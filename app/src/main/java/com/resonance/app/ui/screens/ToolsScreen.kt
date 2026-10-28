package com.resonance.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.resonance.app.MainViewModel
import com.resonance.app.PracticeSession
import com.resonance.app.audio.PitchMath
import com.resonance.app.audio.TemperamentType
import com.resonance.app.audio.Waveform
import com.resonance.app.data.DroneQuality
import com.resonance.app.ui.theme.AccentButton
import com.resonance.app.ui.theme.AccentSlider
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.Choice
import com.resonance.app.ui.theme.CompactSwitch
import com.resonance.app.ui.theme.Dropdown
import com.resonance.app.ui.theme.IconAction
import com.resonance.app.ui.theme.Ink
import com.resonance.app.ui.theme.LocalAccent
import com.resonance.app.ui.theme.LocalOnAccent
import com.resonance.app.ui.theme.MenuAction
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.Stepper
import com.resonance.app.ui.theme.ToolColumn
import com.resonance.app.ui.theme.chipTint
import kotlin.math.abs

private val INTERVAL_NAMES = listOf(
    "Unison", "Minor 2nd", "Major 2nd", "Minor 3rd", "Major 3rd", "Perfect 4th", "Tritone",
    "Perfect 5th", "Minor 6th", "Major 6th", "Minor 7th", "Major 7th", "Octave",
)
private val SHORT_INTERVALS = listOf("R", "m2", "M2", "m3", "M3", "P4", "TT", "P5", "m6", "M6", "m7", "M7")
private fun shortInterval(semis: Int): String = if (semis == 12) "8ve" else if (semis > 12) SHORT_INTERVALS[semis % 12] + "+8" else SHORT_INTERVALS[semis]
private val OCTAVES = (1..6).toList()
private val MODES = listOf("Notes", "Intervals", "Tuning")

@Composable
fun ToolsScreen(vm: MainViewModel, initialTab: Int) {
    var tab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    ToolColumn(title = "Tools") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MODES.forEachIndexed { i, m -> Choice(m, tab == i, { tab = i }, Modifier.weight(1f), compact = true) }
        }
        when (tab) {
            0 -> NotesTool(vm.session)
            1 -> IntervalsTool(vm.session)
            else -> TemperamentTool(vm.session)
        }
    }
}

