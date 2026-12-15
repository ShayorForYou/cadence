package com.shayor.cadence.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ripple
import androidx.compose.foundation.border
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shayor.cadence.ui.theme.Cadence
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalLayoutDirection

val PanelShape = CardShape

// --- Entrance -------------------------------------------------------------------------------------

/**
 * Hands out stagger slots in composition order; one per page so each visit replays once. Items
 * that show up after the page has settled (a side switch, an expanding section) get slot 0, so
 * they never wait behind a stagger.
 */
class RevealOrder {
    private val born = android.os.SystemClock.uptimeMillis()
    private var next = 0
    fun take(): Int = if (android.os.SystemClock.uptimeMillis() - born > 400) 0 else next++
}

/** Null outside pages (sheets, dialogs): those appear without a stagger. */
val LocalReveal = staticCompositionLocalOf<RevealOrder?> { null }

/**
 * Fades and lifts content into place, a beat after the item before it. Runs once, entirely in
 * the graphics layer (no relayout, no recomposition per frame), and costs nothing afterwards.
 */
@Composable
fun Modifier.reveal(): Modifier {
    val order = LocalReveal.current ?: return this
    val slot = remember { order.take() }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(45L * slot.coerceAtMost(7))
        // Slightly under-damped: each item rises, overshoots a hair and settles.
        progress.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 240f))
    }
    return graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        // The fade goes onto each draw instead of an offscreen copy of the item: a page entering
        // would otherwise cost one render pass per card for every frame of its stagger.
        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
        translationY = (1f - p) * 22.dp.toPx()
        val s = 0.97f + 0.03f * p
        scaleX = s
        scaleY = s
    }
}

/** A soft rounded surface that groups related controls. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    padding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .reveal()
            .fillMaxWidth()
            .glass()
            .padding(padding),
        content = content,
    )
}

/** Quiet heading above a panel, with an optional small [tag] beside it (see [Tag]). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, tag: String? = null, tagIcon: ImageVector? = null) {
    Row(
        modifier.reveal().padding(start = 8.dp, top = 24.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight(700)), color = Cadence.colors.text)
        if (tag != null) {
            Spacer(Modifier.width(8.dp))
            Tag(tag, tagIcon)
        }
    }
}

/** A fine outlined pill for a short qualifier such as "Experimental": present, never loud. */
@Composable
fun Tag(text: String, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    val c = Cadence.colors
    Row(
        modifier
            .height(20.dp)
            .clip(CircleShape)
            .background(c.accent.copy(alpha = if (c.dark) 0.10f else 0.08f))
            .border(1.dp, c.accent.copy(alpha = 0.30f), CircleShape)
            .padding(start = if (icon != null) 6.dp else 8.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold, letterSpacing = 0.3.sp),
            color = c.accent,
            maxLines = 1,
        )
    }
}

/** Gentle shrink on press: feedback without noise. */
@Composable
fun Modifier.pressScale(source: MutableInteractionSource): Modifier {
    val pressed by source.collectIsPressedAsState()
    // A quick dip on press, released with a soft overshoot.
    val scale by animateFloatAsState(
        if (pressed) 0.96f else 1f,
        if (pressed) spring(stiffness = 900f) else spring(dampingRatio = 0.5f, stiffness = 450f),
        label = "press",
    )
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
fun CadenceButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    /** Gives the icon a short ring-like wiggle on each tap. */
    wiggleIcon: Boolean = false,
) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val wiggle = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Row(
        modifier
            .liquidPress(source, to = 1.04f)
            .heightIn(min = 52.dp)
            .then(if (filled) Modifier.accentFill(CircleShape) else Modifier.glass(CircleShape, c.glassStrong))
            .clickable(source, indication = androidx.compose.foundation.LocalIndication.current, enabled = enabled, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                if (wiggleIcon) {
                    scope.launch {
                        wiggle.snapTo(0f)
                        wiggle.animateTo(0f, keyframes {
                            durationMillis = 600
                            18f at 60; -16f at 140; 13f at 220; -10f at 300; 6f at 380; -3f at 460
                        })
                    }
                }
                onClick()
            }
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (filled) c.onAccent else c.text
        if (icon != null) {
            Icon(icon, null, tint = if (filled) c.onAccent else c.accent, modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = wiggle.value })
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
    }
}

