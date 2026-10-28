package com.resonance.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.drawText
import androidx.compose.foundation.layout.padding
import com.resonance.app.audio.AccentState
import com.resonance.app.audio.GraphPoint
import com.resonance.app.ui.theme.InkHairline
import com.resonance.app.ui.theme.LocalAccent
import com.resonance.app.ui.theme.Paper
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.rememberReduceMotion
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Horizontal cents meter with a lightly damped spring needle. */
@Composable
fun TunerMeter(cents: Double?, window: Int, modifier: Modifier = Modifier, description: String) {
    val accent = LocalAccent.current
    val ink = com.resonance.app.ui.theme.Ink
    val hair = InkHairline
    val paper = Paper
    val reduce = rememberReduceMotion()
    val target = ((cents ?: 0.0).coerceIn(-50.0, 50.0) / 50.0).toFloat()
    val pos by animateFloatAsState(
        target, if (reduce) snap() else spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow), label = "needle",
    )
    val inTune = cents != null && abs(cents) <= window
    Canvas(modifier.fillMaxWidth().height(96.dp).semantics { contentDescription = description }) {
        val w = size.width
        val cx = w / 2
        val baseY = size.height * 0.62f
        val half = w / 2 - 12.dp.toPx()
        // in-tune window band
        val bandHalf = half * (window / 50f)
        drawRect(accent.copy(alpha = 0.10f), Offset(cx - bandHalf, baseY - 36.dp.toPx()), Size(bandHalf * 2, 36.dp.toPx()))
        // ticks every 10 cents
        for (c in -50..50 step 10) {
            val x = cx + half * (c / 50f)
            val len = if (c == 0) 28.dp.toPx() else if (c % 50 == 0) 18.dp.toPx() else 12.dp.toPx()
            drawLine(if (c == 0) accent else ink.copy(alpha = 0.35f), Offset(x, baseY), Offset(x, baseY - len), strokeWidth = if (c == 0) 2.dp.toPx() else 1.dp.toPx(), cap = StrokeCap.Round)
        }
        drawLine(hair, Offset(cx - half, baseY), Offset(cx + half, baseY), strokeWidth = 1.dp.toPx())
        // needle
        val nx = cx + half * pos
        val alpha = if (cents == null) 0.3f else 1f
        drawLine(accent.copy(alpha = alpha), Offset(nx, baseY + 6.dp.toPx()), Offset(nx, baseY - 44.dp.toPx()), strokeWidth = if (inTune) 4.dp.toPx() else 2.dp.toPx(), cap = StrokeCap.Round)
        val r = 9.dp.toPx()
        if (inTune) drawCircle(accent, r, Offset(nx, baseY + 16.dp.toPx()))
        else drawCircle(accent.copy(alpha = alpha), r, Offset(nx, baseY + 16.dp.toPx()), style = Stroke(2.dp.toPx()))
    }
}

