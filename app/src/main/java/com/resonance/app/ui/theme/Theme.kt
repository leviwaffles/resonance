package com.resonance.app.ui.theme

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.resonance.app.R
import com.resonance.app.data.ColorPart
import com.resonance.app.data.ThemeMode

val PaperLight = Color(0xFFFCFBF4)
val InkLight = Color(0xFF000000)
val PaperDark = Color(0xFF121210)
private val CardDark = Color(0xFF1C1C19)

/** The 12 selectable accents; index 0 is the default. Only one is ever shown at a time. */
val AccentColors: List<Color> = listOf(
    0xFF051436, 0xFFC77398, 0xFF6C8EBF, 0xFF4F9A94, 0xFF9A86C2, 0xFFD9826B,
    0xFFB8923F, 0xFF6B7A8F, 0xFF8A4F7D, 0xFF36454F, 0xFF333333, 0xFF2F4A3A,
).map { Color(it) }

fun contrastRatio(a: Color, b: Color): Double {
    val l1 = a.luminance().toDouble()
    val l2 = b.luminance().toDouble()
    return (maxOf(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
}

/** Picks paper or black for text on an accent fill, whichever has the higher WCAG contrast. */
fun onAccentFor(accent: Color): Color =
    if (contrastRatio(PaperLight, accent) >= contrastRatio(InkLight, accent)) PaperLight else InkLight

/** Lightens an accent until it reads clearly (4.5:1) on the dark background. */
fun accentForDark(accent: Color, bg: Color = PaperDark): Color {
    var c = accent
    var t = 0f
    while (contrastRatio(c, bg) < 4.5 && t < 0.9f) { t += 0.05f; c = lerp(accent, Color.White, t) }
    return c
}

/** The accent as actually drawn (dark mode lightens dark accents). */
fun shownAccent(index: Int, dark: Boolean): Color {
    val raw = AccentColors[index.coerceIn(0, AccentColors.lastIndex)]
    return if (dark) accentForDark(raw) else raw
}

/** Subtle top-to-bottom shading used on buttons, selected chips and the bottom bar. */
fun shadeBrush(accent: Color): Brush =
    Brush.verticalGradient(listOf(lerp(accent, Color.White, 0.10f), lerp(accent, Color.Black, 0.12f)))

val LocalAccent = compositionLocalOf { AccentColors[0] }
val LocalOnAccent = compositionLocalOf { PaperLight }
val LocalPaper = compositionLocalOf { PaperLight }
val LocalInk = compositionLocalOf { InkLight }
val LocalCardColor = compositionLocalOf { PaperLight }
val LocalDark = compositionLocalOf { false }

/** Theme-aware surface/text colors. Composable getters: capture them in a val before using in draw lambdas. */
val Paper: Color
    @Composable @ReadOnlyComposable get() = LocalPaper.current
val Ink: Color
    @Composable @ReadOnlyComposable get() = LocalInk.current
val InkSecondary: Color
    @Composable @ReadOnlyComposable get() = LocalInk.current.copy(alpha = 0.6f)
val InkHairline: Color
    @Composable @ReadOnlyComposable get() = LocalInk.current.copy(alpha = 0.14f)
val CardColor: Color
    @Composable @ReadOnlyComposable get() = LocalCardColor.current

/** The background color washed with [alpha] of the accent. */
@Composable
fun accentTint(alpha: Float): Color = lerp(LocalPaper.current, LocalAccent.current, alpha)

/** Unselected chip fill: the card color washed with a little accent. */
@Composable
fun chipTint(): Color = lerp(LocalCardColor.current, LocalAccent.current, 0.12f)

@Composable
fun isDark(mode: ThemeMode): Boolean {
    val system = isSystemInDarkTheme()
    return when (mode) { ThemeMode.SYSTEM -> system; ThemeMode.LIGHT -> false; ThemeMode.DARK -> true }
}

/** True when the system animation scale is 0 ("reduce motion"). */
@Composable
fun rememberReduceMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/** Bundled typeface (IBM Plex Mono, SIL OFL) in the three weights the type scale uses. */
val PlexMono = FontFamily(
    Font(R.font.ibm_plex_mono_light, FontWeight.Light),
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
)

object ResType {
    val hero = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Light, fontSize = 64.sp, letterSpacing = (-1).sp)
    val title = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Light, fontSize = 22.sp)
    val label = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Medium, fontSize = 16.sp)
    val caption = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Normal, fontSize = 13.sp)
    /** Small caps-style label over a value (dropdown fields, readouts). */
    val fieldLabel = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Medium, fontSize = 10.sp, letterSpacing = 0.8.sp)
    val value = TextStyle(fontFamily = PlexMono, fontWeight = FontWeight.Medium, fontSize = 15.sp)
}

private val Shape8 = RoundedCornerShape(8.dp)

