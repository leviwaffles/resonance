package com.resonance.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.resonance.app.MainViewModel
import com.resonance.app.audio.PitchMath
import com.resonance.app.audio.TemperamentType
import com.resonance.app.audio.Waveform
import com.resonance.app.data.DroneQuality
import com.resonance.app.ui.theme.AccentButton
import com.resonance.app.ui.theme.AccentSlider
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.Choice
import com.resonance.app.ui.theme.FlowChoices
import com.resonance.app.ui.theme.IconAction
import com.resonance.app.ui.theme.InkHairline
import com.resonance.app.ui.theme.LocalAccent
import com.resonance.app.ui.theme.LocalOnAccent
import com.resonance.app.ui.theme.Paper
import com.resonance.app.ui.theme.ResCard
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.ScreenColumn
import com.resonance.app.ui.theme.Stepper
import com.resonance.app.ui.theme.ToggleRow
import kotlin.math.abs

private val INTERVAL_NAMES = listOf(
    "Unison", "Minor 2nd", "Major 2nd", "Minor 3rd", "Major 3rd", "Perfect 4th", "Tritone",
    "Perfect 5th", "Minor 6th", "Major 6th", "Minor 7th", "Major 7th", "Octave",
)
private val SHORT_INTERVALS = listOf("R", "m2", "M2", "m3", "M3", "P4", "TT", "P5", "m6", "M6", "m7", "M7")
private fun shortInterval(semis: Int): String = if (semis == 12) "8ve" else if (semis > 12) SHORT_INTERVALS[semis % 12] + "+8" else SHORT_INTERVALS[semis]

@Composable
fun ToolsScreen(vm: MainViewModel, initialTab: Int) {
    var tab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    ScreenColumn(title = "Tools") {
        ScrollChips(listOf("Tone & drone", "Intervals", "Temperaments"), tab) { tab = it }
        when (tab) {
            0 -> NotesTab(vm)
            1 -> IntervalsTab(vm)
            else -> TemperamentTab(vm)
        }
    }
}

@Composable
private fun NotesTab(vm: MainViewModel) {
    val session = vm.session
    val settings by session.settings.collectAsStateWithLifecycle()
    val drone by session.drone.collectAsStateWithLifecycle()
    val tone by session.tone.collectAsStateWithLifecycle()
    var vol by remember { mutableFloatStateOf(session.engine.noteVolume) }
    var freqDialog by remember { mutableStateOf(false) }

    ResCard { NotePadBody(vm, full = true) }
    ResCard {
        Text("Timbre", style = ResType.label)
        FlowChoices(Waveform.values().map { it.label }, tone.wave.ordinal) { session.updateTone { t -> t.copy(wave = Waveform.values()[it]) } }
        Caption("Fine tune: %+d\u00A2".format(tone.fineCents))
        AccentSlider(tone.fineCents / 50f, { v -> session.updateTone { it.copy(fineCents = (v * 50).toInt()) } }, -1f..1f, "Fine tune in cents")
        Caption("Volume")
        AccentSlider(vol, { vol = it; session.engine.noteVolume = it }, description = "Notes volume")
        if (tone.freq != null) {
            Caption("Playing %.1f Hz".format(tone.freq))
            AccentButton("Stop frequency", { session.stopFrequency() }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Stop)
        } else {
            AccentButton("Play a frequency", { freqDialog = true }, Modifier.fillMaxWidth(), filled = false)
        }
    }
    ResCard {
        Text("Voices (${drone.voices.size}/4)", style = ResType.label)
        drone.voices.forEachIndexed { i, v ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(shortInterval(v.semitones), style = ResType.label)
                    Stepper(INTERVAL_NAMES.getOrElse(v.semitones.coerceIn(0, 12)) { "" }.take(9), { session.updateDroneVoice(i) { it.copy(semitones = (it.semitones - 1).coerceAtLeast(0)) } },
                        { session.updateDroneVoice(i) { it.copy(semitones = (it.semitones + 1).coerceAtMost(12)) } }, "interval of voice ${i + 1}")
                    IconAction(Icons.Rounded.Close, "Remove voice ${i + 1}", { session.removeDroneVoice(i) })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Caption("Octave")
                    Stepper(if (v.octave > 0) "+${v.octave}" else "${v.octave}", { session.updateDroneVoice(i) { it.copy(octave = (it.octave - 1).coerceAtLeast(-1)) } },
                        { session.updateDroneVoice(i) { it.copy(octave = (it.octave + 1).coerceAtMost(1)) } }, "octave of voice ${i + 1}")
                    Choice(if (v.muted) "Muted" else "On", !v.muted, { session.updateDroneVoice(i) { it.copy(muted = !it.muted) } })
                }
                AccentSlider(v.volume, { x -> session.updateDroneVoice(i) { it.copy(volume = x) } }, description = "Volume of voice ${i + 1}")
            }
        }
        if (drone.voices.size < 4) AccentButton("Add voice", { session.addDroneVoice() }, Modifier.fillMaxWidth(), filled = false)
    }
    if (freqDialog) NumberDialog("Frequency (Hz)", "440.0", { freqDialog = false }) { session.playFrequency(it); freqDialog = false }
}

