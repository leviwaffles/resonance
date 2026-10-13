package com.resonance.app.audio

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/** Pure helpers for note/frequency/cents conversion. All MIDI numbers are *concert* pitch. */
object PitchMath {
    val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    /** Equal-tempered frequency of a (possibly fractional) MIDI note. */
    fun equalFreq(midi: Double, a4: Double): Double = a4 * 2.0.pow((midi - 69.0) / 12.0)

    /** Fractional MIDI number of a frequency under equal temperament. */
    fun freqToMidi(freq: Double, a4: Double): Double = 69.0 + 12.0 * ln(freq / a4) / ln(2.0)

    /** Signed cents from [ref] to [freq] (positive = sharp). */
    fun cents(freq: Double, ref: Double): Double = 1200.0 * ln(freq / ref) / ln(2.0)

    fun pitchClass(midi: Int): Int = ((midi % 12) + 12) % 12

    /** Octave number in scientific notation (MIDI 60 = C4). */
    fun octave(midi: Int): Int = Math.floorDiv(midi, 12) - 1

    fun noteName(midi: Int): String = NOTE_NAMES[pitchClass(midi)]

    fun fullName(midi: Int): String = noteName(midi) + octave(midi)

    fun midiOf(pitchClass: Int, octave: Int): Int = (octave + 1) * 12 + pitchClass

    /** Display (written) MIDI note for a concert note, given an instrument transposition in semitones. */
    fun toWritten(concertMidi: Int, transpose: Int): Int = concertMidi + transpose

    fun toConcert(writtenMidi: Int, transpose: Int): Int = writtenMidi - transpose

    /** Italian tempo marking for a BPM. */
    fun tempoMarking(bpm: Int): String = when {
        bpm < 40 -> "Grave"
        bpm < 60 -> "Largo"
        bpm < 66 -> "Larghetto"
        bpm < 76 -> "Adagio"
        bpm < 108 -> "Andante"
        bpm < 120 -> "Moderato"
        bpm < 156 -> "Allegro"
        bpm < 176 -> "Vivace"
        bpm < 200 -> "Presto"
        else -> "Prestissimo"
    }

    fun centsLabel(cents: Double, window: Int): String {
        val c = cents.roundToInt()
        return when {
            abs(cents) <= window -> "In tune"
            c > 0 -> "Sharp +$c\u00A2"
            else -> "Flat $c\u00A2"
        }
    }
}
