package com.resonance.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.resonance.app.MainViewModel
import com.resonance.app.audio.ClickSound
import com.resonance.app.audio.PitchMath
import com.resonance.app.audio.TemperamentType
import com.resonance.app.data.CrashLog
import com.resonance.app.data.FocusBehavior
import com.resonance.app.ui.theme.AccentButton
import com.resonance.app.ui.theme.AccentColors
import com.resonance.app.ui.theme.AccentSlider
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.Choice
import com.resonance.app.ui.theme.FlowChoices
import com.resonance.app.ui.theme.InkHairline
import com.resonance.app.ui.theme.LocalAccent
import com.resonance.app.ui.theme.ResCard
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.ScreenColumn
import com.resonance.app.ui.theme.Stepper
import com.resonance.app.ui.theme.ToggleRow
import com.resonance.app.ui.theme.onAccentFor

/** Grid of circular accent swatches; the selected one carries a check. Applied live. */
@Composable
fun AccentSwatches(selected: Int, onSelect: (Int) -> Unit) {
    AccentColors.withIndex().chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            row.forEach { (i, c) ->
                Box(
                    Modifier.size(52.dp).background(c, CircleShape)
                        .border(if (i == selected) 0.dp else 1.dp, InkHairline, CircleShape)
                        .clickable { onSelect(i) }
                        .semantics { contentDescription = "Accent color ${i + 1}${if (i == selected) ", selected" else ""}" },
                    contentAlignment = Alignment.Center,
                ) { if (i == selected) Icon(Icons.Rounded.Check, null, tint = onAccentFor(c)) }
            }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
    }
}

