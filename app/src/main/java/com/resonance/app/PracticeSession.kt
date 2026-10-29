package com.resonance.app

import android.content.Context
import com.resonance.app.audio.AccentState
import com.resonance.app.audio.AudioFocusController
import com.resonance.app.audio.ClickSound
import com.resonance.app.audio.FocusEvent
import com.resonance.app.audio.GraphPoint
import com.resonance.app.audio.MetronomeConfig
import com.resonance.app.audio.PitchMath
import com.resonance.app.audio.ResonanceEngine
import com.resonance.app.audio.Subdivision
import com.resonance.app.audio.TemperamentType
import com.resonance.app.audio.Tuning
import com.resonance.app.audio.VoiceSpec
import com.resonance.app.audio.Waveform
import com.resonance.app.data.DroneQuality
import com.resonance.app.data.DroneState
import com.resonance.app.data.DroneVoice
import com.resonance.app.data.FocusBehavior
import com.resonance.app.data.RecordingsRepository
import com.resonance.app.data.Settings
import com.resonance.app.data.SettingsRepository
import com.resonance.app.data.Setup
import com.resonance.app.data.SetupsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.pow
import kotlin.math.roundToInt

data class TunerReading(val freq: Double, val targetMidi: Int, val cents: Double, val timeMs: Long)

/** Shared sound options for the notes pad. [freq] is a typed frequency that sounds until stopped. */
data class ToneState(
    val wave: Waveform = Waveform.ORGAN,
    val fineCents: Int = 0,
    val freq: Double? = null,
)

/**
 * Which notes are sounding: fingers down ([pressed]) and latched by Hold ([latched]). Notes are keys: semitones
 * above C of the drone's root octave, so 12 is the C an octave up and -1 the B below (swiping round the wheel
 * past C changes octave).
 */
data class NoteState(
    val hold: Boolean = false,
    val pressed: Set<Int> = emptySet(),
    val latched: Set<Int> = emptySet(),
) {
    val active: Set<Int> get() = pressed + latched
}

/**
 * Global state holder shared by every tool. Reference pitch, transposition, temperament, key
 * center and the current target note live here (settings are persisted via DataStore), so
 * changing any of them in one place updates the tuner, drone, tone generator and charts.
 */
