package com.resonance.app.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.tanh

/** One sounding note request. [id] keeps a voice's phase/envelope stable while the note list changes. */
data class VoiceSpec(val id: Int, val freq: Double, val volume: Float)

data class BeatEvent(val seq: Long = 0, val beat: Int = 0, val sub: Int = 0, val bar: Int = 0, val bpm: Int = 0, val countIn: Boolean = false, val audible: Boolean = false)

/** One analysed microphone frame. [freq] is null when no stable pitch was found. */
data class PitchFrame(val freq: Double?, val rms: Float, val timeMs: Long)

data class RecordedFile(val file: File, val durationMs: Long)

/**
 * The one shared audio engine. It owns:
 *  - an output thread (AudioTrack, low-latency, float PCM) that sums the metronome, drone
 *    voices and the tone generator into a master mixer with a soft limiter;
 *  - an input thread (AudioRecord) that feeds the YIN pitch detector and, optionally, the recorder.
 *
 * Latency note: AudioTrack with PERFORMANCE_MODE_LOW_LATENCY and a 256-frame write size is used
 * instead of Oboe/NDK to keep the project buildable with no native toolchain. Typical latency is
 * 20-40 ms on modern devices versus 10-20 ms with Oboe; click *spacing* is sample-exact either way.
 */
class ResonanceEngine(private val context: Context) {
    companion object {
        const val SR = 48_000
        private const val BLOCK = 256
        private const val MAX_CLICKS = 8
        private const val MAX_VOICES = 16
        private const val HOP = 1024
        private const val FRAME = 2048
    }

    // ---------------- observable state ----------------
    private val _beat = MutableStateFlow(BeatEvent())
    val beat: StateFlow<BeatEvent> = _beat
    private val _pitch = MutableStateFlow<PitchFrame?>(null)
    val pitch: StateFlow<PitchFrame?> = _pitch
    private val _micLevel = MutableStateFlow(0f)
    val micLevel: StateFlow<Float> = _micLevel
    private val _recordingMs = MutableStateFlow(0L)
    val recordingMs: StateFlow<Long> = _recordingMs
    private val _micError = MutableStateFlow(false)
    val micError: StateFlow<Boolean> = _micError

    // ---------------- control (written from UI, read by audio threads) ----------------
    @Volatile private var metroRunning = false
    @Volatile private var notes: List<VoiceSpec> = emptyList()
    @Volatile var noteWave = Waveform.ORGAN
    @Volatile var noteVolume = 0.8f
    @Volatile var masterVolume = 1f
    @Volatile var duck = 1f
    @Volatile private var metroResetPending = false
    @Volatile var gateSensitivity = 0.5f
    @Volatile var feedbackGuard = true
    private var beatSeq = 0L

    private val scheduler = MetronomeScheduler(SR)

    private val clicks: Array<Array<FloatArray>> = Array(ClickSound.values().size) { s ->
        Array(3) { l -> Synth.click(ClickSound.values()[s], l, SR) }
    }

    // ---------------- output side ----------------
    private val clickBuf = arrayOfNulls<FloatArray>(MAX_CLICKS)
    private val clickPos = IntArray(MAX_CLICKS)
    private val clickDelay = IntArray(MAX_CLICKS)
    private val clickGain = FloatArray(MAX_CLICKS)
    // polyphonic note voices (tone generator + drone share this pool)
    private val vId = IntArray(MAX_VOICES) { -1 }
    private val vFreq = DoubleArray(MAX_VOICES)
    private val vTarget = FloatArray(MAX_VOICES)
    private val vPhase = DoubleArray(MAX_VOICES)
    private val vAmp = FloatArray(MAX_VOICES)
    private var appliedNotes: List<VoiceSpec>? = null
    private val attackCoef = (1.0 - exp(-1.0 / (SR * 0.03))).toFloat()
    private val releaseCoef = (1.0 - exp(-1.0 / (SR * 0.12))).toFloat()
    private val monitorRing = SampleRing()
    @Volatile private var recordIncludeOutput = true