/** Room around a segmented control for its lens to lift and swell into. */
private val SegRoom = 8.dp
private val SegPad = 4.dp

/**
 * Equal-width options on a recessed track, with the choice marked by a lens of liquid glass. Choosing
 * another, the lens glides there, stretching on the way (front first, back catching up) and lifting
 * a little as it travels; held, it lifts into clear glass that magnifies the option beneath it, and
 * it can be dragged along the track like iOS's, ticking past each option. Options show a [glyph]
 * (which animates when chosen) or an [icon] above their name.
 */
@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: ((T) -> ImageVector)? = null,
    glyph: ((T) -> com.shayor.cadence.ui.icons.Glyph)? = null,
) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val index = options.indexOf(selected)
    val n = options.size.coerceAtLeast(1)
    val picker = rememberLiquidPicker(index)
    val shown by animateFloatAsState(if (index >= 0) 1f else 0f, tween(200), label = "seg-shown")
    val lift by animateFloatAsState(if (picker.held) 1f else 0f, LiftSpring, label = "seg-lift")
    val rtl = LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    val tall = icon != null || glyph != null

    fun Density.slotWidth(width: Float) = (width - 2 * (SegRoom + SegPad).toPx()) / n
    fun Density.lens(size: Size): Lens? {
        if (shown <= 0.01f) return null
        val w = slotWidth(size.width)
        val stretch = picker.stretch.coerceAtMost(1.5f)
        val raised = maxOf(lift, (stretch * 2f).coerceAtMost(1f) * 0.7f)
        val along = picker.middle + 0.5f
        val x = (SegRoom + SegPad).toPx() + w * (if (rtl) n - along else along)
        val h = size.height - 2 * (SegRoom + SegPad).toPx()
        return Lens(
            center = Offset(x, size.height / 2f),
            half = Size(w / 2f + picker.stretch * w / 2f + 4.dp.toPx() * raised, h / 2f * (1f - 0.14f * stretch.coerceAtMost(1f)) + 4.dp.toPx() * raised),
            lift = raised,
            radius = (if (tall) 18.dp else 14.dp).toPx() + 4.dp.toPx() * raised,
        )
    }

    val density = androidx.compose.ui.platform.LocalDensity.current
    Box(
        modifier
            .fillMaxWidth()
            .liquidPick(
                picker, n,
                current = { index },
                slotAt = { x, width ->
                    with(density) {
                        val w = slotWidth(width + 2 * SegRoom.toPx())
                        val f = (x - SegPad.toPx()) / w - 0.5f
                        if (rtl) n - 1 - f else f
                    }
                },
                onTick = { haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
                onPick = { i -> haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onSelect(options[i]) },
            )
            .glassRoom(SegRoom)
            .liquidLens(c) { lens(it) }
            .drawBehind {
                val room = SegRoom.toPx()
                val track = Size(size.width - 2 * room, size.height - 2 * room)
                val r = CornerRadius((if (tall) 22.dp else 18.dp).toPx())
                drawRoundRect(c.well, Offset(room, room), track, r)
                drawRoundRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = if (c.dark) 0.20f else 0.05f), c.rimLow),
                        startY = room, endY = room + track.height,
                    ),
                    Offset(room, room), track, r,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
                )
                lens(size)?.let { drawLensBody(it, c.lens.copy(alpha = c.lens.alpha * shown), c, clear = 0.15f) }
            }
            .padding(SegRoom)
            .padding(SegPad),
    ) {
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, option ->
                val isOn = i == index
                // Animate the selection, not the colours: a theme change then snaps instead of
                // recomposing every segment for a few hundred milliseconds.
                val on by animateFloatAsState(if (isOn) 1f else 0f, tween(240), label = "seg-on")
                val fg = lerp(c.textDim, c.text, on)
                val iconTint = lerp(c.textDim, c.accent, on)
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .selectable(isOn, interactionSource = null, indication = null, role = Role.Tab) {
                            if (!isOn) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(option)
                        }
                        .padding(vertical = if (tall) 12.dp else 11.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (glyph != null) {
                        com.shayor.cadence.ui.icons.GlyphIcon(glyph(option), isOn, iconTint, size = 24.dp)
                        Spacer(Modifier.height(6.dp))
                    } else if (icon != null) {
                        val scale by animateFloatAsState(if (isOn) 1.1f else 1f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "seg-icon")
                        Icon(icon(option), null, tint = iconTint, modifier = Modifier.size(22.dp).graphicsLayer { scaleX = scale; scaleY = scale })
                        Spacer(Modifier.height(6.dp))
                    }
                    androidx.compose.foundation.text.BasicText(
                        label(option),
                        style = MaterialTheme.typography.labelMedium.copy(color = fg, textAlign = TextAlign.Center),
                        maxLines = 1,
                        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                            minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize,
                        ),
                    )
                }
            }
        }
    }
}

