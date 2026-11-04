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
import com.resonance.app.data.ExportFormat
import com.resonance.app.data.RecordingExport
import androidx.compose.material.icons.rounded.Download
import kotlinx.coroutines.launch
import com.resonance.app.ui.theme.AccentButton
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.Choice
import com.resonance.app.ui.theme.IconAction
import com.resonance.app.ui.theme.ResCard
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.ScreenColumn
import com.resonance.app.ui.theme.ToolColumn
import com.resonance.app.ui.theme.ControlDeck
import com.resonance.app.ui.theme.DeckDivider
import com.resonance.app.ui.theme.DeckRow
import com.resonance.app.ui.theme.DeckVDivider
import com.resonance.app.ui.theme.InkSecondary
import androidx.compose.foundation.layout.padding
import com.resonance.app.ui.theme.CompactSwitch
import com.resonance.app.ui.theme.Dropdown
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.rounded.Edit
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
    var renaming by remember { mutableStateOf<com.resonance.app.data.RecordingMeta?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        session.refreshMic()
        if (granted) session.startRecording(include)
    }

    ToolColumn(title = "Recordings") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (recording) fmt(elapsed) else "0:00", style = ResType.hero, color = if (recording) com.resonance.app.ui.theme.LocalAccent.current else com.resonance.app.ui.theme.Ink, maxLines = 1, softWrap = false)
                Text(if (recording) "RECORDING" else "READY", style = ResType.fieldLabel, color = InkSecondary)
            }
            AccentButton(
                if (recording) "Stop" else "Record",
                {
                    if (recording) session.stopRecording()
                    else if (session.engine.hasMicPermission()) session.startRecording(include)
                    else launcher.launch(Manifest.permission.RECORD_AUDIO)
                },
                icon = if (recording) Icons.Rounded.Stop else Icons.Rounded.Mic,
            )
        }
        ControlDeck {
            CompactSwitch("Include click & drone", include, { include = it }, Modifier.fillMaxWidth().padding(horizontal = 8.dp))
            DeckDivider()
            // Metronome controls, so you can set the click without leaving the record screen
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("METRONOME", style = ResType.fieldLabel, color = InkSecondary, modifier = Modifier.weight(1f))
                BeatDots(cfg.accents, beat.beat, metroOn, Modifier.weight(2f))
            }
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                com.resonance.app.ui.theme.Stepper("${cfg.bpm}", { session.setBpm(cfg.bpm - 1) }, { session.setBpm(cfg.bpm + 1) }, "tempo", onValueClick = { bpmDialog = true })
                AccentButton("Tap", { session.tapTempo() }, Modifier.weight(1f), filled = false)
                IconAction(if (metroOn) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, if (metroOn) "Stop metronome" else "Start metronome", { session.setMetronomeRunning(!metroOn) }, filled = true)
            }
            DeckDivider()
            DeckRow {
                Dropdown("Beats", "${cfg.beats}", (1..12).map { "$it" }, cfg.beats - 1, { session.setBeats(it + 1) }, Modifier.weight(1f))
                DeckVDivider()
                Dropdown("Note", "/${cfg.denominator}", listOf(2, 4, 8, 16).map { "/$it" }, listOf(2, 4, 8, 16).indexOf(cfg.denominator),
                    { session.setDenominator(listOf(2, 4, 8, 16)[it]) }, Modifier.weight(1f))
                DeckVDivider()
                val counts = listOf("Off" to 0, "1 bar" to 1, "2 bars" to 2)
                Dropdown("Count-in", counts.first { it.second == cfg.countInBars }.first, counts.map { it.first }, counts.indexOfFirst { it.second == cfg.countInBars },
                    { i -> session.updateMetronome { it.copy(countInBars = counts[i].second) } }, Modifier.weight(1f))
            }
        }
        Text("TAKES", style = ResType.fieldLabel, color = InkSecondary)
        // The list of takes scrolls on its own; the recorder above always stays in view.
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (list.isEmpty()) item { Caption("No recordings yet. Record a take and review your intonation afterwards.") }
            items(list, key = { it.id }) { r ->
                ResCard(onClick = { nav.navigate("recording/${r.id}") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.name, style = ResType.label)
                            Caption(fmt(r.durationMs) + " · " + java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(r.createdAt)))
                        }
                        IconAction(Icons.Rounded.Edit, "Rename ${r.name}", { renaming = r })
                    }
                }
            }
        }
    }
    if (bpmDialog) NumberDialog("Tempo (20\u2013300 BPM)", "${cfg.bpm}", { bpmDialog = false }) { session.setBpm(it.toInt()); bpmDialog = false }
    renaming?.let { r -> NameDialog("Rename recording", r.name, "Save", { renaming = null }) { vm.renameRecording(r.id, it); renaming = null } }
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
    var exporting by remember { mutableStateOf(false) }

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
                IconAction(Icons.Rounded.Download, "Save to phone as WAV, MP3 or M4A", { exporting = true })
                IconAction(Icons.Rounded.Share, "Share as WAV, MP3 or M4A", { exporting = true })
                IconAction(Icons.Rounded.Delete, "Delete", { confirmDelete = true })
            }
        }
    }
    if (exporting) ExportDialog(meta, session.recordingsRepo.fileOf(meta), onRename = { vm.renameRecording(meta.id, it) }) { exporting = false }
    if (rename) NameDialog("Rename recording", meta.name, "Save", { rename = false }) { vm.renameRecording(meta.id, it); rename = false }
    if (confirmDelete) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this recording?", style = ResType.label) },
        confirmButton = { androidx.compose.material3.TextButton({ player.release(); vm.deleteRecording(meta); confirmDelete = false; nav.popBackStack() }) { Text("Delete", color = com.resonance.app.ui.theme.LocalAccent.current) } },
        dismissButton = { androidx.compose.material3.TextButton({ confirmDelete = false }) { Text("Cancel", color = com.resonance.app.ui.theme.LocalAccent.current) } },
    )
}

