package com.resonance.app

import com.resonance.app.audio.PitchMath
import org.junit.Assert.assertEquals
import org.junit.Test

class PitchMathTest {
    @Test fun a4IsReference() {
        assertEquals(440.0, PitchMath.equalFreq(69.0, 440.0), 1e-9)
        assertEquals(442.0, PitchMath.equalFreq(69.0, 442.0), 1e-9)
    }

    @Test fun octaveDoubles() {
        assertEquals(880.0, PitchMath.equalFreq(81.0, 440.0), 1e-9)
        assertEquals(1200.0, PitchMath.cents(880.0, 440.0), 1e-9)
    }

    @Test fun centsOfSemitone() {
        assertEquals(100.0, PitchMath.cents(PitchMath.equalFreq(70.0, 440.0), 440.0), 1e-9)
    }

    @Test fun names() {
        assertEquals("A4", PitchMath.fullName(69))
        assertEquals("C4", PitchMath.fullName(60))
        assertEquals("C#3", PitchMath.fullName(49))
        assertEquals(60, PitchMath.midiOf(0, 4))
        assertEquals(11, PitchMath.pitchClass(-1))
    }

    @Test fun transpositionRoundTrip() {
        // Bb trumpet: concert Bb4 (70) is written C5 (72)
        assertEquals(72, PitchMath.toWritten(70, 2))
        assertEquals(70, PitchMath.toConcert(72, 2))
    }

    @Test fun tempoMarkings() {
        assertEquals("Largo", PitchMath.tempoMarking(50))
        assertEquals("Allegro", PitchMath.tempoMarking(120))
        assertEquals("Presto", PitchMath.tempoMarking(180))
    }

    @Test fun centsLabels() {
        assertEquals("In tune", PitchMath.centsLabel(3.0, 5))
        assertEquals("Sharp +12\u00A2", PitchMath.centsLabel(12.0, 5))
        assertEquals("Flat -8\u00A2", PitchMath.centsLabel(-8.0, 5))
    }
}
