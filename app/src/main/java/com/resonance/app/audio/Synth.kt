package com.resonance.app.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class Waveform(val label: String) {
    SINE("Sine"), TRIANGLE("Soft triangle"), ORGAN("Organ"), STRING("String");
}

/** Stateless oscillator and click-sample generators. */
object Synth {
    private const val TWO_PI = 2.0 * PI

    /** One sample of [w] for a phase in [0,1). Output is roughly within [-1, 1]. */
    fun sample(w: Waveform, phase: Double): Float {
        val p = phase * TWO_PI
        return when (w) {
            Waveform.SINE -> sin(p).toFloat()
            Waveform.TRIANGLE -> ((sin(p) - sin(3 * p) / 9.0 + sin(5 * p) / 25.0) / 1.08).toFloat()
            Waveform.ORGAN -> ((sin(p) + 0.5 * sin(2 * p) + 0.33 * sin(3 * p) + 0.2 * sin(4 * p) + 0.12 * sin(6 * p)) / 1.8).toFloat()
            Waveform.STRING -> {
                var s = 0.0
                for (k in 1..8) s += sin(k * p) / k
                (s * 0.55).toFloat()
            }
        }
    }

    /** Warm, drone-friendly timbre (fundamental plus gentle partials). */
    fun droneSample(phase: Double): Float {
        val p = phase * TWO_PI
        return ((sin(p) + 0.35 * sin(2 * p) + 0.15 * sin(3 * p)) / 1.5).toFloat()
    }

    /** Pre-render a click. [level] 0 = accent, 1 = normal, 2 = soft. */
    fun click(sound: ClickSound, level: Int, sampleRate: Int): FloatArray {
        val (baseFreq, decay) = when (sound) {
            ClickSound.WOOD -> 950.0 to 0.014
            ClickSound.SOFT -> 620.0 to 0.022
            ClickSound.BEEP -> 1000.0 to 0.05
            ClickSound.RIM -> 1700.0 to 0.012
        }
        val freq = baseFreq * when (level) { 0 -> 1.35; 1 -> 1.0; else -> 0.85 }
        val amp = when (level) { 0 -> 1.0; 1 -> 0.75; else -> 0.4 }
        val n = (decay * 7 * sampleRate).toInt()
        val rnd = java.util.Random(7)
        val out = FloatArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sampleRate
            var s = sin(TWO_PI * freq * t) * exp(-t / decay)
            if (sound == ClickSound.RIM || sound == ClickSound.WOOD) {
                s += (rnd.nextDouble() * 2 - 1) * exp(-t / (decay * 0.3)) * 0.35
            }
            val attack = if (i < 24) i / 24.0 else 1.0 // avoid a hard step at the first sample
            out[i] = (s * amp * attack * 0.9).toFloat()
        }
        return out
    }
}
