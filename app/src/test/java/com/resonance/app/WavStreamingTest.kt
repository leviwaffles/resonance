package com.resonance.app

import com.resonance.app.audio.PitchAnalysis
import com.resonance.app.audio.Tuning
import com.resonance.app.audio.WavFile
import com.resonance.app.audio.WavReader
import com.resonance.app.audio.WavWriter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

class WavStreamingTest {
    private val sr = 48_000

    private fun tone(n: Int, freq: Double = 440.0) = ShortArray(n) { (sin(2 * PI * freq * it / sr) * 12_000).toInt().toShort() }

    private fun write(samples: ShortArray): File {
        val f = File.createTempFile("resonance", ".wav").also { it.deleteOnExit() }
        WavWriter(f, sr).apply { write(samples, samples.size); finish() }
        return f
    }

    @Test fun blocksReproduceTheFile() {
        val samples = tone(20_001) // odd length, not a multiple of the block size
        val f = write(samples)
        assertEquals(samples.size, WavReader.sampleCount(f))
        val back = ArrayList<Short>()
        WavReader.forEachBlock(f, 4096) { b, n -> for (i in 0 until n) back.add(b[i]) }
        assertArrayEquals(samples, back.toShortArray())
    }

    @Test fun emptyAndMissingData() {
        val f = write(ShortArray(0))
        assertEquals(0, WavReader.sampleCount(f))
        var calls = 0
        WavReader.forEachBlock(f) { _, _ -> calls++ }
        assertEquals(0, calls)
    }

    @Test fun randomAccessPadsWithSilence() {
        val samples = tone(5000)
        WavFile(write(samples)).use { w ->
            assertEquals(5000, w.size)
            val buf = ShortArray(100)
            w.read(1234, buf, 100)
            assertArrayEquals(samples.copyOfRange(1234, 1334), buf)
            w.read(4950, buf, 100) // runs off the end
            assertArrayEquals(samples.copyOfRange(4950, 5000), buf.copyOfRange(0, 50))
            assertTrue(buf.copyOfRange(50, 100).all { it == 0.toShort() })
            w.read(-40, buf, 100) // starts before the beginning
            assertTrue(buf.copyOfRange(0, 40).all { it == 0.toShort() })
            assertArrayEquals(samples.copyOfRange(0, 60), buf.copyOfRange(40, 100))
            w.read(9000, buf, 100)
            assertTrue(buf.all { it == 0.toShort() })
        }
    }

    @Test fun streamedAnalysisMatchesOneShot() {
        val samples = tone(sr * 2 + 777)
        val whole = PitchAnalysis.analyze(samples, sr, Tuning())
        val streamed = PitchAnalysis.Analyzer(sr, Tuning())
        WavReader.forEachBlock(write(samples), 1001) { b, n -> streamed.feed(b, n) } // odd blocks split decimation pairs
        assertEquals(whole, streamed.points)
        val a4 = whole.last()
        assertEquals(69, a4.note); assertTrue(kotlin.math.abs(a4.cents!!) < 2f)
    }
}
