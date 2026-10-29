package com.resonance.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.resonance.app.MainViewModel
import com.resonance.app.PracticeSession
import com.resonance.app.audio.ClickSound
import com.resonance.app.audio.MetronomeConfig
import com.resonance.app.audio.PitchMath
import com.resonance.app.audio.Subdivision
import com.resonance.app.ui.theme.AccentButton
import com.resonance.app.ui.theme.AccentSlider
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.Choice
import com.resonance.app.ui.theme.Dropdown
import com.resonance.app.ui.theme.IconAction
import com.resonance.app.ui.theme.InkSecondary
import com.resonance.app.ui.theme.LocalAccent
import com.resonance.app.ui.theme.MenuAction
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.Stepper
import com.resonance.app.ui.theme.ToggleRow
import com.resonance.app.ui.theme.ToolColumn
import com.resonance.app.ui.theme.ControlDeck
import com.resonance.app.ui.theme.DeckDivider
import com.resonance.app.ui.theme.DeckRow
import com.resonance.app.ui.theme.DeckVDivider
import androidx.compose.foundation.layout.padding

private val DENOMINATORS = listOf(2, 4, 8, 16)
private val COUNT_INS = listOf("Off" to 0, "1 bar" to 1, "2 bars" to 2)

private fun practiceSummary(c: MetronomeConfig) = when {
    c.trainerEnabled && c.silentEnabled -> "Trainer + silent"
    c.trainerEnabled -> "Trainer"
    c.silentEnabled -> "Silent bars"
    else -> "Off"
}

@Composable
fun MetronomeScreen(vm: MainViewModel, nav: androidx.navigation.NavController) {
    val session = vm.session
    val cfg by session.metronome.collectAsStateWithLifecycle()
    val on by session.metroRunning.collectAsStateWithLifecycle()
    val beat by session.engine.beat.collectAsStateWithLifecycle()
    val setups by vm.setups.collectAsStateWithLifecycle()
    var bpmDialog by remember { mutableStateOf(false) }
    var practiceDialog by remember { mutableStateOf(false) }
    var saveDialog by remember { mutableStateOf(false) }
    // Brief glow on each audible beat, stronger on accented beats.
    val pulse = remember { androidx.compose.animation.core.Animatable(0f) }
    val reduce = com.resonance.app.ui.theme.rememberReduceMotion()
    androidx.compose.runtime.LaunchedEffect(beat.seq) {
        if (on && !reduce && beat.seq > 0 && beat.audible) {
            val strong = cfg.accents.getOrNull(beat.beat) == com.resonance.app.audio.AccentState.ACCENT
            pulse.snapTo(if (strong) 1f else 0.55f)
            pulse.animateTo(0f, androidx.compose.animation.core.tween(280))
        }
    }

    ToolColumn(title = "Metronome", actions = {
        Dropdown(
            "Setup", if (setups.isEmpty()) "None" else "Load…", setups.map { it.name }, -1,
            { session.applySetup(setups[it]) }, Modifier.widthIn(max = 150.dp),
            actions = listOf(MenuAction("Save current…") { saveDialog = true }, MenuAction("Manage…") { nav.navigate("setups") }),
            live = false, // rolling past a setup must not load it; tap the one you want
        )
    }) {
        // The dial takes whatever height is left, so everything below stays on screen.
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            MetronomeDial(cfg.bpm, { session.setBpm(it) }, Modifier.fillMaxHeight().widthIn(max = 340.dp), marking = PitchMath.tempoMarking(cfg.bpm), pulse = pulse.value)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(Icons.Rounded.Remove, "Decrease tempo", { session.setBpm(cfg.bpm - 1) })
            AccentButton("−5", { session.setBpm(cfg.bpm - 5) }, filled = false)
            AccentButton("Tap", { session.tapTempo() }, Modifier.weight(1f), filled = false)
            AccentButton("+5", { session.setBpm(cfg.bpm + 5) }, filled = false)
            IconAction(Icons.Rounded.Add, "Increase tempo", { session.setBpm(cfg.bpm + 1) })
            IconAction(Icons.Rounded.Edit, "Type a tempo", { bpmDialog = true })
        }
        BeatDots(cfg.accents, beat.beat, on, onTap = { session.cycleAccent(it) })
        Caption(
            if (cfg.countInBars > 0 && on && beat.countIn) "Count-in…" else "Tap a dot: accent, normal, soft, muted",
            Modifier.fillMaxWidth(), align = androidx.compose.ui.text.style.TextAlign.Center,
        )
        ControlDeck {
            DeckRow {
                Dropdown("Beats", "${cfg.beats}", (1..12).map { "$it" }, cfg.beats - 1, { session.setBeats(it + 1) }, Modifier.weight(1f))
                DeckVDivider()
                Dropdown("Note", "/${cfg.denominator}", DENOMINATORS.map { "/$it" }, DENOMINATORS.indexOf(cfg.denominator), { session.setDenominator(DENOMINATORS[it]) }, Modifier.weight(1f))
                DeckVDivider()
                Dropdown("Subdivision", cfg.subdivision.label, Subdivision.values().map { it.label }, cfg.subdivision.ordinal, { session.setSubdivision(Subdivision.values()[it]) }, Modifier.weight(1.3f))
            }
            DeckDivider()
            DeckRow {
                Dropdown("Sound", cfg.sound.label, ClickSound.values().map { it.label }, cfg.sound.ordinal, { session.setSound(ClickSound.values()[it]) }, Modifier.weight(1f))
                DeckVDivider()
                Dropdown("Count-in", COUNT_INS.first { it.second == cfg.countInBars }.first, COUNT_INS.map { it.first }, COUNT_INS.indexOfFirst { it.second == cfg.countInBars },
                    { i -> session.updateMetronome { it.copy(countInBars = COUNT_INS[i].second) } }, Modifier.weight(1f))
                DeckVDivider()
                Dropdown("Practice", practiceSummary(cfg), emptyList(), -1, {}, Modifier.weight(1.3f),
                    actions = listOf(MenuAction("Tempo trainer and silent bars…") { practiceDialog = true }))
            }
            if (cfg.subdivision == Subdivision.CUSTOM) {
                DeckDivider()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                    cfg.customMask.forEachIndexed { i, sounding ->
                        Choice("${i + 1}", sounding, {
                            session.updateMetronome { c -> c.copy(customMask = c.customMask.toMutableList().also { it[i] = !it[i] }) }
                        }, Modifier.weight(1f), compact = true)
                    }
                }
            }
            DeckDivider()
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.size(20.dp), tint = InkSecondary)
                AccentSlider(cfg.volume, { v -> session.updateMetronome { it.copy(volume = v) } }, description = "Click volume", modifier = Modifier.weight(1f).padding(start = 8.dp))
            }
        }
        AccentButton(if (on) "Stop" else "Start", { session.setMetronomeRunning(!on) }, Modifier.fillMaxWidth(), icon = if (on) Icons.Rounded.Stop else Icons.Rounded.PlayArrow)
    }

    if (bpmDialog) NumberDialog("Tempo (20–300 BPM)", "${cfg.bpm}", { bpmDialog = false }) { session.setBpm(it.toInt()); bpmDialog = false }
    if (saveDialog) NameDialog("Name this setup", "", "Save", { saveDialog = false }) { vm.saveSetup(it); saveDialog = false }
    if (practiceDialog) PracticeDialog(session, cfg) { practiceDialog = false }
}

