package com.shayor.cadence.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.setValue
import com.shayor.cadence.ui.theme.CadenceColors
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/*
 * Liquid glass: a piece of glass laid over a control that bends what's under it. At rest it lies
 * frosted on the page; touched, it lifts, swells, turns clear and magnifies, so the track or icon
 * beneath can be seen curving through its rim. Moving, it stretches: its front gets there first and
 * its back catches up.
 *
 * The bending is a RuntimeShader on the control's own layer (Android 13+). Older phones get the
 * same piece of glass with a plain rim and shadow. Everything is read in the draw phase, so a moving
 * lens costs a redraw per frame and nothing at rest.
 */

/** The front of a moving piece arrives first and its back catches up: in between it's stretched. */
val FrontSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 540f)
val BackSpring = spring<Float>(dampingRatio = 0.86f, stiffness = 200f)

/** How a held piece of glass lifts: quick, with a little overshoot, like iOS. */
val LiftSpring = spring<Float>(dampingRatio = 0.55f, stiffness = 420f)

/**
 * Where a piece of glass is and how far it's [lift]ed: 0 lying on the page, 1 held up under the
 * finger. Its corners are round up to [radius] (a capsule by default).
 */
class Lens(val center: Offset, val half: Size, val lift: Float, val radius: Float = Float.MAX_VALUE) {
    val topLeft get() = Offset(center.x - half.width, center.y - half.height)
    val size get() = Size(half.width * 2, half.height * 2)
    val corner get() = CornerRadius(minOf(radius, half.width, half.height))
}

/** Room around a control that its glass can swell and cast a shadow into, without taking part in layout. */
fun Modifier.glassRoom(by: Dp): Modifier = layout { measurable, constraints ->
    val b = by.roundToPx()
    val placeable = measurable.measure(constraints.offset(2 * b, 2 * b))
    layout(placeable.width - 2 * b, placeable.height - 2 * b) { placeable.place(-b, -b) }
}

/** True where the lens can bend light; elsewhere it's drawn as a plain piece of glass. */
val LiquidCapable: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/**
 * Lays the refracting lens over whatever this element draws, at [lens] (in this element's own
 * coordinates, including any [glassRoom]). Read while drawing only, so moving it recomposes nothing.
 */
@Composable
fun Modifier.liquidLens(c: CadenceColors, lens: Density.(Size) -> Lens?): Modifier {
    if (!LiquidCapable) return this
    val effect = remember { LensEffect() }
    return graphicsLayer {
        val l = lens(size)
        renderEffect = if (l == null) null else effect.of(l, c, this)
    }
}

/**
 * The body of a piece of glass, drawn under the lens: [tint] while it rests, nearly clear when
 * lifted ([clear] is how much of the tint stays). Below Android 13 it also gets its rim and shadow.
 */
fun DrawScope.drawLensBody(lens: Lens, tint: Color, c: CadenceColors, clear: Float = 0.12f) {
    val lift = lens.lift.coerceIn(0f, 1f)
    if (!LiquidCapable) {
        for (i in 1..3) {
            val grow = i * 1.3.dp.toPx()
            drawRoundRect(
                c.shadow.copy(alpha = (c.shadow.alpha * 0.9f) * (0.5f + 0.5f * lift) / i),
                lens.topLeft - Offset(grow, grow - 1.5.dp.toPx()),
                Size(lens.size.width + 2 * grow, lens.size.height + 2 * grow),
                CornerRadius(lens.corner.x + grow),
            )
        }
    }
    val alpha = tint.alpha * (1f + (clear - 1f) * lift)
    // Frosted a little thicker at the top and bottom than across the middle, as a lens is.
    drawRoundRect(
        Brush.verticalGradient(
            0f to tint.copy(alpha = alpha),
            0.5f to tint.copy(alpha = alpha * 0.84f),
            1f to tint.copy(alpha = alpha),
            startY = lens.topLeft.y,
            endY = lens.topLeft.y + lens.size.height,
        ),
        lens.topLeft, lens.size, lens.corner,
    )
    if (!LiquidCapable) {
        drawRoundRect(glassEdge(c), lens.topLeft, lens.size, lens.corner, style = Stroke(1.dp.toPx()))
    }
}

