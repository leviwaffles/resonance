package com.resonance.app

import com.resonance.app.data.ByronColors
import com.resonance.app.data.ColorPart
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class ByronColorsTest {
    @Test fun savedColorsRoundTrip() {
        val map = ByronColors.defaults + (ColorPart.TUNER to 0xFF123456.toInt())
        assertEquals(map, ByronColors.decode(ByronColors.encode(map)))
    }

    @Test fun missingOrUnknownPartsFallBackToDefaults() {
        assertEquals(ByronColors.defaults, ByronColors.decode(null))
        val d = ByronColors.decode("METRONOME:-1,GONE:5,TUNER:x")
        assertEquals(-1, d[ColorPart.METRONOME])
        assertEquals(ColorPart.TUNER.default, d[ColorPart.TUNER])
        assertEquals(ColorPart.entries.size, d.size)
    }

    @Test fun shuffleGivesEveryPartADifferentColor() {
        val s = ByronColors.shuffled(Random(3))
        assertEquals(ColorPart.entries.toSet(), s.keys)
        assertEquals(s.size, s.values.toSet().size)
    }
}
