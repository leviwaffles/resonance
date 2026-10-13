package com.resonance.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.resonance.app.MainViewModel
import com.resonance.app.audio.PitchMath
import com.resonance.app.data.DroneQuality
import com.resonance.app.ui.theme.AccentButton
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.LocalAccent
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.Stepper
import com.resonance.app.ui.theme.ToggleRow

/**
 * The combined tone generator + drone: a chromatic note wheel you can play with several fingers at once.
 * Tap = the note sounds while held. Hold on = tapping latches a note, tapping again releases it.
 * Each note plays the selected chord stack (root only by default) in the active temperament.
 */
@Composable
fun ColumnScope.NotePadBody(vm: MainViewModel, full: Boolean) {
    val session = vm.session
    val settings by session.settings.collectAsStateWithLifecycle()
    val notes by session.notes.collectAsStateWithLifecycle()
    val drone by session.drone.collectAsStateWithLifecycle()
    val tone by session.tone.collectAsStateWithLifecycle()
    val active = notes.active

    CircleOfFifths(
        selectedPc = null, onSelect = {}, labelOffset = settings.transpose,
        order = CHROMATIC, activePcs = active,
        onPress = { session.notePress(it) }, onRelease = { session.noteRelease(it) },
        center = {
            val names = active.sorted().joinToString("  ") { pretty(PitchMath.NOTE_NAMES[(it + settings.transpose).mod(12)]) }
            Text(if (active.isEmpty()) "\u2013" else names, style = ResType.label, color = LocalAccent.current, maxLines = 1, softWrap = false)
            Caption(if (notes.hold) "Hold on" else "Tap to play")
        },
    )
    Caption("Use several fingers to play notes together.")
    ToggleRow("Hold", "Tap a note to latch it, tap again to release", notes.hold) { session.setHold(it) }
    if (notes.hold && (active.isNotEmpty() || tone.freq != null)) {
        AccentButton("Release all", { session.clearNotes() }, Modifier.fillMaxWidth(), filled = false)
    }
    Caption("Chord played from each note")
    ScrollChips(DroneQuality.values().map { it.label }, drone.quality.ordinal) { session.setDroneQuality(DroneQuality.values()[it]) }
    if (full) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Caption("Octave")
            Stepper("${drone.rootOctave}", { session.setRootOctave(drone.rootOctave - 1) }, { session.setRootOctave(drone.rootOctave + 1) }, "octave")
        }
    }
}
