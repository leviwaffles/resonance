package com.resonance.app

import com.resonance.app.audio.TemperamentType
import com.resonance.app.audio.Tuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class TemperamentTest {
    @Test fun equalHasNoOffsets() {
        val t = Tuning(440.0, TemperamentType.EQUAL, 0)
        for (pc in 0 until 12) assertEquals(0.0, t.offsetCents(pc), 1e-9)
    }

    @Test fun justMajorThirdIsAbout14CentsFlat() {
        val t = Tuning(440.0, TemperamentType.JUST_MAJOR, 0)
        assertEquals(-13.686, t.offsetCents(4), 0.01)
        assertEquals(1.955, t.offsetCents(7), 0.01)
    }

    @Test fun meantoneThirdIsPure() {
        val t = Tuning(440.0, TemperamentType.MEANTONE, 0)
        assertEquals(-13.686, t.offsetCents(4), 0.01)
        assertEquals(-3.42, t.offsetCents(7), 0.02)
    }

    @Test fun keyRotatesTheTable() {
        val inC = Tuning(440.0, TemperamentType.JUST_MAJOR, 0)
        val inG = Tuning(440.0, TemperamentType.JUST_MAJOR, 7)
        // the major third above the key center is the same size whatever the key
        assertEquals(inC.offsetCents(4), inG.offsetCents(11), 1e-9)
        assertEquals(0.0, inG.offsetCents(7), 1e-9)
    }

    @Test fun intervalCentsAddsOctaves() {
        val t = Tuning(440.0, TemperamentType.JUST_MAJOR, 0)
        assertEquals(t.intervalCents(4) + 1200.0, t.intervalCents(16), 1e-9)
        assertEquals(701.955, t.intervalCents(7), 0.01)
    }

    @Test fun nearestFindsTemperedNote() {
        val t = Tuning(440.0, TemperamentType.JUST_MAJOR, 0)
        val e4 = t.freq(64)
        val (note, cents) = t.nearest(e4)
        assertEquals(64, note)
        assertEquals(0.0, cents, 1e-6)
        val (note2, cents2) = t.nearest(e4 * Math.pow(2.0, 10.0 / 1200.0))
        assertEquals(64, note2)
        assertEquals(10.0, cents2, 1e-6)
    }

    @Test fun referencePitchScalesEverything() {
        val a = Tuning(440.0).freq(60)
        val b = Tuning(442.0).freq(60)
        assertEquals(442.0 / 440.0, b / a, 1e-9)
    }

    @Test fun historicalTablesAreWithinAQuarterSemitone() {
        for (type in listOf(TemperamentType.WERCKMEISTER, TemperamentType.KIRNBERGER, TemperamentType.PYTHAGOREAN)) {
            val t = Tuning(440.0, type, 0)
            for (pc in 0 until 12) assertTrue("$type $pc", abs(t.offsetCents(pc)) < 25.0)
        }
    }

    @Test fun customTableIsAbsoluteByPitchClass() {
        val custom = List(12) { if (it == 9) -10.0 else 0.0 }
        val t = Tuning(440.0, TemperamentType.CUSTOM, 3, custom)
        assertEquals(-10.0, t.offsetCents(9), 1e-9)
        assertEquals(0.0, t.offsetCents(0), 1e-9)
    }
}
