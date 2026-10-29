package com.resonance.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role

private val Shape8 = RoundedCornerShape(8.dp)

/** True inside a [ControlDeck]: fields drop their own box and sit on the deck's surface. */
private val LocalInDeck = compositionLocalOf { false }

/** Standard screen: 24dp margins, 16dp rhythm, scrolls (works at 200% font scale). */
@Composable
fun ScreenColumn(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (title != null) Text(title, style = ResType.title, color = Ink, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 8.dp))
        content()
        Spacer(Modifier.height(24.dp))
    }
}

/** Plain card (white on cream, or the dark card color) with a very soft shadow. */
@Composable
fun ResCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = CardColor, contentColor = Ink)
    val elev = CardDefaults.cardElevation(defaultElevation = 1.dp)
    val inner: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
    }
    if (onClick != null) Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = Shape8, colors = colors, elevation = elev, content = inner)
    else Card(modifier = modifier.fillMaxWidth(), shape = Shape8, colors = colors, elevation = elev, content = inner)
}

/**
 * One calm panel holding a screen's settings. Rows of fields are separated by hairlines ([DeckDivider],
 * [DeckVDivider]) instead of each field drawing its own box.
 */
@Composable
fun ControlDeck(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().shadow(1.dp, Shape8, clip = false).clip(Shape8).background(CardColor, Shape8),
    ) {
        CompositionLocalProvider(LocalInDeck provides true) { content() }
    }
}

/** A row of fields inside a [ControlDeck]. Put a [DeckVDivider] between fields. */
@Composable
fun DeckRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
fun DeckDivider() = Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(1.dp).background(InkHairline))

@Composable
fun DeckVDivider() = Box(Modifier.width(1.dp).height(32.dp).background(InkHairline))

@Composable
fun Caption(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) =
    Text(text, style = ResType.caption, color = InkSecondary, modifier = modifier, textAlign = align)

@Composable
fun Label(text: String, modifier: Modifier = Modifier) = Text(text, style = ResType.label, modifier = modifier)

/** Big numerals / note names in the accent color, never wrapped. */
@Composable
fun HeroText(text: String, modifier: Modifier = Modifier) =
    Text(text, style = ResType.hero, color = LocalAccent.current, maxLines = 1, softWrap = false, modifier = modifier)

/** Selectable chip. Selected: flat accent fill. Unselected: the card surface with a hairline. Never wraps. */
@Composable
fun Choice(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    val accent = LocalAccent.current
    val fill = if (selected) Modifier.background(accent, Shape8)
    else Modifier.background(CardColor, Shape8).border(1.dp, InkHairline, Shape8)
    Box(
        modifier.heightIn(min = 48.dp).clip(Shape8).then(fill)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (selected) "$label, selected" else label }
            .padding(horizontal = if (compact) 4.dp else 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = ResType.label, color = if (selected) LocalOnAccent.current else Ink, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
    }
}

/** Mutually exclusive options in one rounded track; the chosen one is filled with the accent. */
@Composable
fun Segmented(items: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    Row(
        modifier.fillMaxWidth().shadow(1.dp, Shape8, clip = false).clip(Shape8).background(CardColor, Shape8).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(6.dp))
                    .background(if (on) accent else CardColor, RoundedCornerShape(6.dp))
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .semantics { contentDescription = if (on) "$label, selected" else label },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = ResType.label, color = if (on) LocalOnAccent.current else Ink, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Filled buttons are flat accent; outlined ones sit on the card surface with a light accent outline. */
@Composable
fun AccentButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, filled: Boolean = true, enabled: Boolean = true) {
    val accent = LocalAccent.current
    val fill = if (filled) Modifier.background(accent, Shape8)
    else Modifier.background(CardColor, Shape8).border(1.dp, accent.copy(alpha = 0.35f), Shape8)
    Box(
        modifier.heightIn(min = 48.dp).alpha(if (enabled) 1f else 0.4f).clip(Shape8).then(fill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            val c = if (filled) LocalOnAccent.current else accent
            if (icon != null) { Icon(icon, null, Modifier.size(20.dp), tint = c); Spacer(Modifier.width(8.dp)) }
            Text(text, style = ResType.label, color = c, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun IconAction(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = false) {
    val accent = LocalAccent.current
    val side = if (filled) 56.dp else 48.dp
    val fill = if (filled) Modifier.background(accent, Shape8)
    else Modifier.background(CardColor, Shape8).border(1.dp, InkHairline, Shape8)
    Box(
        modifier.size(side).clip(Shape8).then(fill)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(if (filled) 28.dp else 24.dp), tint = if (filled) LocalOnAccent.current else accent) }
}

/** − value + control used for BPM, reference pitch, octave, etc. [onValueClick] makes the value itself tappable. */
@Composable
fun Stepper(valueText: String, onMinus: () -> Unit, onPlus: () -> Unit, description: String, modifier: Modifier = Modifier, onValueClick: (() -> Unit)? = null) {
    Row(modifier.semantics { contentDescription = description }, verticalAlignment = Alignment.CenterVertically) {
        IconAction(Icons.Rounded.Remove, "Decrease $description", onMinus)
        Text(
            valueText, style = ResType.label, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 72.dp).let { if (onValueClick != null) it.heightIn(min = 48.dp).clip(Shape8).clickable(role = Role.Button, onClick = onValueClick).padding(vertical = 12.dp) else it }
                .padding(horizontal = 6.dp),
        )
        IconAction(Icons.Rounded.Add, "Increase $description", onPlus)
    }
}

@Composable
fun AccentSlider(value: Float, onChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float> = 0f..1f, description: String, modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    Slider(
        value = value, onValueChange = onChange, valueRange = range,
        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = accent.copy(alpha = 0.16f)),
        modifier = modifier.semantics { contentDescription = description },
    )
}

@Composable
fun ToggleRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) {
    val accent = LocalAccent.current
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Label(title)
            if (subtitle != null) Caption(subtitle)
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LocalOnAccent.current, checkedTrackColor = accent,
                uncheckedThumbColor = InkSecondary, uncheckedTrackColor = Paper, uncheckedBorderColor = InkSecondary,
            ),
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}

