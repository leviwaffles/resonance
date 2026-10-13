package com.resonance.app.ui.screens

import android.Manifest
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.resonance.app.PracticeSession
import com.resonance.app.audio.PitchMath
import com.resonance.app.ui.theme.LocalAccent
import com.resonance.app.ui.theme.ResType

/** "C#4" -> "C♯4" */
fun pretty(name: String) = name.replace("#", "\u266F")

/** Pitch-class name of a *concert* pitch class as seen by the player (written). */
fun writtenPcName(concertPc: Int, transpose: Int) = pretty(PitchMath.NOTE_NAMES[(((concertPc + transpose) % 12) + 12) % 12])

fun writtenFull(concertMidi: Int, transpose: Int) = pretty(PitchMath.fullName(concertMidi + transpose))

val TRANSPOSE_PRESETS = listOf("C" to 0, "B\u266D" to 2, "E\u266D" to 9, "F" to 7, "A" to 3)

fun headphonesConnected(context: Context): Boolean {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
        when (it.type) {
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET -> true
            else -> false
        }
    }
}

/** Returns a function that starts the tuner, requesting the mic permission in context if needed. */
@Composable
fun rememberTunerToggle(session: PracticeSession): (Boolean) -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        session.refreshMic()
        if (granted) session.setTunerRunning(true)
    }
    return { on ->
        if (!on) session.setTunerRunning(false)
        else if (session.engine.hasMicPermission()) session.setTunerRunning(true)
        else launcher.launch(Manifest.permission.RECORD_AUDIO)
    }
}

@Composable
fun SectionHeader(title: String, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .semantics { contentDescription = if (onClick != null) "$title, open full screen" else title },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, style = ResType.label)
        if (onClick != null) Icon(Icons.Rounded.ChevronRight, null, tint = LocalAccent.current)
    }
}

@Composable
fun NameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = ResType.label) },
        text = { OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton({ if (text.isNotBlank()) onConfirm(text.trim()) }) { Text(confirm, color = LocalAccent.current) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = LocalAccent.current) } },
    )
}

@Composable
fun NumberDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (Double) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = ResType.label) },
        text = {
            OutlinedTextField(
                text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
            )
        },
        confirmButton = { TextButton({ text.toDoubleOrNull()?.let(onConfirm) }) { Text("Set", color = LocalAccent.current) } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = LocalAccent.current) } },
    )
}

/** Horizontally scrolling row of chips. */
@Composable
fun ScrollChips(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, label -> com.resonance.app.ui.theme.Choice(label, i == selected, { onSelect(i) }) }
    }
}
