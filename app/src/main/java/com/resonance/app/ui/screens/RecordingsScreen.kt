package com.resonance.app.ui.screens

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.resonance.app.MainViewModel
import com.resonance.app.audio.GraphPoint
import com.resonance.app.audio.PitchAnalysis
import com.resonance.app.audio.RecordingPlayer
import com.resonance.app.audio.ResonanceEngine
import com.resonance.app.audio.WavReader
import com.resonance.app.ui.theme.AccentButton
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.Choice
import com.resonance.app.ui.theme.IconAction
import com.resonance.app.ui.theme.ResCard
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.ScreenColumn
import com.resonance.app.ui.theme.ToggleRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max

private fun fmt(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun RecordingsScreen(vm: MainViewModel, nav: NavController) {
    val session = vm.session
    val recording by session.recording.collectAsStateWithLifecycle()
    val elapsed by session.engine.recordingMs.collectAsStateWithLifecycle()
    val list by vm.recordings.collectAsStateWithLifecycle()
    var include by remember { mutableStateOf(true) }
    val cfg by session.metronome.collectAsStateWithLifecycle()
    val metroOn by session.metroRunning.collectAsStateWithLifecycle()
    val beat by session.engine.beat.collectAsStateWithLifecycle()
    var bpmDialog by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        session.refreshMic()
        if (granted) session.startRecording(include)
    }

    ScreenColumn(title = "Recordings") {
        ResCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                com.resonance.app.ui.theme.HeroText(if (recording) fmt(elapsed) else "0:00")
                Caption(if (recording) "Recording\u2026" else "Ready")
            }
            ToggleRow("Include metronome and drone", "Off records only the microphone", include) { include = it }
            AccentButton(
                if (recording) "Stop recording" else "Record",
                {
                    if (recording) session.stopRecording()
                    else if (session.engine.hasMicPermission()) session.startRecording(include)
                    else launcher.launch(Manifest.permission.RECORD_AUDIO)
                },
                Modifier.fillMaxWidth(), icon = if (recording) Icons.Rounded.Stop else Icons.Rounded.Mic,
            )
        }
        // Metronome controls, so you can set the click without leaving the record screen
        ResCard {
            Text("Metronome", style = ResType.label)
            BeatDots(cfg.accents, beat.beat, metroOn)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    com.resonance.app.ui.theme.HeroText("${cfg.bpm}")
                    Caption(com.resonance.app.audio.PitchMath.tempoMarking(cfg.bpm))
                }
                com.resonance.app.ui.theme.Stepper("${cfg.bpm}", { session.setBpm(cfg.bpm - 1) }, { session.setBpm(cfg.bpm + 1) }, "tempo")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AccentButton("\u22125", { session.setBpm(cfg.bpm - 5) }, Modifier.weight(1f), filled = false)
                AccentButton("Tap", { session.tapTempo() }, Modifier.weight(2f), filled = false)
                AccentButton("+5", { session.setBpm(cfg.bpm + 5) }, Modifier.weight(1f), filled = false)
            }
            AccentButton("Type a tempo", { bpmDialog = true }, Modifier.fillMaxWidth(), filled = false)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Caption("Beats per bar")
                com.resonance.app.ui.theme.Stepper("${cfg.beats}", { session.setBeats(cfg.beats - 1) }, { session.setBeats(cfg.beats + 1) }, "beats per bar")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(2, 4, 8, 16).forEach { d -> Choice("$d", cfg.denominator == d, { session.setDenominator(d) }, Modifier.weight(1f), compact = true) }
            }
            Caption("Count-in")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf("Off" to 0, "1 bar" to 1, "2 bars" to 2).forEach { (l, n) ->
                    Choice(l, cfg.countInBars == n, { session.updateMetronome { it.copy(countInBars = n) } }, Modifier.weight(1f), compact = true)
                }
            }
            AccentButton(
                if (metroOn) "Stop metronome" else "Start metronome", { session.setMetronomeRunning(!metroOn) }, Modifier.fillMaxWidth(),
                icon = if (metroOn) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, filled = !metroOn,
            )
        }
        if (list.isEmpty()) Caption("No recordings yet. Record a take and review your intonation afterwards.")
        list.forEach { r ->
            ResCard(onClick = { nav.navigate("recording/${r.id}") }) {
                Text(r.name, style = ResType.label)
                Caption(fmt(r.durationMs) + " \u00B7 " + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(r.createdAt)))
            }
        }
    }
    if (bpmDialog) NumberDialog("Tempo (20\u2013300 BPM)", "${cfg.bpm}", { bpmDialog = false }) { session.setBpm(it.toInt()); bpmDialog = false }
}