@Composable
fun ResonanceTheme(
    accentIndex: Int,
    mode: ThemeMode = ThemeMode.SYSTEM,
    launcherAccent: Color? = null,
    byronColors: Map<ColorPart, Int>? = null,
    byronLevel: Int = 1,
    content: @Composable () -> Unit,
) {
    val dark = isDark(mode)
    val bg = if (dark) PaperDark else PaperLight
    val ink = if (dark) PaperLight else InkLight
    val parts = remember(byronColors, dark) {
        byronColors?.mapValues { (_, c) -> Color(c).let { if (dark) accentForDark(it) else it } }
    }
    // Byron's colors win when on; then Themed Launcher's accent when "Match launcher accent" is on and it answers.
    val accent = parts?.get(ColorPart.APP)
        ?: launcherAccent?.let { if (dark) accentForDark(it) else it } ?: shownAccent(accentIndex, dark)
    val onAccent = onAccentFor(accent)
    // House style: plain white cards on cream (#1C1C19 on the dark background); accent only on active things.
    val card = if (dark) CardDark else Color.White
    val scheme = lightColorScheme(
        primary = accent, onPrimary = onAccent,
        secondary = accent, onSecondary = onAccent,
        primaryContainer = accent, onPrimaryContainer = onAccent,
        secondaryContainer = bg, onSecondaryContainer = ink,
        background = bg, onBackground = ink,
        surface = bg, onSurface = ink,
        surfaceVariant = bg, onSurfaceVariant = ink.copy(alpha = 0.6f),
        surfaceTint = Color.Transparent,
        surfaceContainer = bg, surfaceContainerLow = bg, surfaceContainerHigh = card,
        surfaceContainerHighest = card, surfaceContainerLowest = bg,
        outline = ink.copy(alpha = 0.14f), outlineVariant = ink.copy(alpha = 0.14f),
    )
    val b = Typography()
    fun TextStyle.f() = copy(fontFamily = PlexMono)
    val typography = Typography(
        displayLarge = b.displayLarge.f(), displayMedium = b.displayMedium.f(), displaySmall = b.displaySmall.f(),
        headlineLarge = b.headlineLarge.f(), headlineMedium = b.headlineMedium.f(), headlineSmall = b.headlineSmall.f(),
        titleLarge = ResType.title, titleMedium = ResType.label, titleSmall = b.titleSmall.f(),
        bodyLarge = ResType.label.copy(fontWeight = FontWeight.Normal), bodyMedium = ResType.caption.copy(fontSize = 15.sp),
        bodySmall = ResType.caption,
        labelLarge = ResType.label, labelMedium = b.labelMedium.f(), labelSmall = b.labelSmall.f(),
    )
    CompositionLocalProvider(
        LocalAccent provides accent, LocalOnAccent provides onAccent, LocalPaper provides bg,
        LocalInk provides ink, LocalCardColor provides card, LocalDark provides dark, LocalPartColors provides parts,
        LocalByronLevel provides byronLevel, LocalBasePaper provides bg, LocalBaseCard provides card,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = Shapes(Shape8, Shape8, Shape8, Shape8, Shape8),
            content = content,
        )
    }
}

@Composable
@ReadOnlyComposable
fun accent(): Color = LocalAccent.current

/** Byron's colors for each part as drawn (already lightened for dark mode); null when they're off. */
val LocalPartColors = compositionLocalOf<Map<ColorPart, Color>?> { null }

/** The color [part] is drawn in: its Byron color when those are on, otherwise the app accent. */
@Composable
@ReadOnlyComposable
fun partColor(part: ColorPart): Color = LocalPartColors.current?.get(part) ?: LocalAccent.current

/** How strongly section colors wash into backgrounds and cards (0 some, 1 more, 2 most). */
val LocalByronLevel = compositionLocalOf { 1 }
/** The plain background and card colors, before any section tint. */
val LocalBasePaper = compositionLocalOf { PaperLight }
val LocalBaseCard = compositionLocalOf { Color.White }

/** The background of a section drawn in [color] at Byron [level]. */
fun sectionPaper(base: Color, color: Color, level: Int): Color = lerp(base, color, listOf(0f, 0.10f, 0.20f)[level.coerceIn(0, 2)])

/** A card inside a section drawn in [color] at Byron [level]. */
fun sectionCard(base: Color, color: Color, level: Int): Color = lerp(base, color, listOf(0f, 0.07f, 0.14f)[level.coerceIn(0, 2)])

/**
 * Draws [content] with [part]'s Byron color as the accent. With [tintSurfaces] the background and cards take a
 * wash of it too (how much depends on the color amount). Changes nothing when Byron's colors are off.
 */
@Composable
fun PartAccent(part: ColorPart, tintSurfaces: Boolean = true, content: @Composable () -> Unit) {
    val color = LocalPartColors.current?.get(part)
    if (color == null) { content(); return }
    val on = onAccentFor(color)
    val level = LocalByronLevel.current
    val paper = if (tintSurfaces) sectionPaper(LocalBasePaper.current, color, level) else LocalPaper.current
    val card = if (tintSurfaces) sectionCard(LocalBaseCard.current, color, level) else LocalCardColor.current
    val scheme = MaterialTheme.colorScheme.copy(
        primary = color, onPrimary = on, secondary = color, onSecondary = on,
        primaryContainer = color, onPrimaryContainer = on,
        background = paper, surface = paper, secondaryContainer = paper, surfaceVariant = paper,
        surfaceContainer = paper, surfaceContainerLow = paper, surfaceContainerLowest = paper,
        surfaceContainerHigh = card, surfaceContainerHighest = card,
    )
    CompositionLocalProvider(
        LocalAccent provides color, LocalOnAccent provides on, LocalPaper provides paper, LocalCardColor provides card,
    ) {
        MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
    }
}
