package com.shayor.cadence.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import com.shayor.cadence.ui.theme.Cadence

/*
 * Earbud and case artwork, as pearl glass. The earbud outline is the very same one as the app
 * icon, splash and notification art (res/drawable/bud_art_*, built from the same path data), so
 * they always match.
 *
 * Everything is one draw pass over paths parsed once. The only motion: a glint that runs across
 * the glass when the art appears (and when an earbud comes back), the case's lid lifting on a
 * spring, and, only while charging, the case's status light breathing. At rest nothing animates.
 */

// The earbud, left, ear tip pointing right, in a 100 x 140 box.
private const val BodyData = "M34,112 L29.5,80 C29,76 26,73 22,69 C15,62 13,52 14,44 C16,26 31,14 49,14 " +
    "C66,14 79,25 81,40 C83,54 74,66 62,72 C55,75.5 51,78 50.5,84 L54,112 A10,10 0 0 1 34,112 Z"
private const val TipData = "M83,27 C93,27 100,36 100,46 C100,56 93,65 83,65 C79,65 77,58 77,46 C77,34 79,27 83,27 Z"
private const val StripData = "M33.4,88 A3,3 0 0 1 39.4,87.6 L40.8,103 A3,3 0 0 1 34.8,103.4 Z"
private const val SpecData = "M24,40 C25,28 34,20 46,19 C38,23 31,31 29,42 C28,46 24,45 24,40 Z"

private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

private object BudPaths {
    val body = parse(BodyData)
    val tip = parse(TipData)
    val strip = parse(StripData)
    val spec = parse(SpecData)
    val tipGloss = parse("M86,30.5 C93,31.5 97.5,38 98,45 C95,39.5 91,35.5 86,34 Z")
    val tipFlare = parse("M85,30 C81,36 80.5,56 85,62")
}

/** The glass's colours for the current theme. */
private class GlassInk(dark: Boolean, accent: Color) {
    val top = Color.White
    val mid = if (dark) Color(0xFFE9EDF2) else Color(0xFFF1F3F6)
    val low = if (dark) Color(0xFFA9B2BE) else Color(0xFFB9C1CC)
    val depth = Color(0xFF384050).copy(alpha = if (dark) 0.28f else 0.22f)
    val rimHi = Color.White
    val rimLow = Color.White.copy(alpha = 0.25f)
    /** A dark hairline outside the rim, so the pearl holds its edge on light cards. */
    val outline = if (dark) Color.Transparent else Color.Black.copy(alpha = 0.16f)
    val shadow = Color.Black.copy(alpha = if (dark) 0.42f else 0.2f)
    /** Light bent through the glass picks up a trace of the accent. */
    val caustic = lerp(Color.White, accent, 0.28f)
    val tipHi = Color(0xFFA3ABB6)
    val tipMid = Color(0xFF6A727D)
    val tipLo = Color(0xFF3A4048)
    val mic = Color(0xFF2C3036)
}

/**
 * Runs the glint across once when the art first shows, and again whenever [key] turns true
 * (an earbud put back in, say). Its progress, 0..1, is read only in the draw pass.
 */
@Composable
private fun rememberGlint(key: Boolean, delayMs: Int = 120): Animatable<Float, *> {
    val glint = remember { Animatable(0f) }
    LaunchedEffect(key) {
        if (!key) return@LaunchedEffect
        glint.snapTo(0f)
        glint.animateTo(1f, tween(950, delayMillis = delayMs, easing = FastOutSlowInEasing))
    }
    return glint
}

/** A soft diagonal band of light across [w] x [h] at progress [p] (0..1); nothing at either end. */
private fun DrawScope.glintBand(p: Float, w: Float, h: Float, strength: Float = 0.75f) {
    if (p <= 0f || p >= 1f) return
    val x = -w * 0.6f + (w * 2.2f) * p
    val band = w * 0.32f
    val fade = (1f - (2f * p - 1f) * (2f * p - 1f)) * strength
    drawRect(
        Brush.linearGradient(
            0f to Color.Transparent, 0.5f to Color.White.copy(alpha = fade), 1f to Color.Transparent,
            start = Offset(x - band, 0f), end = Offset(x + band * 0.4f, -h * 0.25f),
        ),
        size = Size(w, h),
    )
}