/** Scrolling pitch history: cents against the target note's centre line. */
@Composable
fun PitchGraph(
    points: List<GraphPoint>, startMs: Long, endMs: Long, modifier: Modifier = Modifier,
    playheadMs: Long? = null, description: String = "Pitch history graph",
) {
    val accent = LocalAccent.current
    val ink = com.resonance.app.ui.theme.Ink
    val hair = InkHairline
    val paper = Paper
    Canvas(modifier.fillMaxWidth().height(160.dp).semantics { contentDescription = description }) {
        val h = size.height
        val w = size.width
        fun y(c: Float) = h / 2 - (c / 60f) * (h / 2)
        drawLine(accent.copy(alpha = 0.5f), Offset(0f, y(0f)), Offset(w, y(0f)), strokeWidth = 1.5.dp.toPx())
        listOf(-25f, 25f, -50f, 50f).forEach { drawLine(hair, Offset(0f, y(it)), Offset(w, y(it)), strokeWidth = 1.dp.toPx()) }
        val span = max(1L, endMs - startMs).toFloat()
        var path = Path()
        var open = false
        var lastNote: Int? = null
        fun flush() {
            if (open) drawPath(path, accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            path = Path(); open = false
        }
        for (p in points) {
            if (p.timeMs < startMs || p.timeMs > endMs) continue
            val c = p.cents
            if (c == null || (lastNote != null && p.note != lastNote)) { flush() }
            lastNote = p.note
            if (c == null) continue
            val x = (p.timeMs - startMs) / span * w
            if (!open) { path.moveTo(x, y(c)); open = true } else path.lineTo(x, y(c))
        }
        flush()
        if (playheadMs != null) {
            val x = ((playheadMs - startMs) / span * w).coerceIn(0f, w)
            drawLine(ink.copy(alpha = 0.7f), Offset(x, 0f), Offset(x, h), strokeWidth = 1.5.dp.toPx())
        }
    }
}

/** Row of beat dots. The current beat fades to the accent in ~80 ms. */
@Composable
fun BeatDots(accents: List<AccentState>, current: Int, running: Boolean, modifier: Modifier = Modifier, onTap: ((Int) -> Unit)? = null) {
    val accent = LocalAccent.current
    val ink = com.resonance.app.ui.theme.Ink
    val hair = InkHairline
    val paper = Paper
    val reduce = rememberReduceMotion()
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (onTap != null) 0.dp else 10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        accents.forEachIndexed { i, a ->
            val on = running && i == current
            val fill by animateColorAsState(if (on) accent else Paper, if (reduce) snap() else tween(80), label = "dot")
            val d = when (a) { AccentState.ACCENT -> 22.dp; AccentState.NORMAL -> 18.dp; AccentState.SOFT -> 13.dp; AccentState.MUTED -> 9.dp }
            val dot = Modifier.size(d).background(fill, CircleShape).border(1.5.dp, if (a == AccentState.MUTED && !on) InkHairline else accent, CircleShape)
            val label = "Beat ${i + 1}, ${a.name.lowercase()}"
            if (onTap == null) Box(dot.semantics { contentDescription = label })
            else Box(
                // Tap target wider than the dot; twelve of them still fit across a phone.
                Modifier.size(width = 30.dp, height = 44.dp).clickable(role = Role.Button) { onTap(i) }
                    .semantics { contentDescription = "$label. Tap to change." },
                contentAlignment = Alignment.Center,
            ) { Box(dot) }
        }
    }
}

/**
 * Circular tempo dial. Drag around the ring (or tap it) to set 20-300 BPM. Ticks every 20 BPM, labels at the
 * common tempos. [pulse] (0..1) briefly brightens the ring on each beat; the knob eases to a new tempo.
 */
