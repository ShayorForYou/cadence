package com.shayor.cadence.ui.components

import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shayor.cadence.ui.theme.Cadence
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sqrt
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Cadence's own controls, in place of the platform defaults: a toggle, a capsule slider, a
 * hairline, a spinner, a text field and a dialog. Each draws itself with a few shapes and animates
 * only when its value changes (the spinner runs only while it's on screen).
 */

/** Room around the switch and slider for a lifted knob of glass and its shadow. */
private val KnobRoom = 10.dp
private val SwitchWidth = 62.dp
private val SwitchHeight = 28.dp
private val SwitchKnob = Size(38f, 24f)

/**
 * The on/off switch, as iOS draws it: a pill track that floods with the accent, under a white
 * knob of glass. Pressed, the knob lifts off the track into a clear lens, bigger than the track,
 * that bends the track beneath it. Released, it springs across, stretching on the way (its front
 * arrives first), and settles back into a white knob. It can also be dragged: it follows the
 * finger, ticks as it crosses the middle, and lands on whichever side it's let go.
 *
 * The row around it takes taps (pass its [interaction] so the knob lifts with the press); drags
 * on the switch itself call [onChange].
 */
@Composable
fun GlassToggle(
    checked: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interaction: InteractionSource? = null,
    onChange: ((Boolean) -> Unit)? = null,
) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val change by rememberUpdatedState(onChange)
    val now by rememberUpdatedState(checked)
    val start = if (checked) 1f else 0f
    val front = remember { Animatable(start) }
    val back = remember { Animatable(start) }
    var dragging by remember { mutableStateOf(false) }
    var touched by remember { mutableStateOf(false) }
    val rowPressed = interaction?.collectIsPressedAsState()?.value ?: false
    LaunchedEffect(checked) {
        if (dragging) return@LaunchedEffect
        val t = if (checked) 1f else 0f
        launch { front.animateTo(t, FrontSpring) }
        back.animateTo(t, BackSpring)
    }
    val lift by animateFloatAsState(if ((rowPressed || touched || dragging) && enabled) 1f else 0f, LiftSpring, label = "toggle-lift")
    val off = c.text.copy(alpha = if (c.dark) 0.18f else 0.11f)
    // A white knob would vanish on a pearl track, so a light accent is deepened to silver there.
    val on = if (c.accent.luminance() > 0.6f) lerp(c.accent, Color.Black, 0.32f) else c.accent
    val knob = Color.White
    val knobPath = remember { Path() }

    fun Density.lens(size: Size): Lens {
        val room = KnobRoom.toPx()
        val inset = 2.dp.toPx()
        val kw = SwitchKnob.width.dp.toPx()
        val travel = size.width - 2 * room - 2 * inset - kw
        val apart = abs(front.value - back.value).coerceAtMost(1f)
        val middle = (front.value + back.value) / 2f
        val along = if (rtl) 1f - middle else middle
        val raised = maxOf(lift, (apart * 2.6f).coerceAtMost(1f))
        return Lens(
            center = Offset(room + inset + kw / 2f + travel * along, size.height / 2f),
            half = Size(
                kw / 2f + (8.dp * raised + 7.dp * apart).toPx(),
                SwitchKnob.height.dp.toPx() / 2f + (6.dp * raised - 1.5.dp * apart).toPx(),
            ),
            lift = raised,
        )
    }

    Box(
        modifier
            .size(SwitchWidth, SwitchHeight)
            .then(
                if (onChange != null && enabled) {
                    Modifier.pointerInput(rtl) {
                        val travel = (SwitchWidth - 4.dp - SwitchKnob.width.dp).toPx()
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            touched = true
                            try {
                                val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { ch, _ -> ch.consume() }
                                if (slop != null) {
                                    dragging = true
                                    val from = if (now) 1f else 0f
                                    var side = from > 0.5f
                                    horizontalDrag(slop.id) { ch ->
                                        val dx = (ch.position.x - down.position.x) * (if (rtl) -1f else 1f)
                                        val p = (from + dx / travel).coerceIn(0f, 1f)
                                        scope.launch { front.snapTo(p) }
                                        scope.launch { back.animateTo(p, BackSpring) }
                                        if ((p > 0.5f) != side) {
                                            side = p > 0.5f
                                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        }
                                        ch.consume()
                                    }
                                    dragging = false
                                    val result = front.value > 0.5f
                                    if (result != now) {
                                        haptics.performHapticFeedback(if (result) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                                        change?.invoke(result)
                                    }
                                    // Settle on the side it landed (or back where it was).
                                    val t = if (result) 1f else 0f
                                    scope.launch { front.animateTo(t, FrontSpring) }
                                    scope.launch { back.animateTo(t, BackSpring) }
                                }
                            } finally {
                                touched = false
                                dragging = false
                            }
                        }
                    }
                } else Modifier,
            )
            .glassRoom(KnobRoom)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .liquidLens(c) { lens(it) }
            .drawBehind {
                val room = KnobRoom.toPx()
                val track = Size(size.width - 2 * room, size.height - 2 * room)
                val r = CornerRadius(track.height / 2f)
                val v = back.value.coerceIn(0f, 1f)
                val fill = lerp(off, on, v)
                val glass = lens(size)
                val clear = glass.lift.coerceIn(0f, 1f)
                fun DrawScope.track() {
                    drawRoundRect(fill, Offset(room, room), track, r)
                    // Recessed: a little darker along the top.
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = if (c.dark) 0.18f else 0.07f), Color.Transparent), startY = room, endY = room + track.height * 0.6f),
                        Offset(room, room), track, r,
                    )
                }
                if (clear <= 0.01f) {
                    track()
                } else {
                    // Lifted, the knob turns to clear glass as the slider's does: under it the track
                    // thins to the slider's slim tube, so the lens shows the page through it rather
                    // than a magnified slab of track. Outside the knob the track stays as it is.
                    knobPath.rewind()
                    knobPath.addRoundRect(RoundRect(Rect(glass.topLeft, glass.size), glass.corner))
                    clipPath(knobPath, ClipOp.Difference) { track() }
                    clipPath(knobPath) {
                        drawRoundRect(fill, Offset(room, room), track, r, alpha = 1f - clear)
                        val half = (3.dp + 1.5.dp * clear).toPx()
                        drawRoundRect(
                            fill.copy(alpha = maxOf(fill.alpha, if (c.dark) 0.5f else 0.35f)),
                            Offset(room, size.height / 2f - half), Size(track.width, half * 2), CornerRadius(half),
                            alpha = clear,
                        )
                    }
                }
                drawLensBody(glass, knob, c, clear = 0.10f)
            }
            .semantics { stateDescription = if (checked) "On" else "Off" },
    )
}

