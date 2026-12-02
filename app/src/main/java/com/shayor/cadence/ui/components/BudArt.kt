package com.shayor.cadence.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.shayor.cadence.R
import com.shayor.cadence.ui.theme.Cadence

/*
 * Earbud and case artwork for inside the app. The earbud is the very same vector drawing as
 * the app icon and launch screen (res/drawable/bud_art_*), so all three always match; the
 * lighter graphite version is used on dark themes, as on the dark launch screen.
 */

/**
 * One earbud in the icon's pose. The right bud is the left mirrored. [stemGlow] (0..1) lights
 * the stem's touch strip in the accent; [presence] (0..1) fades the bud when it's away or in
 * the case. Both only touch the graphics layer.
 */
@Composable
fun BudArt(right: Boolean, modifier: Modifier = Modifier, stemGlow: Float = 0f, presence: Float = 1f) {
    val c = Cadence.colors
    val art = painterResource(if (c.dark) R.drawable.bud_art_dark else R.drawable.bud_art_light)
    Box(
        modifier.graphicsLayer {
            if (right) scaleX = -1f
            alpha = presence.coerceIn(0f, 1f)
        },
    ) {
        Image(art, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.matchParentSize())
        if (stemGlow > 0f) {
            Image(
                painterResource(R.drawable.bud_stem_glow),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(c.accent),
                modifier = Modifier.matchParentSize().graphicsLayer { alpha = stemGlow.coerceIn(0f, 1f) },
            )
        }
    }
}

private data class CasePalette(val body: Color, val lid: Color, val seam: Color, val hi: Color, val shadow: Color, val ledOff: Color)

/** Status-light colour for a charge level: red when low, amber in the middle, green when full. */
fun chargeColor(percent: Int): Color = when {
    percent <= 20 -> Color(0xFFE5675A)
    percent <= 50 -> Color(0xFFF0B04A)
    else -> Color(0xFF5FD38A)
}

/**
 * The charging case, lid closed, in the same flat charcoal as the earbuds. Its status light
 * shows the charge ([level], 0..100) by colour and glows while [charging]; dark when unknown.
 */
@Composable
fun CaseArt(modifier: Modifier = Modifier, charging: Boolean = false, presence: Float = 1f, level: Int? = null) {
    val c = Cadence.colors
    val p = if (c.dark) {
        CasePalette(Color(0xFF4B515B), Color(0xFF565D67), Color(0xFF262A2F), Color(0xFF9AA1AB), Color(0x66000000), Color(0xFF6B727D))
    } else {
        CasePalette(Color(0xFF23262B), Color(0xFF2E333A), Color(0xFF101113), Color(0xFF5A616B), Color(0x1F000000), Color(0xFF3D424A))
    }
    val led = level?.let(::chargeColor)
    Canvas(modifier.graphicsLayer { alpha = presence.coerceIn(0f, 1f) }) {
        val u = minOf(size.width / 160f, size.height / 100f)
        withTransform({
            translate((size.width - 160f * u) / 2f, (size.height - 100f * u) / 2f)
            scale(u, u, pivot = Offset.Zero)
        }) {
            drawOval(p.shadow, topLeft = Offset(22f, 88f), size = Size(116f, 10f))
            val body = Rect(10f, 12f, 150f, 90f)
            drawRoundRect(p.body, topLeft = body.topLeft, size = body.size, cornerRadius = CornerRadius(38f))
            // Lid: a slightly lighter band above the seam.
            drawRoundRect(p.lid, topLeft = Offset(14f, 15f), size = Size(132f, 24f), cornerRadius = CornerRadius(22f))
            drawLine(p.seam, Offset(18f, 41f), Offset(142f, 41f), strokeWidth = 1.8f)
            // Highlight along the lid's top edge.
            drawLine(p.hi, Offset(40f, 19f), Offset(92f, 19f), strokeWidth = 2.2f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            // Hinge and status light.
            drawRoundRect(p.seam, topLeft = Offset(70f, 84f), size = Size(20f, 3f), cornerRadius = CornerRadius(1.5f))
            if (led != null && charging) drawCircle(led.copy(alpha = 0.3f), radius = 8f, center = Offset(80f, 60f))
            drawCircle(led ?: p.ledOff, radius = 3f, center = Offset(80f, 60f))
        }
    }
}