@Composable
fun MetronomeDial(bpm: Int, onBpm: (Int) -> Unit, modifier: Modifier = Modifier, marking: String, pulse: Float = 0f) {
    val accent = LocalAccent.current
    val ink = com.resonance.app.ui.theme.Ink
    val track = ink.copy(alpha = 0.08f)
    val card = com.resonance.app.ui.theme.CardColor
    val reduce = rememberReduceMotion()
    val shown by animateFloatAsState(bpm.toFloat(), if (reduce) snap() else tween(160), label = "knob")
    val labelStyle = ResType.caption.copy(fontSize = 10.sp, color = com.resonance.app.ui.theme.InkSecondary)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val current by rememberUpdatedState(onBpm)
    fun fromPoint(p: Offset, size: Size) {
        val dx = p.x - size.width / 2
        val dy = p.y - size.height / 2
        var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
        if (deg < 0) deg += 360.0
        var a = (deg - 135.0 + 360.0) % 360.0
        if (a > 270.0) a = if (a > 315.0) 0.0 else 270.0
        current((20 + a / 270.0 * 280.0).roundToInt())
    }
    Box(
        modifier.aspectRatio(1f).semantics { contentDescription = "Tempo $bpm beats per minute, $marking" }
            .pointerInput(Unit) { detectTapGestures { fromPoint(it, Size(size.width.toFloat(), size.height.toFloat())) } }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { fromPoint(it, Size(size.width.toFloat(), size.height.toFloat())) },
                    onDrag = { c, _ -> fromPoint(c.position, Size(size.width.toFloat(), size.height.toFloat())) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val r = size.minDimension / 2 - 30.dp.toPx()
            val center = Offset(size.width / 2, size.height / 2)
            val tl = Offset(center.x - r, center.y - r)
            val sz = Size(r * 2, r * 2)
            fun angleOf(b: Float) = 135f + (b - 20f) / 280f * 270f
            fun onRing(deg: Float, radius: Float) = Math.toRadians(deg.toDouble()).let { Offset(center.x + radius * cos(it).toFloat(), center.y + radius * sin(it).toFloat()) }
            // soft disc behind the number that brightens with the beat
            drawCircle(accent.copy(alpha = 0.035f + 0.07f * pulse), r - stroke, center)
            drawArc(track, 135f, 270f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
            val sweep = angleOf(shown) - 135f
            drawArc(accent.copy(alpha = 0.85f + 0.15f * pulse), 135f, sweep, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
            if (pulse > 0f) drawArc(accent.copy(alpha = 0.25f * pulse), 135f, 270f, false, tl, sz, style = Stroke(stroke + 8.dp.toPx() * pulse, cap = StrokeCap.Round))
            // ticks outside the ring, with labels at the everyday tempos
            for (b in 20..300 step 20) {
                val deg = angleOf(b.toFloat())
                val major = b % 60 == 0
                val a = onRing(deg, r + stroke / 2 + 4.dp.toPx())
                val e = onRing(deg, r + stroke / 2 + (if (major) 10.dp else 6.dp).toPx())
                drawLine(ink.copy(alpha = if (major) 0.45f else 0.2f), a, e, strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
                if (major) {
                    val t = measurer.measure(b.toString(), labelStyle)
                    val p = onRing(deg, r + stroke / 2 + 20.dp.toPx())
                    drawText(t, topLeft = Offset(p.x - t.size.width / 2f, p.y - t.size.height / 2f))
                }
            }
            val knob = onRing(angleOf(shown), r)
            drawCircle(card, 14.dp.toPx(), knob)
            drawCircle(accent, 14.dp.toPx(), knob, style = Stroke(3.dp.toPx()))
        }
        // The number scales with the dial so it never runs into the ring on a small screen.
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val size = minOf(72f, minOf(maxWidth, maxHeight).value * 0.22f).sp
            androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(bpm.toString(), style = ResType.hero.copy(fontSize = size), color = ink, maxLines = 1, softWrap = false)
                Text(marking.uppercase(), style = ResType.fieldLabel, color = com.resonance.app.ui.theme.InkSecondary)
            }
        }
    }
}

/**
 * Semicircular tuner meter for the space above the controls: ±50 cents across the arc, the in-tune zone shaded
 * (and glowing while you are inside it), a sprung needle, and [content] (the note name) centred under the arc.
 */
@Composable
fun ArcMeter(cents: Double?, window: Int, modifier: Modifier = Modifier, description: String, content: @Composable () -> Unit) {
    val accent = LocalAccent.current
    val ink = com.resonance.app.ui.theme.Ink
    val reduce = rememberReduceMotion()
    val target = ((cents ?: 0.0).coerceIn(-50.0, 50.0) / 50.0).toFloat()
    val pos by animateFloatAsState(target, if (reduce) snap() else spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow), label = "needle")
    val inTune = cents != null && abs(cents) <= window
    val glow by animateFloatAsState(if (inTune) 1f else 0f, if (reduce) snap() else tween(200), label = "glow")
    val labelStyle = ResType.caption.copy(fontSize = 10.sp, color = com.resonance.app.ui.theme.InkSecondary)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.semantics { contentDescription = description }) {
        // The note sits inside the half circle, on the hub.
        val rDp = min(maxWidth.value / 2 - 28f, maxHeight.value - 44f).coerceAtLeast(40f)
        // The hub sits near the bottom so the status line below follows right after; spare room goes on top.
        val hubDp = maxHeight.value - 6f
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val stroke = 10.dp.toPx()
            val r = rDp.dp.toPx()
            val center = Offset(w / 2, hubDp.dp.toPx())
            val tl = Offset(center.x - r, center.y - r)
            val sz = Size(r * 2, r * 2)
            fun deg(c: Float) = 270f + c / 50f * 90f
            fun onArc(d: Float, radius: Float) = Math.toRadians(d.toDouble()).let { Offset(center.x + radius * cos(it).toFloat(), center.y + radius * sin(it).toFloat()) }
            drawArc(ink.copy(alpha = 0.08f), 180f, 180f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
            val band = window / 50f * 90f
            drawArc(accent.copy(alpha = 0.22f + 0.5f * glow), 270f - band, band * 2, false, tl, sz, style = Stroke(stroke + 6.dp.toPx() * glow))
            for (c in -50..50 step 10) {
                val major = c % 50 == 0 || c == 0
                val a = onArc(deg(c.toFloat()), r + stroke / 2 + 4.dp.toPx())
                val e = onArc(deg(c.toFloat()), r + stroke / 2 + (if (major) 11.dp else 6.dp).toPx())
                drawLine(ink.copy(alpha = if (major) 0.45f else 0.2f), a, e, strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
                if (major) {
                    val t = measurer.measure(if (c > 0) "+$c" else "$c", labelStyle)
                    val p = onArc(deg(c.toFloat()), r + stroke / 2 + 21.dp.toPx())
                    drawText(t, topLeft = Offset(p.x - t.size.width / 2f, p.y - t.size.height / 2f))
                }
            }
            // needle from inside the arc to its tip
            val alpha = if (cents == null) 0.25f else 1f
            val tip = onArc(deg(pos * 50f), r + stroke / 2)
            val base = onArc(deg(pos * 50f), r - 26.dp.toPx())
            drawLine(accent.copy(alpha = alpha), base, tip, strokeWidth = (if (inTune) 5.dp else 3.dp).toPx(), cap = StrokeCap.Round)
            drawCircle(accent.copy(alpha = alpha), (if (inTune) 7.dp else 5.dp).toPx(), tip)
        }
        Box(Modifier.fillMaxSize().padding(bottom = (maxHeight.value - hubDp).coerceAtLeast(0f).dp), contentAlignment = Alignment.BottomCenter) { content() }
    }
}