/** Chips that size to their text and wrap as whole chips (never mid-word). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowChoices(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEachIndexed { i, label -> Choice(label, i == selected, { onSelect(i) }) }
    }
}

/**
 * Screen for a tool: fills the space above the bottom bar and never scrolls, so every control is in view.
 * Give the one stretchy element (dial, wheel, meter) `Modifier.weight(1f)`; it shrinks on short screens.
 */
@Composable
fun ToolColumn(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = ResType.title, color = Ink, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
            actions()
        }
        content()
    }
}

/** One entry of a [Dropdown] menu that runs an action instead of selecting a value ("Manage…", "Edit voices…"). */
data class MenuAction(val label: String, val onClick: () -> Unit)

/**
 * Labelled dropdown: a small upper-case label over the current value, opening a menu of [options]
 * ([actions] follow a divider). Inside a [ControlDeck] it is borderless; on its own it is a small card.
 */
@Composable
fun Dropdown(
    label: String,
    value: String,
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    actions: List<MenuAction> = emptyList(),
    enabled: Boolean = true,
    // Press-and-hold then slide is on for any list with a current value (not action menus or "load" lists).
    scrub: Boolean = selected >= 0 && options.size >= 2,
    // The slide can run over its own values, e.g. every Hz from 400 to 480 while the menu lists only presets.
    scrubOptions: List<String> = options,
    scrubSelected: Int = selected,
    onScrub: (Int) -> Unit = onSelect,
) {
    val accent = LocalAccent.current
    val inDeck = LocalInDeck.current
    var open by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    // While sliding, a drum of values floats above the field and follows the finger continuously.
    var drum by remember { mutableFloatStateOf(0f) }
    val drumShown = remember { MutableTransitionState(false) }
    var fieldWidth by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val currentSelected by rememberUpdatedState(scrubSelected)
    val currentOnSelect by rememberUpdatedState(onScrub)
    val values by rememberUpdatedState(scrubOptions)
    val haptics = LocalHapticFeedback.current
    // With [scrub], a tap still opens the menu, but press-and-hold then sliding up or down rolls the drum through
    // the options (one per [ScrubStep] of travel, up = later in the list), with a tick each time the value changes.
    val press = if (scrub && enabled && scrubOptions.size >= 2) Modifier.pointerInput(scrubOptions.size) {
        awaitEachGesture {
            val down = awaitFirstDown()
            var cancelled = false
            val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                waitForUpOrCancellation().also { if (it == null) cancelled = true }
            }
            if (up != null) { up.consume(); open = true; return@awaitEachGesture } // a tap
            if (cancelled) return@awaitEachGesture
            scrubbing = true
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val start = currentSelected.coerceAtLeast(0)
            drum = start.toFloat()
            drumShown.targetState = true
            var shown = start
            var travel = 0f
            val step = ScrubStep.toPx()
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val c = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed) { c.consume(); break }
                    travel += c.previousPosition.y - c.position.y
                    c.consume()
                    drum = (start + travel / step).coerceIn(0f, values.lastIndex.toFloat())
                    val next = drum.roundToInt()
                    if (next != shown) {
                        shown = next
                        currentOnSelect(next)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            } finally {
                scrubbing = false
                // Settle the drum on the chosen value, then let it fade away.
                val from = drum
                scope.launch {
                    animate(from, shown.toFloat(), animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { v, _ -> drum = v }
                    drumShown.targetState = false
                }
            }
        }
    }.semantics {
        role = Role.DropdownList
        onClick { open = true; true }
        customActions = listOf(
            CustomAccessibilityAction("Next") { currentOnSelect((currentSelected + 1).coerceAtMost(values.lastIndex)); true },
            CustomAccessibilityAction("Previous") { currentOnSelect((currentSelected - 1).coerceAtLeast(0)); true },
        )
    } else Modifier.clickable(enabled = enabled, role = Role.DropdownList) { if (options.isEmpty() && actions.size == 1) actions[0].onClick() else open = true }
    val surface = if (inDeck) Modifier
    else Modifier.shadow(1.dp, Shape8, clip = false).background(CardColor, Shape8)
    Box(modifier.onSizeChanged { fieldWidth = it.width }) {
        if (drumShown.currentState || drumShown.targetState) {
            val drumHeight = ScrubRow * 5
            val lift = with(LocalDensity.current) { (drumHeight + 8.dp).roundToPx() }
            Popup(alignment = Alignment.TopCenter, offset = IntOffset(0, -lift), properties = PopupProperties(focusable = false)) {
                AnimatedVisibility(
                    drumShown,
                    enter = fadeIn(tween(160)) + scaleIn(tween(200), initialScale = 0.85f, transformOrigin = TransformOrigin(0.5f, 1f)),
                    exit = fadeOut(tween(220)) + scaleOut(tween(220), targetScale = 0.9f, transformOrigin = TransformOrigin(0.5f, 1f)),
                ) {
                    // At least wide enough for names like "Werckmeister"; the window keeps it on screen.
                    val w = with(LocalDensity.current) { fieldWidth.toDp() }.coerceAtLeast(176.dp)
                    ScrubDrum(scrubOptions, drum, Modifier.width(w).height(drumHeight))
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).then(surface).clip(Shape8).alpha(if (enabled) 1f else 0.38f)
                .then(if (scrubbing) Modifier.border(1.5.dp, accent, Shape8).background(accent.copy(alpha = 0.06f), Shape8) else Modifier)
                // A menu with a single action (and no values) just runs it.
                .then(press)
                .semantics { contentDescription = "$label: $value" }
                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label.uppercase(), style = ResType.fieldLabel, color = InkSecondary, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                Text(value, style = ResType.value, color = Ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            Icon(if (scrubbing) Icons.Rounded.UnfoldMore else Icons.Rounded.ArrowDropDown, null, tint = accent.copy(alpha = if (scrubbing) 1f else 0.7f))
        }
        DropdownMenu(open, { open = false }) {
            options.forEachIndexed { i, o ->
                DropdownMenuItem(
                    text = { Text(o, style = ResType.label, color = if (i == selected) accent else Ink, maxLines = 1) },
                    onClick = { open = false; onSelect(i) },
                    trailingIcon = if (i == selected) ({ Icon(Icons.Rounded.Check, null, tint = accent) }) else null,
                )
            }
            if (actions.isNotEmpty()) {
                if (options.isNotEmpty()) HorizontalDivider()
                actions.forEach { a ->
                    DropdownMenuItem(text = { Text(a.label, style = ResType.label, color = accent, maxLines = 1) }, onClick = { open = false; a.onClick() })
                }
            }
        }
    }
}

/** Switch with a short label, sized for a row of other controls. */
@Composable
fun CompactSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    Row(
        modifier.heightIn(min = 48.dp).clip(Shape8).clickable(role = Role.Switch) { onChange(!checked) }
            .semantics { contentDescription = label }.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, style = ResType.label, maxLines = 1, softWrap = false)
        Switch(
            checked = checked, onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LocalOnAccent.current, checkedTrackColor = accent,
                uncheckedThumbColor = InkSecondary, uncheckedTrackColor = Paper, uncheckedBorderColor = InkSecondary,
            ),
        )
    }
}