/** The light a rim catches: bright at the top-left and bottom-right corners, faint between, as on a real pane. */
fun glassEdge(c: CadenceColors): Brush = Brush.linearGradient(
    0f to c.rim,
    0.45f to c.rimLow,
    1f to c.rim.copy(alpha = c.rim.alpha * 0.75f),
    start = Offset.Zero,
    end = Offset.Infinite,
)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LensEffect {
    private val shader = RuntimeShader(SOURCE)

    fun of(lens: Lens, c: CadenceColors, density: Density): androidx.compose.ui.graphics.RenderEffect = with(density) {
        val lift = lens.lift.coerceIn(0f, 1f)
        shader.setFloatUniform("box", lens.center.x, lens.center.y, lens.half.width, lens.half.height)
        shader.setFloatUniform("radius", lens.corner.x)
        shader.setFloatUniform("edge", (5.dp + 7.dp * lift).toPx())
        shader.setFloatUniform("bend", (1.5.dp + 8.dp * lift).toPx())
        shader.setFloatUniform("zoom", 1f + 0.14f * lift)
        shader.setFloatUniform("rim", (if (c.dark) 0.55f else 0.9f) * (0.7f + 0.3f * lift))
        shader.setFloatUniform("line", 1.25.dp.toPx())
        shader.setFloatUniform("spread", (3.dp + 5.dp * lift).toPx())
        shader.setColorUniform("shade", c.shadow.copy(alpha = (c.shadow.alpha * (1.4f + 1.2f * lift)).coerceAtMost(0.6f)).toArgb())
        RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
    }

    private companion object {
        const val SOURCE = """
            uniform shader content;
            uniform float4 box;     // centre, half size
            uniform float radius;   // corner radius
            uniform float edge;     // how far in from the rim the glass curves
            uniform float bend;     // how far the rim pulls what's under it
            uniform float zoom;
            uniform float rim;
            uniform float line;
            uniform float spread;
            layout(color) uniform half4 shade;

            float away(float2 p) {
                float r = min(radius, min(box.z, box.w));
                float2 q = abs(p) - box.zw + r;
                return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
            }

            half4 main(float2 xy) {
                float2 p = xy - box.xy;
                float d = away(p);

                // Outside it: the page, under a soft shadow that falls a little downwards.
                half4 out4 = content.eval(xy);
                float s = 1.0 - smoothstep(-spread, spread, away(p - float2(0.0, spread * 0.35)));
                s = s * s * shade.a;
                out4 = half4(shade.rgb, 1.0) * half(s) + out4 * half(1.0 - s);
                if (d > 1.0) return out4;

                // Inside it: flat in the middle, curving down towards the rim.
                float2 n = float2(away(p + float2(1.0, 0.0)) - away(p - float2(1.0, 0.0)),
                                  away(p + float2(0.0, 1.0)) - away(p - float2(0.0, 1.0)));
                n = n / max(length(n), 0.001);
                float t = clamp(1.0 + d / edge, 0.0, 1.0);
                float curve = 1.0 - sqrt(max(1.0 - t * t, 0.0));
                float2 base = box.xy + p / zoom;
                float2 pull = n * curve * bend;
                half4 c = content.eval(base - pull);
                // A slight split into colours where it bends most.
                c.r = content.eval(base - pull * 0.92).r;
                c.b = content.eval(base - pull * 1.08).b;
                c.a = max(c.a, max(c.r, max(c.g, c.b)));

                // Light along the rim, strongest at the corners facing it and facing away.
                float facing = dot(n, float2(-0.5, -0.86));
                float glint = smoothstep(-line, -line * 0.25, d) * (0.16 + 0.84 * facing * facing);
                float sheen = t * t * max(facing, 0.0) * 0.16;
                half h = half(clamp((glint + sheen) * rim, 0.0, 1.0));
                c = c * (1.0 - h) + half4(h);
                return mix(c, out4, half(smoothstep(-0.5, 0.5, d)));
            }
        """
    }
}

// --- Touch ----------------------------------------------------------------------------------------

/**
 * How glass answers a touch: light wells up under the finger and spreads as a soft ring to the
 * element's edges, never past its shape, then fades. Keyboard focus lights the whole shape.
 * Installed app-wide as the default indication (see CadenceTheme).
 */
