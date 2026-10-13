package com.resonance.app

import com.resonance.app.ui.screens.FIFTHS
import com.resonance.app.ui.screens.keySignature
import org.junit.Assert.assertEquals
import org.junit.Test

class CircleOfFifthsTest {
    @Test fun coversEveryPitchClassOnce() {
        assertEquals((0..11).toList(), FIFTHS.sorted())
    }

    @Test fun eachStepIsAFifth() {
        for (i in 0 until 12) assertEquals(7, (FIFTHS[(i + 1) % 12] - FIFTHS[i] + 12) % 12)
    }

    @Test fun keySignatures() {
        assertEquals("No \u266F/\u266D", keySignature(0))
        assertEquals("1\u266F", keySignature(7))   // G
        assertEquals("2\u266F", keySignature(2))   // D
        assertEquals("1\u266D", keySignature(5))   // F
        assertEquals("2\u266D", keySignature(10))  // Bb
        assertEquals("6\u266F", keySignature(6))   // F#
        assertEquals("5\u266D", keySignature(1))   // Db
    }
}