    private val outLock = Object()
    private var outThread: Thread? = null
    @Volatile private var outRunning = false

    fun setMetronome(config: MetronomeConfig) { scheduler.config = config }

    fun setMetronomeRunning(on: Boolean) {
        if (on && !metroRunning) metroResetPending = true
        metroRunning = on
        if (on) ensureOutput()
    }

    /** Replaces the set of sounding notes. Notes that disappear release smoothly; new ones fade in. */
    fun setNotes(list: List<VoiceSpec>) {
        notes = list
        if (list.isNotEmpty()) ensureOutput()
    }

    val outputActive: Boolean get() = metroRunning || notes.isNotEmpty()

    private fun ensureOutput() {
        synchronized(outLock) {
            if (outThread == null) {
                outRunning = true
                outThread = Thread({ outputLoop() }, "resonance-out").apply {
                    priority = Thread.MAX_PRIORITY
                    start()
                }
            } else {
                outLock.notifyAll()
            }
        }
    }

    private fun outputLoop() {
        var track: AudioTrack? = null
        try {
            val minBuf = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
            val t = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
                )
                .setAudioFormat(
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(SR)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .setBufferSizeInBytes(max(minBuf, BLOCK * 4 * 2))
                .build()
            track = t
            val buf = FloatArray(BLOCK)
            var idleBlocks = 0
            t.play()
            while (outRunning) {
                val peak = render(buf, BLOCK)
                val written = t.write(buf, 0, BLOCK, AudioTrack.WRITE_BLOCKING)
                if (written < 0) throw IllegalStateException("AudioTrack write failed: $written")
                if (!outputActive && peak < 1e-5f) idleBlocks++ else idleBlocks = 0
                if (idleBlocks > SR / BLOCK / 2) {
                    t.pause(); t.flush()
                    synchronized(outLock) {
                        while (outRunning && !outputActive) outLock.wait(500)
                    }
                    idleBlocks = 0
                    if (outRunning) t.play()
                }
            }
        } catch (_: InterruptedException) {
        } catch (e: Throwable) {
            // Never let an audio-device hiccup take the whole app down; the next play request restarts the thread.
            Log.e("Resonance", "output loop stopped", e)
        } finally {
            runCatching { track?.stop() }
            runCatching { track?.release() }
            synchronized(outLock) { outThread = null }
        }
    }

    /** Maps the requested notes onto voice slots (audio thread). */
    private fun reconcile(cur: List<VoiceSpec>) {
        val claimed = BooleanArray(MAX_VOICES)
        for (v in 0 until MAX_VOICES) vTarget[v] = 0f
        for (spec in cur) {
            var slot = -1
            for (v in 0 until MAX_VOICES) if (vId[v] == spec.id && !claimed[v]) { slot = v; break }
            if (slot < 0) for (v in 0 until MAX_VOICES) if (!claimed[v] && vId[v] == -1) { slot = v; break }
            if (slot < 0) { // steal the quietest unclaimed voice
                var best = Float.MAX_VALUE
                for (v in 0 until MAX_VOICES) if (!claimed[v] && vAmp[v] < best) { best = vAmp[v]; slot = v }
            }
            if (slot < 0) continue
            claimed[slot] = true
            vId[slot] = spec.id
            vFreq[slot] = spec.freq
            vTarget[slot] = spec.volume
        }
    }

    private fun addClick(offset: Int, tick: Tick, cfg: MetronomeConfig) {
        var slot = (0 until MAX_CLICKS).firstOrNull { clickBuf[it] == null }
        if (slot == null) slot = 0
        clickBuf[slot] = clicks[cfg.sound.ordinal][tick.level]
        clickPos[slot] = 0
        clickDelay[slot] = offset
        clickGain[slot] = cfg.volume
    }

