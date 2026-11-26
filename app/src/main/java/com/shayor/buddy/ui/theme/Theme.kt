package com.shayor.buddy.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** A colour mood: a deep base, four drifting aurora fields, and a two-stop accent gradient. */
@Immutable
data class Palette(
    val name: String,
    val base: Color,
    val blobs: List<Color>,
    val accent: Color,
    val accent2: Color,
    val onAccent: Color,
) {
    val brush: Brush = Brush.horizontalGradient(listOf(accent, accent2))
}

object Palettes {
    val Aurora = Palette(
        name = "Aurora",
        base = Color(0xFF0A0918),
        blobs = listOf(Color(0xFF6A4BFF), Color(0xFF19C3D6), Color(0xFFC94BFF), Color(0xFF2E5BFF)),
        accent = Color(0xFFA493FF),
        accent2 = Color(0xFF52E3EA),
        onAccent = Color(0xFF0A0918),
    )
    val Sunset = Palette(
        name = "Sunset",
        base = Color(0xFF15090F),
        blobs = listOf(Color(0xFFFF6A5C), Color(0xFFFFAE5C), Color(0xFFB8398F), Color(0xFFFF3D7F)),
        accent = Color(0xFFFF8F70),
        accent2 = Color(0xFFFFCB78),
        onAccent = Color(0xFF1A0A0E),
    )
    val Lagoon = Palette(
        name = "Lagoon",
        base = Color(0xFF051219),
        blobs = listOf(Color(0xFF0E8FB8), Color(0xFF1FD1A8), Color(0xFF2B62E8), Color(0xFF14B8D9)),
        accent = Color(0xFF46E5CC),
        accent2 = Color(0xFF62AEFF),
        onAccent = Color(0xFF041016),
    )
    val all = listOf(Aurora, Sunset, Lagoon)
}

val LocalPalette = compositionLocalOf { Palettes.Aurora }

/** Neutrals shared by every palette: text and frosted-glass surfaces are white at varying strength. */
object Buddy {
    val Ink = Color(0xFF0A0918)
    val Surface = Color(0xFF15132A)
    val SurfaceHigh = Color(0xFF221F3A)
    val Glass = Color(0x14FFFFFF)
    val GlassStrong = Color(0x24FFFFFF)
    val Hairline = Color(0x1CFFFFFF)
    val HairlineStrong = Color(0x38FFFFFF)

    val Text = Color(0xFFF8F7FC)
    val TextDim = Color(0xB8F8F7FC)
    val TextFaint = Color(0x75F8F7FC)

    val Danger = Color(0xFFFF5C72)
}

private val BuddyTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.Light, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-1).sp),
    displayMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.6).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.1.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.2.sp),
)

/** Palette changes cross-fade over 700 ms rather than snapping. */
@Composable
fun BuddyTheme(palette: Palette = Palettes.Aurora, content: @Composable () -> Unit) {
    val spec = tween<Color>(700)
    val base by animateColorAsState(palette.base, spec, label = "base")
    val b0 by animateColorAsState(palette.blobs[0], spec, label = "b0")
    val b1 by animateColorAsState(palette.blobs[1], spec, label = "b1")
    val b2 by animateColorAsState(palette.blobs[2], spec, label = "b2")
    val b3 by animateColorAsState(palette.blobs[3], spec, label = "b3")
    val accent by animateColorAsState(palette.accent, spec, label = "accent")
    val accent2 by animateColorAsState(palette.accent2, spec, label = "accent2")
    val onAccent by animateColorAsState(palette.onAccent, spec, label = "onAccent")
    val animated = Palette(palette.name, base, listOf(b0, b1, b2, b3), accent, accent2, onAccent)

    val colors = darkColorScheme(
        background = base,
        surface = Buddy.Surface,
        primary = accent,
        onPrimary = onAccent,
        onBackground = Buddy.Text,
        onSurface = Buddy.Text,
        onSurfaceVariant = Buddy.TextDim,
        outline = Buddy.Hairline,
    )
    MaterialTheme(colorScheme = colors, typography = BuddyTypography) {
        CompositionLocalProvider(LocalPalette provides animated, LocalContentColor provides Buddy.Text, content = content)
    }
}
