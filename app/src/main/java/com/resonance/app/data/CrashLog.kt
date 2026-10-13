package com.resonance.app.data

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps a record of uncaught exceptions in app-private storage so a crash can be shared from Settings.
 * Nothing leaves the device unless the user shares the report.
 */
object CrashLog {
    private const val MAX_BYTES = 256 * 1024L
    private const val MARKER = "=== Crash "

    private fun stamp(ms: Long = System.currentTimeMillis()) = SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date(ms))

    private fun dir(context: Context) = File(context.filesDir, "crashes").also { it.mkdirs() }
    fun file(context: Context) = File(dir(context), "crash-log.txt")

    /** Records every uncaught exception, then lets the system handle the crash as usual. */
    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching { record(file(app), thread.name, e, describe(app)) }
            previous?.uncaughtException(thread, e)
        }
    }

    /** Appends one crash to [file]. When the log grows past its limit the oldest entries are dropped. */
    fun record(file: File, threadName: String, e: Throwable, details: String) {
        val trace = StringWriter().also { e.printStackTrace(PrintWriter(it, true)) }
        val entry = "$MARKER${stamp()} ===\n$details\nThread: $threadName\n$trace\n"
        val old = if (file.exists()) file.readText() else ""
        var text = old + entry
        while (text.length > MAX_BYTES) {
            val next = text.indexOf(MARKER, MARKER.length)
            if (next < 0) break
            text = text.substring(next)
        }
        file.writeText(text)
    }

    fun count(file: File): Int = if (file.exists()) file.readText().split(MARKER).size - 1 else 0

    fun clear(context: Context) { file(context).delete() }

    private fun describe(context: Context): String {
        val version = runCatching {
            val p = context.packageManager.getPackageInfo(context.packageName, 0)
            "${p.versionName} (${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(p)})"
        }.getOrDefault("?")
        return "App: ${context.packageName} $version\nDevice: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    }

    /**
     * Builds the file that gets shared: the recorded crashes plus the reasons Android itself logged for
     * recent exits of the app (these also cover native crashes, freezes and low-memory kills).
     */
    fun buildReport(context: Context): File {
        val out = File(dir(context), "resonance-crash-report.txt")
        val log = file(context)
        out.writeText(buildString {
            append("Resonance crash report, ${stamp()}\n${describe(context)}\n\n")
            append(if (log.exists()) log.readText() else "No crashes recorded by the app.\n")
            append("\n=== Recent exits recorded by Android ===\n")
            append(systemExits(context))
        })
        return out
    }

    private fun systemExits(context: Context): String {
        if (Build.VERSION.SDK_INT < 30) return "Not available before Android 11.\n"
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val exits = am.getHistoricalProcessExitReasons(context.packageName, 0, 15)
            if (exits.isEmpty()) "None.\n" else exits.joinToString("") { x ->
                val trace = if (x.reason == ApplicationExitInfo.REASON_ANR || x.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) {
                    runCatching { x.traceInputStream?.use { s -> s.reader().readText().take(20_000) } }.getOrNull()
                } else null
                "${stamp(x.timestamp)}  ${reasonName(x.reason)}  ${x.description ?: ""}\n" + (trace?.let { "$it\n" } ?: "")
            }
        }.getOrElse { Log.e("Resonance", "cannot read exit reasons", it); "Unavailable.\n" }
    }

    private fun reasonName(reason: Int) = when (reason) {
        ApplicationExitInfo.REASON_CRASH -> "crash"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "native crash"
        ApplicationExitInfo.REASON_ANR -> "not responding"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "low memory"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "excessive resource use"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "closed by user"
        ApplicationExitInfo.REASON_USER_STOPPED -> "user stopped"
        ApplicationExitInfo.REASON_SIGNALED -> "killed by signal"
        ApplicationExitInfo.REASON_EXIT_SELF -> "exited itself"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "permission change"
        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "app updated"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "failed to start"
        else -> "other ($reason)"
    }
}