class PracticeSession(
    private val context: Context,
    val engine: ResonanceEngine,
    private val settingsRepo: SettingsRepository,
    val setupsRepo: SetupsRepository,
    val recordingsRepo: RecordingsRepository,
) {
    /** Uncaught errors in background work are logged instead of crashing the app. */
    val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            kotlinx.coroutines.CoroutineExceptionHandler { _, e -> android.util.Log.e("Resonance", "session error", e) },
    )

    // ---- shared settings / tuning ----
    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded

    // ---- tools ----
    private val _metronome = MutableStateFlow(MetronomeConfig())
    val metronome: StateFlow<MetronomeConfig> = _metronome
    private val _drone = MutableStateFlow(DroneState())
    val drone: StateFlow<DroneState> = _drone
    private val _tone = MutableStateFlow(ToneState())
    val tone: StateFlow<ToneState> = _tone

    private val _metroRunning = MutableStateFlow(false)
    val metroRunning: StateFlow<Boolean> = _metroRunning
    private val _notes = MutableStateFlow(NoteState())
    val notes: StateFlow<NoteState> = _notes
    private val _extra = MutableStateFlow<List<Pair<Int, Double>>>(emptyList())
    private val _sounding = MutableStateFlow(false)
    /** True while any note (wheel, typed frequency, chart or interval preview) is sounding. */
    val sounding: StateFlow<Boolean> = _sounding
    /** Kept for older call sites: the drone is now just "notes are sounding". */
    val droneRunning: StateFlow<Boolean> = _sounding
    private var extraJob: kotlinx.coroutines.Job? = null
    private var extraSeq = 10_000
    private val _tunerRunning = MutableStateFlow(false)
    val tunerRunning: StateFlow<Boolean> = _tunerRunning
    private val _recording = MutableStateFlow(false)
    val recording: StateFlow<Boolean> = _recording
    private val _micGranted = MutableStateFlow(engine.hasMicPermission())
    val micGranted: StateFlow<Boolean> = _micGranted

    // ---- tuner ----
    private val _reading = MutableStateFlow<TunerReading?>(null)
    val reading: StateFlow<TunerReading?> = _reading
    private val _history = MutableStateFlow<List<GraphPoint>>(emptyList())
    val history: StateFlow<List<GraphPoint>> = _history
    private val _lock = MutableStateFlow<Int?>(null)
    /** Concert MIDI note the tuner is locked to, or null. */
    val lock: StateFlow<Int?> = _lock
    private val _target = MutableStateFlow<Int?>(null)
    /** The current target note (concert MIDI): locked note, else the last detected note. */
    val targetNote: StateFlow<Int?> = _target

    /** True while anything is making sound or recording (drives the service and "now playing"). */
    val anyActive: StateFlow<Boolean> = MutableStateFlow(false)
    private val anyActiveFlow get() = anyActive as MutableStateFlow<Boolean>

    private val focus = AudioFocusController(context) { onFocus(it) }
    private data class Paused(val metro: Boolean, val latched: Set<Int>, val freq: Double?)
    private var pausedByFocus: Paused? = null
    private val taps = ArrayDeque<Long>()

    init {
        scope.launch {
            settingsRepo.settings.collect { s ->
                val first = !_loaded.value
                val prevClick = _settings.value.clickSound
                _settings.value = s
                engine.gateSensitivity = s.gateSensitivity
                engine.feedbackGuard = s.feedbackGuard
                if (first || s.clickSound != prevClick) _metronome.value = _metronome.value.copy(sound = s.clickSound)
                _loaded.value = true
            }
        }
        scope.launch { _metronome.collect { engine.setMetronome(it) } }
        scope.launch {
            combine(_notes, _drone, _settings, _tone, _extra) { n, d, st, t, x -> noteSpecs(n, d, st, t, x) }
                .collect { engine.setNotes(it); _sounding.value = it.isNotEmpty() }
        }
        scope.launch { _tone.collect { engine.noteWave = it.wave } }
        scope.launch {
            engine.pitch.collect { f ->
                if (f == null) { _reading.value = null; return@collect }
                val st = _settings.value
                val hz = f.freq
                if (hz == null) {
                    _reading.value = null
                    val h = _history.value
                    if (h.isNotEmpty() && h.last().cents != null) _history.value = trim(h + GraphPoint(f.timeMs, null, null), f.timeMs)
                } else {
                    val lock = _lock.value
                    val (note, cents) = if (lock != null) lock to PitchMath.cents(hz, st.tuning.freq(lock)) else st.tuning.nearest(hz)
                    _reading.value = TunerReading(hz, note, cents, f.timeMs)
                    _target.value = note
                    _history.value = trim(_history.value + GraphPoint(f.timeMs, cents.coerceIn(-60.0, 60.0).toFloat(), note), f.timeMs)
                }
            }
        }
        scope.launch {
            combine(_metroRunning, _sounding, _recording) { m, d, r -> m || d || r }
                .distinctUntilChanged().collect { anyActiveFlow.value = it }
        }
        scope.launch {
            combine(_metroRunning, _sounding) { m, d -> m || d }
                .distinctUntilChanged().collect { if (it) focus.acquire() else focus.release() }
        }
    }

    private fun trim(list: List<GraphPoint>, now: Long): List<GraphPoint> {
        val cut = now - 10_000
        val i = list.indexOfFirst { it.timeMs >= cut }
        return if (i <= 0) list else list.subList(i, list.size)
    }

    // ================= settings mutators =================
    fun updateSettings(t: (Settings) -> Settings) { scope.launch { settingsRepo.update(t) } }
    fun setAccent(i: Int) = updateSettings { it.copy(accentIndex = i) }
    fun setA4(v: Double) = updateSettings { it.copy(a4 = v.coerceIn(400.0, 480.0)) }
    fun setTranspose(semis: Int) = updateSettings { it.copy(transpose = semis) }
    fun setTemperament(t: TemperamentType) = updateSettings { it.copy(temperament = t) }
    fun setKey(k: Int) = updateSettings { it.copy(key = k) }
    fun setCustomOffset(pc: Int, cents: Double) = updateSettings { s ->
        s.copy(custom = s.custom.toMutableList().also { it[pc] = cents.coerceIn(-50.0, 50.0) })
    }
    fun resetSettings() { scope.launch { settingsRepo.reset() } }
    fun refreshMic() { _micGranted.value = engine.hasMicPermission() }

    // ================= tuner =================
    fun setTunerRunning(on: Boolean) {
        if (on && !engine.hasMicPermission()) return
        _tunerRunning.value = on
        engine.setTunerActive(on)
        if (!on) { _reading.value = null; _history.value = emptyList() }
    }
    /** Called after the mic permission result while the Tune screen is showing. */
    fun setTunerActiveOnScreen() { setTunerRunning(true) }
    fun toggleLock() { _lock.value = if (_lock.value != null) null else _target.value }
    fun lockNote(concertMidi: Int?) { _lock.value = concertMidi; if (concertMidi != null) _target.value = concertMidi }

    // ================= metronome =================
    fun setMetronomeRunning(on: Boolean) { _metroRunning.value = on; engine.setMetronomeRunning(on) }
    fun updateMetronome(t: (MetronomeConfig) -> MetronomeConfig) { _metronome.value = t(_metronome.value) }
    fun setBpm(b: Int) = updateMetronome { it.copy(bpm = b.coerceIn(20, 300)) }
    fun setBeats(n: Int) = updateMetronome { c ->
        val beats = n.coerceIn(1, 12)
        c.copy(beats = beats, accents = List(beats) { c.accents.getOrNull(it) ?: AccentState.NORMAL })
    }
    fun setDenominator(d: Int) = updateMetronome { it.copy(denominator = d) }
    fun cycleAccent(i: Int) = updateMetronome { c ->
        val current = c.accents.getOrNull(i) ?: return@updateMetronome c
        val next = when (current) {
            AccentState.ACCENT -> AccentState.NORMAL
            AccentState.NORMAL -> AccentState.SOFT
            AccentState.SOFT -> AccentState.MUTED
            AccentState.MUTED -> AccentState.ACCENT
        }
        c.copy(accents = c.accents.toMutableList().also { it[i] = next })
    }
    fun setSubdivision(s: Subdivision) = updateMetronome { it.copy(subdivision = s) }
    fun setSound(s: ClickSound) = updateMetronome { it.copy(sound = s) }

    /** Tap tempo: averages the last few taps; a pause over 2 s starts a new measurement. */
    fun tapTempo(nowMs: Long = System.currentTimeMillis()) {
        if (taps.isNotEmpty() && nowMs - taps.last() > 2000) taps.clear()
        taps.addLast(nowMs)
        while (taps.size > 6) taps.removeFirst()
        if (taps.size >= 2) {
            val avg = (taps.last() - taps.first()).toDouble() / (taps.size - 1)
            setBpm((60000.0 / avg).roundToInt())
        }
    }

    // ================= notes pad (tone generator + drone in one) =================
    private fun updateNotes(t: (NoteState) -> NoteState) { _notes.value = t(_notes.value) }

    /**
     * A finger reached note [key] (see [NoteState]). With Hold on, a tap toggles the note and a swipe ([sweep])
     * latches every note it crosses; with Hold off the note sounds while the finger is on it.
     */
    fun notePress(key: Int, sweep: Boolean = false) {
        val k = clampKey(key)
        _drone.value = _drone.value.copy(rootPc = k.mod(12))
        updateNotes { n ->
            if (n.hold) n.copy(latched = if (!sweep && k in n.latched) n.latched - k else n.latched + k)
            else n.copy(pressed = n.pressed + k)
        }
    }

    fun noteRelease(key: Int) {
        val k = clampKey(key)
        updateNotes { it.copy(pressed = it.pressed - k) }
    }

    /** Keeps swiped-to notes between C1 and C8. */
    private fun clampKey(key: Int): Int {
        val c = PitchMath.midiOf(0, _drone.value.rootOctave)
        return key.coerceIn(24 - c, 108 - c)
    }

    /** Turning Hold off releases everything that was latched. */
    fun setHold(on: Boolean) = updateNotes { if (on) it.copy(hold = true) else it.copy(hold = false, latched = emptySet()) }

    /** Releases every note, typed frequency and preview. */
    fun clearNotes() {
        extraJob?.cancel()
        _extra.value = emptyList()
        _tone.value = _tone.value.copy(freq = null)
        updateNotes { it.copy(pressed = emptySet(), latched = emptySet()) }
    }

    fun setRootOctave(o: Int) { _drone.value = _drone.value.copy(rootOctave = o.coerceIn(1, 6)) }
    fun setDroneQuality(q: DroneQuality) = _drone.update { d ->
        val base = if (q == DroneQuality.CUSTOM) d.voices else q.semitones.map { DroneVoice(it) }
        d.copy(quality = q, voices = base)
    }
    fun updateDroneVoice(i: Int, t: (DroneVoice) -> DroneVoice) = _drone.update { d ->
        d.copy(quality = DroneQuality.CUSTOM, voices = d.voices.toMutableList().also { if (i in it.indices) it[i] = t(it[i]) })
    }
    fun addDroneVoice() = _drone.update { d ->
        if (d.voices.size >= 4) d else d.copy(quality = DroneQuality.CUSTOM, voices = d.voices + DroneVoice(semitones = 4))
    }
    fun removeDroneVoice(i: Int) = _drone.update { d ->
        if (d.voices.size <= 1) d else d.copy(quality = DroneQuality.CUSTOM, voices = d.voices.filterIndexed { idx, _ -> idx != i })
    }
    /** "Follow tuner": latches the detected/locked note as a drone. */
    fun droneFollowTuner() {
        val t = _target.value ?: return
        _drone.value = _drone.value.copy(rootPc = PitchMath.pitchClass(t), rootOctave = PitchMath.octave(t).coerceIn(1, 6))
        updateNotes { it.copy(hold = true, latched = setOf(PitchMath.pitchClass(t))) }
    }

    private inline fun <T> MutableStateFlow<T>.update(t: (T) -> T) { value = t(value) }

    private fun noteSpecs(n: NoteState, d: DroneState, s: Settings, t: ToneState, extra: List<Pair<Int, Double>>): List<VoiceSpec> {
        val tuning = s.tuning
        val fine = 2.0.pow(t.fineCents / 1200.0)
        val out = ArrayList<VoiceSpec>()
        for (key in n.active) {
            val rootFreq = tuning.freq(PitchMath.midiOf(0, d.rootOctave) + key)
            d.voices.forEachIndexed { i, v ->
                if (!v.muted) {
                    val cents = tuning.intervalCents(v.semitones + 12 * v.octave)
                    out.add(VoiceSpec(key * 10 + i, rootFreq * 2.0.pow(cents / 1200.0) * fine, v.volume))
                }
            }
        }
        t.freq?.let { out.add(VoiceSpec(1000, it * fine, 0.9f)) }
        extra.forEach { (id, f) -> out.add(VoiceSpec(id, f, 0.9f)) }
        return out
    }

    fun updateTone(t: (ToneState) -> ToneState) { _tone.value = t(_tone.value) }
    /** Plays a typed frequency until [stopFrequency]. */
    fun playFrequency(hz: Double) { updateTone { it.copy(freq = hz.coerceIn(30.0, 4000.0)) } }
    fun stopFrequency() { updateTone { it.copy(freq = null) } }

    /** Plays a concert note for a moment (used by the temperament chart). */
    fun playConcertNote(concertMidi: Int, ms: Long = 1200) {
        val f = _settings.value.tuning.freq(concertMidi)
        extraJob?.cancel()
        extraJob = scope.launch {
            _extra.value = listOf(extraSeq++ to f)
            delay(ms)
            _extra.value = emptyList()
        }
    }

    /** Interval trainer: plays [semitones] above [baseConcert] in the active temperament. */
    fun playInterval(baseConcert: Int, semitones: Int, harmonic: Boolean) {
        val tuning = _settings.value.tuning
        val f1 = tuning.freq(baseConcert)
        val f2 = f1 * 2.0.pow(tuning.intervalCents(semitones) / 1200.0)
        extraJob?.cancel()
        extraJob = scope.launch {
            if (harmonic) {
                _extra.value = listOf(extraSeq++ to f1, extraSeq++ to f2)
                delay(1800)
            } else {
                _extra.value = listOf(extraSeq++ to f1); delay(900)
                _extra.value = emptyList(); delay(120)
                _extra.value = listOf(extraSeq++ to f2); delay(900)
            }
            _extra.value = emptyList()
        }
    }

    /** Stops every sounding note (used when the user leaves the app). */
    fun stopDrone() = clearNotes()

    // ================= master =================
    val anyRunning: Boolean get() = _metroRunning.value || _sounding.value || _tunerRunning.value
    fun startAll() { setMetronomeRunning(true); setTunerRunning(true) }
    fun stopAll() {
        setMetronomeRunning(false); setTunerRunning(false)
        clearNotes()
        if (_recording.value) stopRecording()
    }

    // ================= recorder =================
    fun startRecording(includeOutput: Boolean): Boolean {
        val file = recordingsRepo.newFile()
        val ok = engine.startRecording(file, includeOutput)
        _recording.value = ok
        return ok
    }
    fun stopRecording() {
        scope.launch {
            val rf = engine.stopRecording()
            _recording.value = false
            if (rf != null) recordingsRepo.add(rf.file, rf.durationMs)
        }
    }

    // ================= setups =================
    fun captureSetup(name: String): Setup {
        val s = _settings.value
        return Setup(name = name, metronome = _metronome.value, drone = _drone.value,
            a4 = s.a4, transpose = s.transpose, temperament = s.temperament, key = s.key)
    }
    fun applySetup(setup: Setup) {
        _metronome.value = setup.metronome.copy(sound = setup.metronome.sound)
        _drone.value = setup.drone
        updateSettings { it.copy(a4 = setup.a4, transpose = setup.transpose, temperament = setup.temperament, key = setup.key) }
    }

    // ================= audio focus =================
    private fun onFocus(e: FocusEvent) {
        when (e) {
            FocusEvent.DUCK -> if (_settings.value.focusBehavior == FocusBehavior.DUCK) engine.duck = 0.25f else pauseForFocus()
            FocusEvent.PAUSE -> pauseForFocus()
            FocusEvent.RESUME -> {
                engine.duck = 1f
                pausedByFocus?.let { p ->
                    if (p.metro) setMetronomeRunning(true)
                    updateNotes { it.copy(latched = p.latched) }
                    _tone.value = _tone.value.copy(freq = p.freq)
                }
                pausedByFocus = null
            }
            FocusEvent.LOST -> { pausedByFocus = null; engine.duck = 1f; stopAll() }
        }
    }
    private fun pauseForFocus() {
        pausedByFocus = Paused(_metroRunning.value, _notes.value.latched, _tone.value.freq)
        setMetronomeRunning(false); clearNotes()
    }

    /** Short summary used by the notification and the "now playing" strip. */
    val activeSummary: StateFlow<String> = MutableStateFlow("").also { out ->
        scope.launch {
            combine(_metroRunning, _sounding, _tunerRunning, _metronome) { m, d, t, cfg ->
                buildList {
                    if (m) add("Metronome ${cfg.bpm}")
                    if (d) add("Notes")
                    if (t) add("Tuner")
                }.joinToString(" \u00B7 ")
            }.collect { out.value = it }
        }
    }
}
