package com.resonance.app.audio

import kotlin.math.ceil
import kotlin.math.max

enum class AccentState { ACCENT, NORMAL, SOFT, MUTED }

enum class ClickSound(val label: String) { WOOD("Wood"), SOFT("Soft"), BEEP("Beep"), RIM("Rim") }

/** Subdivision patterns as onset fractions within one beat. */
enum class Subdivision(val label: String, val onsets: DoubleArray) {
    QUARTER("Quarter", doubleArrayOf(0.0)),
    EIGHTHS("Eighths", doubleArrayOf(0.0, 0.5)),
    TRIPLETS("Triplets", doubleArrayOf(0.0, 1.0 / 3, 2.0 / 3)),
    SIXTEENTHS("Sixteenths", doubleArrayOf(0.0, 0.25, 0.5, 0.75)),
    SWING("Swing", doubleArrayOf(0.0, 2.0 / 3)),
    CUSTOM("Custom", doubleArrayOf(0.0, 0.25, 0.5, 0.75));
}

/** Immutable metronome settings, swapped atomically into the audio thread. */
data class MetronomeConfig(
    val bpm: Int = 100,
    val beats: Int = 4,
    val denominator: Int = 4,
    val subdivision: Subdivision = Subdivision.QUARTER,
    /** Sounding mask over the four sixteenth slots for [Subdivision.CUSTOM]. */
    val customMask: List<Boolean> = listOf(true, false, true, false),
    val accents: List<AccentState> = defaultAccents(4),
    val sound: ClickSound = ClickSound.WOOD,
    val volume: Float = 0.8f,
    val countInBars: Int = 0,
    val trainerEnabled: Boolean = false,
    val trainerEveryBars: Int = 4,
    val trainerStep: Int = 4,
    val trainerTarget: Int = 160,
    val silentEnabled: Boolean = false,
    val silentPlayBars: Int = 3,
    val silentMuteBars: Int = 1,
) {
    companion object {
        fun defaultAccents(n: Int): List<AccentState> =
            List(n) { if (it == 0) AccentState.ACCENT else AccentState.NORMAL }
    }
}

/** One scheduled click. [level] 0 = accent, 1 = normal, 2 = soft. */
data class Tick(val beat: Int, val sub: Int, val level: Int, val audible: Boolean, val bar: Int, val bpm: Int, val countIn: Boolean)

/**
 * Sample-accurate scheduler. It is driven *only* by the number of frames rendered, so it
 * cannot drift against the audio clock and does not depend on Handlers or Timers.
 * Fractional sample remainders are carried in a double accumulator.
 */
class MetronomeScheduler(private val sampleRate: Int) {
    @Volatile var config: MetronomeConfig = MetronomeConfig()

    private var untilNext = 0.0
    private var beat = 0
    private var sub = 0
    private var bar = 0
    private var countInLeft = 0
    private var currentBpm = 0
    private var started = false

    fun reset() { untilNext = 0.0; beat = 0; sub = 0; bar = 0; started = false }

    private fun subOnsets(c: MetronomeConfig) = if (countInLeft > 0) Subdivision.QUARTER.onsets else c.subdivision.onsets

    /**
     * Advance by [frames] samples, calling [emit] with the in-block sample offset of every tick.
     */
    fun render(frames: Int, emit: (offset: Int, tick: Tick) -> Unit) {
        val c = config
        if (!started) {
            started = true
            currentBpm = c.bpm
            countInLeft = c.countInBars
            bar = 0; beat = 0; sub = 0
        }
        if (!c.trainerEnabled) currentBpm = c.bpm
        while (untilNext < frames) {
            val cfg = config
            val offset = max(0, ceil(untilNext).toInt())
            val onsets = subOnsets(cfg)
            if (sub >= onsets.size) sub = 0
            val inCount = countInLeft > 0
            val beatState = cfg.accents.getOrElse(beat) { AccentState.NORMAL }
            val level: Int
            var audible: Boolean
            if (sub == 0) {
                level = when (if (inCount && beatState == AccentState.MUTED) AccentState.NORMAL else beatState) {
                    AccentState.ACCENT -> 0
                    AccentState.NORMAL -> 1
                    else -> 2
                }
                audible = inCount || beatState != AccentState.MUTED
            } else {
                level = 2
                audible = if (cfg.subdivision == Subdivision.CUSTOM) cfg.customMask.getOrElse(sub) { true } else true
            }
            if (!inCount && cfg.silentEnabled) {
                val cycle = (cfg.silentPlayBars + cfg.silentMuteBars).coerceAtLeast(1)
                if (bar % cycle >= cfg.silentPlayBars) audible = false
            }
            emit(offset, Tick(beat, sub, level, audible, bar, currentBpm, inCount))

            // duration of this slot
            val beatSamples = 60.0 / currentBpm.coerceAtLeast(1) * (4.0 / cfg.denominator) * sampleRate
            val nextOnset = if (sub + 1 < onsets.size) onsets[sub + 1] else 1.0
            untilNext += (nextOnset - onsets[sub]) * beatSamples

            // advance position
            sub++
            if (sub >= onsets.size) {
                sub = 0
                beat++
                if (beat >= cfg.beats) {
                    beat = 0
                    if (countInLeft > 0) countInLeft-- else {
                        bar++
                        if (cfg.trainerEnabled && cfg.trainerEveryBars > 0 && bar % cfg.trainerEveryBars == 0) {
                            currentBpm = (currentBpm + cfg.trainerStep).coerceAtMost(max(cfg.trainerTarget, cfg.bpm))
                        }
                    }
                }
            }
        }
        untilNext -= frames
    }
}
