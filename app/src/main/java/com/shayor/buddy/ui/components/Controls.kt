package com.shayor.buddy.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shayor.buddy.ui.theme.Buddy
import com.shayor.buddy.ui.theme.LocalPalette
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val CardShape = RoundedCornerShape(26.dp)

// --- Surfaces -------------------------------------------------------------------------------------

/** Frosted glass: a whisper of white over the aurora, edged by a hairline. */
@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .clip(CardShape)
            .background(Buddy.Glass)
            .border(1.dp, Buddy.Hairline, CardShape)
            .padding(20.dp),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), modifier, style = MaterialTheme.typography.labelSmall, color = Buddy.TextFaint)
}

// --- Buttons --------------------------------------------------------------------------------------

/** Accent gradient for the main action; glass for everything else. */
@Composable
fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true) {
    val palette = LocalPalette.current
    Box(
        modifier
            .height(52.dp)
            .bounceClick(onClick = onClick)
            .then(
                if (filled) Modifier.background(palette.brush, CircleShape)
                else Modifier.background(Buddy.Glass, CircleShape).border(1.dp, Buddy.Hairline, CircleShape),
            )
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (filled) palette.onAccent else Buddy.Text)
    }
}

/** A capsule that blends glass → accent gradient as [fill] goes 0 → 1, resizing smoothly with its label. */
@Composable
fun MorphButton(
    text: String,
    fill: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalPalette.current
    val f = animateFloatAsState(fill, tween(450), label = "morph")
    Box(
        modifier
            .height(44.dp)
            .bounceClick(enabled = enabled, onClick = onClick)
            .drawBehind {
                val r = CornerRadius(size.height / 2f)
                drawRoundRect(Buddy.Glass, cornerRadius = r, alpha = 1f - f.value)
                drawRoundRect(Buddy.Hairline, cornerRadius = r, style = Stroke(1.dp.toPx()), alpha = 1f - f.value)
                if (f.value > 0f) drawRoundRect(palette.brush, cornerRadius = r, alpha = f.value)
            }
            .animateContentSize(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = lerp(Buddy.Text, palette.onAccent, f.value),
            maxLines = 1,
        )
    }
}