    /** Renders one block into [out]; returns its peak level. Runs on the audio thread only. */
    private fun render(out: FloatArray, n: Int): Float {
        java.util.Arrays.fill(out, 0, n, 0f)

        if (metroResetPending) { scheduler.reset(); metroResetPending = false }
        if (metroRunning) {
            val cfg = scheduler.config
            scheduler.render(n) { off, t ->
                if (t.audible) addClick(off, t, cfg)
                if (t.sub == 0) {
                    beatSeq++
                    _beat.value = BeatEvent(beatSeq, t.beat, t.sub, t.bar, t.bpm, t.countIn, t.audible)
                }
            }
        }
        // clicks
        for (v in 0 until MAX_CLICKS) {
            val b = clickBuf[v] ?: continue
            var pos = clickPos[v]
            var delay = clickDelay[v]
            val g = clickGain[v]
            for (i in 0 until n) {
                if (delay > 0) { delay--; continue }
                if (pos >= b.size) break
                out[i] += b[pos++] * g
            }
            if (pos >= b.size) clickBuf[v] = null
            clickPos[v] = pos; clickDelay[v] = delay
        }
        // notes: phase accumulation with an attack/release envelope per voice (no clicks)
        val cur = notes
        if (cur !== appliedNotes) { appliedNotes = cur; reconcile(cur) }
        val wave = noteWave
        val level = 0.22f * noteVolume
        for (v in 0 until MAX_VOICES) {
            if (vId[v] == -1 && vAmp[v] == 0f) continue
            val tgt = vTarget[v] * level
            val inc = vFreq[v] / SR
            var ph = vPhase[v]
            var amp = vAmp[v]
            for (i in 0 until n) {
                amp += (tgt - amp) * (if (tgt > amp) attackCoef else releaseCoef)
                ph += inc
                if (ph >= 1.0) ph -= 1.0
                out[i] += Synth.sample(wave, ph) * amp
            }
            vPhase[v] = ph
            if (vTarget[v] == 0f && amp < 1e-5f) { amp = 0f; vId[v] = -1 }
            vAmp[v] = amp
        }
        // master gain + soft limiter
        val g = masterVolume * duck
        var peak = 0f
        for (i in 0 until n) {
            val x = out[i] * g
            val a = abs(x)
            val y = if (a < 0.8f) x else Math.signum(x) * (0.8f + 0.2f * tanh((a - 0.8f) / 0.2f))
            out[i] = y
            if (abs(y) > peak) peak = abs(y)
        }
        if (recordingActive && recordIncludeOutput) monitorRing.write(out, n)
        return peak
    }

    // ---------------- input side ----------------
    @Volatile private var tunerWanted = false
    @Volatile private var recordingActive = false
    @Volatile private var inWant = false
    private var inThread: Thread? = null
    private val inLock = Any()
    private val writerLock = Any()
    private var writer: WavWriter? = null

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun setTunerActive(on: Boolean) {
        tunerWanted = on
        if (!on) { _pitch.value = null }
        refreshInput()
    }

    /**
     * Decides whether the input thread should run. Start/stop can come in quick succession (opening and
     * leaving the Tune screen), so the thread itself restarts if it is still wanted when it winds down.
     */
    private fun refreshInput() {
        synchronized(inLock) {
            inWant = (tunerWanted || recordingActive) && hasMicPermission()
            if (inWant && inThread == null) startInputThread()
        }
    }

    private fun startInputThread() { // inLock must be held
        _micError.value = false
        inThread = Thread({ inputLoop() }, "resonance-in").apply { priority = Thread.MAX_PRIORITY; start() }
    }

