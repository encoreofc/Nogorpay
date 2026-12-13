package com.nogorpay.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

enum class Tone { Normal, Ok, Warn, Bad, Muted }

/**
 * Press feel for anything tappable: a small scale-down while the finger is down, a ripple, and a haptic tick
 * (or a firmer click when [firm]). Use pressedScale = 1f for wide rows that should not shrink.
 */
fun Modifier.softClick(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    pressedScale: Float = 0.97f,
    firm: Boolean = false,
    onClick: () -> Unit,
): Modifier = composed {
    val haptics = LocalHaptics.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, tween(110, easing = FastOutSlowInEasing), label = "press")
    this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(
            interactionSource = source,
            indication = ripple(),
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
        ) {
            if (firm) haptics.click() else haptics.tick()
            onClick()
        }
}

@Composable
fun toneColor(tone: Tone): Color {
    val c = LocalPalette.current
    return when (tone) {
        Tone.Normal -> c.text
        Tone.Ok -> c.ok
        Tone.Warn -> c.warn
        Tone.Bad -> c.bad
        Tone.Muted -> c.muted
    }
}

/** A soft surface that groups rows. No outline: depth comes from the surface step, not from borders. */
@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalPalette.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = c.surface,
        modifier = modifier.fillMaxWidth(),
    ) { Column(Modifier.padding(horizontal = 20.dp), content = content) }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) = HorizontalDivider(modifier = modifier, color = LocalPalette.current.border)

@Composable
fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = LocalPalette.current.muted,
        modifier = Modifier.padding(top = 28.dp, bottom = 12.dp),
    )
}

@Composable
fun StatusChip(text: String, tone: Tone) {
    val p = LocalPalette.current
    val (bg, fg) = when (tone) {
        Tone.Ok -> p.accentContainer to p.onAccentContainer
        Tone.Warn -> p.warnContainer to p.onWarnContainer
        Tone.Bad -> p.badContainer to p.onBadContainer
        Tone.Muted -> p.surface2 to p.muted
        Tone.Normal -> p.surface2 to p.text
    }
    Text(
        text,
        color = fg,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun InfoRow(
    label: String,
    value: String,
    tone: Tone = Tone.Normal,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    val c = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = c.muted, style = MaterialTheme.typography.bodySmall)
            Text(value, color = toneColor(tone))
        }
        if (actionLabel != null) TextButton(onClick = onAction) { Text(actionLabel, color = c.ok) }
    }
}

@Composable
fun ToggleRow(title: String, description: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val c = LocalPalette.current
    val haptics = LocalHaptics.current
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = { haptics.toggle(it); onChange(it) })
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, color = if (enabled) c.text else c.muted)
            if (description.isNotBlank()) Text(description, color = c.muted, style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent, checkedTrackColor = c.accent, checkedBorderColor = c.accent,
                uncheckedThumbColor = c.muted, uncheckedTrackColor = c.surface2, uncheckedBorderColor = c.muted.copy(alpha = 0.6f),
            ),
        )
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier.fillMaxWidth(), enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalPalette.current
    val haptics = LocalHaptics.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(110, easing = FastOutSlowInEasing), label = "primary-press")
    Button(
        onClick = { haptics.click(); onClick() },
        enabled = enabled,
        interactionSource = source,
        shape = RoundedCornerShape(50),
        modifier = modifier.heightIn(min = 48.dp).graphicsLayer { scaleX = scale; scaleY = scale },
        colors = ButtonDefaults.buttonColors(
            containerColor = c.accent, contentColor = c.onAccent,
            disabledContainerColor = c.surface2, disabledContentColor = c.muted,
        ),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier.fillMaxWidth(), danger: Boolean = false, onClick: () -> Unit) {
    val c = LocalPalette.current
    val haptics = LocalHaptics.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, tween(110, easing = FastOutSlowInEasing), label = "secondary-press")
    OutlinedButton(
        onClick = { haptics.tick(); onClick() },
        interactionSource = source,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, if (danger) c.bad.copy(alpha = 0.5f) else c.border),
        modifier = modifier.heightIn(min = 48.dp).graphicsLayer { scaleX = scale; scaleY = scale },
        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (danger) c.bad else c.text),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = LocalPalette.current
    val haptics = LocalHaptics.current
    val pill = RoundedCornerShape(50)
    Row(Modifier.fillMaxWidth().clip(pill).background(c.surface).padding(4.dp)) {
        options.forEachIndexed { index, label ->
            val on = index == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(pill)
                    .background(if (on) c.accentContainer else Color.Transparent)
                    .selectable(selected = on, role = Role.RadioButton, onClick = { if (!on) haptics.tick(); onSelect(index) })
                    .heightIn(min = 40.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) c.onAccentContainer else c.muted,
                )
            }
        }
    }
}

/**
 * Bottom tabs. The pill glides to the chosen tab on the same easing the rest of the app uses, the icon and
 * label colours fade, the pressed tab shrinks slightly, and each change gives a light haptic tick.
 */
@Composable
fun TabBar(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = LocalPalette.current
    val haptics = LocalHaptics.current
    Surface(color = c.surface, modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp)) {
            val slot = maxWidth / tabs.size
            val pillW = 64.dp
            val pillX by animateDpAsState(slot * selected + (slot - pillW) / 2, tween(320, easing = FastOutSlowInEasing), label = "tab-pill")
            Box(
                Modifier
                    .offset(x = pillX)
                    .size(width = pillW, height = 32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(c.accentContainer),
            )
            Row(Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, title ->
                    TabItem(index, title, index == selected) {
                        if (index != selected) {
                            haptics.tick()
                            onSelect(index)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.TabItem(index: Int, title: String, on: Boolean, onClick: () -> Unit) {
    val c = LocalPalette.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.92f else 1f, tween(110, easing = FastOutSlowInEasing), label = "tab-press")
    val tint by animateColorAsState(if (on) c.accent else c.accent.copy(alpha = 0.72f), tween(250), label = "tab-tint")
    val label by animateColorAsState(if (on) c.text else c.muted, tween(250), label = "tab-label")
    Column(
        Modifier
            .weight(1f)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .semantics { this.selected = on }
            .clickable(interactionSource = source, indication = ripple(bounded = false, radius = 36.dp), role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(32.dp), contentAlignment = Alignment.Center) { NavIcon(index, tint) }
        Spacer(Modifier.height(4.dp))
        Text(
            title,
            color = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}