/** How far a row's press highlight reaches past its content, into the panel's padding. */
private val RowBleed = 10.dp

/**
 * Lets a full-width row's touch area (and its ripple) reach [x] past each side while its content
 * stays exactly where it was. Pair with the same horizontal padding inside. Without it a row's
 * highlight ends flush with its text and looks cut off.
 */
fun Modifier.bleed(x: Dp): Modifier = layout { measurable, constraints ->
    val px = x.roundToPx()
    val wide = if (constraints.hasBoundedWidth) constraints.copy(minWidth = constraints.minWidth + px * 2, maxWidth = constraints.maxWidth + px * 2) else constraints
    val p = measurable.measure(wide)
    layout((p.width - px * 2).coerceAtLeast(0), p.height) { p.place(-px, 0) }
}

/** Title, optional caption, and a switch; the whole row toggles. */
@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    caption: String? = null,
    enabled: Boolean = true,
    /** An optional icon tile on the left, as in a settings list. */
    icon: ImageVector? = null,
) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .bleed(RowBleed)
            .clip(RoundedCornerShape(14.dp))
            .toggleable(checked, interactionSource = source, indication = androidx.compose.foundation.LocalIndication.current, enabled = enabled, role = Role.Switch) {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onChange(it)
            }
            .padding(horizontal = RowBleed, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            IconBadge(icon, size = 36.dp)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text)
            if (caption != null) {
                Spacer(Modifier.height(2.dp))
                Text(caption, style = MaterialTheme.typography.bodySmall, color = c.textDim)
            }
        }
        GlassToggle(checked, enabled = enabled, interaction = source, onChange = onChange)
    }
}

/** A row that opens something: label on the left, current value and a chevron on the right. */
@Composable
fun NavRow(
    title: String,
    value: String?,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    caption: String? = null,
    valueLoading: Boolean = false,
    /** Replaces the text caption with something richer (e.g. a row of icons). */
    captionContent: (@Composable () -> Unit)? = null,
) {
    val c = Cadence.colors
    Row(
        Modifier
            .fillMaxWidth()
            .bleed(RowBleed)
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = RowBleed, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            IconBadge(icon)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text)
            if (captionContent != null) {
                Spacer(Modifier.height(4.dp))
                captionContent()
            } else if (caption != null) Text(caption, style = MaterialTheme.typography.bodySmall, color = c.textDim)
        }
        if (valueLoading) {
            Placeholder(84.dp, 14.dp)
            Spacer(Modifier.width(4.dp))
        } else if (value != null) {
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    (fadeIn(tween(220, delayMillis = 60)) + slideInVertically(tween(220)) { it / 3 }) togetherWith
                        (fadeOut(tween(120)) + slideOutVertically(tween(120)) { -it / 3 })
                },
                label = "nav-value",
            ) { v ->
                // Capped, so a long value can never squeeze the title into a narrow column.
                Text(
                    v, style = MaterialTheme.typography.bodyMedium, color = c.textDim, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp).widthIn(max = 150.dp),
                )
            }
            Spacer(Modifier.width(4.dp))
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.textDim, modifier = Modifier.size(20.dp))
    }
}

/**
 * One choice in a list. The chosen row warms to the accent: soft fill, accent icon, and a check
 * bubble that fills in. An optional [icon] sits in a badge on the left, like the rest of the app.
 */
