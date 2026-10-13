package com.resonance.app.audio

import kotlin.math.abs
import kotlin.math.sqrt

/** Result of one pitch analysis frame. [freq] is 0 when no pitch was found. */
data class YinResult(val freq: Double, val confidence: Double)

/**
 * YIN pitch detector (de Cheveigné & Kawahara, 2002) with absolute threshold and
 * parabolic interpolation for sub-cent resolution.
 */
class Yin(
    private val sampleRate: Int,
    private val frameSize: Int = 2048,
    private val threshold: Double = 0.12,
    minFreq: Double = 60.0,
) {
    private val half = frameSize / 2
    private val tauMax = minOf(half - 2, (sampleRate / minFreq).toInt())
    private val diff = FloatArray(half)
    private val cmnd = FloatArray(half)

    fun rms(buf: FloatArray, n: Int = frameSize): Double {
        var s = 0.0
        for (i in 0 until n) s += buf[i] * buf[i]
        return sqrt(s / n)
    }

    /** Analyse the first [frameSize] samples of [buf]. */
    fun detect(buf: FloatArray): YinResult {
        // 1. difference function
        for (tau in 1..tauMax) {
            var sum = 0.0
            for (i in 0 until half) {
                val d = (buf[i] - buf[i + tau]).toDouble()
                sum += d * d
            }
            diff[tau] = sum.toFloat()
        }
        // 2. cumulative mean normalised difference
        cmnd[0] = 1f
        var running = 0.0
        for (tau in 1..tauMax) {
            running += diff[tau]
            cmnd[tau] = if (running == 0.0) 1f else (diff[tau] * tau / running).toFloat()
        }
        // 3. absolute threshold: first dip below threshold, then descend to its local minimum
        var tauEst = -1
        var tau = 2
        while (tau < tauMax) {
            if (cmnd[tau] < threshold) {
                while (tau + 1 < tauMax && cmnd[tau + 1] < cmnd[tau]) tau++
                tauEst = tau
                break
            }
            tau++
        }
        if (tauEst < 0) {
            // fall back to global minimum if reasonably periodic
            var min = Float.MAX_VALUE
            for (t in 2 until tauMax) if (cmnd[t] < min) { min = cmnd[t]; tauEst = t }
            if (min > 0.35f) return YinResult(0.0, 1.0 - min.coerceAtMost(1f))
        }
        // 4. parabolic interpolation
        val better = if (tauEst in 1 until tauMax) {
            val s0 = cmnd[tauEst - 1].toDouble()
            val s1 = cmnd[tauEst].toDouble()
            val s2 = cmnd[tauEst + 1].toDouble()
            val denom = 2.0 * (2.0 * s1 - s2 - s0)
            if (abs(denom) < 1e-12) tauEst.toDouble() else tauEst + (s2 - s0) / denom
        } else tauEst.toDouble()
        return YinResult(sampleRate / better, 1.0 - cmnd[tauEst].toDouble())
    }
}