@Composable
fun RecordingDetailScreen(vm: MainViewModel, nav: NavController, id: String) {
    val ctx = LocalContext.current
    val session = vm.session
    val list by vm.recordings.collectAsStateWithLifecycle()
    val settings by session.settings.collectAsStateWithLifecycle()
    val meta = list.firstOrNull { it.id == id }
    val player = remember { RecordingPlayer() }
    val pos by player.positionMs.collectAsStateWithLifecycle()
    val playing by player.playing.collectAsStateWithLifecycle()
    var peaks by remember { mutableStateOf(FloatArray(0)) }
    var graph by remember { mutableStateOf<List<GraphPoint>>(emptyList()) }
    var analysing by remember { mutableStateOf(true) }
    var speed by remember { mutableStateOf(1.0) }
    var loop by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var rename by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    DisposableEffect(Unit) { onDispose { player.release() } }
    LaunchedEffect(meta?.id) {
        val m = meta ?: return@LaunchedEffect
        withContext(Dispatchers.Default) {
            val file = session.recordingsRepo.fileOf(m)
            try {
                player.load(file)
                // One streaming pass builds the waveform and the pitch graph, whatever the length of the take.
                val bins = 160
                val per = max(1, WavReader.sampleCount(file) / bins)
                val maxes = IntArray(bins)
                val analyzer = PitchAnalysis.Analyzer(ResonanceEngine.SR, settings.tuning)
                var index = 0
                WavReader.forEachBlock(file) { block, n ->
                    ensureActive() // leaving the screen abandons the pass
                    for (i in 0 until n) {
                        val b = (index + i) / per
                        if (b < bins) maxes[b] = max(maxes[b], abs(block[i].toInt()))
                    }
                    index += n
                    analyzer.feed(block, n)
                }
                peaks = FloatArray(bins) { maxes[it] / 32768f * 1.6f }
                graph = analyzer.points
            } catch (e: java.io.IOException) {
                // A missing or unreadable file must not crash the screen; it just shows an empty take.
            }
            analysing = false
        }
    }
    LaunchedEffect(speed) { player.speed = speed }

    if (meta == null) { ScreenColumn(title = "Recording") { Caption("This recording no longer exists.") }; return }
    val dur = max(1L, player.durationMs.takeIf { it > 0 } ?: meta.durationMs)

    ScreenColumn(title = meta.name) {
        ResCard {
            WaveformView(
                peaks, (pos.toFloat() / dur).coerceIn(0f, 1f), loop?.first, loop?.second,
                onSeek = { player.seekMs((it * dur).toLong()) },
                onLoop = { a, b ->
                    loop = if (a != null && b != null) a to b else null
                    player.setLoop(if (a != null) (a * dur).toLong() else null, if (b != null) (b * dur).toLong() else null)
                },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Caption("${fmt(pos)} / ${fmt(dur)}")
                Caption(if (loop != null) "Looping selection" else "Drag to select a loop")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                IconAction(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", { if (playing) player.pause() else player.play() }, filled = true)
            }
            Caption("Speed (pitch preserved, basic overlap-add stretch)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(0.5 to "50%", 0.75 to "75%", 1.0 to "100%", 1.25 to "125%").forEach { (v, l) ->
                    Choice(l, speed == v, { speed = v }, Modifier.weight(1f), compact = true)
                }
            }
        }
        ResCard {
            Text("Intonation", style = ResType.label)
            if (analysing) Caption("Analysing pitch\u2026") else {
                PitchGraph(graph, 0, dur, playheadMs = pos, description = "Pitch of the recording against the nearest note")
                Caption("Centre line is the target note. Closer to it means closer to in tune.")
            }
        }
        ResCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                IconAction(Icons.Rounded.Edit, "Rename", { rename = true })
                IconAction(Icons.Rounded.Share, "Share", {
                    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", session.recordingsRepo.fileOf(meta))
                    val send = Intent(Intent.ACTION_SEND).setType("audio/wav").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    ctx.startActivity(Intent.createChooser(send, "Share recording"))
                })
                IconAction(Icons.Rounded.Delete, "Delete", { confirmDelete = true })
            }
        }
    }
    if (rename) NameDialog("Rename recording", meta.name, "Save", { rename = false }) { vm.renameRecording(meta.id, it); rename = false }
    if (confirmDelete) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this recording?", style = ResType.label) },
        confirmButton = { androidx.compose.material3.TextButton({ player.release(); vm.deleteRecording(meta); confirmDelete = false; nav.popBackStack() }) { Text("Delete", color = com.resonance.app.ui.theme.LocalAccent.current) } },
        dismissButton = { androidx.compose.material3.TextButton({ confirmDelete = false }) { Text("Cancel", color = com.resonance.app.ui.theme.LocalAccent.current) } },
    )
}
