package com.nogorpay.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

enum class Tone { Normal, Ok, Warn, Bad, Muted }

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

/** Container and content colours for a small badge: green is working, amber needs a look, red is broken. */
@Composable
fun toneBadge(tone: Tone): Pair<Color, Color> {
    val p = LocalPalette.current
    return when (tone) {
        Tone.Ok -> p.accentContainer to p.ok
        Tone.Warn -> p.warnContainer to p.warn
        Tone.Bad -> p.badContainer to p.bad
        Tone.Muted -> p.surface2 to p.muted
        Tone.Normal -> p.surface2 to p.text
    }
}

/**
 * What a finger-down looks like: a quick soft shade over the element (clipped to its own shape, so it can
 * never spill outside a rounded card) and, if asked, a small scale-down. Both are read in the draw phase,
 * so pressing never recomposes anything. No ripple: a ripple is a flat rectangle, and on rounded cards it
 * is what made rows look broken when pressed.
 */
fun Modifier.pressFx(
    source: InteractionSource,
    enabled: Boolean = true,
    pressedScale: Float = 1f,
    shape: Shape = RectangleShape,
    glow: Boolean = true,
): Modifier = composed {
    val c = LocalPalette.current
    val pressed by source.collectIsPressedAsState()
    val on = pressed && enabled
    val scale = animateFloatAsState(
        targetValue = if (on) pressedScale else 1f,
        animationSpec = tween(if (on) 70 else 200, easing = FastOutSlowInEasing),
        label = "press-scale",
    )
    val shade = animateFloatAsState(
        targetValue = if (on && glow) 1f else 0f,
        animationSpec = tween(if (on) 60 else 260),
        label = "press-shade",
    )
    val tint = c.text
    this
        .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .then(if (shape === RectangleShape) Modifier else Modifier.clip(shape))
        .drawWithContent {
            drawContent()
            val a = shade.value
            if (a > 0.001f) drawRect(tint.copy(alpha = 0.08f * a))
        }
}

/** A tap target with the app's press feel and a haptic tick (a firmer click when [firm]). */
fun Modifier.softClick(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    pressedScale: Float = 0.97f,
    firm: Boolean = false,
    shape: Shape = RectangleShape,
    glow: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val haptics = LocalHaptics.current
    val source = remember { MutableInteractionSource() }
    this
        .pressFx(source, enabled, pressedScale, shape, glow)
        .clickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
        ) {
            if (firm) haptics.click() else haptics.tick()
            onClick()
        }
}

// ───────────────────────────── surfaces ─────────────────────────────

/** A rounded card that clips what is inside it. Rows inside bring their own padding, so a press shades the full width. */
@Composable
fun Panel(modifier: Modifier = Modifier, tint: Color? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalPalette.current
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(tint ?: c.surface),
        content = content,
    )
}

/** One row of a list that is drawn as a single card: only the first and last row round their outer corners. */
@Composable
fun GroupedRow(first: Boolean, last: Boolean, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalPalette.current
    val shape = RoundedCornerShape(
        topStart = if (first) 24.dp else 0.dp,
        topEnd = if (first) 24.dp else 0.dp,
        bottomEnd = if (last) 24.dp else 0.dp,
        bottomStart = if (last) 24.dp else 0.dp,
    )
    Column(modifier.fillMaxWidth().clip(shape).background(c.surface), content = content)
}

@Composable
fun Hairline(modifier: Modifier = Modifier, start: Dp = 20.dp, end: Dp = 20.dp) =
    HorizontalDivider(
        modifier = modifier.padding(start = start, end = end),
        thickness = 0.5.dp,
        color = LocalPalette.current.border,
    )

@Composable
fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = LocalPalette.current.muted,
        modifier = Modifier.padding(start = 4.dp, top = 28.dp, bottom = 10.dp),
    )
}

@Composable
fun ScreenTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineMedium,
        modifier = Modifier.padding(start = 4.dp, top = 20.dp, bottom = 12.dp),
    )
}

