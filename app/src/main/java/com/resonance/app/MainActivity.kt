package com.resonance.app

import android.graphics.Color
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.resonance.app.ui.AppRoot

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent { AppRoot(vm) }
    }

    /**
     * Leaving the app (home, app switcher, back) stops the drone and tone. A screen-off stop keeps
     * everything running so the metronome and drone can play with the display off.
     */
    override fun onStop() {
        super.onStop()
        val interactive = getSystemService(PowerManager::class.java)?.isInteractive ?: true
        if (!isChangingConfigurations && interactive) vm.session.stopDrone()
    }

    override fun onResume() {
        super.onResume()
        vm.session.refreshMic()
        com.resonance.app.data.LauncherAccent.refresh(this)
    }
}
