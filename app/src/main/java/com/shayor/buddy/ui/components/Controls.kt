package com.shayor.buddy.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shayor.buddy.ui.theme.Buddy
import com.shayor.buddy.ui.theme.Type
import kotlin.math.abs
import kotlin.math.roundToInt

// --- Structure ------------------------------------------------------------------------------------

/** Small tracked capitals. */
@Composable
fun Caps(text: String, modifier: Modifier = Modifier, color: Color = Buddy.colors.textDim) {
    Text(text.uppercase(), modifier, style = Type.Caps, color = color, maxLines = 1)
}

/** A hairline across the full width. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    val line = Buddy.colors.line
    Spacer(modifier.fillMaxWidth().height(1.dp).drawBehind { drawRect(line) })
}

/**
 * A section: a hairline, a tracked-caps heading (with an optional value on the right), then the
 * content directly on the black. No cards.
 */
@Composable
fun Section(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        Hairline()
        Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Caps(title)
            Spacer(Modifier.weight(1f))
            if (trailing != null) Caps(trailing, color = Buddy.colors.textFaint)
        }
        content()
        Spacer(Modifier.height(22.dp))
    }
}

/** A row in a hairline-separated list. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    first: Boolean = false,
    titleColor: Color = Buddy.colors.text,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val c = Buddy.colors
    val line = c.line
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(if (onClick != null) Modifier.bounceClick(pressedScale = 0.99f, onClick = onClick) else Modifier)
            .drawBehind { if (!first) drawRect(line, Offset.Zero, Size(size.width, 1.dp.toPx())) }
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = titleColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

/** An outlined icon in a hairline circle, for the start of list rows. */
@Composable
fun IconBadge(icon: ImageVector, modifier: Modifier = Modifier, tint: Color = Buddy.colors.textDim) {
    Box(modifier.size(30.dp).border(1.dp, Buddy.colors.lineStrong, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
    }
}

// --- Buttons --------------------------------------------------------------------------------------

/** The primary action: solid accent with dark tracked caps. [filled] = false gives a hairline outline. */
@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true) {
    val c = Buddy.colors
    Box(
        modifier
            .height(44.dp)
            .bounceClick(onClick = onClick)
            .then(if (filled) Modifier.background(c.accent, CircleShape) else Modifier.border(1.dp, c.lineStrong, CircleShape))
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Caps(text, color = if (filled) c.onAccent else c.text)
    }
}

/** A hairline capsule with tracked caps; its outline and label turn accent as [fill] goes 0 → 1. */
@Composable
fun ChipButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fill: Float = 0f,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val c = Buddy.colors
    val f = animateFloatAsState(fill, tween(350), label = "chip")
    val edge = lerp(c.lineStrong, c.accent, f.value)
    val fg = lerp(if (enabled) c.text else c.textFaint, c.accent, f.value)
    Row(
        modifier
            .height(32.dp)
            .bounceClick(enabled = enabled, onClick = onClick)
            .drawBehind {
                drawRoundRect(edge, cornerRadius = CornerRadius(size.height / 2f), style = Stroke(1.dp.toPx()))
            }
            .animateContentSize(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(7.dp))
        }
        Caps(text, color = fg)
    }
}

/** A bare icon with a generous touch target. */
@Composable
fun IconTap(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    tint: Color = Buddy.colors.text,
) {
    Box(modifier.size(size).bounceClick(pressedScale = 0.88f, onClickLabel = label, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(iconSize))
    }
}

// --- Choice ---------------------------------------------------------------------------------------

/**
 * Text tabs over a hairline; a short accent rule slides under the chosen one. With [icon], each
 * option is an icon in a hairline circle over its label instead, and the circle turns accent.
 */