/** A square wheel that shrinks to the height left over, so the controls under it stay on screen. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.WheelArea(content: @Composable (Modifier) -> Unit) {
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        content(Modifier.fillMaxHeight().widthIn(max = 400.dp))
    }
}

/** Tone generator and drone: a chromatic note wheel you can play with several fingers. */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.NotesTool(session: PracticeSession) {
    val settings by session.settings.collectAsStateWithLifecycle()
    val notes by session.notes.collectAsStateWithLifecycle()
    val drone by session.drone.collectAsStateWithLifecycle()
    val tone by session.tone.collectAsStateWithLifecycle()
    var vol by remember { mutableFloatStateOf(session.engine.noteVolume) }
    var freqDialog by remember { mutableStateOf(false) }
    var voicesDialog by remember { mutableStateOf(false) }
    val active = notes.active

    WheelArea { m ->
        CircleOfFifths(
            selectedPc = null, onSelect = {}, modifier = m, labelOffset = settings.transpose,
            order = CHROMATIC, activePcs = active,
            onPress = { session.notePress(it) }, onRelease = { session.noteRelease(it) },
            center = {
                val names = active.sorted().joinToString("  ") { pretty(PitchMath.NOTE_NAMES[(it + settings.transpose).mod(12)]) }
                Text(if (active.isEmpty()) "–" else names, style = ResType.label, color = LocalAccent.current, maxLines = 1, softWrap = false)
                Caption(if (notes.hold) "Tap to latch" else "Hold to play")
            },
        )
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CompactSwitch("Hold", notes.hold, { session.setHold(it) })
        Spacer(Modifier.weight(1f))
        val f = tone.freq
        when {
            f != null -> AccentButton("Stop %.1f Hz".format(f), { session.stopFrequency() }, icon = Icons.Rounded.Stop)
            active.isNotEmpty() && notes.hold -> AccentButton("Release all", { session.clearNotes() }, filled = false)
            else -> AccentButton("Play Hz…", { freqDialog = true }, filled = false)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TemperamentDropdown(session, settings, Modifier.weight(1.4f))
        KeyDropdown(session, settings, Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Dropdown(
            "Chord", drone.quality.label, DroneQuality.values().map { it.label }, drone.quality.ordinal,
            { session.setDroneQuality(DroneQuality.values()[it]) }, Modifier.weight(1.2f),
            actions = listOf(MenuAction("Edit voices…") { voicesDialog = true }),
        )
        Dropdown("Octave", "${drone.rootOctave}", OCTAVES.map { "$it" }, OCTAVES.indexOf(drone.rootOctave), { session.setRootOctave(OCTAVES[it]) }, Modifier.weight(1f))
        Dropdown("Sound", tone.wave.label, Waveform.values().map { it.label }, tone.wave.ordinal,
            { session.updateTone { t -> t.copy(wave = Waveform.values()[it]) } }, Modifier.weight(1.2f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Caption("Fine tune %+d¢".format(tone.fineCents))
            AccentSlider(tone.fineCents / 50f, { v -> session.updateTone { it.copy(fineCents = (v * 50).toInt()) } }, -1f..1f, "Fine tune in cents")
        }
        Column(Modifier.weight(1f)) {
            Caption("Volume")
            AccentSlider(vol, { vol = it; session.engine.noteVolume = it }, description = "Notes volume")
        }
    }
    if (freqDialog) NumberDialog("Frequency (Hz)", "440.0", { freqDialog = false }) { session.playFrequency(it); freqDialog = false }
    if (voicesDialog) VoicesDialog(session) { voicesDialog = false }
}

/** The chord stack each note plays. Edited rarely, so it lives in a dialog. */
@Composable
private fun VoicesDialog(session: PracticeSession, onDismiss: () -> Unit) {
    val drone by session.drone.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Voices (${drone.voices.size}/4)", style = ResType.label) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
        },
        confirmButton = { TextButton(onDismiss) { Text("Done", color = LocalAccent.current) } },
    )
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.IntervalsTool(session: PracticeSession) {
    val settings by session.settings.collectAsStateWithLifecycle()
    var basePc by remember { mutableIntStateOf(0) }
    var baseOct by remember { mutableIntStateOf(4) }
    var semis by remember { mutableIntStateOf(7) }
    var harmonic by remember { mutableStateOf(false) }
    val cents = settings.tuning.intervalCents(semis)

    WheelArea { m -> CircleOfFifths(selectedPc = basePc, onSelect = { basePc = it }, modifier = m) }
    Caption(
        "${INTERVAL_NAMES[semis]} above ${pretty(PitchMath.NOTE_NAMES[basePc])}$baseOct: %.1f¢ (equal %d¢)".format(cents, semis * 100),
        Modifier.fillMaxWidth(), align = TextAlign.Center,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Dropdown("Interval", INTERVAL_NAMES[semis], INTERVAL_NAMES, semis, { semis = it }, Modifier.weight(1.4f))
        Dropdown("Play as", if (harmonic) "Harmonic" else "Melodic", listOf("Melodic (one by one)", "Harmonic (together)"), if (harmonic) 1 else 0, { harmonic = it == 1 }, Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Dropdown("Octave", "$baseOct", OCTAVES.map { "$it" }, OCTAVES.indexOf(baseOct), { baseOct = OCTAVES[it] }, Modifier.weight(0.8f))
        TemperamentDropdown(session, settings, Modifier.weight(1.3f))
        AccentButton("Play", { session.playInterval(PitchMath.midiOf(basePc, baseOct), semis, harmonic) }, Modifier.weight(1f), icon = Icons.Rounded.PlayArrow)
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.TemperamentTool(session: PracticeSession) {
    val settings by session.settings.collectAsStateWithLifecycle()
    val tuning = settings.tuning
    val custom = settings.temperament == TemperamentType.CUSTOM
    var byFifths by remember { mutableStateOf(false) }
    var editing by remember { mutableIntStateOf(0) }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TemperamentDropdown(session, settings, Modifier.weight(1.4f))
        KeyDropdown(session, settings, Modifier.weight(1f))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Caption(
            if (custom) "Tap a note to hear it and set its offset below." else "Cents from equal temperament. Tap a note to hear it.",
            Modifier.weight(1f),
        )
        Dropdown("Order", if (byFifths) "Fifths" else "Chromatic", listOf("Chromatic", "Fifths"), if (byFifths) 1 else 0, { byFifths = it == 1 }, Modifier.weight(0.8f))
    }
    // 4 rows of 3 tiles share the height that is left, up to a comfortable tile size.
    Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
        for (row in 0 until 4) {
            Row(Modifier.weight(1f, fill = false).heightIn(max = 96.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0 until 3) {
                    val d = row * 3 + col
                    val step = if (byFifths) FIFTHS[d] else d
                    val pc = if (custom) step else (settings.key + step) % 12
                    val off = tuning.offsetCents(pc)
                    val selected = custom && editing == pc
                    val accent = LocalAccent.current
                    val shape = RoundedCornerShape(8.dp)
                    Column(
                        Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).clip(shape)
                            .background(if (selected) accent else chipTint(), shape)
                            .border(1.dp, accent.copy(alpha = 0.28f), shape)
                            .clickable { editing = pc; session.playConcertNote(PitchMath.midiOf(pc, 4)) }
                            .semantics { contentDescription = "${PitchMath.NOTE_NAMES[pc]}, ${"%+.1f".format(off)} cents from equal. Tap to play." }
                            .padding(4.dp),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val c = if (selected) LocalOnAccent.current else Ink
                        Text(pretty(PitchMath.NOTE_NAMES[pc]), style = ResType.label, color = c, maxLines = 1)
                        Text(if (abs(off) < 0.05) "0.0¢" else "%+.1f¢".format(off), style = ResType.caption, color = c, maxLines = 1)
                    }
                }
            }
        }
    }
    if (custom) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(pretty(PitchMath.NOTE_NAMES[editing]), style = ResType.label, modifier = Modifier.widthIn(min = 40.dp))
            AccentSlider((settings.custom[editing] / 50.0).toFloat(), { session.setCustomOffset(editing, it * 50.0) }, -1f..1f,
                "Cents offset for ${PitchMath.NOTE_NAMES[editing]}", Modifier.weight(1f))
            Text("%+.0f¢".format(settings.custom[editing]), style = ResType.caption, modifier = Modifier.widthIn(min = 44.dp), textAlign = TextAlign.End)
        }
    }
}