@Composable
private fun IntervalsTab(vm: MainViewModel) {
    val session = vm.session
    val settings by session.settings.collectAsStateWithLifecycle()
    var basePc by remember { mutableIntStateOf(0) }
    var baseOct by remember { mutableIntStateOf(4) }
    var semis by remember { mutableIntStateOf(7) }
    var harmonic by remember { mutableStateOf(false) }
    val tuning = settings.tuning
    val cents = tuning.intervalCents(semis)

    ResCard {
        Text("Interval trainer", style = ResType.label)
        Caption("Lower note (concert pitch)")
        CircleOfFifths(selectedPc = basePc, onSelect = { basePc = it })
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Caption("Octave")
            Stepper("$baseOct", { baseOct = (baseOct - 1).coerceAtLeast(1) }, { baseOct = (baseOct + 1).coerceAtMost(6) }, "octave")
        }
        Caption("Interval")
        FlowChoices((0..12).map { shortInterval(it) }.let { it }, semis) { semis = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Choice("Melodic", !harmonic, { harmonic = false }, Modifier.weight(1f), compact = true)
            Choice("Harmonic", harmonic, { harmonic = true }, Modifier.weight(1f), compact = true)
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(INTERVAL_NAMES[semis], style = ResType.label)
            Caption("%.1f\u00A2 in %s (equal: %d\u00A2)".format(cents, settings.temperament.label, semis * 100))
        }
        AccentButton("Play", { session.playInterval(PitchMath.midiOf(basePc, baseOct), semis, harmonic) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.PlayArrow)
    }
}

@Composable
private fun TemperamentTab(vm: MainViewModel) {
    val session = vm.session
    val settings by session.settings.collectAsStateWithLifecycle()
    val tuning = settings.tuning
    var byFifths by remember { mutableStateOf(false) }

    ResCard {
        Text("Temperament", style = ResType.label)
        FlowChoices(TemperamentType.values().map { it.short }, settings.temperament.ordinal) {
            session.setTemperament(TemperamentType.values()[it])
        }
        Caption(settings.temperament.label)
        Text("Key center (concert pitch)", style = ResType.label)
        CircleOfFifths(selectedPc = settings.key, onSelect = { session.setKey(it) })
    }
    ResCard {
        Text("Cents from equal temperament", style = ResType.label)
        Caption("Tap a note to hear it. A just major third sits about 14\u00A2 flat of equal.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Choice("Chromatic", !byFifths, { byFifths = false }, Modifier.weight(1f), compact = true)
            Choice("By fifths", byFifths, { byFifths = true }, Modifier.weight(1f), compact = true)
        }
        for (d in 0 until 12) {
            val step = if (byFifths) FIFTHS[d] else d
            val pc = if (settings.temperament == TemperamentType.CUSTOM) step else (settings.key + step) % 12
            val off = tuning.offsetCents(pc)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { session.playConcertNote(PitchMath.midiOf(pc, 4)) }
                    .semantics { contentDescription = "${PitchMath.NOTE_NAMES[pc]}, ${"%+.1f".format(off)} cents from equal. Tap to play." },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(pretty(PitchMath.NOTE_NAMES[pc]), style = ResType.label)
                Text(if (abs(off) < 0.05) "0.0\u00A2" else "%+.1f\u00A2".format(off), style = ResType.label)
            }
        }
    }
    if (settings.temperament == TemperamentType.CUSTOM) {
        ResCard {
            Text("Custom table", style = ResType.label)
            Caption("Cents offset for each pitch class (\u00B150).")
            for (pc in 0 until 12) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(pretty(PitchMath.NOTE_NAMES[pc]), style = ResType.label, modifier = Modifier.padding(end = 12.dp))
                    AccentSlider((settings.custom[pc] / 50.0).toFloat(), { session.setCustomOffset(pc, it * 50.0) }, -1f..1f,
                        "Cents offset for ${PitchMath.NOTE_NAMES[pc]}", Modifier.weight(1f))
                    Text("%+.0f".format(settings.custom[pc]), style = ResType.caption, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}
