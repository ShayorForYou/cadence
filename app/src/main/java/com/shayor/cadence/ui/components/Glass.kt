package com.shayor.cadence.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shayor.cadence.ui.theme.Cadence
import com.shayor.cadence.ui.theme.CadenceColors
import kotlin.math.abs

/*
 * The glass language, built for zero ongoing cost: every surface is plain fills, gradients and a
 * border, drawn only when its content changes. Nothing here animates by itself or blurs live;
 * motion happens only on entrance and touch (see reveal(), pressScale() and drawLens()).
 */

val CardShape = RoundedCornerShape(26.dp)

/** Bright along the top-left edge, gone across the middle, a hint again at the bottom right. */
private fun rimBrush(c: CadenceColors) = Brush.linearGradient(
    0f to c.rim,
    0.4f to Color.Transparent,
    0.75f to Color.Transparent,
    1f to c.rimLow,
    start = Offset.Zero,
    end = Offset.Infinite,
)

/** A glass surface in [shape]: optional soft shadow, translucent [fill], corner sheen and light rim. */
@Composable
fun Modifier.glass(
    shape: Shape = CardShape,
    fill: Color = Cadence.colors.glass,
    elevation: Dp = 0.dp,
    sheen: Boolean = true,
): Modifier {
    val c = Cadence.colors
    val sheenColor = c.sheen
    return this
        .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape, clip = false, ambientColor = c.shadow, spotColor = c.shadow) else Modifier)
        .clip(shape)
        .background(fill)
        .then(
            if (sheen) {
                Modifier.drawWithCache {
                    val brush = Brush.radialGradient(
                        listOf(sheenColor, Color.Transparent),
                        center = Offset(size.width * 0.15f, 0f),
                        radius = size.maxDimension * 0.7f,
                    )
                    onDrawBehind { drawRect(brush) }
                }
            } else Modifier,
        )
        .border(1.dp, rimBrush(c), shape)
}

/** A small raised glass disc, for icon buttons and badges. */
@Composable
fun Modifier.glassChip(shape: Shape = CircleShape): Modifier = glass(shape, fill = Cadence.colors.glassStrong)

/**
 * The prominent fill for primary actions: the accent with a light top edge, like tinted glass
 * catching the light.
 */
@Composable
fun Modifier.accentFill(shape: Shape): Modifier {
    val c = Cadence.colors
    return this
        .clip(shape)
        .background(c.accent)
        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.20f), Color.Transparent, Color.Black.copy(alpha = 0.05f))))
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.40f), Color.Transparent)), shape)
}

/**
 * The light behind the glass: the background with two soft glows tinted from the accent. Static,
 * and its brushes are built once per size, so it costs the same as a plain background.
 */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier) {
    val c = Cadence.colors
    Box(
        modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val c1 = Offset(w * 0.15f, h * 0.08f)
                val r1 = w * 1.0f
                val c2 = Offset(w * 0.95f, h * 0.55f)
                val r2 = w * 0.9f
                val g1 = Brush.radialGradient(listOf(c.glow1, c.glow1.copy(alpha = 0f)), center = c1, radius = r1)
                val g2 = Brush.radialGradient(listOf(c.glow2, c.glow2.copy(alpha = 0f)), center = c2, radius = r2)
                onDrawBehind {
                    drawRect(c.background)
                    drawCircle(g1, r1, c1)
                    drawCircle(g2, r2, c2)
                }
            },
    )
}

/**
 * The liquid lens marking the chosen item in segmented controls and the tab bar. While it moves it
 * stretches along its path (from [velocity], items per second) and settles back as it lands. It's
 * drawn from an Animatable read in the draw phase, so a move costs a redraw per frame and nothing
 * once it rests.
 */
fun DrawScope.drawLens(c: CadenceColors, slot: Rect, velocity: Float, alpha: Float = 1f, corner: Float = slot.height / 2f) {
    if (alpha <= 0f) return
    val squeeze = (abs(velocity) / 14f).coerceAtMost(0.16f)
    val w = slot.width * (1f + squeeze)
    val h = slot.height * (1f - squeeze * 0.45f)
    val topLeft = Offset(slot.center.x - w / 2f, slot.center.y - h / 2f)
    val size = Size(w, h)
    val r = CornerRadius(corner.coerceAtMost(h / 2f))
    drawRoundRect(c.lens, topLeft, size, r, alpha = alpha)
    drawRoundRect(
        Brush.verticalGradient(listOf(c.rim, Color.Transparent, c.rimLow), startY = topLeft.y, endY = topLeft.y + h),
        topLeft, size, r,
        alpha = alpha,
        style = Stroke(1.dp.toPx()),
    )
}

/** Paints a soft outline-only glass row highlight, for rows that lift when chosen. */
fun DrawScope.drawRaised(c: CadenceColors, alpha: Float, corner: Float) {
    if (alpha <= 0f) return
    val r = CornerRadius(corner)
    drawRoundRect(c.glassStrong, cornerRadius = r, alpha = alpha)
    drawRoundRect(Brush.verticalGradient(listOf(c.rim, Color.Transparent)), cornerRadius = r, alpha = alpha, style = Stroke(1.dp.toPx()))
}
