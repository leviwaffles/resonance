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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow

private val Shape8 = RoundedCornerShape(8.dp)

/** Standard screen: 24dp margins, 16dp rhythm, scrolls (works at 200% font scale). */
@Composable
fun ScreenColumn(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (title != null) Text(title, style = ResType.title, color = LocalAccent.current, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 8.dp))
        content()
        Spacer(Modifier.height(24.dp))
    }
}

/** Card washed with a little accent, softly elevated. */
@Composable
fun ResCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = CardDefaults.cardColors(containerColor = CardColor, contentColor = Ink)
    val elev = CardDefaults.cardElevation(defaultElevation = 3.dp)
    val inner: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
    }
    if (onClick != null) Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = Shape8, colors = colors, elevation = elev, content = inner)
    else Card(modifier = modifier.fillMaxWidth(), shape = Shape8, colors = colors, elevation = elev, content = inner)
}

@Composable
fun Caption(text: String, modifier: Modifier = Modifier, align: TextAlign? = null) =
    Text(text, style = ResType.caption, color = InkSecondary, modifier = modifier, textAlign = align)

@Composable
fun Label(text: String, modifier: Modifier = Modifier) = Text(text, style = ResType.label, modifier = modifier)

/** Big numerals / note names in the accent color, never wrapped. */
@Composable
fun HeroText(text: String, modifier: Modifier = Modifier) =
    Text(text, style = ResType.hero, color = LocalAccent.current, maxLines = 1, softWrap = false, modifier = modifier)

/**
 * Selectable chip. Selected: flat accent fill. Unselected: accent-washed fill with a faint accent outline.
 * Text never wraps; [compact] trims the horizontal padding.
 */
@Composable
fun Choice(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, compact: Boolean = false) {
    val accent = LocalAccent.current
    val fill = if (selected) Modifier.background(accent, Shape8)
    else Modifier.background(chipTint(), Shape8).border(1.dp, accent.copy(alpha = 0.28f), Shape8)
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

/** Filled buttons are flat accent; outlined ones are accent-tinted with an accent border. */
@Composable
fun AccentButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, filled: Boolean = true, enabled: Boolean = true) {
    val accent = LocalAccent.current
    val fill = if (filled) Modifier.background(accent, Shape8)
    else Modifier.background(accentTint(0.10f), Shape8).border(1.dp, accent, Shape8)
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
    val fill = if (filled) Modifier.background(accent, Shape8) else Modifier.background(accentTint(0.10f), Shape8)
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
        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = accent.copy(alpha = 0.22f)),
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
            Text(title, style = ResType.title, color = LocalAccent.current, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
            actions()
        }
        content()
    }
}

/** One entry of a [Dropdown] menu that runs an action instead of selecting a value ("Manage…", "Edit voices…"). */
data class MenuAction(val label: String, val onClick: () -> Unit)

/**
 * Compact labelled dropdown: a small caption over the current value, opening a menu of [options].
 * [actions] are listed after a divider. Selecting never wraps or resizes the field.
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
) {
    val accent = LocalAccent.current
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).alpha(if (enabled) 1f else 0.4f).clip(Shape8)
                .background(chipTint(), Shape8).border(1.dp, accent.copy(alpha = 0.28f), Shape8)
                // A menu with a single action (and no values) just runs it.
                .clickable(enabled = enabled, role = Role.DropdownList) { if (options.isEmpty() && actions.size == 1) actions[0].onClick() else open = true }
                .semantics { contentDescription = "$label: $value" }
                .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = ResType.caption.copy(fontSize = 11.sp), color = InkSecondary, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                Text(value, style = ResType.label.copy(fontSize = 15.sp), color = Ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.ArrowDropDown, null, tint = accent)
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