/**
 * One earbud in the icon's pose, in pearl glass. The right bud is the left mirrored.
 * [stemGlow] (0..1) lights the stem's touch strip in the accent; [presence] (0..1) fades the bud
 * when it's away or in the case. Both reach only the draw pass.
 */
@Composable
fun BudArt(right: Boolean, modifier: Modifier = Modifier, stemGlow: Float = 0f, presence: Float = 1f) {
    val c = Cadence.colors
    val shown by animateFloatAsState(presence.coerceIn(0f, 1f), spring(stiffness = 300f), label = "bud-presence")
    val glint = rememberGlint(presence >= 0.9f, delayMs = if (right) 200 else 120)
    val glow = stemGlow.coerceIn(0f, 1f)
    Spacer(
        modifier
            .graphicsLayer {
                if (right) scaleX = -1f
                alpha = shown
                // Kept as a texture: the art is a dozen anti-aliased paths, which the GPU would
                // otherwise rasterize afresh whenever a scroll or an entrance moves them a subpixel.
                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
            }
            .drawWithCache {
                val u = minOf(size.width / 100f, size.height / 140f)
                val dx = (size.width - 100f * u) / 2f
                val dy = (size.height - 140f * u) / 2f
                val ink = GlassInk(c.dark, c.accent)
                val p = BudPaths
                val bodyFill = Brush.linearGradient(
                    0f to ink.top, 0.45f to ink.mid, 1f to ink.low,
                    start = Offset(18f, 16f), end = Offset(66f, 122f),
                )
                val depth = Brush.radialGradient(
                    0f to Color.Transparent, 0.7f to Color.Transparent, 1f to ink.depth,
                    center = Offset(36f, 40f), radius = 100f,
                )
                val caustic = Brush.linearGradient(
                    0f to Color.Transparent, 0.55f to Color.Transparent, 1f to ink.caustic.copy(alpha = 0.9f),
                    start = Offset(20f, 20f), end = Offset(66f, 118f),
                )
                val rim = Brush.linearGradient(
                    0f to ink.rimHi, 0.5f to ink.rimLow, 1f to ink.rimHi.copy(alpha = 0.6f),
                    start = Offset(14f, 14f), end = Offset(56f, 124f),
                )
                val tipFill = Brush.linearGradient(0f to ink.tipHi, 0.55f to ink.tipMid, 1f to ink.tipLo, start = Offset(84f, 27f), end = Offset(92f, 65f))
                val spec = Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.9f), Color.Transparent), start = Offset(26f, 22f), end = Offset(34f, 44f),
                )
                val shadow = Brush.radialGradient(listOf(ink.shadow, Color.Transparent), center = Offset(44f, 124f), radius = 28f)
                val strip = Brush.linearGradient(
                    listOf(Color.Black.copy(alpha = 0.19f), Color.Black.copy(alpha = 0.07f)), start = Offset(34f, 88f), end = Offset(41f, 104f),
                )
                onDrawBehind {
                    withTransform({
                        translate(dx, dy)
                        scale(u, u, pivot = Offset.Zero)
                    }) {
                        scale(1f, 0.18f, pivot = Offset(44f, 124f)) { drawCircle(shadow, radius = 28f, center = Offset(44f, 124f)) }
                        // Ear tip: a soft silicone dome, smokier than the glass, flaring from its stem.
                        drawPath(p.tip, tipFill)
                        drawPath(p.tipFlare, Color.Black.copy(alpha = 0.25f), style = Stroke(1.2f, cap = StrokeCap.Round))
                        drawPath(p.tipGloss, Color.White.copy(alpha = 0.4f))
                        drawPath(p.tip, Color.White.copy(alpha = 0.2f), style = Stroke(0.8f))
                        // The body, and what the light does inside it.
                        drawPath(p.body, ink.outline, style = Stroke(2.4f))
                        drawPath(p.body, bodyFill)
                        clipPath(p.body) {
                            drawRect(depth, size = Size(100f, 140f))
                            translate(-2.2f, -2.4f) { drawPath(p.body, caustic, style = Stroke(3.2f)) }
                            glintBand(glint.value, 100f, 140f)
                        }
                        drawPath(p.body, rim, style = Stroke(1.4f))
                        drawPath(p.spec, spec)
                        // Touch strip, lit when asked, and the mic.
                        drawPath(p.strip, strip)
                        if (glow > 0f) {
                            drawPath(p.strip, c.accent.copy(alpha = 0.3f * glow), style = Stroke(5f * glow))
                            drawPath(p.strip, c.accent.copy(alpha = glow))
                        }
                        drawLine(Color.White.copy(alpha = 0.5f), Offset(35.2f, 90.5f), Offset(36.9f, 101f), 0.8f, StrokeCap.Round)
                        drawCircle(ink.mic, 2.2f, Offset(44f, 108f))
                    }
                }
            },
    )
}

