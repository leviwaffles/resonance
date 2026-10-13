package com.resonance.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.resonance.app.MainViewModel
import com.resonance.app.R
import com.resonance.app.ui.theme.AccentButton
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.InkHairline
import com.resonance.app.ui.theme.LocalAccent
import com.resonance.app.ui.theme.Paper
import com.resonance.app.ui.theme.ResType
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(vm: MainViewModel) {
    val session = vm.session
    val settings by session.settings.collectAsStateWithLifecycle()
    val granted by session.micGranted.collectAsStateWithLifecycle()
    val pager = rememberPagerState { 3 }
    val scope = rememberCoroutineScope()
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { session.refreshMic() }
    fun finish() = session.updateSettings { it.copy(onboardingDone = true) }

    Column(Modifier.fillMaxSize().background(Paper).safeDrawingPadding().padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            AccentButton("Skip", { finish() }, filled = false)
        }
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
                when (page) {
                    0 -> {
                        com.resonance.app.ui.theme.HeroText(stringResource(R.string.app_name))
                        Text(stringResource(R.string.tagline), style = ResType.title)
                        Caption("A tuner, drone, tone generator, metronome and recorder that share one audio engine, so you can hold a drone, keep time and watch your intonation at once.")
                    }
                    1 -> {
                        Text("Microphone", style = ResType.title)
                        Caption("The tuner and recorder listen through your microphone. Audio stays on your device. The metronome, drone and tone generator work without it.")
                        AccentButton(
                            if (granted) "Microphone allowed" else "Allow microphone",
                            {
                                val p = mutableListOf(Manifest.permission.RECORD_AUDIO)
                                if (Build.VERSION.SDK_INT >= 33) p += Manifest.permission.POST_NOTIFICATIONS
                                permissions.launch(p.toTypedArray())
                            },
                            Modifier.fillMaxWidth(), enabled = !granted,
                        )
                    }
                    else -> {
                        Text("Pick an accent", style = ResType.title)
                        Caption("One color highlights what is active. You can change it any time in Settings.")
                        AccentSwatches(settings.accentIndex) { session.setAccent(it) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            repeat(3) { i ->
                Box(Modifier.size(8.dp).background(if (pager.currentPage == i) LocalAccent.current else InkHairline, CircleShape))
            }
        }
        AccentButton(
            if (pager.currentPage == 2) "Start practising" else "Next",
            { if (pager.currentPage == 2) finish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            Modifier.fillMaxWidth(),
        )
    }
}
