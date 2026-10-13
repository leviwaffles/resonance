package com.resonance.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.resonance.app.MainViewModel
import com.resonance.app.audio.PitchMath
import com.resonance.app.data.TunerView
import com.resonance.app.ui.theme.AccentButton
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.Choice
import com.resonance.app.ui.theme.InkSecondary
import com.resonance.app.ui.theme.LocalAccent
import com.resonance.app.ui.theme.ResCard
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.ScreenColumn
import com.resonance.app.ui.theme.Stepper

@Composable
fun TunerScreen(vm: MainViewModel) {
    val session = vm.session
    val settings by session.settings.collectAsStateWithLifecycle()
    val on by session.tunerRunning.collectAsStateWithLifecycle()
    val granted by session.micGranted.collectAsStateWithLifecycle()
    val micError by session.engine.micError.collectAsStateWithLifecycle()
    val reading by session.reading.collectAsStateWithLifecycle()
    val history by session.history.collectAsStateWithLifecycle()
    val lock by session.lock.collectAsStateWithLifecycle()
    val metroOn by session.metroRunning.collectAsStateWithLifecycle()
    val droneOn by session.droneRunning.collectAsStateWithLifecycle()
    var asked by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val permission = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        session.refreshMic()
        if (ok) session.setTunerActiveOnScreen()
    }
    // The tuner listens whenever this screen is visible and the app is in the foreground.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        session.refreshMic()
        if (session.engine.hasMicPermission()) session.setTunerRunning(true)
        else if (!asked) { asked = true; permission.launch(android.Manifest.permission.RECORD_AUDIO) }
        onPauseOrDispose { session.setTunerRunning(false) }
    }
    val ctx = LocalContext.current
    var a4Dialog by remember { mutableStateOf(false) }
    val r = reading

    ScreenColumn(title = "Tune") {
        // headphone hint (dismissible)
        if ((metroOn || droneOn) && on && !settings.headphoneHintDismissed && !headphonesConnected(ctx)) {
            ResCard {
                Caption("Metronome or drone through the speaker can confuse the tuner. Headphones work best.")
                AccentButton("Dismiss", { session.updateSettings { it.copy(headphoneHintDismissed = true) } }, filled = false)
            }
        }
        ResCard {
            val noteText = if (r != null) writtenFull(r.targetMidi, settings.transpose) else "\u2013"
            Column(
                Modifier.fillMaxWidth().clickable { session.toggleLock() }
                    .semantics { contentDescription = "Detected note $noteText. Tap to ${if (lock != null) "unlock" else "lock"} the target note." },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                com.resonance.app.ui.theme.HeroText(noteText)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(if (lock != null) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null, tint = if (lock != null) LocalAccent.current else InkSecondary)
                    Caption(if (lock != null) "Locked to ${writtenFull(lock!!, settings.transpose)} \u00B7 tap to unlock" else "Tap the note to lock it")
                }
            }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    when {
                        !granted -> "Microphone off"
                        micError -> "Microphone unavailable"
                        r != null -> PitchMath.centsLabel(r.cents, settings.inTuneWindow)
                        on -> "Listening\u2026"
                        else -> "Starting\u2026"
                    }, style = ResType.label, textAlign = TextAlign.Center,
                )
                Caption(if (r != null) "%.1f Hz \u00B7 %+.1f\u00A2".format(r.freq, r.cents) else "A4 = ${"%.0f".format(settings.a4)} Hz")
            }
            if (settings.tunerView == TunerView.METER) {
                TunerMeter(r?.cents, settings.inTuneWindow, description = if (r != null) PitchMath.centsLabel(r.cents, settings.inTuneWindow) else "Tuner idle")
            } else {
                val end = history.lastOrNull()?.timeMs ?: 0L
                PitchGraph(history, end - 8000, end, description = "Pitch history, last 8 seconds")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Choice("Meter", settings.tunerView == TunerView.METER, { session.updateSettings { it.copy(tunerView = TunerView.METER) } }, Modifier.weight(1f), compact = true)
                Choice("History", settings.tunerView == TunerView.HISTORY, { session.updateSettings { it.copy(tunerView = TunerView.HISTORY) } }, Modifier.weight(1f), compact = true)
            }
            if (!granted) {
                Caption("The tuner needs the microphone. Audio stays on your device.")
                AccentButton("Allow microphone", { permission.launch(android.Manifest.permission.RECORD_AUDIO) }, Modifier.fillMaxWidth())
            }
            AccentButton("Set drone to this note", { session.droneFollowTuner() }, Modifier.fillMaxWidth(), filled = false, enabled = r != null || lock != null)
        }

        ResCard {
            Label2("Reference pitch")
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Stepper("${"%.0f".format(settings.a4)} Hz", { session.setA4(settings.a4 - 1) }, { session.setA4(settings.a4 + 1) }, "reference pitch A4")
                AccentButton("Enter", { a4Dialog = true }, filled = false)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(415, 440, 442, 443).forEach { hz ->
                    Choice("$hz", settings.a4.toInt() == hz && settings.a4 == hz.toDouble(), { session.setA4(hz.toDouble()) }, Modifier.weight(1f), compact = true)
                }
            }
        }

        ResCard {
            Label2("Transposition")
            val base = settings.transpose.mod(12)
            val octave = (settings.transpose - base) / 12
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TRANSPOSE_PRESETS.forEach { (label, semis) ->
                    Choice(label, base == semis, { session.setTranspose(semis + 12 * octave) }, Modifier.weight(1f), compact = true)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Caption("Octave shift")
                Stepper(if (octave > 0) "+$octave" else "$octave", { session.setTranspose(settings.transpose - 12) }, { session.setTranspose(settings.transpose + 12) }, "octave shift")
            }
            Caption("Notes are shown as written for your instrument. Tuning itself stays at concert pitch.")
        }
    }

    if (a4Dialog) NumberDialog("Reference A4 (400\u2013480 Hz)", "%.0f".format(settings.a4), { a4Dialog = false }) { session.setA4(it); a4Dialog = false }
}

@Composable
private fun Label2(text: String) = Text(text, style = ResType.label)
