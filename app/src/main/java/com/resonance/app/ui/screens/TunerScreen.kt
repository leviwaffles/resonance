package com.resonance.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.resonance.app.PracticeSession
import com.resonance.app.audio.PitchMath
import com.resonance.app.audio.TemperamentType
import com.resonance.app.data.Settings
import com.resonance.app.data.TunerView
import com.resonance.app.ui.theme.AccentButton
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.Dropdown
import com.resonance.app.ui.theme.InkSecondary
import com.resonance.app.ui.theme.LocalAccent
import com.resonance.app.ui.theme.MenuAction
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.ToolColumn
import com.resonance.app.ui.theme.ControlDeck
import com.resonance.app.ui.theme.DeckDivider
import com.resonance.app.ui.theme.DeckRow
import com.resonance.app.ui.theme.DeckVDivider
import com.resonance.app.ui.theme.Ink
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.sp

private val A4_PRESETS = listOf(415, 440, 442, 443)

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

    ToolColumn(title = "Tune", actions = {
        Dropdown(
            "View", if (settings.tunerView == TunerView.METER) "Meter" else "History", listOf("Meter", "History"), settings.tunerView.ordinal,
            { i -> session.updateSettings { it.copy(tunerView = TunerView.values()[i]) } }, Modifier.fillMaxWidth(0.36f),
        )
    }) {
        if ((metroOn || droneOn) && on && !settings.headphoneHintDismissed && !headphonesConnected(ctx)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Caption("Speaker sound can confuse the tuner. Headphones work best.", Modifier.weight(1f))
                TextButton({ session.updateSettings { it.copy(headphoneHintDismissed = true) } }) { Text("Dismiss", color = LocalAccent.current) }
            }
        }
        // Reading area: takes the height that is left.
        val noteText = if (r != null) writtenFull(r.targetMidi, settings.transpose) else "–"
        val lockModifier = Modifier.clickable { session.toggleLock() }
            .semantics { contentDescription = "Detected note $noteText. Tap to ${if (lock != null) "unlock" else "lock"} the target note." }
        val status = when {
            !granted -> "Microphone off"
            micError -> "Microphone unavailable"
            r != null -> PitchMath.centsLabel(r.cents, settings.inTuneWindow)
            on -> "Listening…"
            else -> "Starting…"
        }
        if (settings.tunerView == TunerView.METER) {
            ArcMeter(
                r?.cents, settings.inTuneWindow, Modifier.weight(1f).fillMaxWidth(),
                description = if (r != null) PitchMath.centsLabel(r.cents, settings.inTuneWindow) else "Tuner idle",
            ) {
                Column(lockModifier, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(noteText, style = ResType.hero.copy(fontSize = 72.sp), color = Ink, maxLines = 1, softWrap = false)
                    LockLine(lock, settings)
                }
            }
        } else {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                Column(lockModifier, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(noteText, style = ResType.hero, color = Ink, maxLines = 1, softWrap = false)
                    LockLine(lock, settings)
                }
                val end = history.lastOrNull()?.timeMs ?: 0L
                PitchGraph(history, end - 8000, end, description = "Pitch history, last 8 seconds")
            }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(status, style = ResType.label, textAlign = TextAlign.Center, color = if (r != null && kotlin.math.abs(r.cents) <= settings.inTuneWindow) LocalAccent.current else Ink)
            Caption(if (r != null) "%.1f Hz · %+.1f¢".format(r.freq, r.cents) else "A4 = ${"%.0f".format(settings.a4)} Hz")
        }
        TuningDropdowns(session, settings, onOtherA4 = { a4Dialog = true })
        if (!granted) AccentButton("Allow microphone", { permission.launch(android.Manifest.permission.RECORD_AUDIO) }, Modifier.fillMaxWidth())
        AccentButton("Set drone to this note", { session.droneFollowTuner() }, Modifier.fillMaxWidth(), filled = false, enabled = r != null || lock != null)
    }

    if (a4Dialog) NumberDialog("Reference A4 (400–480 Hz)", "%.0f".format(settings.a4), { a4Dialog = false }) { session.setA4(it); a4Dialog = false }
}