/** A fine separator line, in the theme's hairline colour. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    val color = Cadence.colors.hairline
    Box(modifier.fillMaxWidth().height(1.dp).drawBehind { drawRect(color) })
}

/** A thin turning arc for "working on it". It animates only while it's on screen. */
@Composable
fun Spinner(modifier: Modifier = Modifier, size: Dp = 20.dp, color: Color = Cadence.colors.accent) {
    val turn = rememberInfiniteTransition(label = "spin").animateFloat(
        0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "spin-t",
    )
    val track = color.copy(alpha = 0.18f)
    Canvas(modifier.size(size)) {
        val stroke = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round)
        val inset = stroke.width / 2f
        val box = Size(this.size.width - inset * 2, this.size.height - inset * 2)
        drawArc(track, 0f, 360f, false, Offset(inset, inset), box, style = stroke)
        drawArc(color, turn.value, 100f, false, Offset(inset, inset), box, style = stroke)
    }
}

/** From each end of the slider's tube to the middle of the knob when it's as far as it goes. */
private val SliderReach = 18.dp

/** A swell running both ways along the tube from [from]; [t] goes from 0 to 1 as it spreads and dies. */
private class Swell(val from: Float, val t: Float, val reach: Float, val width: Float, val height: Float) {
    fun at(x: Float): Float {
        if (t >= 1f) return 0f
        val u = (abs(x - from) - reach * t) / width
        return height * (1f - t) * exp(-u * u)
    }
}

/** The outline of the tube: a capsule of half-height [half] from [left] to [right], swollen wherever [swell] passes. */
private fun Path.tube(left: Float, right: Float, middle: Float, half: Float, swell: Swell) {
    rewind()
    val cap = 8
    val along = 56
    val count = cap + along + cap
    fun x(i: Int): Float = when {
        i <= cap -> left + half * (1f - cos(i * PI.toFloat() / 2 / cap))
        i >= cap + along -> right - half * (1f - cos((count - i) * PI.toFloat() / 2 / cap))
        else -> left + half + (right - left - 2 * half) * (i - cap) / along
    }
    fun tall(x: Float): Float {
        val inward = (minOf(x - left, right - x) / half).coerceIn(0f, 1f)
        return (half + swell.at(x)) * sqrt(1f - (1f - inward) * (1f - inward))
    }
    moveTo(left, middle)
    for (i in 1..count) x(i).let { lineTo(it, middle - tall(it)) }
    for (i in count - 1 downTo 0) x(i).let { lineTo(it, middle + tall(it)) }
    close()
}

