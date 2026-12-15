package com.shayor.cadence.ui.icons

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Cadence's own icons, drawn rather than loaded, so each can move. They share one line: a 24-unit
 * grid, a 1.8-unit rounded stroke, and a filled accent part that appears when chosen. Becoming
 * chosen, each does one small thing of its own (the bars jump, the sliders slide, the rings close
 * in) and comes to rest exactly where it started. Nothing runs at rest.
 */
enum class Glyph { Home, Sound, Controls, Settings, Cancelling, Adaptive, Transparency, Off }

/** A quick bounce that starts and ends at 0: up, a smaller rebound, still. */
private fun bounce(t: Float): Float = if (t <= 0f || t >= 1f) 0f else sin(t * PI.toFloat() * 2.5f) * (1f - t) * (1f - t)

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

@Composable
fun GlyphIcon(glyph: Glyph, selected: Boolean, tint: Color, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    // How chosen it is, with a little overshoot so parts that slide settle like a spring.
    val on by animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 300f), label = "glyph-on")
    val pop = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(selected) {
        if (first) { first = false; return@LaunchedEffect }
        if (selected) {
            pop.snapTo(0f)
            pop.animateTo(1f, tween(720, easing = LinearEasing))
        }
    }
    val path = remember { Path() }
    // Kept as a texture, so moving with the page doesn't re-rasterize its paths every frame.
    Canvas(modifier.size(size).graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }) {
        val u = this.size.minDimension / 24f
        withTransform({ scale(u, u, Offset.Zero) }) {
            draw(glyph, on, pop.value, tint, path)
        }
    }
}

