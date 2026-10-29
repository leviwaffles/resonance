package com.resonance.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.input.pointer.changedToDown
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import com.resonance.app.audio.PitchMath
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.InkHairline
import com.resonance.app.ui.theme.Ink
import com.resonance.app.ui.theme.LocalAccent
import com.resonance.app.ui.theme.LocalOnAccent
import com.resonance.app.ui.theme.ResType
import kotlin.math.cos
import kotlin.math.sin

/** Pitch classes in circle-of-fifths order, starting at C (also the interval chain above any root). */
val FIFTHS: List<Int> = listOf(0, 7, 2, 9, 4, 11, 6, 1, 8, 3, 10, 5)

/** Pitch classes in chromatic order, starting at C. */
val CHROMATIC: List<Int> = (0..11).toList()

/** Key signature of the major key on [pc] ("2\u266F", "3\u266D", or none). */
fun keySignature(pc: Int): String {
    val i = ((pc % 12 + 12) % 12 * 7) % 12
    return when {
        i == 0 -> "No \u266F/\u266D"
        i <= 6 -> "$i\u266F"
        else -> "${12 - i}\u266D"
    }
}

/**
 * Note wheel: circle-of-fifths order by default, or [order] = [CHROMATIC].
 *
 * [selectedPc] and the callbacks use the underlying pitch class; labels show `pc + labelOffset`
 * (used to display written notes for transposing instruments). The wedge around the selected
 * note marks its subdominant and dominant neighbours. When [onPress] is given, notes sound while held.
 */
