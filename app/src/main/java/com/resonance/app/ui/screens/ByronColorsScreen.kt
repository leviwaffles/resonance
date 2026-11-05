package com.resonance.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.resonance.app.MainViewModel
import com.resonance.app.data.ByronColors
import com.resonance.app.data.ColorPart
import com.resonance.app.data.ThemeMode
import com.resonance.app.ui.theme.AccentButton
import com.resonance.app.ui.theme.Caption
import com.resonance.app.ui.theme.CardColor
import com.resonance.app.ui.theme.InkHairline
import com.resonance.app.ui.theme.Label
import com.resonance.app.ui.theme.LocalDark
import com.resonance.app.ui.theme.ResCard
import com.resonance.app.ui.theme.ResType
import com.resonance.app.ui.theme.ScreenColumn
import com.resonance.app.ui.theme.Segmented
import com.resonance.app.ui.theme.ToggleRow
import com.resonance.app.ui.theme.accentForDark
import com.resonance.app.ui.theme.onAccentFor

/**
 * Byron's colors: one bright color per part of the app. Laid out like Themed Launcher's "Which accent each
 * part uses" list, but each row opens a color picker instead of choosing between accents.
 */
@Composable
fun ByronColorsScreen(vm: MainViewModel) {
    val session = vm.session
    val s by session.settings.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ColorPart?>(null) }
    val dark = LocalDark.current
    fun shown(c: Int) = Color(c).let { if (dark) accentForDark(it) else it }

    ScreenColumn(title = "Byron’s colors") {
        ResCard {
            ToggleRow(
                "Use Byron’s colors",
                "A bright color for each part of the app. Replaces the accent and the launcher match.",
                s.byron,
            ) { v -> session.updateSettings { it.copy(byron = v) } }
            PaletteStrip(s.byronColors.values.map(::shown))
            ToggleRow("Dark mode", "Same as the Appearance setting", dark) { v ->
                session.updateSettings { it.copy(themeMode = if (v) ThemeMode.DARK else ThemeMode.LIGHT) }
            }
            Label("Color amount")
            Segmented(listOf("Some", "More", "Most"), s.byronLevel, { i -> session.updateSettings { it.copy(byronLevel = i) } })
            Caption(
                when (s.byronLevel) {
                    0 -> "Colors on buttons, titles and tabs only."
                    1 -> "Each section's background and cards take a wash of its color too."
                    else -> "Strong washes of color on every section."
                },
            )
        }
        ResCard {
            Text("Which color each part uses", style = ResType.label)
            if (!s.byron) Caption("Turn on Byron’s colors above to see these in the app.")
            ColorPart.entries.forEach { part ->
                PartRow(part, shown(s.byronColors.getValue(part)), dimmed = !s.byron) { editing = part }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AccentButton("Shuffle", { session.updateSettings { it.copy(byronColors = ByronColors.shuffled()) } }, Modifier.weight(1f), filled = false)
            AccentButton("Defaults", { session.updateSettings { it.copy(byronColors = ByronColors.defaults) } }, Modifier.weight(1f), filled = false)
        }
    }

    editing?.let { part ->
        ColorPickerDialog(
            title = part.label,
            initial = s.byronColors.getValue(part),
            onDismiss = { editing = null },
            onPick = { c -> session.updateSettings { it.copy(byronColors = it.byronColors + (part to c)) }; editing = null },
        )
    }
}

/** A thin bar of every part's color, so the set reads at a glance. */
@Composable
fun PaletteStrip(colors: List<Color>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))) {
        colors.forEach { Box(Modifier.weight(1f).height(10.dp).background(it)) }
    }
}

@Composable
private fun PartRow(part: ColorPart, color: Color, dimmed: Boolean, onClick: () -> Unit) {
    val hex = "#%06X".format(color.toArgb() and 0xFFFFFF)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "${part.label}, color $hex. Change color" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Label(part.label)
            Caption(part.detail)
        }
        Box(
            Modifier.alpha(if (dimmed) 0.55f else 1f).size(width = 64.dp, height = 36.dp)
                .background(color, RoundedCornerShape(18.dp)).border(1.dp, InkHairline, RoundedCornerShape(18.dp)),
        )
    }
}

