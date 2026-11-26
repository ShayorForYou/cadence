package com.shayor.buddy.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import com.shayor.buddy.ui.theme.LocalPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val TAU = (2 * PI).toFloat()

// Integer frequencies so every path closes seamlessly when the 26 s clock wraps.
private val DriftX = intArrayOf(1, -1, 2, -2)
private val DriftY = intArrayOf(1, 2, -1, 1)

/**
 * A living aurora: four soft colour fields drift on slow closed paths behind the content and fade
 * into the base colour lower down, so cards stay legible. Brushes are unit-sized and rebuilt only
 * when the palette changes; each frame just moves and scales them.
 */
@Composable
fun AmbientBackground(glow: State<Float>, breath: State<Float>, modifier: Modifier = Modifier) {
    val palette = rememberUpdatedState(LocalPalette.current)
    val drift = rememberLoopClock(active = true, periodMillis = 26_000)
    Spacer(
        modifier.fillMaxSize().drawWithCache {
            val p = palette.value // read here: palette changes rebuild the cache, frames don't
            val blobs = p.blobs.map { c ->
                Brush.radialGradient(
                    0f to c.copy(alpha = 0.62f),
                    0.45f to c.copy(alpha = 0.22f),
                    1f to Color.Transparent,
                    center = Offset.Zero,
                    radius = 1f,
                )
            }
            val fade = Brush.verticalGradient(
                0f to Color.Transparent,
                0.38f to p.base.copy(alpha = 0.35f),
                0.72f to p.base.copy(alpha = 0.92f),
                1f to p.base,
                startY = 0f,
                endY = size.height,
            )
            onDrawBehind {
                drawRect(p.base)
                val t = drift.value * TAU
                val b = 0.5f + 0.5f * sin(breath.value * TAU)
                val strength = (0.5f + 0.5f * glow.value) * (0.9f + 0.1f * b)
                val w = size.width
                val h = size.height
                val m = size.maxDimension
                for (i in blobs.indices) {
                    val phase = i * 1.9f
                    val cx = w * (0.5f + 0.42f * sin(DriftX[i] * t + phase))
                    val cy = h * (0.17f + 0.13f * cos(DriftY[i] * t + phase * 1.3f))
                    val r = m * (0.4f + 0.05f * sin(t + i))
                    withTransform({
                        translate(cx, cy)
                        scale(r, r, pivot = Offset.Zero)
                    }) {
                        drawCircle(blobs[i], radius = 1f, center = Offset.Zero, alpha = strength)
                    }
                }
                drawRect(fade)
            }
        },
    )
}

/**
 * Two ceramic earbuds drawn in code, haloed in the palette's accent. While [lifted] they rise apart
 * and float gently out of phase; otherwise they settle close together. Animation is draw-phase only.
 */
@Composable
fun EarbudsArt(lifted: Boolean, breath: State<Float>, modifier: Modifier = Modifier) {
    val palette = rememberUpdatedState(LocalPalette.current)
    val lift = animateFloatAsState(
        targetValue = if (lifted) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessVeryLow),
        label = "lift",
    )
    Spacer(
        modifier.drawWithCache {
            val p = palette.value
            val bud = BudArt(p.accent, p.accent2)
            val halo = Brush.radialGradient(
                listOf(p.accent.copy(alpha = 0.42f), p.accent2.copy(alpha = 0.12f), Color.Transparent),
                center = Offset.Zero,
                radius = 1f,
            )
            onDrawBehind {
                val l = lift.value
                val ph = breath.value * TAU
                val unit = min(size.height / 250f, size.width / 300f)
                val cx = size.width / 2f
                val cy = size.height * 0.44f
                val floor = cy + 104f * unit

                // Accent halo that swells as the buds lift and breathes with them.
                val haloR = (120f + 30f * l + 8f * sin(ph) * l) * unit
                withTransform({
                    translate(cx, cy + 10f * unit)
                    scale(haloR * 1.25f, haloR, pivot = Offset.Zero)
                }) {
                    drawCircle(halo, radius = 1f, center = Offset.Zero, alpha = 0.55f + 0.45f * l)
                }

                val sep = (50f + 20f * l) * unit
                val amp = 7f * unit * l
                val rise = 12f * unit * l
                val yL = sin(ph) * amp - rise
                val yR = sin(ph + 2.2f) * amp - rise
                val rotL = 12f + 4f * l + sin(ph + 1f) * 1.8f * l
                val rotR = -(12f + 4f * l + sin(ph + 3f) * 1.8f * l)

                drawFloorShadow(bud, Offset(cx - sep, floor), unit, yL)
                drawFloorShadow(bud, Offset(cx + sep, floor), unit, yR)
                drawBud(bud, Offset(cx - sep, cy + yL), unit, rotL, mirror = false)
                drawBud(bud, Offset(cx + sep, cy + yR), unit, rotR, mirror = true)
            }
        },
    )
}