@Composable
fun ChoiceRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    caption: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    icon: ImageVector? = null,
    /** Working on it: a small spinner takes the check bubble's place. */
    busy: Boolean = false,
    enabled: Boolean = true,
) {
    val c = Cadence.colors
    val on = animateFloatAsState(if (selected) 1f else 0f, tween(250), label = "choice")
    val dim by animateFloatAsState(if (enabled || busy) 1f else 0.45f, tween(200), label = "choice-dim")
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = dim }
            .pressScale(source)
            .clip(RoundedCornerShape(18.dp))
            // The chosen row lifts into raised glass.
            .drawBehind { drawRaised(c, if (busy) 0.6f else on.value, 18.dp.toPx()) }
            .selectable(selected, enabled = enabled && !busy, interactionSource = source, indication = ripple(), role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = if (icon != null) 12.dp else 16.dp, vertical = if (icon != null) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            val t = on.value
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(lerp(c.well, c.accent, t)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = lerp(c.textDim, c.onAccent, t), modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text)
            if (caption != null) Text(caption, style = MaterialTheme.typography.bodySmall, color = c.textDim)
        }
        if (trailing != null) {
            trailing()
            Spacer(Modifier.width(12.dp))
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            androidx.compose.animation.Crossfade(busy, animationSpec = tween(200), label = "choice-busy") { working ->
                if (working) {
                    Spinner(size = 20.dp)
                } else {
                    Tick(selected)
                }
            }
        }
    }
}

/** A bare accent tick that springs in when [on] and shrinks away when not. */
@Composable
fun Tick(on: Boolean, modifier: Modifier = Modifier) {
    val c = Cadence.colors
    val p by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 450f), label = "tick")
    Icon(
        Icons.Rounded.Check, null, tint = c.accent,
        modifier = modifier.size(22.dp).graphicsLayer {
            alpha = p.coerceIn(0f, 1f)
            val s = 0.4f + 0.6f * p
            scaleX = s; scaleY = s
            rotationZ = (1f - p) * -20f
        },
    )
}

/**
 * The selection mark used across lists and tiles: an empty ring that fills with the accent and
 * shows a tick as [on] goes from 0 to 1.
 */
@Composable
fun CheckBubble(on: Float, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val c = Cadence.colors
    Box(
        modifier
            .size(size)
            .graphicsLayer { val s = 0.9f + 0.1f * on; scaleX = s; scaleY = s }
            .clip(CircleShape)
            .background(c.accent.copy(alpha = on))
            .border(1.5.dp, lerp(c.textDim.copy(alpha = 0.45f), c.accent, on), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (on > 0f) Icon(Icons.Rounded.Check, null, tint = c.onAccent.copy(alpha = on), modifier = Modifier.size(size * 0.66f))
    }
}

/**
 * A compact rounded action for inline use (rows, headers), the small sibling of [CadenceButton]:
 * filled accent for a primary action, a soft tonal fill otherwise.
 */
@Composable
fun Pill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, filled: Boolean = false) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val fg = if (filled) c.onAccent else c.accent
    Row(
        modifier
            .liquidPress(source, to = 1.08f)
            .then(if (filled) Modifier.accentFill(CircleShape) else Modifier.glass(CircleShape, c.glassStrong))
            .clickable(source, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onClick()
            }
            .padding(horizontal = if (icon != null) 14.dp else 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

/** A sheet's heading: optional icon badge, title, and a quieter line of context. */
@Composable
fun SheetHeader(title: String, subtitle: String? = null, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    val c = Cadence.colors
    Row(modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            IconBadge(icon, size = 44.dp)
            Spacer(Modifier.width(14.dp))
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleLarge, color = c.text)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = c.textDim)
        }
    }
}

/** A tiny smooth preview of an EQ curve, for rows and chips. */
@Composable
fun MiniCurve(gains: List<Int>, min: Int, max: Int, active: Boolean, modifier: Modifier = Modifier) {
    val c = Cadence.colors
    val line = if (active) c.accent else c.textDim
    val zeroLine = c.muted
    androidx.compose.foundation.Canvas(modifier.size(width = 56.dp, height = 26.dp)) {
        val n = gains.size
        if (n < 2) return@Canvas
        val range = (max - min).coerceAtLeast(1)
        val pad = 3.dp.toPx()
        fun x(i: Int) = pad + (size.width - pad * 2) * i / (n - 1)
        fun y(g: Int) = pad + (size.height - pad * 2) * (1f - (g - min).toFloat() / range)
        drawLine(zeroLine, Offset(pad, y(0)), Offset(size.width - pad, y(0)), strokeWidth = 1.dp.toPx())
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(x(0), y(gains[0]))
            for (i in 1 until n) {
                val mx = (x(i - 1) + x(i)) / 2f
                cubicTo(mx, y(gains[i - 1]), mx, y(gains[i]), x(i), y(gains[i]))
            }
        }
        drawPath(path, line, style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
    }
}