    private fun openRecord(): AudioRecord? {
        val minBuf = AudioRecord.getMinBufferSize(SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val size = max(minBuf, 8192 * 4)
        for (src in intArrayOf(MediaRecorder.AudioSource.UNPROCESSED, MediaRecorder.AudioSource.MIC)) {
            try {
                val r = AudioRecord(src, SR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT, size)
                if (r.state == AudioRecord.STATE_INITIALIZED) return r
                r.release()
            } catch (_: SecurityException) {
                return null
            } catch (_: Exception) {
                // try the next audio source
            }
        }
        return null
    }

    private fun inputLoop() {
        var rec: AudioRecord? = null
        try {
            rec = openRecord()
            val recorder = rec ?: run { _micError.value = true; inWant = false; return }
            val yin = Yin(SR, FRAME)
            val tracker = PitchTracker()
            val window = FloatArray(FRAME)
            val chunk = FloatArray(HOP)
            val mon = FloatArray(HOP)
            val pcm = ShortArray(HOP)
            val t0 = System.nanoTime()
            recorder.startRecording()
            while (inWant) {
                var got = 0
                while (got < HOP && inWant) {
                    val r = recorder.read(chunk, got, HOP - got, AudioRecord.READ_BLOCKING)
                    if (r < 0) { _micError.value = true; inWant = false; break }
                    if (r == 0) { Thread.sleep(5); continue }
                    got += r
                }
                if (got < HOP) break
                System.arraycopy(window, HOP, window, 0, FRAME - HOP)
                System.arraycopy(chunk, 0, window, FRAME - HOP, HOP)

                synchronized(writerLock) {
                    val w = writer
                    if (recordingActive && w != null) {
                        if (recordIncludeOutput) monitorRing.read(mon, HOP) else java.util.Arrays.fill(mon, 0f)
                        for (i in 0 until HOP) pcm[i] = ((chunk[i] + mon[i]).coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                        try {
                            w.write(pcm, HOP)
                            _recordingMs.value = w.durationMs
                        } catch (e: java.io.IOException) {
                            Log.e("Resonance", "recording write failed", e)
                        }
                    }
                }

                val rms = yin.rms(window).toFloat()
                _micLevel.value = (rms * 8f).coerceIn(0f, 1f)
                if (tunerWanted) {
                    var gate = 0.03f * (1f - gateSensitivity) + 0.0015f
                    if (feedbackGuard && outputActive) gate *= 3f
                    var freq: Double? = null
                    if (rms > gate) {
                        val res = yin.detect(window)
                        if (res.freq in 40.0..4500.0 && res.confidence >= 0.85) freq = res.freq
                    }
                    val stable = tracker.update(freq)
                    _pitch.value = PitchFrame(stable, rms, (System.nanoTime() - t0) / 1_000_000)
                }
            }
        } catch (e: Throwable) {
            Log.e("Resonance", "input loop stopped", e)
            _micError.value = true
            inWant = false
        } finally {
            runCatching { rec?.stop() }
            runCatching { rec?.release() }
            _micLevel.value = 0f
            synchronized(inLock) {
                inThread = null
                if (inWant) startInputThread() // wanted again while winding down
            }
        }
    }

    // ---------------- recorder ----------------
    fun startRecording(file: File, includeOutput: Boolean): Boolean {
        if (!hasMicPermission() || recordingActive) return false
        try {
            file.parentFile?.mkdirs()
            synchronized(writerLock) {
                writer = WavWriter(file, SR)
                recordIncludeOutput = includeOutput
                monitorRing.clear()
                _recordingMs.value = 0
                recordingActive = true
            }
        } catch (e: Exception) {
            Log.e("Resonance", "cannot start recording", e)
            return false
        }
        refreshInput()
        return true
    }

    fun stopRecording(): RecordedFile? {
        val result = synchronized(writerLock) {
            val w = writer
            recordingActive = false
            writer = null
            if (w == null) null else {
                val dur = w.durationMs
                runCatching { w.finish() }
                RecordedFile(w.file, dur)
            }
        }
        refreshInput()
        return result
    }

    val isRecording: Boolean get() = recordingActive

    fun release() {
        outRunning = false
        inWant = false
        synchronized(outLock) { outLock.notifyAll() }
    }
}