/** Geometry and brushes for one earbud in a 120x200 unit box (pivot at 60,100). Built once per palette. */
private class BudArt(accent: Color, accent2: Color) {
    val stemPath = Path().apply { addRoundRect(RoundRect(40f, 78f, 66f, 192f, CornerRadius(13f))) }

    val tipBrush = Brush.radialGradient(
        listOf(Color(0xFF55545E), Color(0xFF2A2932), Color(0xFF17161C)),
        center = Offset(86f, 42f),
        radius = 24f,
    )
    val stemBrush = Brush.horizontalGradient(
        listOf(Color(0xFFC9C8D0), Color(0xFFF8F8FA), Color(0xFFE4E3E9), Color(0xFFA6A5AE)),
        startX = 40f,
        endX = 66f,
    )
    val bandBrush = Brush.horizontalGradient(listOf(accent, accent2, accent), startX = 40f, endX = 66f)
    val bodyBrush = Brush.linearGradient(
        listOf(Color(0xFFFDFDFE), Color(0xFFE6E5EC), Color(0xFFADACB6)),
        start = Offset(26f, 24f),
        end = Offset(96f, 104f),
    )
    val sheen = Brush.radialGradient(
        listOf(Color.White.copy(alpha = 0.9f), Color.White.copy(alpha = 0f)),
        center = Offset(47f, 47f),
        radius = 21f,
    )
    val rim = accent.copy(alpha = 0.45f)
    val rimStroke = Stroke(width = 1.4f)
    val shadowBrush = Brush.radialGradient(
        listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
        center = Offset.Zero,
        radius = 1f,
    )
}

private fun DrawScope.drawBud(art: BudArt, center: Offset, unit: Float, rotation: Float, mirror: Boolean) {
    withTransform({
        translate(center.x, center.y)
        rotate(rotation, pivot = Offset.Zero)
        scale(if (mirror) -unit else unit, unit, pivot = Offset.Zero)
        translate(-60f, -100f)
    }) {
        drawOval(art.tipBrush, topLeft = Offset(70f, 26f), size = Size(34f, 36f))
        drawRoundRect(art.stemBrush, topLeft = Offset(40f, 78f), size = Size(26f, 114f), cornerRadius = CornerRadius(13f))
        clipPath(art.stemPath) {
            drawRect(art.bandBrush, topLeft = Offset(40f, 176f), size = Size(26f, 16f))
        }
        drawCircle(art.bodyBrush, radius = 40f, center = Offset(58f, 62f))
        drawCircle(art.sheen, radius = 21f, center = Offset(47f, 47f))
        drawRoundRect(
            Color(0xFF2A2932).copy(alpha = 0.5f),
            topLeft = Offset(32f, 62f),
            size = Size(7f, 14f),
            cornerRadius = CornerRadius(3.5f),
        )
        drawCircle(art.rim, radius = 40f, center = Offset(58f, 62f), style = art.rimStroke)
    }
}

private fun DrawScope.drawFloorShadow(art: BudArt, at: Offset, unit: Float, heightOffset: Float) {
    val k = (1f + heightOffset / (40f * unit)).coerceIn(0.55f, 1.1f)
    withTransform({
        translate(at.x, at.y)
        scale(36f * unit * k, 7f * unit * k, pivot = Offset.Zero)
    }) {
        drawCircle(art.shadowBrush, radius = 1f, center = Offset.Zero, alpha = 0.35f + 0.4f * k)
    }
}
