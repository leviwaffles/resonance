package com.resonance.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import kotlin.math.PI
import kotlin.math.cos

/**
 * Plays a recording with scrubbing, A-B looping and 50-125 % speed.
 * Time-stretching is a basic overlap-add (50 % Hann grains): pitch is preserved, but
 * speeds far from 100 % can sound slightly phasey. A WSOLA upgrade is on the roadmap.
 */
class RecordingPlayer(private val sampleRate: Int = ResonanceEngine.SR) {
    private val _position = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _position
    private val _playing = MutableStateFlow(false)
    val playing: StateFlow<Boolean> = _playing

    @Volatile private var source: WavFile? = null
    @Volatile private var length = 0
    @Volatile var speed = 1.0
    @Volatile private var pos = 0.0
    @Volatile private var loopStart = -1
    @Volatile private var loopEnd = -1
    @Volatile private var run = false
    private var thread: Thread? = null

    val durationMs: Long get() = length * 1000L / sampleRate

    /** Opens [file] for playback. Samples are read from disk while playing, so long takes use no extra memory. */
    fun load(file: File) {
        release()
        val s = WavFile(file)
        source = s; length = s.size; pos = 0.0; _position.value = 0
    }

    /** Stops playback and closes the file. */
    fun release() { stop(); source?.close(); source = null; length = 0 }

    fun setLoop(startMs: Long?, endMs: Long?) {
        if (startMs == null || endMs == null || endMs <= startMs) { loopStart = -1; loopEnd = -1; return }
        loopStart = (startMs * sampleRate / 1000).toInt(); loopEnd = (endMs * sampleRate / 1000).toInt()
    }

    fun seekMs(ms: Long) {
        pos = (ms * sampleRate / 1000.0).coerceIn(0.0, length.toDouble())
        _position.value = ms
    }

    fun play() {
        if (run || length == 0) return
        if (pos >= length - 1) pos = 0.0
        run = true
        _playing.value = true
        thread = Thread({ loop() }, "resonance-play").also { it.start() }
    }

    fun pause() { run = false; _playing.value = false }

    fun stop() { pause(); thread?.join(300); thread = null }

    private fun loop() {
        val grain = 2048
        val hop = grain / 2
        val win = FloatArray(grain) { (0.5 - 0.5 * cos(2.0 * PI * it / grain)).toFloat() }
        val tail = FloatArray(hop)
        val out = FloatArray(hop)
        val buf = ShortArray(grain)
        var track: AudioTrack? = null
        try {
            val src = source ?: return
            val minBuf = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
            val t = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(maxOf(minBuf, hop * 4 * 4))
                .build()
            track = t
            t.play()
            while (run) {
                val start = pos.toInt()
                src.read(start, buf, grain)
                for (i in 0 until hop) {
                    val sa = buf[i] / 32768f * win[i]
                    val sb = buf[hop + i] / 32768f * win[hop + i]
                    out[i] = tail[i] + sa
                    tail[i] = sb
                }
                if (t.write(out, 0, hop, AudioTrack.WRITE_BLOCKING) < 0) break
                pos += hop * speed
                if (loopEnd > 0 && pos >= loopEnd) pos = loopStart.toDouble()
                if (pos >= src.size) { run = false }
                _position.value = (pos * 1000 / sampleRate).toLong()
            }
        } catch (e: Throwable) {
            // An uncaught exception on this thread would take the whole app down; playback just stops instead.
            Log.e("Resonance", "playback stopped", e)
        } finally {
            runCatching { track?.stop() }
            runCatching { track?.release() }
            _playing.value = false
            run = false
        }
    }
}