/** "Locked to …" under the note name. */
@Composable
private fun LockLine(lock: Int?, settings: Settings) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(if (lock != null) Icons.Rounded.Lock else Icons.Rounded.LockOpen, null, Modifier.size(16.dp), tint = if (lock != null) LocalAccent.current else InkSecondary)
        Caption(if (lock != null) "Locked to ${writtenFull(lock, settings.transpose)}" else "Tap the note to lock it")
    }
}

/** Reference pitch, temperament, key and transposition, in one panel. */
@Composable
private fun TuningDropdowns(session: PracticeSession, settings: Settings, onOtherA4: () -> Unit) = ControlDeck {
    DeckRow {
        TemperamentDropdown(session, settings, Modifier.weight(1.4f))
        DeckVDivider()
        KeyDropdown(session, settings, Modifier.weight(1f))
    }
    DeckDivider()
    DeckRow {
        val preset = A4_PRESETS.indexOfFirst { settings.a4 == it.toDouble() }
        Dropdown(
            "Reference A4", "${"%.0f".format(settings.a4)} Hz", A4_PRESETS.map { "$it Hz" }, preset,
            { session.setA4(A4_PRESETS[it].toDouble()) }, Modifier.weight(1f),
            actions = listOf(
                MenuAction("1 Hz higher") { session.setA4(settings.a4 + 1) },
                MenuAction("1 Hz lower") { session.setA4(settings.a4 - 1) },
                MenuAction("Other…", onOtherA4),
            ),
            // Sliding runs through every whole Hz, not just the presets.
            scrub = true,
            scrubOptions = (400..480).map { "$it Hz" },
            scrubSelected = (kotlin.math.round(settings.a4).toInt() - 400).coerceIn(0, 80),
            onScrub = { session.setA4(400.0 + it) },
        )
        DeckVDivider()
        TransposeDropdown(session, settings, Modifier.weight(1f))
    }
}

@Composable
fun TemperamentDropdown(session: PracticeSession, settings: Settings, modifier: Modifier = Modifier) {
    Dropdown(
        "Temperament", settings.temperament.short, TemperamentType.values().map { it.label }, settings.temperament.ordinal,
        { session.setTemperament(TemperamentType.values()[it]) }, modifier, scrubOptions = TemperamentType.values().map { it.short },
    )
}

/** Key center (concert pitch). Equal temperament sounds the same in every key, so the field is dimmed there. */
@Composable
fun KeyDropdown(session: PracticeSession, settings: Settings, modifier: Modifier = Modifier) {
    Dropdown(
        "Key", pretty(PitchMath.NOTE_NAMES[settings.key]), PitchMath.NOTE_NAMES.map { pretty(it) }, settings.key,
        { session.setKey(it) }, modifier, enabled = settings.temperament != TemperamentType.EQUAL,
    )
}

/** Instrument transposition preset, plus octave shifts. */
@Composable
fun TransposeDropdown(session: PracticeSession, settings: Settings, modifier: Modifier = Modifier) {
    val base = settings.transpose.mod(12)
    val octave = (settings.transpose - base) / 12
    val preset = TRANSPOSE_PRESETS.indexOfFirst { it.second == base }
    val name = if (preset >= 0) TRANSPOSE_PRESETS[preset].first else "+$base"
    val value = name + when { octave > 0 -> " +$octave oct"; octave < 0 -> " $octave oct"; else -> "" }
    Dropdown(
        "Instrument in", value, TRANSPOSE_PRESETS.map { if (it.second == 0) "C (concert)" else it.first }, preset,
        { session.setTranspose(TRANSPOSE_PRESETS[it].second + 12 * octave) }, modifier,
        scrub = false, // the presets aren't in any order worth sliding through
        actions = listOf(
            MenuAction("Octave up") { session.setTranspose(settings.transpose + 12) },
            MenuAction("Octave down") { session.setTranspose(settings.transpose - 12) },
        ),
    )
}
