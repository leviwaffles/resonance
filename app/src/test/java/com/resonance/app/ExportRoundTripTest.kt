package com.resonance.app

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.resonance.app.audio.WavWriter
import com.resonance.app.data.ExportFormat
import com.resonance.app.data.RecordingExport
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

/** Runs each export format end to end on a 3 s take (M4A here uses Robolectric's stand-in codec and muxer). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExportRoundTripTest {
    private fun take(): File {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val f = File(app.filesDir, "take.wav")
        val pcm = ShortArray(48_000 * 3) { (sin(2 * PI * 330 * it / 48_000) * 9_000).toInt().toShort() }
        WavWriter(f, 48_000).apply { write(pcm, pcm.size); finish() }
        return f
    }

    private fun export(format: ExportFormat): Pair<File, Float> {
        val app = ApplicationProvider.getApplicationContext<Application>()
        var last = 0f
        val out = runBlocking { withTimeout(60_000) { RecordingExport.encode(app, take(), "Take 1: test", format) { last = it } } }
        return out to last
    }

    @Test fun wav() {
        val (f, p) = export(ExportFormat.WAV)
        assertEquals("Take 1- test.wav", f.name)
        assertEquals(44L + 48_000 * 3 * 2, f.length())
        assertEquals(1f, p)
    }

    @Test fun mp3() {
        val (f, p) = export(ExportFormat.MP3)
        assertTrue("size ${f.length()}", f.length() in 50_000L..70_000L) // 3 s at 160 kbps = 60 KB
        assertEquals(1f, p)
    }

    @Test fun m4aFinishes() {
        val (f, p) = export(ExportFormat.M4A)
        assertTrue(f.exists())
        assertEquals(1f, p)
    }
}