/** Status-light colour for a charge level: red when low, amber in the middle, green when full. */
fun chargeColor(percent: Int): Color = when {
    percent <= 20 -> Color(0xFFE5675A)
    percent <= 50 -> Color(0xFFF0B04A)
    else -> Color(0xFF5FD38A)
}

/**
 * The charging case, in the same pearl glass as the earbuds.
 * Its status light shows the charge ([level], 0..100) by colour and breathes while [charging];
 * dark when unknown. When [open], the lid lifts on a spring to show the earbuds in their wells.
 */
@Composable
fun CaseArt(modifier: Modifier = Modifier, charging: Boolean = false, presence: Float = 1f, level: Int? = null, open: Boolean = false) {
    val c = Cadence.colors
    val led = level?.let(::chargeColor)
    val glint = rememberGlint(true, delayMs = 260)
    val lid = remember { Animatable(if (open) 1f else 0f) }
    LaunchedEffect(open) { lid.animateTo(if (open) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 220f)) }
    val breath = if (charging && led != null) {
        rememberInfiniteTransition(label = "case-led").animateFloat(
            0.35f, 1f, infiniteRepeatable(tween(1_400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "case-led-t",
        )
    } else null
    Spacer(
        modifier
            .graphicsLayer {
                alpha = presence.coerceIn(0f, 1f)
                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen // as BudArt
            }
            .drawWithCache {
                val u = minOf(size.width / 160f, size.height / 100f)
                val dx = (size.width - 160f * u) / 2f
                val dy = (size.height - 100f * u) / 2f
                val ink = GlassInk(c.dark, c.accent)
                val seam = 42f
                val shell = Path().apply { addRoundRect(RoundRect(10f, 12f, 150f, 90f, CornerRadius(36f, 36f))) }
                val fill = Brush.linearGradient(
                    0f to ink.top, 0.5f to ink.mid, 1f to ink.low,
                    start = Offset(20f, 10f), end = Offset(110f, 100f),
                )
                val depth = Brush.radialGradient(
                    0f to Color.Transparent, 0.6f to Color.Transparent, 1f to ink.depth,
                    center = Offset(56f, 30f), radius = 130f,
                )
                val caustic = Brush.linearGradient(
                    0f to Color.Transparent, 0.6f to Color.Transparent, 1f to ink.caustic.copy(alpha = 0.9f),
                    start = Offset(30f, 10f), end = Offset(130f, 92f),
                )
                val rim = Brush.linearGradient(
                    0f to ink.rimHi, 0.5f to ink.rimLow, 1f to ink.rimHi.copy(alpha = 0.6f),
                    start = Offset(10f, 12f), end = Offset(150f, 90f),
                )
                val shadow = Brush.radialGradient(listOf(ink.shadow, Color.Transparent), center = Offset(80f, 93f), radius = 66f)
                val well = Brush.verticalGradient(listOf(Color(0xFF15171A), Color(0xFF30353C)), startY = 30f, endY = seam)
                val lidSpec = parse("M19,44 C19,28 30,18 50,16.5 C38,21 29,30 26,44 C25,48 19,48 19,44 Z")
                val spec = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.9f), Color.Transparent), start = Offset(24f, 20f), end = Offset(30f, 46f))
                onDrawBehind {
                    withTransform({
                        translate(dx, dy)
                        scale(u, u, pivot = Offset.Zero)
                    }) {
                        val open01 = lid.value
                        scale(1f, 0.1f, pivot = Offset(80f, 93f)) { drawCircle(shadow, radius = 66f, center = Offset(80f, 93f)) }
                        drawPath(shell, ink.outline, style = Stroke(2.4f))

                        // The base, below the seam.
                        clipRect(0f, seam, 160f, 100f) { glassShell(shell, fill, depth, caustic, glint.value) }

                        // Opened: the lid rises straight up, and in the gap the dark tray shows the
                        // pearl tops of the earbuds resting in their wells.
                        val gap = 11f * open01
                        if (open01 > 0.01f) {
                            clipRect(0f, seam - gap, 160f, seam + 0.5f) {
                                drawPath(shell, well)
                                for (x in listOf(57f, 103f)) {
                                    val top = seam - 1f - 4.5f * open01
                                    drawOval(
                                        Brush.verticalGradient(listOf(Color.White, ink.low), startY = top, endY = top + 8f),
                                        Offset(x - 11f, top), Size(22f, 8f),
                                    )
                                }
                            }
                            // The base's lit rim along the opening.
                            drawLine(Color.White.copy(alpha = 0.7f * open01), Offset(16f, seam + 0.6f), Offset(144f, seam + 0.6f), 1f)
                        }

                        // The lid.
                        translate(top = -gap) {
                            clipRect(0f, 0f, 160f, seam) { glassShell(shell, fill, depth, caustic, glint.value) }
                            // The same curved highlight the earbuds carry, on the lid's shoulder.
                            drawPath(lidSpec, spec)
                            drawLine(Color.White.copy(alpha = 0.55f), Offset(60f, 15.5f), Offset(118f, 15.5f), 1.4f, StrokeCap.Round)
                            // Its underside edge, catching a little shadow.
                            if (open01 > 0.01f) drawLine(Color.Black.copy(alpha = 0.25f * open01), Offset(16f, seam - 0.6f), Offset(144f, seam - 0.6f), 1.2f)
                        }
                        // The seam, fading as the lid comes up, and the hinge at the foot.
                        if (open01 < 0.5f) {
                            val k = 1f - 2f * open01
                            drawLine(Color.Black.copy(alpha = 0.22f * k), Offset(12f, seam), Offset(148f, seam), 1.4f)
                            drawLine(Color.White.copy(alpha = 0.5f * k), Offset(14f, seam + 1.4f), Offset(146f, seam + 1.4f), 0.8f)
                        }
                        drawRoundRect(Color.Black.copy(alpha = 0.18f), Offset(70f, 84f), Size(20f, 2.6f), CornerRadius(1.3f))
                        // Status light.
                        val ledAt = Offset(80f, 63f)
                        if (led != null) {
                            val b = breath?.value ?: 0f
                            if (b > 0f) drawCircle(Brush.radialGradient(listOf(led.copy(alpha = 0.55f * b), Color.Transparent), ledAt, 11f), 11f, ledAt)
                            drawCircle(led, 3f, ledAt)
                            drawCircle(Color.White.copy(alpha = 0.7f), 1f, ledAt + Offset(-0.9f, -0.9f))
                        } else {
                            drawCircle(Color.Black.copy(alpha = 0.25f), 3f, ledAt)
                        }
                        drawPath(shell, rim, style = Stroke(1.4f))
                    }
                }
            },
    )
}

/** Fill a glass shape: the pearl body, its depth, light gathered along the far edge, and a glint. */
private fun DrawScope.glassShell(shape: Path, fill: Brush, depth: Brush, caustic: Brush, glint: Float) {
    drawPath(shape, fill)
    clipPath(shape) {
        drawRect(depth, size = Size(160f, 100f))
        translate(-2.2f, -2.4f) { drawPath(shape, caustic, style = Stroke(3.2f)) }
        glintBand(glint, 160f, 100f, 0.6f)
    }
}