/** Finger travel per value when sliding through a [Dropdown] with `scrub`. */
private val ScrubStep = 44.dp
private val ScrubRow = 40.dp

/**
 * The rolling column of values shown while sliding: [position] is fractional, so it moves smoothly with the
 * finger; the value nearest the middle is in the accent, and values fade and shrink toward the edges.
 */
@Composable
private fun ScrubDrum(options: List<String>, position: Float, modifier: Modifier) {
    val accent = LocalAccent.current
    val shape = RoundedCornerShape(12.dp)
    Box(modifier.shadow(6.dp, shape).clip(shape).background(CardColor, shape), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(ScrubRow).background(accent.copy(alpha = 0.10f)))
        val rowPx = with(LocalDensity.current) { ScrubRow.toPx() }
        val nearest = position.roundToInt()
        for (i in options.indices) {
            val d = i - position
            if (abs(d) > 2.6f) continue
            val f = (1f - abs(d) / 2.8f).coerceIn(0f, 1f)
            Text(
                options[i], style = ResType.value.copy(fontSize = (14f + 6f * f).sp), maxLines = 1, softWrap = false,
                color = (if (i == nearest) accent else Ink).copy(alpha = f),
                modifier = Modifier.offset { IntOffset(0, (-d * rowPx).roundToInt()) }, // later values sit above
            )
        }
    }
}