@Composable
fun BackBar(title: String, onBack: () -> Unit) {
    val c = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).softClick(role = Role.Button, pressedScale = 0.9f, shape = CircleShape, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { Ico(I.Back, c.text, 24.dp) }
        Spacer(Modifier.width(4.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
fun StatusChip(text: String, tone: Tone) {
    val (bg, fg) = toneBadge(tone)
    Text(
        text,
        color = fg,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun IconBadge(icon: ImageVector, tone: Tone, size: Dp = 40.dp) {
    val (bg, fg) = toneBadge(tone)
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(bg),
        contentAlignment = Alignment.Center,
    ) { Ico(icon, fg, size * 0.55f) }
}

/** Icon, title and an optional end slot, over a hairline. Opens a card that lists rows. */
@Composable
fun CardHeader(icon: ImageVector, title: String, trailing: (@Composable () -> Unit)? = null) {
    val c = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Ico(icon, c.accent, 22.dp)
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
    Hairline(start = 0.dp, end = 0.dp)
}

/** A small pill button: the fix for the row it sits in. */
@Composable
fun ActionPill(text: String, tone: Tone = Tone.Ok, onClick: () -> Unit) {
    val (bg, fg) = toneBadge(tone)
    Text(
        text,
        color = fg,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        modifier = Modifier
            .softClick(role = Role.Button, pressedScale = 0.94f, shape = RoundedCornerShape(50), onClick = onClick)
            .background(bg)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/**
 * The one row shape used for every fact: a drawn icon, the caption small and muted, the value under it.
 * [tone] colours the value (and the icon when it is not plain). Tapping the row, or one of its pills, is optional.
 */
@Composable
fun FactRow(
    icon: ImageVector,
    label: String,
    value: String,
    tone: Tone = Tone.Normal,
    action: String? = null,
    onAction: () -> Unit = {},
    secondAction: String? = null,
    onSecondAction: () -> Unit = {},
    onClick: (() -> Unit)? = null,
    mono: Boolean = false,
) {
    val c = LocalPalette.current
    val iconTint = if (tone == Tone.Normal || tone == Tone.Muted) c.muted else toneColor(tone)
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.softClick(role = Role.Button, pressedScale = 1f, onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(38.dp)) { Ico(icon, iconTint, 22.dp) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = c.muted)
            Text(
                value,
                style = MaterialTheme.typography.bodyLarge,
                color = toneColor(tone),
                fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            )
        }
        if (action != null || secondAction != null) {
            Spacer(Modifier.width(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (secondAction != null) ActionPill(secondAction, Tone.Muted, onSecondAction)
                if (action != null) ActionPill(action, if (tone == Tone.Bad) Tone.Bad else Tone.Ok, onAction)
            }
        } else if (onClick != null) {
            Spacer(Modifier.width(10.dp))
            Ico(I.Chevron, c.muted, 20.dp)
        }
    }
}

/** A row that opens something: icon, title, optional second line, chevron. */
@Composable
fun NavRow(icon: ImageVector, title: String, description: String = "", tone: Tone = Tone.Normal, onClick: () -> Unit) {
    val c = LocalPalette.current
    val iconTint = if (tone == Tone.Normal) c.muted else toneColor(tone)
    Row(
        Modifier
            .fillMaxWidth()
            .softClick(role = Role.Button, pressedScale = 1f, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(38.dp)) { Ico(icon, iconTint, 22.dp) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (tone == Tone.Bad) c.bad else c.text)
            if (description.isNotBlank()) Text(description, style = MaterialTheme.typography.bodySmall, color = c.muted)
        }
        Spacer(Modifier.width(10.dp))
        Ico(I.Chevron, c.muted, 20.dp)
    }
}

@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    description: String = "",
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    val c = LocalPalette.current
    val haptics = LocalHaptics.current
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .pressFx(source, enabled)
            .toggleable(
                value = checked,
                interactionSource = source,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { haptics.toggle(it); onChange(it) },
            )
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Box(Modifier.width(38.dp)) { Ico(icon, c.muted, 22.dp) }
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = if (enabled) c.text else c.muted)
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

// ───────────────────────────── buttons ─────────────────────────────

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier.fillMaxWidth(), enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalPalette.current
    val bg by animateColorAsState(if (enabled) c.accent else c.surface2, tween(200), label = "primary-bg")
    val fg by animateColorAsState(if (enabled) c.onAccent else c.muted, tween(200), label = "primary-fg")
    Box(
        modifier
            .heightIn(min = 54.dp)
            .softClick(enabled = enabled, role = Role.Button, firm = true, pressedScale = 0.97f, shape = RoundedCornerShape(50), onClick = onClick)
            .background(bg)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = fg, style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp)) }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier.fillMaxWidth(), danger: Boolean = false, onClick: () -> Unit) {
    val c = LocalPalette.current
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .heightIn(min = 54.dp)
            .softClick(role = Role.Button, pressedScale = 0.97f, shape = shape, onClick = onClick)
            .border(1.dp, if (danger) c.bad.copy(alpha = 0.5f) else c.border, shape)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (danger) c.bad else c.text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp)) }
}