/** Waveform with tap-to-seek, drag-to-select loop and double-tap to clear the loop. */
@Composable
fun WaveformView(
    peaks: FloatArray, playhead: Float, loopStart: Float?, loopEnd: Float?,
    onSeek: (Float) -> Unit, onLoop: (Float?, Float?) -> Unit, modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    val ink = com.resonance.app.ui.theme.Ink
    val hair = InkHairline
    val paper = Paper
    val seek by rememberUpdatedState(onSeek)
    val loop by rememberUpdatedState(onLoop)
    Canvas(
        modifier.fillMaxWidth().height(120.dp)
            .semantics { contentDescription = "Recording waveform. Tap to seek, drag to select a loop, double tap to clear." }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { seek((it.x / size.width).coerceIn(0f, 1f)) },
                    onDoubleTap = { loop(null, null) },
                )
            }
            .pointerInput(Unit) {
                var anchor = 0f
                detectDragGestures(
                    onDragStart = { anchor = (it.x / size.width).coerceIn(0f, 1f) },
                    onDrag = { c, _ ->
                        val x = (c.position.x / size.width).coerceIn(0f, 1f)
                        loop(min(anchor, x), max(anchor, x))
                    },
                )
            },
    ) {
        val w = size.width
        val h = size.height
        if (loopStart != null && loopEnd != null) {
            drawRect(accent.copy(alpha = 0.12f), Offset(loopStart * w, 0f), Size((loopEnd - loopStart) * w, h))
        }
        if (peaks.isNotEmpty()) {
            val step = w / peaks.size
            for (i in peaks.indices) {
                val a = peaks[i].coerceIn(0.02f, 1f) * h / 2
                val x = i * step + step / 2
                drawLine(if (i.toFloat() / peaks.size <= playhead) accent else ink.copy(alpha = 0.3f),
                    Offset(x, h / 2 - a), Offset(x, h / 2 + a), strokeWidth = max(1f, step * 0.6f), cap = StrokeCap.Round)
            }
        }
        drawLine(accent, Offset(playhead * w, 0f), Offset(playhead * w, h), strokeWidth = 2.dp.toPx())
    }
}
