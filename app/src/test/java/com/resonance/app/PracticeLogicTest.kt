package com.resonance.app

import com.resonance.app.audio.Synth
import com.resonance.app.audio.Waveform
import com.resonance.app.audio.ClickSound
import com.resonance.app.ui.theme.AccentColors
import com.resonance.app.ui.theme.InkLight
import com.resonance.app.ui.theme.PaperLight
import com.resonance.app.ui.theme.PaperDark
import com.resonance.app.ui.theme.accentForDark
import com.resonance.app.ui.theme.contrastRatio
import com.resonance.app.ui.theme.onAccentFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PracticeLogicTest {
    @Test fun twelveAccentsDefaultFirst() {
        assertEquals(12, AccentColors.size)
        assertEquals(0x05, (AccentColors[0].red * 255).toInt())
        assertEquals(0x14, (AccentColors[0].green * 255).toInt())
        assertEquals(0x36, (AccentColors[0].blue * 255).toInt())
    }

    @Test fun textOnEveryAccentReachesAtLeastThreeToOne() {
        // WCAG AA for large/bold UI text is 3:1; the best of paper/black is always chosen.
        AccentColors.forEach { c ->
            val best = maxOf(contrastRatio(onAccentFor(c), c), 0.0)
            assertTrue("accent $c contrast $best", best >= 3.0)
            assertEquals(maxOf(contrastRatio(PaperLight, c), contrastRatio(InkLight, c)), best, 1e-9)
        }
    }

    @Test fun accentsAreReadableOnDarkBackground() {
        AccentColors.forEach { c ->
            val shown = accentForDark(c)
            assertTrue("accent $c -> $shown", contrastRatio(shown, PaperDark) >= 4.5)
        }
    }

    @Test fun waveformsStayInRange() {
        for (w in Waveform.values()) for (i in 0 until 200) {
            val s = Synth.sample(w, i / 200.0)
            assertTrue("$w $s", abs(s) <= 1.2f)
        }
    }

    @Test fun clicksStartAndEndNearZero() {
        for (s in ClickSound.values()) for (l in 0..2) {
            val c = Synth.click(s, l, 48_000)
            assertTrue(abs(c.first()) < 0.05f)
            assertTrue(abs(c.last()) < 0.05f)
        }
    }
}

