package com.resonance.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.resonance.app.MainActivity
import com.resonance.app.R
import com.resonance.app.ResonanceApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground service with a media-style notification. Holding it keeps the process (and the
 * audio threads) alive when the screen is off so the metronome and drone keep running.
 */
class PracticeService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val channelId = "practice"
    private var watchJob: kotlinx.coroutines.Job? = null
    private var lastStartId = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(channelId, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        val session = (application as ResonanceApp).session
        if (intent?.action == ACTION_STOP) session.stopAll()
        // Every start must reach startForeground: the system kills the app if a service requested with
        // startForegroundService() is stopped first. So the service always goes foreground, then stops itself.
        val n = build("Practice running")
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(1, n)
        } catch (e: Exception) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        watchJob?.cancel()
        watchJob = scope.launch {
            val summary = launch {
                session.activeSummary.collect { text ->
                    val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
                    nm.notify(1, build(text.ifBlank { "Practice running" }))
                }
            }
            // Stop once nothing has been active for a moment; short gaps between notes keep the service up.
            session.anyActive.collectLatest { active ->
                if (!active) {
                    delay(IDLE_STOP_MS)
                    summary.cancel()
                    // Passing the start id means a start that is already on its way keeps the service alive.
                    stopSelf(startId)
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun build(text: String): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(
            this, 1, Intent(this, PracticeService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .addAction(0, getString(R.string.notif_stop), stop)
            .setStyle(androidx.media.app.NotificationCompat.MediaStyle().setShowActionsInCompactView(0))
            .build()
    }

    /** Swiping the app away from recents ends the session. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        (application as ResonanceApp).session.stopAll()
        stopSelf(lastStartId)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    companion object {
        const val ACTION_STOP = "com.resonance.app.STOP"
        private const val IDLE_STOP_MS = 400L
    }
}