/** Color [c] as hue (0..360) plus a shade (-1 darker .. +1 lighter) of the fully bright hue. */
private fun hueOf(c: Int): Float {
    val hsv = FloatArray(3); android.graphics.Color.colorToHSV(c, hsv); return hsv[0]
}

internal fun colorFrom(hue: Float, shade: Float): Color {
    val pure = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    return if (shade < 0) lerp(pure, Color.Black, -shade * 0.6f) else lerp(pure, Color.White, shade * 0.6f)
}

/**
 * Pick from Byron's bright palette, or slide along the rainbow and shade bars for any other color.
 * Nothing changes until "Use color".
 */
@Composable
fun ColorPickerDialog(title: String, initial: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    var picked by remember { mutableStateOf(initial) }
    var hue by remember { mutableFloatStateOf(hueOf(initial)) }
    var shade by remember { mutableFloatStateOf(0f) }
    val color = Color(picked)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().background(CardColor, RoundedCornerShape(12.dp)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = ResType.label, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(width = 72.dp, height = 32.dp).background(color, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text("#%06X".format(picked and 0xFFFFFF), style = ResType.fieldLabel, color = onAccentFor(color)) }
            }
            // The bright palette, four to a row.
            ByronColors.palette.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { c ->
                        val selected = c == picked
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).background(Color(c))
                                .clickable(role = Role.Button) { picked = c; hue = hueOf(c); shade = 0f }
                                .semantics { contentDescription = "Color #%06X${if (selected) ", selected" else ""}".format(c and 0xFFFFFF) },
                            contentAlignment = Alignment.Center,
                        ) { if (selected) Icon(Icons.Rounded.Check, null, tint = onAccentFor(Color(c))) }
                    }
                }
            }
            Caption("Or slide for any color")
            val rainbow = remember { (0..6).map { colorFrom(it * 60f, 0f) } }
            SlideBar(
                fraction = hue / 360f, brush = Brush.horizontalGradient(rainbow), description = "Hue",
            ) { f -> hue = f * 360f; picked = colorFrom(hue, shade).toArgb() }
            SlideBar(
                fraction = (shade + 1f) / 2f,
                brush = Brush.horizontalGradient(listOf(colorFrom(hue, -1f), colorFrom(hue, 0f), colorFrom(hue, 1f))),
                description = "Shade",
            ) { f -> shade = f * 2f - 1f; picked = colorFrom(hue, shade).toArgb() }
            // The buttons preview the color being picked.
            androidx.compose.runtime.CompositionLocalProvider(
                com.resonance.app.ui.theme.LocalAccent provides color,
                com.resonance.app.ui.theme.LocalOnAccent provides onAccentFor(color),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AccentButton("Cancel", onDismiss, Modifier.weight(1f), filled = false)
                    AccentButton("Use color", { onPick(picked) }, Modifier.weight(1f))
                }
            }
        }
    }
}

/** A gradient bar with a round thumb: touch or drag anywhere on it to set [fraction] (0..1). */
@Composable
private fun SlideBar(fraction: Float, brush: Brush, description: String, onChange: (Float) -> Unit) {
    val thumb = 28.dp
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(thumb).semantics { contentDescription = description }
            .pointerInput(Unit) {
                val pad = thumb.toPx() / 2
                fun set(x: Float) = onChange(((x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f))
                awaitEachGesture {
                    val down = awaitFirstDown()
                    set(down.position.x)
                    drag(down.id) { set(it.position.x); it.consume() }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.padding(horizontal = thumb / 2).fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(brush))
        val travel = maxWidth - thumb
        Canvas(Modifier.offset(x = travel * fraction.coerceIn(0f, 1f)).size(thumb)) {
            drawCircle(Color.Black.copy(alpha = 0.25f), radius = size.minDimension / 2)
            drawCircle(Color.White, radius = size.minDimension / 2 - 1.dp.toPx())
            drawCircle(Color.Black.copy(alpha = 0.15f), radius = size.minDimension / 2 - 6.dp.toPx(), center = Offset(size.width / 2, size.height / 2))
        }
    }
}
