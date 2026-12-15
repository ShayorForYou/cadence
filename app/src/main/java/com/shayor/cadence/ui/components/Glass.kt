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

val CardShape = RoundedCornerShape(28.dp)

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
    // A sheet of glass with light falling across it from one corner: a touch clearer in the middle.
    val sheet = Brush.linearGradient(
        0f to fill,
        0.55f to fill.copy(alpha = fill.alpha * 0.86f),
        1f to fill.copy(alpha = fill.alpha * 0.94f),
        start = Offset.Zero,
        end = Offset.Infinite,
    )
    return this
        .then(if (elevation > 0.dp) Modifier.shadow(elevation, shape, clip = false, ambientColor = c.shadow, spotColor = c.shadow) else Modifier)
        .clip(shape)
        .background(sheet)
        .then(
            if (sheen) {
                Modifier.drawWithCache {
                    val brush = Brush.radialGradient(
                        listOf(sheenColor, Color.Transparent),
                        center = Offset(size.width * 0.15f, 0f),
                        radius = size.maxDimension * 0.7f,
                    )
                    // The far corner catches a little light too, as a thick pane does.
                    val far = Brush.radialGradient(
                        listOf(sheenColor.copy(alpha = sheenColor.alpha * 0.5f), Color.Transparent),
                        center = Offset(size.width, size.height),
                        radius = size.maxDimension * 0.45f,
                    )
                    onDrawBehind {
                        drawRect(brush)
                        drawRect(far)
                    }
                }
            } else Modifier,
        )
        .border(1.dp, glassEdge(c), shape)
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
 * The light behind the glass: the background with three soft glows tinted from the accent. Static
 * at rest; when [phase] changes (a new tab) the glows drift slowly to new places, so the glass above
 * them catches different light on every page. Its brushes are built per frame only while it drifts.
 */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier, phase: Int = 0) {
    val c = Cadence.colors
    val drift = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(phase.toFloat()) }
    androidx.compose.runtime.LaunchedEffect(phase) {
        // Ends once the glows move less than a pixel a frame, rather than creeping on for a second more.
        drift.animateTo(phase.toFloat(), androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 18f, visibilityThreshold = 0.03f))
    }
    Box(
        modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val p = drift.value
                val c1 = Offset(w * (0.15f + 0.55f * wave(p, 0f)), h * (0.06f + 0.10f * wave(p, 1.3f)))
                val r1 = w * 1.0f
                val c2 = Offset(w * (0.95f - 0.6f * wave(p, 2.1f)), h * (0.50f + 0.12f * wave(p, 0.7f)))
                val r2 = w * 0.9f
                val c3 = Offset(w * (0.20f + 0.5f * wave(p, 3.4f)), h * (0.98f - 0.10f * wave(p, 2.6f)))
                val r3 = w * 0.75f
                val g1 = Brush.radialGradient(listOf(c.glow1, c.glow1.copy(alpha = 0f)), center = c1, radius = r1)
                val g2 = Brush.radialGradient(listOf(c.glow2, c.glow2.copy(alpha = 0f)), center = c2, radius = r2)
                val g3 = Brush.radialGradient(listOf(c.glow1.copy(alpha = c.glow1.alpha * 0.7f), Color.Transparent), center = c3, radius = r3)
                onDrawBehind {
                    drawRect(c.background)
                    drawCircle(g1, r1, c1)
                    drawCircle(g2, r2, c2)
                    drawCircle(g3, r3, c3)
                }
            },
    )
}

/** 0..1 along a gentle loop for phase [p], offset by [shift], so each page gets its own arrangement. */
private fun wave(p: Float, shift: Float): Float = (kotlin.math.sin(p * 1.7f + shift) + 1f) / 2f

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
