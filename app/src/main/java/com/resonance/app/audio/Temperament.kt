package com.resonance.app.audio

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.round

enum class TemperamentType(val label: String, val short: String) {
    EQUAL("Equal", "Equal"),
    JUST_MAJOR("Just (major)", "Just major"),
    JUST_MINOR("Just (minor)", "Just minor"),
    PYTHAGOREAN("Pythagorean", "Pythagorean"),
    MEANTONE("Meantone (1/4 comma)", "Meantone"),
    WERCKMEISTER("Werckmeister III", "Werckmeister"),
    KIRNBERGER("Kirnberger III", "Kirnberger"),
    CUSTOM("Custom", "Custom");
}

/**
 * Tuning systems expressed as cents offsets from equal temperament, per scale degree
 * (0 = key center). The key center is anchored at its equal-tempered pitch, so A4 only
 * equals the reference when the key is A or the temperament is Equal.
 * Historical tables (Werckmeister, Kirnberger) are defined on C and are rotated to the chosen key.
 */
object Temperaments {
    private fun cents(ratio: Double) = 1200.0 * ln(ratio) / ln(2.0)

    private fun fromRatios(vararg r: Double): DoubleArray =
        DoubleArray(12) { cents(r[it]) - 100.0 * it }

    private fun fromAbsolute(vararg c: Double): DoubleArray =
        DoubleArray(12) { c[it] - 100.0 * it }

    private fun meantone(fifth: Double): DoubleArray = DoubleArray(12) { d ->
        var n = (d * 7) % 12
        if (n > 8) n -= 12
        var c = (n * fifth) % 1200.0
        if (c < 0) c += 1200.0
        // keep the value near the equal-tempered position
        var off = c - 100.0 * d
        if (off > 600) off -= 1200.0
        if (off < -600) off += 1200.0
        off
    }

    private val justMajor = fromRatios(
        1.0, 16.0 / 15, 9.0 / 8, 6.0 / 5, 5.0 / 4, 4.0 / 3, 45.0 / 32, 3.0 / 2, 8.0 / 5, 5.0 / 3, 9.0 / 5, 15.0 / 8
    )
    private val justMinor = fromRatios(
        1.0, 16.0 / 15, 10.0 / 9, 6.0 / 5, 5.0 / 4, 4.0 / 3, 64.0 / 45, 3.0 / 2, 8.0 / 5, 27.0 / 16, 16.0 / 9, 15.0 / 8
    )
    private val pythagorean = fromRatios(
        1.0, 256.0 / 243, 9.0 / 8, 32.0 / 27, 81.0 / 64, 4.0 / 3, 729.0 / 512, 3.0 / 2, 128.0 / 81, 27.0 / 16, 16.0 / 9, 243.0 / 128
    )
    private val quarterComma = meantone(cents(5.0) / 4.0)
    private val werckmeister = fromAbsolute(
        0.0, 90.225, 192.18, 294.135, 390.225, 498.045, 588.27, 696.09, 792.18, 888.27, 996.09, 1092.18
    )
    private val kirnberger = fromAbsolute(
        0.0, 90.225, 193.157, 294.135, 386.314, 498.045, 590.224, 696.578, 792.18, 889.735, 996.09, 1088.269
    )

    /** Offsets (cents vs equal) for degrees 0..11 above the key center. */
    fun offsets(type: TemperamentType, custom: List<Double>): DoubleArray = when (type) {
        TemperamentType.EQUAL -> DoubleArray(12)
        TemperamentType.JUST_MAJOR -> justMajor
        TemperamentType.JUST_MINOR -> justMinor
        TemperamentType.PYTHAGOREAN -> pythagorean
        TemperamentType.MEANTONE -> quarterComma
        TemperamentType.WERCKMEISTER -> werckmeister
        TemperamentType.KIRNBERGER -> kirnberger
        TemperamentType.CUSTOM -> DoubleArray(12) { custom.getOrElse(it) { 0.0 } }
    }
}

/** A concrete tuning: reference pitch + temperament + key center. Immutable value. */
data class Tuning(
    val a4: Double = 440.0,
    val type: TemperamentType = TemperamentType.EQUAL,
    val key: Int = 0,
    val custom: List<Double> = List(12) { 0.0 },
) {
    private val offs: DoubleArray = Temperaments.offsets(type, custom)

    /** Cents offset from equal temperament for a concert pitch class. */
    fun offsetCents(pitchClass: Int): Double =
        if (type == TemperamentType.CUSTOM) offs[((pitchClass % 12) + 12) % 12] else offs[((pitchClass - key) % 12 + 12) % 12]

    /**
     * Size in cents of an interval of [semitones] above any root, in this temperament
     * (the root is treated as the key center). Used by drones and the interval trainer.
     */
    fun intervalCents(semitones: Int): Double {
        val deg = ((semitones % 12) + 12) % 12
        val oct = Math.floorDiv(semitones, 12)
        val off = if (type == TemperamentType.CUSTOM) offs[(key + deg) % 12] - offs[key] else offs[deg]
        return oct * 1200.0 + deg * 100.0 + off
    }

    /** Target frequency of a concert MIDI note in this tuning. */
    fun freq(midi: Int, fineCents: Double = 0.0): Double =
        PitchMath.equalFreq(midi.toDouble(), a4) * 2.0.pow((offsetCents(PitchMath.pitchClass(midi)) + fineCents) / 1200.0)

    /** The tuned note closest to [freq] and the signed cents distance to it. */
    fun nearest(freq: Double): Pair<Int, Double> {
        val base = round(PitchMath.freqToMidi(freq, a4)).toInt()
        var best = base
        var bestCents = PitchMath.cents(freq, freq(base))
        for (m in (base - 1)..(base + 1)) {
            val c = PitchMath.cents(freq, freq(m))
            if (abs(c) < abs(bestCents)) { best = m; bestCents = c }
        }
        return best to bestCents
    }
}