/**
 * The slider, as iOS draws it: a slim tube filled with the accent up to a white knob of glass.
 * Touched, the knob lifts into a clear lens that magnifies the tube through it, and it stretches with
 * the speed it's dragged at (its front leads, its back lags). It follows the finger smoothly between
 * steps, ticks once for each step it passes (harder at the ends), and on release settles on the
 * nearest step while a swell runs out along the tube. A tap jumps to the spot; vertical swipes still
 * scroll the page.
 */
@Composable
fun CapsuleSlider(value: Int, max: Int, onChange: (Int) -> Unit, label: String, modifier: Modifier = Modifier) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val top = max.coerceAtLeast(1)
    val change by rememberUpdatedState(onChange)
    val current by rememberUpdatedState(value)
    // Where the finger holds it (0..1), or -1 when it's let go and the value leads.
    var held by remember { mutableFloatStateOf(-1f) }
    val target = if (held >= 0f) held else value.coerceIn(0, top) / top.toFloat()
    val lead = animateFloatAsState(target, spring(dampingRatio = 0.8f, stiffness = 900f), label = "slider-lead")
    val trail = animateFloatAsState(target, spring(dampingRatio = 0.9f, stiffness = 200f), label = "slider-trail")
    var touched by remember { mutableStateOf(false) }
    val lift = animateFloatAsState(if (touched) 1f else 0f, LiftSpring, label = "slider-lift")
    val swell = remember { Animatable(1f) }
    var swellFrom by remember { mutableFloatStateOf(0f) }
    fun sendSwell(from: Float) {
        scope.launch {
            swellFrom = from
            swell.snapTo(0f)
            swell.animateTo(1f, tween(800, easing = LinearEasing))
        }
    }
    val accent = c.accent
    val well = c.text.copy(alpha = if (c.dark) 0.16f else 0.10f)
    val tube = remember { Path() }

    fun Density.lens(size: Size): Lens {
        val reach = (KnobRoom + SliderReach).toPx()
        val run = size.width - 2 * reach
        val x = reach + run * (if (rtl) 1f - lead.value else lead.value)
        val up = lift.value
        val pulled = (abs(lead.value - trail.value) * run / 40.dp.toPx()).coerceAtMost(1f)
        return Lens(
            center = Offset(x, size.height / 2f),
            half = Size((17.dp + 9.dp * up + 7.dp * pulled).toPx(), (11.dp + 7.dp * up - 2.dp * pulled).toPx()),
            lift = maxOf(up, pulled * 0.8f),
        )
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .pointerInput(rtl, top) {
                val reach = SliderReach.toPx()
                fun at(x: Float): Float {
                    val run = size.width - 2 * reach
                    val f = ((x - reach) / run).coerceIn(0f, 1f)
                    return if (rtl) 1f - f else f
                }
                var sent = -1
                fun follow(f: Float) {
                    held = f
                    val step = (f * top).roundToInt().coerceIn(0, top)
                    if (step != sent) {
                        if (sent >= 0) {
                            haptics.performHapticFeedback(
                                if (step == 0 || step == top) HapticFeedbackType.SegmentTick else HapticFeedbackType.SegmentFrequentTick,
                            )
                        }
                        sent = step
                        change(step)
                    }
                }
                fun done() {
                    held = -1f
                    sendSwell(sent.coerceAtLeast(0) / top.toFloat())
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    touched = true
                    sent = current
                    try {
                        val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { ch, _ -> ch.consume() }
                        if (slop != null) {
                            follow(at(slop.position.x))
                            horizontalDrag(slop.id) {
                                follow(at(it.position.x))
                                it.consume()
                            }
                            done()
                        } else {
                            val up = currentEvent.changes.firstOrNull { it.id == down.id }
                            if (up != null && !up.pressed && (up.position - down.position).getDistance() < viewConfiguration.touchSlop) {
                                follow(at(up.position.x))
                                done()
                            }
                        }
                    } finally {
                        touched = false
                        held = -1f
                    }
                }
            }
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..top.toFloat(), steps = (top - 1).coerceAtLeast(0))
                setProgress { v -> change(v.roundToInt().coerceIn(0, top)); true }
            }
            .glassRoom(KnobRoom)
            .liquidLens(c) { lens(it) }
            .drawBehind {
                val lens = lens(size)
                val room = KnobRoom.toPx()
                val middle = size.height / 2f
                val half = (3.dp + 1.5.dp * lift.value).toPx()
                val left = room
                val right = size.width - room
                val reach = (KnobRoom + SliderReach).toPx()
                val run = size.width - 2 * reach
                val sx = reach + run * (if (rtl) 1f - swellFrom else swellFrom)
                val wave = Swell(sx, swell.value, 120.dp.toPx(), 13.dp.toPx(), 4.dp.toPx())
                tube.tube(left, right, middle, half, wave)
                drawPath(tube, well)
                // The accent fills the tube up to the knob; empty fades in over the first step.
                val full = (lead.value * 14f).coerceIn(0f, 1f)
                if (full > 0f) {
                    val from = if (rtl) lens.center.x else left
                    val to = if (rtl) right else lens.center.x
                    clipRect(left = from, right = to) {
                        drawPath(
                            tube,
                            Brush.horizontalGradient(0f to accent.copy(alpha = 0.55f), 1f to accent, startX = if (rtl) right else left, endX = lens.center.x),
                            alpha = full,
                        )
                    }
                    // The liquid ends in a round front, seen through the knob when it's clear.
                    drawArc(
                        accent, if (rtl) 90f else -90f, 180f, true,
                        Offset(lens.center.x - half, middle - half), Size(half * 2, half * 2), alpha = full,
                    )
                }
                // The tube's own shine along its top edge.
                drawPath(
                    tube,
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (c.dark) 0.18f else 0.6f),
                        0.6f to Color.White.copy(alpha = 0f),
                        startY = middle - half, endY = middle + half,
                    ),
                    style = Stroke(0.75.dp.toPx()),
                )
                drawLensBody(lens, Color.White, c, clear = 0.08f)
            },
    )
}