private fun DrawScope.draw(glyph: Glyph, on: Float, pop: Float, tint: Color, path: Path) {
    val line = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val b = bounce(pop)
    val fill = tint.copy(alpha = tint.alpha * on.coerceIn(0f, 1f))
    when (glyph) {
        Glyph.Home -> {
            // The house squashes on its base and springs back up.
            withTransform({ scale(1f + 0.10f * b, 1f - 0.12f * b, Offset(12f, 20.5f)) }) {
                path.rewind()
                path.moveTo(4f, 10.4f)
                path.lineTo(12f, 3.9f)
                path.lineTo(20f, 10.4f)
                path.lineTo(20f, 18.2f)
                path.quadraticTo(20f, 20.2f, 18f, 20.2f)
                path.lineTo(6f, 20.2f)
                path.quadraticTo(4f, 20.2f, 4f, 18.2f)
                path.close()
                drawPath(path, tint, style = line)
                // The door lights up when chosen.
                path.rewind()
                path.moveTo(9.8f, 20.2f)
                path.lineTo(9.8f, 15.6f)
                path.quadraticTo(9.8f, 13.6f, 12f, 13.6f)
                path.quadraticTo(14.2f, 13.6f, 14.2f, 15.6f)
                path.lineTo(14.2f, 20.2f)
                drawPath(path, fill)
                drawPath(path, tint, style = line)
            }
        }
        Glyph.Sound -> {
            // An equaliser: the bars jump to a new shape, each a beat after the last.
            val rest = floatArrayOf(2.2f, 5.2f, 8.2f, 4.6f, 2.2f)
            val lit = floatArrayOf(3.6f, 7.4f, 4.4f, 8.0f, 3.0f)
            for (i in 0..4) {
                val x = 4f + i * 4f
                val wave = sin((pop * 3f - i * 0.35f).coerceIn(0f, 3f) * PI.toFloat()) * (1f - pop) * 2.4f
                val h = (lerp(rest[i], lit[i], on) + wave).coerceIn(0.9f, 9.2f)
                drawLine(tint, Offset(x, 12f - h), Offset(x, 12f + h), strokeWidth = 2.1f, cap = StrokeCap.Round)
            }
        }
        Glyph.Controls -> {
            // A tap: a dot, a ring, and two arcs of ripple that spread out once and come back.
            val r = lerp(2.3f, 3.1f, on) + 0.6f * b
            drawCircle(tint, r, Offset(12f, 12f))
            drawCircle(tint, 6.2f + 1.0f * b, Offset(12f, 12f), style = line)
            val out = 9.6f + 2.2f * b
            val arc = Size(out * 2, out * 2)
            val tl = Offset(12f - out, 12f - out)
            drawArc(tint.copy(alpha = tint.alpha * (0.5f + 0.5f * on)), 200f, 50f, false, tl, arc, style = line)
            drawArc(tint.copy(alpha = tint.alpha * (0.5f + 0.5f * on)), -70f, 50f, false, tl, arc, style = line)
            drawArc(tint.copy(alpha = tint.alpha * 0.5f * on), 110f, 50f, false, tl, arc, style = line)
            drawArc(tint.copy(alpha = tint.alpha * 0.5f * on), 20f, 50f, false, tl, arc, style = line)
        }
        Glyph.Settings -> {
            // Three sliders whose knobs slide to new places when chosen.
            val ys = floatArrayOf(6.5f, 12f, 17.5f)
            val rest = floatArrayOf(15f, 8f, 13.5f)
            val lit = floatArrayOf(8.5f, 15.5f, 10f)
            for (i in 0..2) {
                val y = ys[i]
                val x = lerp(rest[i], lit[i], on)
                val gap = 2.3f + 1.4f
                if (x - gap > 3.5f) drawLine(tint, Offset(3.5f, y), Offset(x - gap, y), strokeWidth = 1.8f, cap = StrokeCap.Round)
                if (x + gap < 20.5f) drawLine(tint, Offset(x + gap, y), Offset(20.5f, y), strokeWidth = 1.8f, cap = StrokeCap.Round)
                drawCircle(fill, 2.3f, Offset(x, y))
                drawCircle(tint, 2.3f, Offset(x, y), style = line)
            }
        }
        Glyph.Cancelling -> {
            // Sealed: a solid core in two closed rings that draw in tight when it's chosen.
            drawCircle(tint, 3.1f + 0.4f * on, Offset(12f, 12f))
            drawCircle(tint, 6.6f * (1f + 0.16f * b), Offset(12f, 12f), style = line)
            drawCircle(tint.copy(alpha = tint.alpha * 0.5f), 10f * (1f + 0.12f * b), Offset(12f, 12f), style = line)
        }
        Glyph.Adaptive -> {
            // Adjusting: a core in a ring of four arcs that turn a quarter and settle.
            drawCircle(tint, 3.1f + 0.4f * on, Offset(12f, 12f))
            val turn = if (pop >= 1f) 0f else 90f * (1f - (1f - pop) * (1f - pop) * (1f - pop))
            for (k in 0..3) {
                drawArc(tint, -80f + k * 90f + turn, 60f, false, Offset(4.5f, 4.5f), Size(15f, 15f), style = line)
            }
            // A small spark at the corner, brighter when chosen.
            val s = 1.6f * (0.6f + 0.4f * on) * (1f + 0.5f * b)
            drawLine(tint, Offset(20f, 4f - s), Offset(20f, 4f + s), strokeWidth = 1.5f, cap = StrokeCap.Round)
            drawLine(tint, Offset(20f - s, 4f), Offset(20f + s, 4f), strokeWidth = 1.5f, cap = StrokeCap.Round)
        }
        Glyph.Transparency -> {
            // Open: a hollow core with sound passing in from both sides.
            drawCircle(fill, 3.2f, Offset(12f, 12f))
            drawCircle(tint, 3.2f, Offset(12f, 12f), style = line)
            for (r in floatArrayOf(7f, 10.4f)) {
                val rr = r - 1.4f * b
                val tl = Offset(12f - rr, 12f - rr)
                val box = Size(rr * 2, rr * 2)
                val a = if (r > 8f) 0.5f else 1f
                drawArc(tint.copy(alpha = tint.alpha * a), 145f, 70f, false, tl, box, style = line)
                drawArc(tint.copy(alpha = tint.alpha * a), -35f, 70f, false, tl, box, style = line)
            }
        }
        Glyph.Off -> {
            // A ring with a slash that draws itself in when chosen.
            drawCircle(tint, 7.6f, Offset(12f, 12f), style = line)
            val k = if (pop >= 1f) 1f else (1f - (1f - pop) * (1f - pop) * (1f - pop))
            val from = Offset(6.6f, 17.4f)
            val to = Offset(17.4f, 6.6f)
            drawLine(tint, from, from + (to - from) * k, strokeWidth = 1.8f, cap = StrokeCap.Round)
            drawCircle(fill, 2.0f * on, Offset(12f, 12f))
        }
    }
}
