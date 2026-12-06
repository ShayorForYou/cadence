package com.shayor.cadence.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.Alignment
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shayor.cadence.ui.theme.Cadence
import kotlin.math.abs
import kotlin.math.roundToInt

private fun freqLabel(hz: Int) = if (hz >= 1000) "${hz / 1000}k" else "$hz"
private fun dbLabel(g: Int) = when {
    g > 0 -> "+$g"
    g < 0 -> "−${-g}"
    else -> "0"
}

/** Room on the left for the dB scale; a little on the right so the last knob isn't clipped. */
private val PadLeft = 40.dp
private val PadRight = 18.dp
private val PadY = 22.dp
private val PlotHeight = 196.dp
/** How far from a band's dot a touch still picks it up (about a fingertip). */
private val HandleReach = 26.dp

/**
 * A curve you shape directly: drag a band's dot up to boost that range or down to soften it.
 * It starts locked under a soft veil with an Edit button; once unlocked, only the dots respond,
 * so a scroll that starts on the chart scrolls the page instead. Done (or leaving) locks it again. A dB scale on the left shows how far each point goes; the curve is
 * smoothed between bands and filled down to 0 dB so the overall shape reads at a glance.
 */
@Composable
fun EqEditor(
    freqs: List<Int>,
    gains: List<Int>,
    min: Int,
    max: Int,
    onChange: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
    /** Open ready to drag, for when the person has just asked to tune (fine-tuning a preset). */
    startUnlocked: Boolean = false,
) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val n = freqs.size.coerceAtLeast(2)
    // Local copy so dragging is instant; resynced whenever the buds report something new.
    val local = remember(gains, n) { mutableStateListOf<Int>().apply { addAll(List(n) { gains.getOrElse(it) { 0 } }) } }
    var active by remember { mutableIntStateOf(-1) }
    // Locked until Edit is tapped, so nothing on the way past the chart can reshape (and save) it.
    // Not saved: leaving the screen locks it again.
    var editing by remember(startUnlocked) { mutableStateOf(startUnlocked) }
    val unlocked by animateFloatAsState(if (editing) 1f else 0f, tween(260), label = "eq-lock")
    var dragging by remember { mutableStateOf(false) }
    // What the curve draws: follows `local`, instantly under a finger, with a spring otherwise
    // (presets, saved sounds, readbacks). Read only in the draw phase.
    val shown = remember(n) { List(n) { Animatable(gains.getOrElse(it) { 0 }.toFloat()) } }
    val targets = local.toList()
    LaunchedEffect(targets, dragging) {
        targets.forEachIndexed { i, g ->
            launch {
                if (dragging) shown[i].snapTo(g.toFloat())
                else shown[i].animateTo(g.toFloat(), spring(dampingRatio = 0.8f, stiffness = 320f))
            }
        }
    }
    val change by rememberUpdatedState(onChange)
    val range = (max - min).coerceAtLeast(1)
    // Scale ticks: ends, middle, and the halfway points (e.g. +6 +3 0 −3 −6).
    val ticks = listOf(max, max / 2, 0, min / 2, min).distinct()

    fun yDp(g: Int): Dp = PadY + (PlotHeight - PadY * 2) * (1f - (g - min).toFloat() / range)

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = maxWidth
        Column {
            Row(
                Modifier.fillMaxWidth().height(30.dp).padding(start = PadLeft, end = PadRight, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Boost", style = MaterialTheme.typography.labelSmall, color = c.textDim, modifier = Modifier.weight(1f))
                // One pill in the corner: Edit while locked, Done while editing.
                Row(
                    Modifier
                        .clip(CircleShape)
                        .background(c.accent)
                        .clickable(role = Role.Button, onClickLabel = if (editing) "Lock the curve" else "Edit the curve") {
                            haptics.performHapticFeedback(if (editing) HapticFeedbackType.Confirm else HapticFeedbackType.ContextClick)
                            editing = !editing
                        }
                        .animateContentSize(spring(dampingRatio = 0.8f, stiffness = 500f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedContent(
                        targetState = editing,
                        transitionSpec = { (fadeIn(tween(180, 60)) + scaleIn(initialScale = 0.8f)) togetherWith fadeOut(tween(100)) },
                        label = "eq-pill",
                    ) { on ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (on) Icons.Rounded.Check else Icons.Rounded.Edit, null, tint = c.onAccent, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (on) "Done" else "Edit", style = MaterialTheme.typography.labelMedium, color = c.onAccent)
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text("dB", style = MaterialTheme.typography.labelSmall, color = c.textDim)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(PlotHeight)
                    .semantics {
                        contentDescription = "Equalizer: " + freqs.indices.joinToString { "${freqLabel(freqs[it])} hertz ${local[it]} decibels" }
                    }
                    // Only a band's dot answers a drag. Anywhere else, the touch is left alone so
                    // the page scrolls; scrolling past the chart can never reshape (and save) it.
                    .pointerInput(n, min, max, editing) {
                        if (!editing) return@pointerInput
                        val left = PadLeft.toPx()
                        val right = PadRight.toPx()
                        val padY = PadY.toPx()
                        val grab = HandleReach.toPx()
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val step = (size.width - left - right) / (n - 1)
                            val plot = size.height - padY * 2
                            val i = ((down.position.x - left) / step).roundToInt().coerceIn(0, n - 1)
                            val hx = left + step * i
                            val hy = padY + plot * (1f - (local[i] - min).toFloat() / range)
                            val reachX = minOf(grab, step / 2f)
                            if (abs(down.position.x - hx) > reachX || abs(down.position.y - hy) > grab) return@awaitEachGesture
                            down.consume()
                            active = i
                            dragging = true
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            // Relative to where it was grabbed, so picking a dot up never makes it jump.
                            val startGain = local[i]
                            val startY = down.position.y
                            val perDb = plot / range
                            try {
                                while (true) {
                                    val move = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                    if (!move.pressed) break
                                    move.consume()
                                    val g = (startGain - (move.position.y - startY) / perDb).roundToInt().coerceIn(min, max)
                                    if (local[i] != g) {
                                        local[i] = g
                                        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                        change(local.toList())
                                    }
                                }
                            } finally {
                                dragging = false
                            }
                        }
                    },
            ) {
                Canvas(Modifier.matchParentSize().blur(((1f - unlocked) * 1.2f).dp, BlurredEdgeTreatment.Unbounded).graphicsLayer { alpha = 0.7f + 0.3f * unlocked }) {
                    val left = PadLeft.toPx()
                    val right = PadRight.toPx()
                    val padY = PadY.toPx()
                    val w = size.width - left - right
                    val h = size.height - padY * 2
                    fun x(i: Int) = left + w * i / (n - 1)
                    fun y(g: Int) = padY + h * (1f - (g - min).toFloat() / range)
                    fun yf(g: Float) = padY + h * (1f - (g - min) / range)
                    val zero = y(0)

                    // Horizontal grid at each scale tick; 0 dB is dashed and a touch stronger.
                    for (t in ticks) {
                        if (t == 0) continue
                        drawLine(c.muted.copy(alpha = 0.7f), Offset(left - 6.dp.toPx(), y(t)), Offset(left + w, y(t)), strokeWidth = 1.dp.toPx())
                    }
                    drawLine(
                        c.textDim.copy(alpha = 0.45f), Offset(left - 6.dp.toPx(), zero), Offset(left + w, zero),
                        strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)),
                    )
                    // A track per band.
                    for (i in 0 until n) {
                        drawLine(c.muted, Offset(x(i), padY), Offset(x(i), padY + h), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    }

                    // Smooth curve through the band points (horizontal-tangent cubic segments).
                    val pts = List(n) { Offset(x(it), yf(shown[it].value)) }
                    val curve = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        for (i in 1 until n) {
                            val a = pts[i - 1]
                            val b = pts[i]
                            val mx = (a.x + b.x) / 2f
                            cubicTo(mx, a.y, mx, b.y, b.x, b.y)
                        }
                    }
                    val fill = Path().apply {
                        addPath(curve)
                        lineTo(pts.last().x, zero)
                        lineTo(pts.first().x, zero)
                        close()
                    }
                    drawPath(fill, Brush.verticalGradient(listOf(c.accent.copy(alpha = 0.28f), c.accent.copy(alpha = 0.04f))))
                    drawPath(curve, c.accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))

                    pts.forEachIndexed { i, p ->
                        val big = dragging && i == active
                        drawCircle(c.surface, radius = (if (big) 13f else 10f).dp.toPx(), center = p)
                        drawCircle(c.accent, radius = (if (big) 9f else 6.5f).dp.toPx(), center = p)
                    }
                }
                // dB scale, right-aligned against the plot.
                for (t in ticks) {
                    Text(
                        dbLabel(t),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (t == 0) c.text else c.textDim,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(PadLeft - 12.dp).offset(y = yDp(t) - 8.dp),
                    )
                }
                // The lock: a light veil, so the curve still reads clearly beneath. A tap anywhere
                // on it unlocks too; drags pass straight through, so the page still scrolls.
                if (unlocked < 1f) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = 1f - unlocked }
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.surface.copy(alpha = 0.28f))
                            .clickable(enabled = !editing, role = Role.Button, onClickLabel = "Edit the curve") {
                                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                                editing = true
                            },
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = PadLeft, end = PadRight, top = 2.dp)) {
                Text("Cut", style = MaterialTheme.typography.labelSmall, color = c.textDim)
            }
            // Gain and frequency, centred under each band.
            Box(Modifier.fillMaxWidth().height(40.dp)) {
                val labelW = 48.dp
                for (i in 0 until n) {
                    val cx = PadLeft + (width - PadLeft - PadRight) * i / (n - 1)
                    Column(Modifier.width(labelW).offset(x = cx - labelW / 2)) {
                        val g = local[i]
                        Text(
                            dbLabel(g),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (i == active && dragging) c.accent else c.text,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            freqLabel(freqs.getOrElse(i) { 0 }),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textDim,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = PadLeft, end = PadRight)) {
                Text("Bass", style = MaterialTheme.typography.labelSmall, color = c.textDim, modifier = Modifier.weight(1f))
                Text("Treble", style = MaterialTheme.typography.labelSmall, color = c.textDim)
            }
        }
    }
}