/** A round glass button for icons. */
@Composable
fun GlassCircle(size: Dp, onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .size(size)
            .bounceClick(pressedScale = 0.88f, onClick = onClick)
            .background(Buddy.Glass, CircleShape)
            .border(1.dp, Buddy.Hairline, CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

// --- Segmented ------------------------------------------------------------------------------------

/** Equal segments on a glass track; a gradient pill springs to the chosen one. */
@Composable
fun <T> Segmented(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    val index = options.indexOf(selected)
    val position = animateFloatAsState(
        targetValue = index.coerceAtLeast(0).toFloat(),
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f),
        label = "seg",
    )
    val shown = animateFloatAsState(if (index >= 0) 1f else 0f, tween(300), label = "seg-shown")
    Box(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(Buddy.Glass)
            .border(1.dp, Buddy.Hairline, CircleShape)
            .drawBehind {
                val pad = 4.dp.toPx()
                val cell = size.width / options.size
                val h = size.height - pad * 2
                drawRoundRect(
                    palette.brush,
                    topLeft = Offset(cell * position.value + pad, pad),
                    size = Size(cell - pad * 2, h),
                    cornerRadius = CornerRadius(h / 2f),
                    alpha = shown.value,
                )
            },
    ) {
        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { i, option ->
                // Text colour follows the pill as it passes, so the label inverts exactly under it.
                val near = (1f - kotlin.math.abs(position.value - i)).coerceIn(0f, 1f) * shown.value
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            this.selected = i == index
                            role = Role.Tab
                        }
                        .bounceClick(pressedScale = 0.94f) {
                            if (i != index) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelect(option)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label(option),
                        style = MaterialTheme.typography.labelLarge,
                        color = lerp(Buddy.TextDim, palette.onAccent, near),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

// --- Battery --------------------------------------------------------------------------------------

/** A 270° ring in the accent gradient with a glowing tip; the number counts up with the sweep. */
@Composable
fun BatteryRing(level: Int?, modifier: Modifier = Modifier, compact: Boolean = false, charging: Boolean = false) {
    val palette = LocalPalette.current
    val progress = animateFloatAsState(
        targetValue = (level ?: 0) / 100f,
        animationSpec = tween(durationMillis = 1_300, easing = EaseOutExpo),
        label = "battery",
    )
    val low = level != null && level <= 20
    val accent = rememberUpdatedState(palette)
    Box(
        modifier.drawWithCache {
            val p = accent.value
            val stroke = (if (compact) 5.dp else 6.dp).toPx()
            val inset = stroke / 2f + 8.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val style = Stroke(stroke, cap = StrokeCap.Round)
            val sweepBrush = Brush.sweepGradient(
                0f to p.accent2,
                0.75f to p.accent,
                1f to p.accent2,
                center = Offset(size.width / 2f, size.height / 2f),
            )
            val tipGlow = 7.dp.toPx()
            val tipDot = 3.dp.toPx()
            onDrawBehind {
                drawArc(Buddy.Hairline, 135f, 270f, false, topLeft, arcSize, style = style)
                val sweep = 270f * progress.value
                if (sweep > 0.5f) {
                    // Rotate so the gradient starts where the arc does.
                    rotate(135f) {
                        if (low) drawArc(Buddy.Danger, 0f, sweep, false, topLeft, arcSize, style = style)
                        else drawArc(sweepBrush, 0f, sweep, false, topLeft, arcSize, style = style)
                    }
                    val angle = Math.toRadians((135f + sweep).toDouble())
                    val r = arcSize.width / 2f
                    val tip = Offset(center.x + r * cos(angle).toFloat(), center.y + r * sin(angle).toFloat())
                    drawCircle(if (low) Buddy.Danger else p.accent2, tipGlow, tip, alpha = 0.4f)
                    drawCircle(Buddy.Text, tipDot, tip)
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (charging) {
                Icon(Icons.Rounded.Bolt, "Charging", tint = palette.accent2, modifier = Modifier.size(if (compact) 13.dp else 16.dp))
            }
            if (level == null) {
                Text("—", style = if (compact) CompactNumber else Number, color = Buddy.TextFaint)
            } else {
                CountingPercent(progress, compact)
            }
        }
    }
}

private val Number = TextStyle(fontWeight = FontWeight.Light, fontSize = 28.sp, letterSpacing = (-0.6).sp)
private val CompactNumber = TextStyle(fontWeight = FontWeight.Light, fontSize = 20.sp, letterSpacing = (-0.3).sp)

/** Own scope so only this text recomposes while the number counts. */
@Composable
private fun CountingPercent(progress: State<Float>, compact: Boolean) {
    Text(
        "${(progress.value * 100).roundToInt()}%",
        style = if (compact) CompactNumber else Number,
        color = Buddy.Text,
    )
}

// --- Slider ---------------------------------------------------------------------------------------

/**
 * Gradient slider. Dragging updates a local fraction drawn directly, so the finger never waits on a
 * round trip; the value is committed only when the step changes, with a haptic tick.
 */
@Composable
fun StepSlider(
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    val palette = rememberUpdatedState(LocalPalette.current)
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
    val grow = animateFloatAsState(
        targetValue = if (dragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "thumb",
    )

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

    Box(
        modifier
            .height(40.dp)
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
                val inset = 11.dp.toPx()
                detectTapGestures {
                    lastStep.intValue = currentValue
                    update(it.x, size.width, inset)
                }
            }
            .pointerInput(range) {
                val inset = 11.dp.toPx()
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
            .drawWithCache {
                val p = palette.value
                val track = 5.dp.toPx()
                val inset = 11.dp.toPx()
                val thumb = 9.dp.toPx()
                val halo = 17.dp.toPx()
                val usable = size.width - 2 * inset
                val y = size.height / 2f
                val fill = Brush.horizontalGradient(listOf(p.accent, p.accent2), startX = inset, endX = inset + usable)
                val radius = CornerRadius(track / 2f)
                onDrawBehind {
                    val f = if (dragging) dragFraction.floatValue else settled.value
                    val x = inset + usable * f
                    val g = grow.value
                    drawRoundRect(Buddy.Glass, Offset(inset, y - track / 2), Size(usable, track), radius)
                    drawRoundRect(fill, Offset(inset, y - track / 2), Size(x - inset, track), radius)
                    if (g > 0.01f) drawCircle(p.accent2, halo * (1f + 0.35f * g), Offset(x, y), alpha = 0.22f * g)
                    drawCircle(Buddy.Text, thumb * (1f + 0.15f * g), Offset(x, y))
                }
            },
    )
}
