package com.resonance.app.audio

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

/**
 * Stabilises raw YIN output: holds through brief dropouts, rejects isolated octave jumps,
 * median-filters, then exponentially smooths in the log-frequency domain.
 */
class PitchTracker(private val smoothing: Double = 0.45) {
    private val window = ArrayDeque<Double>()
    private var last: Double? = null
    private var smooth: Double? = null
    private var misses = 0
    private var octavePending = 0

    fun reset() { window.clear(); last = null; smooth = null; misses = 0; octavePending = 0 }

    private fun cents(a: Double, b: Double) = 1200.0 * ln(a / b) / ln(2.0)

    /** Feed a detection (null/0 = none). Returns the stabilised frequency or null when silent. */
    fun update(freq: Double?): Double? {
        if (freq == null || freq <= 0.0) {
            misses++
            if (misses > 6) { reset(); return null }
            return smooth
        }
        misses = 0
        val prev = last
        if (prev != null) {
            val c = cents(freq, prev)
            val isOctaveJump = abs(abs(c) - 1200.0) < 40.0
            if (isOctaveJump) {
                octavePending++
                if (octavePending < 4) return smooth
            }
        }
        octavePending = 0
        last = freq
        window.addLast(freq)
        if (window.size > 5) window.removeFirst()
        val median = window.sorted()[window.size / 2]
        val s = smooth
        smooth = if (s == null || abs(cents(median, s)) > 60.0) {
            window.clear(); window.addLast(median); median
        } else {
            s * (median / s).pow(smoothing)
        }
        return smooth
    }
}
