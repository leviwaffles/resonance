package com.resonance.app

import com.resonance.app.audio.PitchTracker
import com.resonance.app.audio.PitchMath
import com.resonance.app.audio.Yin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class YinTest {
    private val sr = 48_000

    private fun sine(freq: Double, n: Int = 2048, amp: Double = 0.5, harmonics: Boolean = false) =
        FloatArray(n) { i ->
            var s = sin(2 * PI * freq * i / sr)
            if (harmonics) s = s + 0.5 * sin(4 * PI * freq * i / sr) + 0.3 * sin(6 * PI * freq * i / sr)
            (s * amp).toFloat()
        }

    @Test fun detectsPureTonesWithinTwoCents() {
        val yin = Yin(sr)
        for (f in listOf(82.41, 110.0, 261.63, 440.0, 880.0, 1760.0)) {
            val r = yin.detect(sine(f))
            assertTrue("no pitch at $f", r.freq > 0)
            assertEquals("freq $f", 0.0, PitchMath.cents(r.freq, f), 2.0)
        }
    }

    @Test fun detectsFundamentalOfHarmonicTone() {
        val yin = Yin(sr)
        val r = yin.detect(sine(220.0, harmonics = true))
        assertEquals(0.0, PitchMath.cents(r.freq, 220.0), 2.0)
    }

    @Test fun detectsDetunedPitchSubCent() {
        val yin = Yin(sr)
        val target = 440.0 * Math.pow(2.0, 7.3 / 1200.0)
        val r = yin.detect(sine(target))
        assertEquals(7.3, PitchMath.cents(r.freq, 440.0), 1.0)
    }

    @Test fun noPitchInSilence() {
        val yin = Yin(sr)
        val r = yin.detect(FloatArray(2048))
        assertTrue(r.freq == 0.0 || r.confidence < 0.5)
    }

    @Test fun trackerHoldsThroughShortDropoutsThenClears() {
        val t = PitchTracker()
        repeat(6) { t.update(440.0) }
        assertNotNull(t.update(null))
        repeat(10) { t.update(null) }
        assertNull(t.update(null))
    }

    @Test fun trackerRejectsIsolatedOctaveError() {
        val t = PitchTracker()
        repeat(8) { t.update(440.0) }
        val v = t.update(880.0)!!
        assertEquals(0.0, PitchMath.cents(v, 440.0), 5.0)
    }

    @Test fun trackerFollowsRealNoteChange() {
        val t = PitchTracker()
        repeat(8) { t.update(440.0) }
        var v = 0.0
        repeat(8) { v = t.update(493.88)!! }
        assertEquals(0.0, PitchMath.cents(v, 493.88), 10.0)
    }
}