/** Tempo trainer and silent bars: rarely changed, so they live in a dialog instead of on the screen. */
@Composable
private fun PracticeDialog(session: PracticeSession, cfg: MetronomeConfig, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Practice modes", style = ResType.label) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToggleRow("Tempo trainer", "Speed up every few bars until the target", cfg.trainerEnabled) { v -> session.updateMetronome { it.copy(trainerEnabled = v) } }
                if (cfg.trainerEnabled) {
                    StepRow("Every (bars)", "${cfg.trainerEveryBars}",
                        { session.updateMetronome { it.copy(trainerEveryBars = (it.trainerEveryBars - 1).coerceAtLeast(1)) } },
                        { session.updateMetronome { it.copy(trainerEveryBars = (it.trainerEveryBars + 1).coerceAtMost(32)) } }, "bars between increases")
                    StepRow("Add BPM", "+${cfg.trainerStep}",
                        { session.updateMetronome { it.copy(trainerStep = (it.trainerStep - 1).coerceAtLeast(1)) } },
                        { session.updateMetronome { it.copy(trainerStep = (it.trainerStep + 1).coerceAtMost(30)) } }, "tempo increase")
                    StepRow("Target BPM", "${cfg.trainerTarget}",
                        { session.updateMetronome { it.copy(trainerTarget = (it.trainerTarget - 5).coerceAtLeast(20)) } },
                        { session.updateMetronome { it.copy(trainerTarget = (it.trainerTarget + 5).coerceAtMost(300)) } }, "target tempo")
                }
                ToggleRow("Silent bars", "Mute the click for some bars", cfg.silentEnabled) { v -> session.updateMetronome { it.copy(silentEnabled = v) } }
                if (cfg.silentEnabled) {
                    StepRow("Play (bars)", "${cfg.silentPlayBars}",
                        { session.updateMetronome { it.copy(silentPlayBars = (it.silentPlayBars - 1).coerceAtLeast(1)) } },
                        { session.updateMetronome { it.copy(silentPlayBars = (it.silentPlayBars + 1).coerceAtMost(16)) } }, "audible bars")
                    StepRow("Mute (bars)", "${cfg.silentMuteBars}",
                        { session.updateMetronome { it.copy(silentMuteBars = (it.silentMuteBars - 1).coerceAtLeast(1)) } },
                        { session.updateMetronome { it.copy(silentMuteBars = (it.silentMuteBars + 1).coerceAtMost(16)) } }, "silent bars")
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Done", color = LocalAccent.current) } },
    )
}

@Composable
private fun StepRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, description: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Caption(label)
        Stepper(value, onMinus, onPlus, description)
    }
}