/** A single-line text field on a glass well, with the accent cursor and a soft accent rim. */
@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    onDone: () -> Unit = {},
) {
    val c = Cadence.colors
    val shape = RoundedCornerShape(16.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
        cursorBrush = SolidColor(c.accent),
        keyboardOptions = KeyboardOptions(capitalization = capitalization, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.well)
            .border(1.dp, c.accent.copy(alpha = 0.5f), shape),
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.textDim)
                inner()
            }
        },
    )
}

/**
 * A dialog on a glass card: title, content, and actions on the right. It scales and fades in
 * gently when it opens.
 */
@Composable
fun GlassDialog(
    title: String,
    onDismiss: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Cadence.colors
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val enter = remember { Animatable(0f) }
        LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 420f)) }
        Box(Modifier.fillMaxWidth().padding(horizontal = 28.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        // Pops in from a little larger, as an iOS alert does, settling with a hint of give.
                        val p = enter.value
                        alpha = (p * 1.6f).coerceIn(0f, 1f)
                        val s = 1.12f - 0.12f * p
                        scaleX = s
                        scaleY = s
                    }
                    .glass(RoundedCornerShape(30.dp), fill = c.surface, elevation = 24.dp)
                    .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 16.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = c.text)
                Spacer(Modifier.height(10.dp))
                content()
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    actions()
                }
            }
        }
    }
}

/** A dialog action: the main one is a filled accent pill, the others quiet text pills. */
@Composable
fun DialogAction(text: String, onClick: () -> Unit, primary: Boolean = false, enabled: Boolean = true) {
    val c = Cadence.colors
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .pressScale(source)
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .then(if (primary) Modifier.accentFill(CircleShape) else Modifier)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (primary) c.onAccent else c.textDim)
    }
}

/**
 * An indeterminate progress line: a soft band of the accent gliding along a hairline track. It
 * animates only while it's on screen.
 */
@Composable
fun SweepBar(modifier: Modifier = Modifier) {
    val c = Cadence.colors
    val t = rememberInfiniteTransition(label = "sweep").animateFloat(
        -0.35f, 1f, infiniteRepeatable(tween(1_300, easing = LinearEasing)), label = "sweep-t",
    )
    val track = c.text.copy(alpha = 0.10f)
    val band = c.accent
    Canvas(modifier.height(4.dp)) {
        val r = CornerRadius(size.height / 2f)
        drawRoundRect(track, cornerRadius = r)
        val w = size.width * 0.35f
        val x = t.value * size.width
        val left = x.coerceAtLeast(0f)
        val right = (x + w).coerceAtMost(size.width)
        if (right > left) drawRoundRect(band, Offset(left, 0f), Size(right - left, size.height), r)
    }
}