data class TouchLight(private val color: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Node(interactionSource, color)

    private class Node(private val source: InteractionSource, private val color: Color) : Modifier.Node(), DrawModifierNode {
        private val shown = Animatable(0f)
        private val spread = Animatable(1f)
        private var from = Offset.Unspecified

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collectLatest { touch ->
                    when (touch) {
                        is PressInteraction.Press -> {
                            from = touch.pressPosition
                            spread.snapTo(0f)
                            // Not tied to the press: a quick tap still sends its ring all the way out.
                            this@Node.coroutineScope.launch { spread.animateTo(1f, tween(520, easing = LinearOutSlowInEasing)) }
                            shown.animateTo(1f, tween(80))
                        }
                        is FocusInteraction.Focus -> {
                            spread.snapTo(1f)
                            shown.animateTo(1f, tween(90))
                        }
                        is PressInteraction.Release -> {
                            shown.animateTo(1f, tween(60))
                            shown.animateTo(0f, tween(460))
                        }
                        is PressInteraction.Cancel, is FocusInteraction.Unfocus -> shown.animateTo(0f, tween(200))
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            drawContent()
            val strength = shown.value
            if (strength <= 0f) return
            val out = spread.value
            val at = if (from.isSpecified) from else center
            val radius = (size.maxDimension * (0.15f + 1.25f * out)).coerceAtLeast(1f)
            drawRect(
                Brush.radialGradient(
                    0f to color.copy(alpha = color.alpha * 0.7f),
                    0.62f to color.copy(alpha = color.alpha * 0.55f),
                    0.82f to color.copy(alpha = color.alpha * (0.55f + 0.9f * (1f - out))),
                    1f to color.copy(alpha = 0f),
                    center = at,
                    radius = radius,
                ),
                alpha = strength,
            )
        }
    }
}

/**
 * Interactive glass, as iOS does it: under the finger the piece swells a little towards you, and
 * lets go with a soft bounce. For buttons and chips; rows use [pressScale].
 */
@Composable
fun Modifier.liquidPress(source: InteractionSource, to: Float = 1.06f): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(pressed) {
        scale.animateTo(
            if (pressed) to else 1f,
            if (pressed) spring(dampingRatio = 0.6f, stiffness = 700f) else spring(dampingRatio = 0.42f, stiffness = 380f),
        )
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}

// --- Picking --------------------------------------------------------------------------------------

/**
 * The lens that marks the chosen item in a row of choices (segmented controls, the tab bar). Its
 * [front] and [back] are positions in items; apart, the lens is stretched between them. [held] while
 * a finger is on it, which lifts it.
 */
@androidx.compose.runtime.Stable
class LiquidPicker internal constructor(private val scope: kotlinx.coroutines.CoroutineScope, start: Float) {
    val front = Animatable(start)
    val back = Animatable(start)
    var held by androidx.compose.runtime.mutableStateOf(false)
    var dragging by androidx.compose.runtime.mutableStateOf(false)

    fun goTo(index: Int) {
        val t = index.toFloat()
        scope.launch { front.animateTo(t, FrontSpring) }
        scope.launch { back.animateTo(t, BackSpring) }
    }

    fun follow(at: Float) {
        scope.launch { front.snapTo(at) }
        scope.launch { back.animateTo(at, BackSpring) }
    }

    /** How far it's stretched, in items. */
    val stretch: Float get() = kotlin.math.abs(front.value - back.value)
    val middle: Float get() = (front.value + back.value) / 2f
}

/** A picker that glides (and stretches) to [index] whenever it changes, unless a finger is dragging it. */
@Composable
fun rememberLiquidPicker(index: Int): LiquidPicker {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val picker = remember { LiquidPicker(scope, index.coerceAtLeast(0).toFloat()) }
    LaunchedEffect(index) {
        if (!picker.dragging && index >= 0 && picker.front.targetValue != index.toFloat()) picker.goTo(index)
    }
    return picker
}

/**
 * Lets the lens be grabbed and dragged along the row, as on iOS: a press on the chosen item lifts it,
 * a sideways drag from anywhere pulls it along under the finger (ticking as it passes each item),
 * and letting go drops it on the nearest item and picks that. Taps are left to the items themselves.
 * [slotAt] turns an x position into a (fractional) item index.
 */
@Composable
fun Modifier.liquidPick(
    picker: LiquidPicker,
    count: Int,
    current: () -> Int,
    slotAt: (x: Float, width: Float) -> Float,
    onTick: () -> Unit,
    onPick: (Int) -> Unit,
): Modifier {
    val currentNow by androidx.compose.runtime.rememberUpdatedState(current)
    val slotNow by androidx.compose.runtime.rememberUpdatedState(slotAt)
    val tickNow by androidx.compose.runtime.rememberUpdatedState(onTick)
    val pickNow by androidx.compose.runtime.rememberUpdatedState(onPick)
    return liquidPickInput(picker, count, { currentNow() }, { x, w -> slotNow(x, w) }, { tickNow() }, { pickNow(it) })
}

private fun Modifier.liquidPickInput(
    picker: LiquidPicker,
    count: Int,
    current: () -> Int,
    slotAt: (x: Float, width: Float) -> Float,
    onTick: () -> Unit,
    onPick: (Int) -> Unit,
): Modifier = this.then(
    Modifier.pointerInput(picker, count) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val cur = current()
            val w = size.width.toFloat()
            picker.held = cur >= 0 && kotlin.math.abs(slotAt(down.position.x, w) - cur) < 0.5f
            try {
                val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { ch, _ -> ch.consume() }
                if (slop != null) {
                    picker.dragging = true
                    picker.held = true
                    fun at(x: Float) = slotAt(x, w).coerceIn(0f, (count - 1).toFloat())
                    var last = cur
                    picker.follow(at(slop.position.x))
                    horizontalDrag(slop.id) { ch ->
                        val p = at(ch.position.x)
                        picker.follow(p)
                        val r = kotlin.math.round(p).toInt()
                        if (r != last) {
                            last = r
                            onTick()
                        }
                        ch.consume()
                    }
                    val end = kotlin.math.round(picker.front.value).toInt().coerceIn(0, count - 1)
                    picker.dragging = false
                    picker.goTo(end)
                    if (end != cur) onPick(end)
                }
            } finally {
                picker.held = false
                picker.dragging = false
            }
        }
    },
)
