package com.resonance.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Text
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
import com.resonance.app.audio.AccentState
import com.resonance.app.audio.ClickSound
import com.resonance.app.audio.PitchMath
import com.resonance.app.audio.Subdivision
import com.resonance.app.ui.theme.AccentButton
import com.resonance.app.ui.theme.AccentSlider
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.Choice
import com.resonance.app.ui.theme.FlowChoices
import com.resonance.app.ui.theme.IconAction
import com.resonance.app.ui.theme.ResCard
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.ScreenColumn
import com.resonance.app.ui.theme.Stepper
import com.resonance.app.ui.theme.ToggleRow

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun MetronomeScreen(vm: MainViewModel, nav: androidx.navigation.NavController) {
    val session = vm.session
    val cfg by session.metronome.collectAsStateWithLifecycle()
    val on by session.metroRunning.collectAsStateWithLifecycle()
    val beat by session.engine.beat.collectAsStateWithLifecycle()
    val setups by vm.setups.collectAsStateWithLifecycle()
    var bpmDialog by remember { mutableStateOf(false) }

    ScreenColumn(title = "Metronome") {
        // Setups quick-switch (tempo, drone and tuning together)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Caption("Setups")
                AccentButton("Manage", { nav.navigate("setups") }, filled = false)
            }
            if (setups.isEmpty()) Caption("Save tempo, notes and tuning as a named setup.")
            else Row(
                Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) { setups.forEach { st -> Choice(st.name, false, { vm.session.applySetup(st) }) } }
        }
        ResCard {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                MetronomeDial(cfg.bpm, { session.setBpm(it) }, marking = PitchMath.tempoMarking(cfg.bpm))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Stepper("${cfg.bpm}", { session.setBpm(cfg.bpm - 1) }, { session.setBpm(cfg.bpm + 1) }, "tempo")
                AccentButton("Type", { bpmDialog = true }, filled = false)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AccentButton("\u22125", { session.setBpm(cfg.bpm - 5) }, Modifier.weight(1f), filled = false)
                AccentButton("Tap", { session.tapTempo() }, Modifier.weight(2f), filled = false)
                AccentButton("+5", { session.setBpm(cfg.bpm + 5) }, Modifier.weight(1f), filled = false)
            }
            BeatDots(cfg.accents, beat.beat, on)
            if (cfg.countInBars > 0 && on && beat.countIn) Caption("Count-in\u2026")
            AccentButton(if (on) "Stop" else "Start", { session.setMetronomeRunning(!on) }, Modifier.fillMaxWidth(), icon = if (on) Icons.Rounded.Stop else Icons.Rounded.PlayArrow)
        }

        ResCard {
            Text("Time signature", style = ResType.label)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Stepper("${cfg.beats}", { session.setBeats(cfg.beats - 1) }, { session.setBeats(cfg.beats + 1) }, "beats per bar")
                Text("/", style = ResType.label)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(2, 4, 8, 16).forEach { d -> Choice("$d", cfg.denominator == d, { session.setDenominator(d) }) }
                }
            }
            Caption("Tap a beat to cycle: accent, normal, soft, muted.")
            androidx.compose.foundation.layout.FlowRow(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                cfg.accents.forEachIndexed { i, a ->
                    val l = when (a) { AccentState.ACCENT -> "Accent"; AccentState.NORMAL -> "Normal"; AccentState.SOFT -> "Soft"; AccentState.MUTED -> "Muted" }
                    Choice("${i + 1} $l", a == AccentState.ACCENT, { session.cycleAccent(i) })
                }
            }
        }

        ResCard {
            Text("Subdivision", style = ResType.label)
            FlowChoices(Subdivision.values().map { it.label }, cfg.subdivision.ordinal) { session.setSubdivision(Subdivision.values()[it]) }
            if (cfg.subdivision == Subdivision.CUSTOM) {
                Caption("Custom pattern: sixteenth slots in each beat (slot 1 follows the accent row).")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    cfg.customMask.forEachIndexed { i, sounding ->
                        Choice("${i + 1}", sounding, {
                            session.updateMetronome { c -> c.copy(customMask = c.customMask.toMutableList().also { it[i] = !it[i] }) }
                        }, Modifier.weight(1f), compact = true)
                    }
                }
            }
        }

        ResCard {
            Text("Click", style = ResType.label)
            FlowChoices(ClickSound.values().map { it.label }, cfg.sound.ordinal) { session.setSound(ClickSound.values()[it]) }
            Caption("Volume")
            AccentSlider(cfg.volume, { v -> session.updateMetronome { it.copy(volume = v) } }, description = "Click volume")
        }

        ResCard {
            Text("Practice modes", style = ResType.label)
            Caption("Count-in")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("Off" to 0, "1 bar" to 1, "2 bars" to 2).forEach { (l, n) ->
                    Choice(l, cfg.countInBars == n, { session.updateMetronome { it.copy(countInBars = n) } }, Modifier.weight(1f), compact = true)
                }
            }
            ToggleRow("Tempo trainer", "Speed up every few bars until the target", cfg.trainerEnabled) { v -> session.updateMetronome { it.copy(trainerEnabled = v) } }
            if (cfg.trainerEnabled) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Caption("Every (bars)")
                    Stepper("${cfg.trainerEveryBars}", { session.updateMetronome { it.copy(trainerEveryBars = (it.trainerEveryBars - 1).coerceAtLeast(1)) } }, { session.updateMetronome { it.copy(trainerEveryBars = (it.trainerEveryBars + 1).coerceAtMost(32)) } }, "bars between increases")
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Caption("Add BPM")
                    Stepper("+${cfg.trainerStep}", { session.updateMetronome { it.copy(trainerStep = (it.trainerStep - 1).coerceAtLeast(1)) } }, { session.updateMetronome { it.copy(trainerStep = (it.trainerStep + 1).coerceAtMost(30)) } }, "tempo increase")
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Caption("Target BPM")
                    Stepper("${cfg.trainerTarget}", { session.updateMetronome { it.copy(trainerTarget = (it.trainerTarget - 5).coerceAtLeast(20)) } }, { session.updateMetronome { it.copy(trainerTarget = (it.trainerTarget + 5).coerceAtMost(300)) } }, "target tempo")
                }
            }
            ToggleRow("Silent bars", "Mute the click for some bars", cfg.silentEnabled) { v -> session.updateMetronome { it.copy(silentEnabled = v) } }
            if (cfg.silentEnabled) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Caption("Play (bars)")
                    Stepper("${cfg.silentPlayBars}", { session.updateMetronome { it.copy(silentPlayBars = (it.silentPlayBars - 1).coerceAtLeast(1)) } }, { session.updateMetronome { it.copy(silentPlayBars = (it.silentPlayBars + 1).coerceAtMost(16)) } }, "audible bars")
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Caption("Mute (bars)")
                    Stepper("${cfg.silentMuteBars}", { session.updateMetronome { it.copy(silentMuteBars = (it.silentMuteBars - 1).coerceAtLeast(1)) } }, { session.updateMetronome { it.copy(silentMuteBars = (it.silentMuteBars + 1).coerceAtMost(16)) } }, "silent bars")
                }
            }
        }
    }

    if (bpmDialog) NumberDialog("Tempo (20\u2013300 BPM)", "${cfg.bpm}", { bpmDialog = false }) { session.setBpm(it.toInt()); bpmDialog = false }
}
