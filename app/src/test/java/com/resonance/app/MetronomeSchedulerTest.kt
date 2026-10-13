package com.resonance.app

import com.resonance.app.audio.AccentState
import com.resonance.app.audio.MetronomeConfig
import com.resonance.app.audio.MetronomeScheduler
import com.resonance.app.audio.Subdivision
import com.resonance.app.audio.Tick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MetronomeSchedulerTest {
    private val sr = 48_000

    private data class At(val pos: Long, val tick: Tick)

    private fun run(cfg: MetronomeConfig, seconds: Double, block: Int = 256): List<At> {
        val s = MetronomeScheduler(sr)
        s.config = cfg
        val out = ArrayList<At>()
        val total = (seconds * sr).toLong()
        var start = 0L
        while (start < total) {
            val b = start
            s.render(block) { off, t -> out.add(At(b + off, t)) }
            start += block
        }
        return out
    }

    @Test fun zeroDriftOverTenMinutes() {
        val ticks = run(MetronomeConfig(bpm = 120), 600.0)
        // 120 BPM => exactly 24000 samples per beat
        ticks.forEachIndexed { k, t -> assertEquals("tick $k", k * 24_000L, t.pos) }
        assertTrue(ticks.size >= 1200)
    }

    @Test fun fractionalTemposStayWithinOneSample() {
        val bpm = 137
        val spb = 60.0 / bpm * sr
        val ticks = run(MetronomeConfig(bpm = bpm), 600.0)
        ticks.forEachIndexed { k, t -> assertTrue("tick $k", abs(t.pos - k * spb) < 1.0) }
    }

    @Test fun blockSizeDoesNotChangeTiming() {
        val a = run(MetronomeConfig(bpm = 97), 30.0, 256).map { it.pos }
        val b = run(MetronomeConfig(bpm = 97), 30.0, 193).map { it.pos }
        assertEquals(a, b)
    }

    @Test fun eighthsSubdivideTheBeat() {
        val ticks = run(MetronomeConfig(bpm = 120, subdivision = Subdivision.EIGHTHS), 2.0)
        assertEquals(0L, ticks[0].pos); assertEquals(12_000L, ticks[1].pos); assertEquals(24_000L, ticks[2].pos)
        assertEquals(0, ticks[1].tick.beat); assertEquals(1, ticks[1].tick.sub)
    }

    @Test fun tripletsAndSwing() {
        val trip = run(MetronomeConfig(bpm = 60, subdivision = Subdivision.TRIPLETS), 1.5)
        assertEquals(0L, trip[0].pos); assertEquals(16_000L, trip[1].pos); assertEquals(32_000L, trip[2].pos); assertEquals(48_000L, trip[3].pos)
        val swing = run(MetronomeConfig(bpm = 60, subdivision = Subdivision.SWING), 1.5)
        assertEquals(32_000L, swing[1].pos); assertEquals(48_000L, swing[2].pos)
    }

    @Test fun accentsAndBarsAdvance() {
        val cfg = MetronomeConfig(bpm = 240, beats = 3, accents = listOf(AccentState.ACCENT, AccentState.SOFT, AccentState.MUTED))
        val t = run(cfg, 3.0).map { it.tick }
        assertEquals(listOf(0, 1, 2, 0, 1, 2), t.take(6).map { it.beat })
        assertEquals(0, t[0].level); assertEquals(2, t[1].level)
        assertFalse(t[2].audible)
        assertEquals(1, t[3].bar)
    }

    @Test fun denominatorEightHalvesBeatLength() {
        val ticks = run(MetronomeConfig(bpm = 120, beats = 6, denominator = 8, accents = MetronomeConfig.defaultAccents(6)), 1.0)
        assertEquals(12_000L, ticks[1].pos)
    }

    @Test fun countInRunsFirstThenBarsStartAtZero() {
        val cfg = MetronomeConfig(bpm = 240, beats = 2, accents = MetronomeConfig.defaultAccents(2), countInBars = 1)
        val t = run(cfg, 3.0).map { it.tick }
        assertTrue(t[0].countIn && t[1].countIn)
        assertFalse(t[2].countIn)
        assertEquals(0, t[2].bar)
    }

    @Test fun tempoTrainerRaisesBpmEveryNBars() {
        val cfg = MetronomeConfig(bpm = 120, beats = 1, accents = MetronomeConfig.defaultAccents(1),
            trainerEnabled = true, trainerEveryBars = 2, trainerStep = 10, trainerTarget = 140)
        val t = run(cfg, 12.0).map { it.tick }
        assertEquals(120, t[0].bpm); assertEquals(120, t[1].bpm)
        assertEquals(130, t[2].bpm)
        assertEquals(140, t[4].bpm)
        assertEquals(140, t.last().bpm) // capped at target
    }

    @Test fun silentBarsMuteTheConfiguredBars() {
        val cfg = MetronomeConfig(bpm = 240, beats = 1, accents = MetronomeConfig.defaultAccents(1),
            silentEnabled = true, silentPlayBars = 2, silentMuteBars = 1)
        val t = run(cfg, 3.0).map { it.tick }
        assertEquals(listOf(true, true, false, true, true, false), t.take(6).map { it.audible })
    }

    @Test fun customPatternMasksSlots() {
        val cfg = MetronomeConfig(bpm = 60, subdivision = Subdivision.CUSTOM, customMask = listOf(true, false, true, false))
        val t = run(cfg, 1.0).map { it.tick }
        assertEquals(listOf(true, false, true, false), t.take(4).map { it.audible })
    }
}
