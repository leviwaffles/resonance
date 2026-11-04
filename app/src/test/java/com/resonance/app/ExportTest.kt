package com.resonance.app

import com.resonance.app.audio.Mp3Encoder
import com.resonance.app.data.ExportFormat
import com.resonance.app.data.RecordingExport
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class ExportTest {
    private val sr = 48_000

    private fun tone(seconds: Int) = ShortArray(sr * seconds) { (sin(2 * PI * 440 * it / sr) * 12_000).toInt().toShort() }

    @Test fun mp3HasValidFramesAtTheChosenBitrate() {
        val pcm = tone(2)
        val enc = Mp3Encoder(sr, bitrateKbps = 160)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(enc.bufferFor(4096))
        var i = 0
        while (i < pcm.size) {
            val n = minOf(4096, pcm.size - i)
            out.write(buf, 0, enc.encode(pcm.copyOfRange(i, i + n), n, buf))
            i += n
        }
        out.write(buf, 0, enc.finish(buf))
        val mp3 = out.toByteArray()
        // first frame header: sync, MPEG-1 Layer III, 160 kbps (index 10), 48 kHz (index 1), mono
        assertEquals(0xFF, mp3[0].toInt() and 0xFF)
        assertEquals(0xFA, mp3[1].toInt() and 0xFE)
        assertEquals(10, (mp3[2].toInt() and 0xF0) shr 4)
        assertEquals(1, (mp3[2].toInt() and 0x0C) shr 2)
        assertEquals(3, (mp3[3].toInt() and 0xC0) shr 6)
        // 2 s at 160 kbps is about 40 KB
        assertTrue("size ${mp3.size}", mp3.size in 36_000..46_000)
    }

    @Test fun wavHeaderDescribesMono16BitAt48k() {
        val h = ByteBuffer.wrap(RecordingExport.wavHeader(1000)).order(ByteOrder.LITTLE_ENDIAN)
        assertArrayEquals("RIFF".toByteArray(), RecordingExport.wavHeader(1000).copyOfRange(0, 4))
        assertEquals(36 + 2000, h.getInt(4))
        assertEquals(1, h.getShort(22).toInt()) // channels
        assertEquals(sr, h.getInt(24))
        assertEquals(16, h.getShort(34).toInt())
        assertEquals(2000, h.getInt(40))
    }

    @Test fun fileNamesAreSafe() {
        assertEquals("Take Oct 28, 12-03.mp3", RecordingExport.fileName("Take Oct 28, 12:03", ExportFormat.MP3))
        assertEquals("a-b-c.wav", RecordingExport.fileName("a/b\\c", ExportFormat.WAV))
        assertEquals("Recording.m4a", RecordingExport.fileName("  ", ExportFormat.M4A))
    }
}