/** Borderless text action: "Paste", "Forgot PIN". */
@Composable
fun TextAction(text: String, modifier: Modifier = Modifier, color: Color = LocalPalette.current.ok, onClick: () -> Unit) {
    Text(
        text,
        color = color,
        style = MaterialTheme.typography.labelLarge,
        modifier = modifier
            .softClick(role = Role.Button, pressedScale = 0.96f, shape = RoundedCornerShape(50), onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

// ───────────────────────────── choice ─────────────────────────────

/** Pill choice. The chosen pill slides to the new option instead of jumping. */
@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val c = LocalPalette.current
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val shape = RoundedCornerShape(50)
    val position = animateFloatAsState(selected.toFloat(), tween(280, easing = FastOutSlowInEasing), label = "segmented")
    BoxWithConstraints(modifier.fillMaxWidth().clip(shape).background(c.surface2.copy(alpha = if (c.dark) 0.7f else 0.8f)).padding(4.dp)) {
        val slot = maxWidth / options.size
        val slotPx = with(density) { slot.toPx() }
        Box(
            Modifier
                .offset { IntOffset((position.value * slotPx).roundToInt(), 0) }
                .size(width = slot, height = 40.dp)
                .clip(shape)
                .background(c.accentContainer),
        )
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, label ->
                val on = index == selected
                val tint by animateColorAsState(if (on) c.onAccentContainer else c.muted, tween(200), label = "segmented-tint")
                val source = remember { MutableInteractionSource() }
                Box(
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(shape)
                        .selectable(
                            selected = on,
                            interactionSource = source,
                            indication = null,
                            role = Role.RadioButton,
                            onClick = { if (!on) haptics.tick(); onSelect(index) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1)
                }
            }
        }
    }
}

/**
 * Bottom tabs. [position] is the pager's live position (page plus the part dragged so far), read only while
 * laying out, so the pill follows a swipe or a tap-animation frame by frame without recomposing the bar.
 * No ripple: the pressed tab shrinks a little, that is all.
 */
@Composable
fun TabBar(tabs: List<String>, position: () -> Float, onSelect: (Int) -> Unit) {
    val c = LocalPalette.current
    val density = LocalDensity.current
    Box(Modifier.fillMaxWidth().background(c.surface)) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp)) {
            val slotPx = with(density) { (maxWidth / tabs.size).toPx() }
            val pillW = 64.dp
            val pillPx = with(density) { pillW.toPx() }
            Box(
                Modifier
                    .offset { IntOffset((position() * slotPx + (slotPx - pillPx) / 2f).roundToInt(), 0) }
                    .size(width = pillW, height = 32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(c.accentContainer),
            )
            Row(Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, title -> TabItem(index, title, position, onSelect) }
            }
        }
    }
}

@Composable
private fun RowScope.TabItem(index: Int, title: String, position: () -> Float, onSelect: (Int) -> Unit) {
    val c = LocalPalette.current
    val source = remember { MutableInteractionSource() }
    val f = (1f - abs(position() - index)).coerceIn(0f, 1f)
    val on = f > 0.5f
    Column(
        Modifier
            .weight(1f)
            .pressFx(source, pressedScale = 0.9f, glow = false)
            .semantics { selected = on }
            .clickable(interactionSource = source, indication = null, role = Role.Tab) { onSelect(index) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(32.dp), contentAlignment = Alignment.Center) {
            NavIcon(index, lerp(c.accent.copy(alpha = 0.7f), c.accent, f))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            title,
            color = lerp(c.muted, c.text, f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

// ───────────────────────────── input ─────────────────────────────

/** A filled, rounded text field with its caption above it and a border that lights up on focus. */
@Composable
fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    icon: ImageVector? = null,
    mono: Boolean = false,
    error: Boolean = false,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    transform: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = LocalPalette.current
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        when {
            error -> c.bad
            focused -> c.accent
            else -> Color.Transparent
        },
        tween(160),
        label = "field-border",
    )
    val shape = RoundedCornerShape(18.dp)
    val style = MaterialTheme.typography.bodyLarge.copy(
        color = c.text,
        fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
    )
    Column(modifier) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (focused) c.ok else c.muted,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        Row(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(c.surface)
                .border(1.5.dp, borderColor, shape)
                .heightIn(min = 56.dp)
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Ico(icon, if (focused) c.accent else c.muted, 22.dp)
                Spacer(Modifier.width(12.dp))
            }
            Box(Modifier.weight(1f).padding(vertical = 14.dp)) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(placeholder, style = style.copy(color = c.muted.copy(alpha = 0.55f)), maxLines = 1)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = style,
                    cursorBrush = SolidColor(c.accent),
                    keyboardOptions = keyboard,
                    visualTransformation = transform,
                    interactionSource = source,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            trailing?.invoke()
        }
    }
}
