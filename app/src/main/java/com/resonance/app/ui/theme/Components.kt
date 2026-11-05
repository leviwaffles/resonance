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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import kotlinx.coroutines.flow.distinctUntilChanged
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
        if (title != null) ScreenTitle(title, Modifier.padding(top = 8.dp))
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
    val source = remember { MutableInteractionSource() }
    val fill = if (selected) Modifier.background(accent, Shape8)
    else Modifier.background(CardColor, Shape8).border(1.dp, InkHairline, Shape8)
    Box(
        modifier.pressScale(source).heightIn(min = 48.dp).clip(Shape8).then(fill)
            .clickable(source, LocalIndication.current, role = Role.Button, onClick = onClick)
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
            val source = remember { MutableInteractionSource() }
            Box(
                Modifier.weight(1f).pressScale(source).heightIn(min = 40.dp).clip(RoundedCornerShape(6.dp))
                    .background(if (on) accent else CardColor, RoundedCornerShape(6.dp))
                    .clickable(source, LocalIndication.current, role = Role.Tab) { onSelect(i) }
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
    val source = remember { MutableInteractionSource() }
    val fill = if (filled) Modifier.background(accent, Shape8)
    else Modifier.background(CardColor, Shape8).border(1.dp, accent.copy(alpha = 0.35f), Shape8)
    Box(
        modifier.pressScale(source).heightIn(min = 48.dp).alpha(if (enabled) 1f else 0.4f).clip(Shape8).then(fill)
            .clickable(source, LocalIndication.current, enabled = enabled, role = Role.Button, onClick = onClick)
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
    val source = remember { MutableInteractionSource() }
    val side = if (filled) 56.dp else 48.dp
    val fill = if (filled) Modifier.background(accent, Shape8)
    else Modifier.background(CardColor, Shape8).border(1.dp, InkHairline, Shape8)
    Box(
        modifier.pressScale(source).size(side).clip(Shape8).then(fill)
            .clickable(source, LocalIndication.current, role = Role.Button, onClick = onClick)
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
            ScreenTitle(title, Modifier.weight(1f))
            actions()
        }
        content()
    }
}

/** An extra entry under a [Dropdown]'s values that runs an action ("Manage…", "Edit voices…", "Type…"). */
data class MenuAction(val label: String, val onClick: () -> Unit)

/**
 * Labelled field that opens a scroll picker: a small upper-case label over the current value. Touching it shows
 * a rolling drum of [options] beside the field straight away.
 *  - Slide your finger up or down from the field to roll through the values; letting go keeps the one in the middle.
 *  - Or just tap: the drum stays open, and you can drag or flick it, or tap a value. Tap outside to close.
 * With [live] the setting follows the drum as it rolls (with a tick per value); otherwise (for example loading a
 * setup) only the value you finally pick is applied. [actions] appear as buttons under the drum; a field with no
 * values and a single action just runs it. Inside a [ControlDeck] the field is borderless; on its own it is a card.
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
    live: Boolean = true,
) {
    val accent = LocalAccent.current
    val inDeck = LocalInDeck.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val values by rememberUpdatedState(options)

    var open by remember { mutableStateOf(false) }
    var sliding by remember { mutableStateOf(false) } // finger came straight from the field
    var pos by remember { mutableFloatStateOf(0f) } // fractional index at the drum's centre
    var settle by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val shown = remember { MutableTransitionState(false) }
    shown.targetState = open

    fun clampPos(p: Float) = p.coerceIn(0f, (values.size - 1).coerceAtLeast(0).toFloat())
    /** Rolls the drum to [index]; then applies it if not live, and closes if asked. */
    fun rollTo(index: Int, close: Boolean) {
        settle?.cancel()
        settle = scope.launch {
            animate(pos, index.toFloat(), animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { v, _ -> pos = v }
            // Make sure the final value lands even if the roll was too quick to be followed live.
            if (index in values.indices && index != currentSelected) currentOnSelect(index)
            if (close) open = false
        }
    }

    // Live: follow the value under the centre line, with a tick each time it changes.
    LaunchedEffect(open) {
        if (!open) return@LaunchedEffect
        var first = true
        androidx.compose.runtime.snapshotFlow { pos.roundToInt() }
            .distinctUntilChanged()
            .collect { i ->
                if (live && i in values.indices && i != currentSelected) currentOnSelect(i)
                if (!first) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                first = false
            }
    }

    val press = if (!enabled) Modifier else Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            if (values.isEmpty()) {
                // Nothing to roll: run the single action, or show the action buttons.
                waitForUpOrCancellation()?.consume() ?: return@awaitEachGesture
                if (actions.size == 1) actions[0].onClick() else open = true
                return@awaitEachGesture
            }
            settle?.cancel()
            val start = currentSelected.coerceIn(0, values.lastIndex)
            pos = start.toFloat()
            open = true
            sliding = true
            val step = ScrubStep.toPx()
            val slop = viewConfiguration.touchSlop
            var travel = 0f
            var dragging = false
            while (true) {
                val event = awaitPointerEvent()
                val c = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed) { c.consume(); break }
                travel += c.previousPosition.y - c.position.y
                c.consume()
                if (!dragging && abs(travel) > slop) dragging = true
                if (dragging) pos = clampPos(start + (travel - kotlin.math.sign(travel) * slop) / step)
            }
            sliding = false
            // A slide picks the value in the middle and closes; a tap leaves the picker open to scroll or tap.
            if (dragging) rollTo(pos.roundToInt(), close = true)
        }
    }.semantics {
        role = Role.DropdownList
        onClick { pos = currentSelected.coerceAtLeast(0).toFloat(); open = true; true }
        if (options.size >= 2) customActions = listOf(
            CustomAccessibilityAction("Next") { currentOnSelect((currentSelected + 1).coerceAtMost(values.lastIndex)); true },
            CustomAccessibilityAction("Previous") { currentOnSelect((currentSelected - 1).coerceAtLeast(0)); true },
        )
    }

    // Open the drum above the field, or below it when the field is near the top of the screen.
    var fieldWidth by remember { mutableIntStateOf(0) }
    var fieldHeight by remember { mutableIntStateOf(0) }
    var fieldTop by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val drumHeight = if (options.isEmpty()) 0.dp else ScrubRow * 5
    val panelHeight = drumHeight + (if (options.isEmpty()) 0.dp else ScrubHint) +
        (if (actions.isEmpty()) 0.dp else ScrubAction * actions.size + 8.dp)
    val surface = if (inDeck) Modifier else Modifier.shadow(1.dp, Shape8, clip = false).background(CardColor, Shape8)
    val highlight by androidx.compose.animation.animateColorAsState(
        if (open) accent.copy(alpha = 0.08f) else androidx.compose.ui.graphics.Color.Transparent, tween(160), label = "field",
    )
    Box(modifier.onSizeChanged { fieldWidth = it.width; fieldHeight = it.height }.onGloballyPositioned { fieldTop = it.positionInWindow().y }) {
        if (shown.currentState || shown.targetState) {
            val gap = with(density) { 8.dp.roundToPx() }
            val panelPx = with(density) { panelHeight.roundToPx() }
            val above = fieldTop > panelPx + gap * 3
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, if (above) -(panelPx + gap) else fieldHeight + gap),
                onDismissRequest = { if (!sliding) open = false },
                properties = PopupProperties(focusable = !sliding),
            ) {
                AnimatedVisibility(
                    shown,
                    enter = fadeIn(tween(160)) + scaleIn(tween(200), initialScale = 0.88f, transformOrigin = TransformOrigin(0.5f, if (above) 1f else 0f)),
                    exit = fadeOut(tween(200)) + scaleOut(tween(200), targetScale = 0.92f, transformOrigin = TransformOrigin(0.5f, if (above) 1f else 0f)),
                ) {
                    val w = with(density) { fieldWidth.toDp() }.coerceAtLeast(176.dp)
                    val shape = RoundedCornerShape(12.dp)
                    Column(Modifier.width(w).shadow(6.dp, shape).clip(shape).background(CardColor, shape)) {
                        if (options.isNotEmpty()) ScrubDrum(
                            options, pos, Modifier.fillMaxWidth().height(drumHeight),
                            onDrag = { dRows -> settle?.cancel(); pos = clampPos(pos + dRows) },
                            onRelease = { velocityRows -> rollTo(clampPos(pos + velocityRows * 0.3f).roundToInt(), close = false) },
                            onTap = { i -> if (i == pos.roundToInt()) rollTo(i, close = true) else rollTo(i, close = false) },
                        )
                        if (options.isNotEmpty()) Text(
                            if (sliding) "Let go to choose" else "Drag or tap a value",
                            style = ResType.caption.copy(fontSize = 11.sp), color = InkSecondary, maxLines = 1, softWrap = false,
                            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().height(ScrubHint).wrapContentHeight().padding(horizontal = 8.dp),
                        )
                        if (actions.isNotEmpty()) {
                            if (options.isNotEmpty()) Box(Modifier.fillMaxWidth().height(1.dp).background(InkHairline))
                            Column(Modifier.padding(vertical = 4.dp)) {
                                actions.forEach { a ->
                                    Box(
                                        Modifier.fillMaxWidth().height(ScrubAction).clickable { open = false; a.onClick() },
                                        contentAlignment = Alignment.Center,
                                    ) { Text(a.label, style = ResType.label, color = accent, maxLines = 1) }
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).then(surface).clip(Shape8).alpha(if (enabled) 1f else 0.38f)
                .background(highlight, Shape8)
                .then(if (open) Modifier.border(1.5.dp, accent, Shape8) else Modifier)
                .then(press)
                .semantics { contentDescription = "$label: $value" }
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label.uppercase(), style = ResType.fieldLabel, color = InkSecondary, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                Text(value, style = ResType.value, color = Ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            if (options.isNotEmpty()) Icon(Icons.Rounded.UnfoldMore, null, Modifier.size(18.dp), tint = accent.copy(alpha = if (open) 1f else 0.55f))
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

/** Finger travel per value when sliding from a [Dropdown] field. */
private val ScrubStep = 44.dp
private val ScrubRow = 44.dp // a comfortable tap target per value
private val ScrubAction = 44.dp
private val ScrubHint = 26.dp

/**
 * The rolling column of values: [position] is fractional, so it moves smoothly; the value nearest the middle is
 * in the accent, and values fade and shrink toward the edges. Dragging it reports movement in rows ([onDrag];
 * pulling down brings later values to the middle), letting go reports the fling speed in rows per second
 * ([onRelease]), and a tap reports the value tapped ([onTap]).
 */
@Composable
private fun ScrubDrum(
    options: List<String>,
    position: Float,
    modifier: Modifier,
    onDrag: (Float) -> Unit = {},
    onRelease: (Float) -> Unit = {},
    onTap: (Int) -> Unit = {},
) {
    val accent = LocalAccent.current
    val rowPx = with(LocalDensity.current) { ScrubRow.toPx() }
    val drag by rememberUpdatedState(onDrag)
    val release by rememberUpdatedState(onRelease)
    val tap by rememberUpdatedState(onTap)
    val pos by rememberUpdatedState(position)
    Box(
        modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val tracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)
                var moved = 0f
                var dragging = false
                while (true) {
                    val e = awaitPointerEvent()
                    val c = e.changes.firstOrNull { it.id == down.id } ?: break
                    tracker.addPosition(c.uptimeMillis, c.position)
                    if (!c.pressed) { c.consume(); break }
                    val dy = c.position.y - c.previousPosition.y
                    moved += dy
                    if (!dragging && abs(moved) > viewConfiguration.touchSlop) dragging = true
                    if (dragging) drag(dy / rowPx)
                    c.consume()
                }
                if (dragging) release(tracker.calculateVelocity().y / rowPx)
                else {
                    // Values sit above the middle for later ones, so a tap at offset y means index pos - y/row.
                    val i = (pos - (down.position.y - size.height / 2f) / rowPx).roundToInt()
                    if (i in options.indices) tap(i)
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxWidth().height(ScrubRow).background(accent.copy(alpha = 0.10f)))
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

/** Buttons shrink a little while pressed and spring back, so every tap feels physical. */
@Composable
private fun Modifier.pressScale(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (pressed) 0.95f else 1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), label = "press",
    )
    return graphicsLayer { scaleX = s; scaleY = s }
}

/**
 * A screen's title. With Byron's colors on it's drawn in the section's color with a matching bar in front, so
 * each part of the app is recognisable at a glance (and matches its tab in the bottom bar).
 */
@Composable
fun ScreenTitle(title: String, modifier: Modifier = Modifier) {
    if (LocalPartColors.current == null) {
        Text(title, style = ResType.title, color = Ink, maxLines = 1, softWrap = false, modifier = modifier)
        return
    }
    val accent = LocalAccent.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(5.dp).height(22.dp).background(accent, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(10.dp))
        Text(title, style = ResType.title.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = accent, maxLines = 1, softWrap = false)
    }
}
