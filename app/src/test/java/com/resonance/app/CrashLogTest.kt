package com.resonance.app

import com.resonance.app.data.CrashLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CrashLogTest {
    private fun temp() = File.createTempFile("crash", ".txt").also { it.delete(); it.deleteOnExit() }

    @Test fun recordsTraceWithCause() {
        val f = temp()
        assertEquals(0, CrashLog.count(f))
        CrashLog.record(f, "main", IllegalStateException("outer", RuntimeException("inner cause")), "App: test")
        val text = f.readText()
        assertEquals(1, CrashLog.count(f))
        assertTrue(text.contains("Thread: main"))
        assertTrue(text.contains("IllegalStateException: outer"))
        assertTrue(text.contains("Caused by: java.lang.RuntimeException: inner cause"))
        assertTrue(text.contains("CrashLogTest"))
    }

    @Test fun appendsAndDropsOldestWhenFull() {
        val f = temp()
        CrashLog.record(f, "t", RuntimeException("first"), "d")
        CrashLog.record(f, "t", RuntimeException("second"), "d")
        assertEquals(2, CrashLog.count(f))
        repeat(120) { CrashLog.record(f, "t", RuntimeException("filler $it " + "x".repeat(4000)), "d") }
        assertTrue(f.length() <= 256 * 1024)
        assertFalse(f.readText().contains("first"))
        assertTrue(f.readText().contains("filler 119"))
        assertTrue(f.readText().startsWith("=== Crash "))
    }
}