@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: ((T) -> ImageVector)? = null,
) {
    val c = Buddy.colors
    val haptics = LocalHapticFeedback.current
    val index = options.indexOf(selected)
    val position = animateFloatAsState(
        targetValue = index.coerceAtLeast(0).toFloat(),
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 380f),
        label = "seg",
    )
    val shown = animateFloatAsState(if (index >= 0) 1f else 0f, tween(250), label = "seg-shown")
    val accent = c.accent
    val line = c.line

    fun pick(i: Int, option: T) {
        if (i != index) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onSelect(option)
        }
    }

    if (icon != null) {
        Row(modifier.fillMaxWidth()) {
            options.forEachIndexed { i, option ->
                val on = i == index
                val ring by animateColorAsState(if (on) accent else c.lineStrong, tween(300), label = "ring")
                val tint by animateColorAsState(if (on) accent else c.textDim, tween(300), label = "tint")
                val text by animateColorAsState(if (on) c.text else c.textFaint, tween(300), label = "text")
                Column(
                    Modifier
                        .weight(1f)
                        .semantics {
                            this.selected = on
                            role = Role.RadioButton
                        }
                        .bounceClick(pressedScale = 0.94f, onClickLabel = label(option)) { pick(i, option) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(42.dp).border(1.dp, ring, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(icon(option), contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.height(9.dp))
                    Caps(label(option), color = text)
                }
            }
        }
        return
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(38.dp)
            .drawBehind {
                val cell = size.width / options.size
                drawRect(line, Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
                val w = cell * 0.4f
                drawRect(
                    accent,
                    Offset(cell * position.value + (cell - w) / 2f, size.height - 1.5.dp.toPx()),
                    Size(w, 1.5.dp.toPx()),
                    alpha = shown.value,
                )
            },
    ) {
        Row(Modifier.fillMaxWidth().height(38.dp)) {
            options.forEachIndexed { i, option ->
                val near = (1f - abs(position.value - i)).coerceIn(0f, 1f) * shown.value
                Box(
                    Modifier
                        .weight(1f)
                        .height(38.dp)
                        .semantics {
                            this.selected = i == index
                            role = Role.Tab
                        }
                        .bounceClick(pressedScale = 0.96f) { pick(i, option) },
                    contentAlignment = Alignment.Center,
                ) {
                    Caps(label(option), color = lerp(c.textFaint, c.text, near))
                }
            }
        }
    }
}

// --- Battery --------------------------------------------------------------------------------------

/** A light figure, a tracked-caps name and a hairline gauge in the accent. */
@Composable
fun BatteryReading(label: String, level: Int?, charging: Boolean, caption: String?, modifier: Modifier = Modifier) {
    val c = Buddy.colors
    val progress = animateFloatAsState((level ?: 0) / 100f, tween(1_200, easing = EaseOutExpo), label = "reading")
    val low = level != null && level <= 20
    val fill = if (low) c.danger else c.accent
    val track = c.lineStrong
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Caps(label)
            if (charging) Icon(Icons.Rounded.Bolt, "Charging", tint = c.accent, modifier = Modifier.padding(start = 3.dp).size(10.dp))
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Top) {
            Text(
                if (level == null) "—" else "${(progress.value * 100).roundToInt()}",
                style = Type.Figure,
                color = if (level == null) c.textFaint else c.text,
            )
            if (level != null) Text("%", style = Type.FigureUnit, color = c.textDim, modifier = Modifier.padding(top = 4.dp, start = 2.dp))
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .drawBehind {
                    drawRect(track)
                    drawRect(fill, size = Size(size.width * progress.value, size.height))
                },
        )
        Spacer(Modifier.height(7.dp))
        Text(caption ?: " ", style = MaterialTheme.typography.bodySmall, color = c.textFaint, maxLines = 1)
    }
}

// --- Slider ---------------------------------------------------------------------------------------

/**
 * Hairline slider with a small accent bead. Dragging updates a local fraction drawn directly, so
 * the finger never waits on a round trip; the value is committed only when the step changes.
 */
@Composable
fun StepSlider(
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    val c = Buddy.colors
    val haptics = LocalHapticFeedback.current
    val onChange by rememberUpdatedState(onValueChange)
    val currentValue by rememberUpdatedState(value)
    var dragging by remember { mutableStateOf(false) }
    val dragFraction = remember { mutableFloatStateOf(0f) }
    val lastStep = remember { mutableIntStateOf(value) }
    val min = range.first
    val steps = (range.last - range.first).coerceAtLeast(0)
    val settled = animateFloatAsState(
        targetValue = if (steps > 0) (value - min).toFloat() / steps else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "slider",
    )
    val grow = animateFloatAsState(if (dragging) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 600f), label = "thumb")

    fun update(x: Float, width: Int, inset: Float) {
        val usable = (width - 2 * inset).coerceAtLeast(1f)
        val f = ((x - inset) / usable).coerceIn(0f, 1f)
        dragFraction.floatValue = f
        val step = min + (f * steps).roundToInt()
        if (step != lastStep.intValue) {
            lastStep.intValue = step
            onChange(step)
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
        }
    }

    val trackColor = c.lineStrong
    val fillColor = c.accent
    val halo = c.accent
    Box(
        modifier
            .height(28.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(
                    value.toFloat(),
                    range.first.toFloat()..range.last.toFloat(),
                    steps = (steps - 1).coerceAtLeast(0),
                )
                setProgress { target ->
                    onChange(target.roundToInt().coerceIn(range.first, range.last))
                    true
                }
            }
            .pointerInput(range) {
                val inset = 8.dp.toPx()
                detectTapGestures {
                    lastStep.intValue = currentValue
                    update(it.x, size.width, inset)
                }
            }
            .pointerInput(range) {
                val inset = 8.dp.toPx()
                detectHorizontalDragGestures(
                    onDragStart = {
                        lastStep.intValue = currentValue
                        dragging = true
                        update(it.x, size.width, inset)
                    },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, _ ->
                    change.consume()
                    update(change.position.x, size.width, inset)
                }
            }
            .drawBehind {
                val track = 1.dp.toPx()
                val inset = 8.dp.toPx()
                val usable = size.width - 2 * inset
                val y = size.height / 2f
                val f = if (dragging) dragFraction.floatValue else settled.value
                val x = inset + usable * f
                drawRect(trackColor, Offset(inset, y - track / 2), Size(usable, track))
                drawRect(fillColor, Offset(inset, y - track / 2), Size(x - inset, track))
                if (grow.value > 0.01f) drawCircle(halo, 11.dp.toPx() * grow.value, Offset(x, y), alpha = 0.18f * grow.value)
                drawCircle(fillColor, 4.5.dp.toPx(), Offset(x, y))
            },
    )
}