/**
 * An icon on a small tile of tinted glass, as in a settings list: the accent, lit from the top with
 * a soft gloss and a bright rim, and a glyph on it in the accent's own contrast colour.
 */
@Composable
fun IconBadge(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 38.dp) {
    val c = Cadence.colors
    val shape = RoundedCornerShape(size * 0.3f)
    val top = lerp(c.accent, Color.White, if (c.dark) 0.10f else 0.22f)
    val bottom = lerp(c.accent, Color.Black, if (c.dark) 0.22f else 0.12f)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(top, bottom)))
            .drawBehind {
                // A gloss across the top half, like light on a glass tile.
                drawRoundRect(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0f)),
                        endY = this.size.height * 0.55f,
                    ),
                    size = Size(this.size.width, this.size.height * 0.55f),
                    cornerRadius = CornerRadius(this.size.width * 0.3f),
                )
            }
            .border(
                1.dp,
                androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.05f))),
                shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = c.onAccent, modifier = Modifier.size(size * 0.52f))
    }
}

private val Low = Color(0xFFD9826F)

/** Thin rounded progress track. */
@Composable
fun Meter(fraction: Float, modifier: Modifier = Modifier, low: Boolean = false) {
    val c = Cadence.colors
    // Fills from empty the first time it appears, then glides between readings. Drawn, not laid out.
    val shown = remember { Animatable(0f) }
    LaunchedEffect(fraction) { shown.animateTo(fraction.coerceIn(0f, 1f), spring(dampingRatio = 0.9f, stiffness = 70f)) }
    val base = if (low) Low else c.accent
    val light = lerp(base, Color.White, if (c.dark) 0.3f else 0.2f)
    Box(
        modifier
            .height(6.dp)
            .clip(CircleShape)
            .background(c.well)
            .drawBehind {
                val w = size.width * shown.value
                if (w > 0f) {
                    drawRoundRect(
                        androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(base, light), startX = 0f, endX = w),
                        size = Size(w, size.height),
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                }
            },
    )
}

@Composable
fun SheetHandle() {
    Box(
        Modifier
            .padding(top = 12.dp, bottom = 8.dp)
            .size(width = 36.dp, height = 4.dp)
            .clip(CircleShape)
            .background(Cadence.colors.muted),
    )
}

// --- Loading placeholders ---------------------------------------------------------------------

/**
 * A soft light sweeping across a muted block, while a value is on its way. The sweep is read
 * only in the draw phase, and the animation exists only while a placeholder is on screen.
 */
@Composable
fun Modifier.shimmer(shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(8.dp)): Modifier {
    val c = Cadence.colors
    val base = c.muted
    val shine = if (c.dark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.55f)
    val sweep = androidx.compose.animation.core.rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            tween(1_200, easing = androidx.compose.animation.core.LinearEasing),
        ),
        label = "sweep",
    )
    return clip(shape).drawBehind {
        drawRect(base)
        val x = sweep.value * size.width
        val band = size.width * 0.5f
        drawRect(
            androidx.compose.ui.graphics.Brush.horizontalGradient(
                listOf(Color.Transparent, shine, Color.Transparent),
                startX = x - band, endX = x + band,
            ),
        )
    }
}

/** A placeholder block the size of the value it stands in for. */
@Composable
fun Placeholder(width: Dp, height: Dp, modifier: Modifier = Modifier, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(8.dp)) {
    Box(modifier.size(width, height).shimmer(shape))
}

/** A setting row whose value hasn't arrived yet: same height and layout as [SwitchRow]. */
@Composable
fun SwitchRowPlaceholder(title: String, caption: String? = null) {
    val c = Cadence.colors
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.text)
            if (caption != null) {
                Spacer(Modifier.height(2.dp))
                Text(caption, style = MaterialTheme.typography.bodySmall, color = c.textDim)
            }
        }
        Placeholder(52.dp, 32.dp, shape = CircleShape)
    }
}
