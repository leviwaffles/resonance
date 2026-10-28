package com.resonance.app.data

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The accent color Themed Launcher (com.themedlauncher) publishes through its AccentProvider.
 * One row: accent (ARGB int), primary, dark.
 */
object LauncherAccent {
    private val uri: Uri = Uri.parse("content://com.themedlauncher.accent")

    private val state = MutableStateFlow<Color?>(null)

    /** Last accent read; null when the launcher isn't installed or doesn't answer. */
    val current: StateFlow<Color?> = state

    fun read(context: Context): Color? = try {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val column = c.getColumnIndex("accent")
            if (column >= 0 && c.moveToFirst()) Color(c.getInt(column)) else null
        }
    } catch (e: Exception) {
        // Launcher missing, provider changed or refused: fall back to the picked accent.
        null
    }

    fun refresh(context: Context): Color? = read(context).also { state.value = it }

    /** Re-reads whenever the launcher reports a change (if it calls notifyChange). */
    fun observe(context: Context, onChange: () -> Unit) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                refresh(context)
                onChange()
            }
        }
        try {
            context.contentResolver.registerContentObserver(uri, true, observer)
        } catch (e: SecurityException) {
            // Not observable; refreshes on app start and resume still apply.
        }
    }
}