@Composable
fun SettingsScreen(vm: MainViewModel, nav: NavController) {
    val session = vm.session
    val s by session.settings.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    var crashes by remember { mutableStateOf(CrashLog.count(CrashLog.file(ctx))) }

    ScreenColumn(title = "Settings") {
        ResCard {
            Text("Appearance", style = ResType.label)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                com.resonance.app.data.ThemeMode.values().forEach { m ->
                    Choice(m.label, s.themeMode == m, { session.updateSettings { it.copy(themeMode = m) } }, Modifier.weight(1f), compact = true)
                }
            }
            val launcher by com.resonance.app.data.LauncherAccent.current.collectAsStateWithLifecycle()
            ToggleRow(
                "Match launcher accent",
                if (launcher == null) "Themed Launcher isn't answering, so your pick below is used." else "Uses Themed Launcher's accent color.",
                s.matchLauncher,
            ) { v -> session.updateSettings { it.copy(matchLauncher = v) } }
            Text("Accent color", style = ResType.label)
            AccentSwatches(s.accentIndex) { session.setAccent(it) }
            if (s.byron) Caption("Byron’s colors are on, so they're used instead of this accent.")
            else if (s.matchLauncher && launcher != null) Caption("Turn off Match launcher accent to use a color from this list.")
        }
        ResCard(onClick = { nav.navigate("byron") }) {
            SectionHeader("Byron’s colors")
            val dark = com.resonance.app.ui.theme.LocalDark.current
            PaletteStrip(s.byronColors.values.map { c ->
                androidx.compose.ui.graphics.Color(c).let { if (dark) com.resonance.app.ui.theme.accentForDark(it) else it }
            })
            Caption(if (s.byron) "On: a bright color for each part of the app." else "Off. Tap to pick a bright color for each part of the app.")
        }
        com.resonance.app.ui.theme.PartAccent(com.resonance.app.data.ColorPart.TUNER) { ResCard {
            Text("Tuning", style = ResType.label)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Caption("Reference A4")
                Stepper("${"%.0f".format(s.a4)} Hz", { session.setA4(s.a4 - 1) }, { session.setA4(s.a4 + 1) }, "reference pitch")
            }
            Caption("Transposition")
            val base = s.transpose.mod(12)
            val oct = (s.transpose - base) / 12
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TRANSPOSE_PRESETS.forEach { (l, semis) -> Choice(l, base == semis, { session.setTranspose(semis + 12 * oct) }, Modifier.weight(1f), compact = true) }
            }
            Caption("Temperament")
            ScrollChips(TemperamentType.values().map { it.short }, s.temperament.ordinal) { session.setTemperament(TemperamentType.values()[it]) }
            Caption("Key center")
            ScrollChips(FIFTHS.map { pretty(PitchMath.NOTE_NAMES[it]) }, FIFTHS.indexOf(s.key)) { session.setKey(FIFTHS[it]) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Caption("In-tune window (\u00B1 cents)")
                Stepper("${s.inTuneWindow}", { session.updateSettings { it.copy(inTuneWindow = (it.inTuneWindow - 1).coerceAtLeast(1)) } },
                    { session.updateSettings { it.copy(inTuneWindow = (it.inTuneWindow + 1).coerceAtMost(25)) } }, "in tune window")
            }
            Caption("Default tuner view")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Choice("Meter", s.tunerView == com.resonance.app.data.TunerView.METER, { session.updateSettings { it.copy(tunerView = com.resonance.app.data.TunerView.METER) } }, Modifier.weight(1f), compact = true)
                Choice("History", s.tunerView == com.resonance.app.data.TunerView.HISTORY, { session.updateSettings { it.copy(tunerView = com.resonance.app.data.TunerView.HISTORY) } }, Modifier.weight(1f), compact = true)
            }
        } }
        com.resonance.app.ui.theme.PartAccent(com.resonance.app.data.ColorPart.METRONOME) { ResCard {
            Text("Metronome", style = ResType.label)
            Caption("Default click sound")
            FlowChoices(ClickSound.values().map { it.label }, s.clickSound.ordinal) { i -> session.updateSettings { it.copy(clickSound = ClickSound.values()[i]) } }
            ToggleRow("Haptic tick", "Vibrate on each beat", s.haptics) { v -> session.updateSettings { it.copy(haptics = v) } }
            ToggleRow("Screen pulse", "Subtle flash on each beat", s.screenPulse) { v -> session.updateSettings { it.copy(screenPulse = v) } }
        } }
        ResCard {
            Text("Audio", style = ResType.label)
            Caption("Output follows the device\u2019s current route. Headphones are recommended when tuning with the metronome or drone running.")
            ToggleRow("Headphone hint", "Show a reminder on the Tune screen", !s.headphoneHintDismissed) { v -> session.updateSettings { it.copy(headphoneHintDismissed = !v) } }
            ToggleRow("Feedback guard", "Raise the input gate while the speaker is playing", s.feedbackGuard) { v -> session.updateSettings { it.copy(feedbackGuard = v) } }
            Caption("Input sensitivity")
            AccentSlider(s.gateSensitivity, { v -> session.updateSettings { it.copy(gateSensitivity = v) } }, description = "Input sensitivity")
            Caption("When another app needs audio")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Choice("Lower volume", s.focusBehavior == FocusBehavior.DUCK, { session.updateSettings { it.copy(focusBehavior = FocusBehavior.DUCK) } }, Modifier.weight(1f), compact = true)
                Choice("Pause", s.focusBehavior == FocusBehavior.PAUSE, { session.updateSettings { it.copy(focusBehavior = FocusBehavior.PAUSE) } }, Modifier.weight(1f), compact = true)
            }
            ToggleRow("Keep screen awake", "While a tool is active", s.keepAwake) { v -> session.updateSettings { it.copy(keepAwake = v) } }
        }
        ResCard(onClick = { nav.navigate("setups") }) { SectionHeader("Setups") }
        ResCard(onClick = { nav.navigate("about") }) { SectionHeader("About Resonance") }
        ResCard {
            Text("Crash log", style = ResType.label)
            Caption(if (crashes == 0) "No crashes recorded. Nothing is sent unless you share the report." else "$crashes recorded. Nothing is sent unless you share the report.")
            AccentButton("Share crash report", {
                val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", CrashLog.buildReport(ctx))
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                ctx.startActivity(Intent.createChooser(send, "Share crash report"))
            }, Modifier.fillMaxWidth(), filled = false)
            if (crashes > 0) AccentButton("Clear crash log", { CrashLog.clear(ctx); crashes = 0 }, Modifier.fillMaxWidth(), filled = false)
        }
        AccentButton("Reset all settings", { confirmReset = true }, Modifier.fillMaxWidth(), filled = false)
    }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("Reset all settings?", style = ResType.label) },
        text = { Caption("Accent, tuning, and audio options return to defaults. Setups and recordings are kept.") },
        confirmButton = { TextButton({ session.resetSettings(); confirmReset = false }) { Text("Reset", color = LocalAccent.current) } },
        dismissButton = { TextButton({ confirmReset = false }) { Text("Cancel", color = LocalAccent.current) } },
    )
}
