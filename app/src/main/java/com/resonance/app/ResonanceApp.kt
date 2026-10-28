package com.resonance.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.content.ContextCompat
import com.resonance.app.audio.ResonanceEngine
import com.resonance.app.data.CrashLog
import com.resonance.app.data.RecordingsRepository
import com.resonance.app.data.SettingsRepository
import com.resonance.app.data.SetupsRepository
import com.resonance.app.service.PracticeService
import kotlinx.coroutines.launch

/** Application class doubling as a tiny manual DI container (see README: Hilt is a roadmap item). */
class ResonanceApp : Application() {
    lateinit var engine: ResonanceEngine
        private set
    lateinit var session: PracticeSession
        private set

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        com.resonance.app.data.LauncherAccent.refresh(this)
        com.resonance.app.data.LauncherAccent.observe(this) {}
        engine = ResonanceEngine(this)
        session = PracticeSession(
            this, engine, SettingsRepository(this), SetupsRepository(this), RecordingsRepository(this)
        )
        // Keep a foreground service alive while anything is sounding or recording. The service stops itself
        // when things go quiet: stopping it from here could beat its startForeground() call, which crashes the app.
        session.scope.launch {
            session.anyActive.collect { active ->
                // Android 12+ refuses to start a foreground service from the background; that must not crash us.
                if (active) runCatching {
                    ContextCompat.startForegroundService(this@ResonanceApp, Intent(this@ResonanceApp, PracticeService::class.java))
                }
            }
        }
        // Haptic tick on the beat.
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        session.scope.launch {
            engine.beat.collect { b ->
                if (b.seq > 0 && b.audible && session.settings.value.haptics && vibrator?.hasVibrator() == true) {
                    vibrator.vibrate(VibrationEffect.createOneShot(12, if (b.beat == 0) 200 else 110))
                }
            }
        }
    }

    override fun onTerminate() {
        engine.release()
        super.onTerminate()
    }
}