/**
 * Save a take to the phone (Downloads/Resonance) or share it, as WAV, MP3 or M4A. Encoding shows progress and
 * stops if the dialog is closed.
 */
@Composable
private fun ExportDialog(
    meta: com.resonance.app.data.RecordingMeta,
    source: java.io.File,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var format by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(ExportFormat.MP3) }
    // The saved or shared file can get its own name; optionally the take in the app is renamed to match.
    var fileName by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(meta.name) }
    var renameTake by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var progress by remember { mutableStateOf<Float?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var pending by remember { mutableStateOf<java.io.File?>(null) }
    // Android 8-9 can't write to Downloads without a permission, so the user picks the place instead.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/*")) { uri ->
        val file = pending ?: return@rememberLauncherForActivityResult
        if (uri != null) message = runCatching { RecordingExport.copyTo(ctx, file, uri); "Saved ${file.name}" }
            .getOrElse { "Couldn’t save: ${it.message}" }
        pending = null
    }
    val minutes = meta.durationMs / 60_000.0
    val sizeMb = minutes * when (format) { ExportFormat.WAV -> 5.76; ExportFormat.MP3 -> 1.2; ExportFormat.M4A -> 0.96 }

    fun run(share: Boolean) {
        job = scope.launch {
            message = null
            progress = 0f
            try {
                val name = fileName.trim().ifBlank { meta.name }
                if (renameTake && name != meta.name) onRename(name)
                val file = RecordingExport.encode(ctx, source, name, format) { progress = it }
                if (share) {
                    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
                    val send = Intent(Intent.ACTION_SEND).setType(format.mime).putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    ctx.startActivity(Intent.createChooser(send, "Share recording"))
                    onDismiss()
                } else {
                    val saved = withContext(Dispatchers.IO) { RecordingExport.saveToDownloads(ctx, file, format) }
                    if (saved != null) message = "Saved to Downloads/Resonance/${file.name}"
                    else { pending = file; picker.launch(file.name) }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Couldn’t export: ${e.message ?: e.javaClass.simpleName}"
            } finally {
                progress = null
            }
        }
    }

    val busy = progress != null
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { job?.cancel(); onDismiss() },
        title = { Text("Save or share", style = ResType.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                com.resonance.app.ui.theme.Segmented(ExportFormat.values().map { it.label }, format.ordinal, { if (!busy) format = ExportFormat.values()[it] })
                androidx.compose.material3.OutlinedTextField(
                    fileName, { fileName = it }, enabled = !busy, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text("File name") }, suffix = { Text(".${format.ext}") },
                )
                com.resonance.app.ui.theme.CompactSwitch("Rename the take too", renameTake, { if (!busy) renameTake = it })
                Caption("${format.detail} · about ${"%.1f".format(sizeMb.coerceAtLeast(0.1))} MB")
                val p = progress
                if (p != null) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { p }, modifier = Modifier.fillMaxWidth(),
                        color = com.resonance.app.ui.theme.LocalAccent.current,
                        trackColor = com.resonance.app.ui.theme.LocalAccent.current.copy(alpha = 0.16f),
                    )
                    Caption("Converting… ${(p * 100).toInt()}%")
                }
                message?.let { Text(it, style = ResType.caption) }
            }
        },
        confirmButton = {
            Row {
                androidx.compose.material3.TextButton({ run(share = true) }, enabled = !busy) {
                    Text("Share", color = com.resonance.app.ui.theme.LocalAccent.current)
                }
                androidx.compose.material3.TextButton({ run(share = false) }, enabled = !busy) {
                    Text("Save to phone", color = com.resonance.app.ui.theme.LocalAccent.current)
                }
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton({ job?.cancel(); onDismiss() }) {
                Text(if (busy) "Cancel" else "Close", color = com.resonance.app.ui.theme.LocalAccent.current)
            }
        },
    )
}