@Composable
fun CircleOfFifths(
    selectedPc: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    labelOffset: Int = 0,
    onPress: ((key: Int, sweep: Boolean) -> Unit)? = null,
    onRelease: ((Int) -> Unit)? = null,
    order: List<Int> = FIFTHS,
    activePcs: Set<Int> = emptySet(),
    center: (@Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit)? = null,
) {
    val accent = LocalAccent.current
    val onAccent = LocalOnAccent.current
    val ink = Ink
    val hair = InkHairline
    val card = com.resonance.app.ui.theme.CardColor
    val node = 48.dp

    fun name(pc: Int) = pretty(PitchMath.NOTE_NAMES[((pc + labelOffset) % 12 + 12) % 12])

    // Square; the caller decides how big (fill the width, or shrink to the height that is left).
    val playable = if (onPress != null) Modifier.playableWheel(order, node, order === CHROMATIC, onPress) { onRelease?.invoke(it) } else Modifier
    BoxWithConstraints(modifier.aspectRatio(1f).then(playable)) {
        val side = minOf(maxWidth, maxHeight)
        val radius = side / 2 - node / 2 - 2.dp
        val selIdx = selectedPc?.let { order.indexOf(((it % 12) + 12) % 12) }
        val fifths = order === FIFTHS

        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(this.size.width / 2, this.size.height / 2)
            val rr = radius.toPx()
            drawCircle(hair, rr, c, style = Stroke(1.dp.toPx()))
            // Lines joining the sounding notes show the chord's shape on the wheel.
            val chord = order.indices.filter { order[it] in activePcs }
            if (chord.size >= 2) {
                val path = androidx.compose.ui.graphics.Path()
                chord.forEachIndexed { k, i ->
                    val a = Math.toRadians(-90.0 + i * 30.0)
                    val p = Offset(c.x + rr * cos(a).toFloat(), c.y + rr * sin(a).toFloat())
                    if (k == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                if (chord.size >= 3) { path.close(); drawPath(path, accent.copy(alpha = 0.05f)) }
                drawPath(path, accent.copy(alpha = 0.4f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            if (fifths && selIdx != null && selIdx >= 0) {
                drawArc(
                    accent.copy(alpha = 0.16f), -90f + selIdx * 30f - 45f, 90f, false,
                    Offset(c.x - rr, c.y - rr), Size(rr * 2, rr * 2),
                    style = Stroke(node.toPx(), cap = StrokeCap.Butt),
                )
            }
        }

        order.forEachIndexed { i, pc ->
            val ang = Math.toRadians(-90.0 + i * 30.0)
            val x = side / 2 + radius * cos(ang).toFloat() - node / 2
            val y = side / 2 + radius * sin(ang).toFloat() - node / 2
            val selected = selIdx == i || pc in activePcs
            val neighbour = fifths && selIdx != null && selIdx >= 0 && (i == (selIdx + 1) % 12 || i == (selIdx + 11) % 12)
            val label = name(pc)
            val base = Modifier.offset(x, y).size(node).clip(CircleShape)
                .padding(3.dp)
                .background(if (selected) accent else card, CircleShape)
                .border(1.dp, if (selected) Color.Transparent else hair, CircleShape)
                .semantics { contentDescription = if (selected) "$label, selected, ${keySignature(pc + labelOffset)}" else label }
            // Playable wheels take touches on the whole ring (see playableWheel); TalkBack still gets a tap per note.
            val interactive = if (onPress != null) base.semantics {
                role = Role.Button
                onClick(label) { onPress(pc, false); onRelease?.invoke(pc); true }
            } else base.clickable(role = Role.Button) { onSelect(pc) }
            androidx.compose.foundation.layout.Box(interactive, contentAlignment = Alignment.Center) {
                Text(
                    label, style = ResType.label, maxLines = 1, softWrap = false,
                    color = if (selected) onAccent else if (neighbour) accent else ink,
                )
            }
        }

        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            if (center != null) center()
            else if (selectedPc != null) {
                val shown = ((selectedPc + labelOffset) % 12 + 12) % 12
                Text(name(selectedPc), style = ResType.title, color = accent, maxLines = 1, softWrap = false)
                Caption(keySignature(shown))
                Caption("rel. minor " + pretty(PitchMath.NOTE_NAMES[(shown + 9) % 12]))
            } else Caption("Pick a note")
        }
    }
}

/** Where one finger is on the wheel: the note slot under it, the note it is sounding, and its octave shift. */
private class Touch(var index: Int, var key: Int, var octave: Int)

/**
 * Lets fingers play the wheel: touching a note presses it, sliding onto the next note releases the old one and
 * presses the new one (as a swipe), and lifting releases it. Each finger is tracked separately. On the chromatic
 * wheel, sliding clockwise past B onto C goes up an octave, and anticlockwise past C onto B goes down one.
 */
private fun Modifier.playableWheel(
    order: List<Int>,
    nodeSize: androidx.compose.ui.unit.Dp,
    wrapOctaves: Boolean,
    onPress: (key: Int, sweep: Boolean) -> Unit,
    onRelease: (Int) -> Unit,
): Modifier = pointerInput(order, wrapOctaves) {
    val touches = HashMap<androidx.compose.ui.input.pointer.PointerId, Touch>()
    fun slotAt(p: Offset): Int? {
        val side = minOf(size.width, size.height).toFloat()
        val node = nodeSize.toPx()
        val r = side / 2 - node / 2 - 2.dp.toPx()
        val dx = p.x - size.width / 2f
        val dy = p.y - size.height / 2f
        val dist = kotlin.math.sqrt(dx * dx + dy * dy)
        // Only the ring of notes plays; the middle and the far corners don't.
        if (dist < r - node * 0.9f || dist > r + node) return null
        var deg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())) + 90.0
        if (deg < 0) deg += 360.0
        return ((deg / 30.0).roundToInt()) % 12
    }
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            for (c in event.changes) {
                val t = touches[c.id]
                if (!c.pressed) {
                    if (t != null) { onRelease(t.key); touches.remove(c.id) }
                    continue
                }
                val slot = slotAt(c.position) ?: continue
                if (t == null) {
                    // A new finger, or one that slid in from the middle.
                    val key = order[slot]
                    touches[c.id] = Touch(slot, key, 0)
                    onPress(key, !c.changedToDown())
                    c.consume()
                } else if (slot != t.index) {
                    if (wrapOctaves) {
                        val step = (slot - t.index + 12) % 12
                        if (step in 1..6 && slot < t.index) t.octave++ // clockwise over the top: B -> C
                        if (step in 7..11 && slot > t.index) t.octave-- // anticlockwise: C -> B
                    }
                    val key = order[slot] + 12 * t.octave
                    onRelease(t.key)
                    onPress(key, true)
                    t.index = slot; t.key = key
                    c.consume()
                } else c.consume()
            }
        }
    }
}
