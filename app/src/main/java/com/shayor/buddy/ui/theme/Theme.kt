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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.shayor.buddy.R

// --- Type -----------------------------------------------------------------------------------------

private fun manrope(weight: Int) = Font(
    R.font.manrope,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

/** Manrope throughout: hairline-light for numbers and names, medium for what you read. */
val Manrope = FontFamily(manrope(200), manrope(300), manrope(400), manrope(500), manrope(600))

object Type {
    /** Battery figures. */
    val Figure = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(200), fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-1.2).sp)
    val FigureUnit = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(300), fontSize = 12.sp, lineHeight = 14.sp)
    /** Device name. */
    val Title = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(300), fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.4).sp)
    /** Small tracked capitals: section heads, statuses, button labels. */
    val Caps = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(600), fontSize = 10.sp, lineHeight = 13.sp, letterSpacing = 1.6.sp)
}

private val BuddyTypography = Typography(
    displayMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(300), fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.8).sp),
    headlineSmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(300), fontSize = 19.sp, lineHeight = 24.sp, letterSpacing = (-0.4).sp),
    titleMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(500), fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = (-0.1).sp),
    bodyLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(400), fontSize = 14.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(400), fontSize = 13.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(400), fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(600), fontSize = 11.sp, letterSpacing = 2.sp),
    labelMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(500), fontSize = 12.sp, letterSpacing = 0.2.sp),
)

// --- Colour ---------------------------------------------------------------------------------------

/** A metal-toned accent. [light] is kept for the data model; the app is dark only. */
@Immutable
data class Palette(val name: String, val light: Color, val dark: Color)

object Palettes {
    val Champagne = Palette("Champagne", light = Color(0xFFCDB68C), dark = Color(0xFFCDB68C))
    val Silver = Palette("Silver", light = Color(0xFFC9CDD3), dark = Color(0xFFC9CDD3))
    val RoseGold = Palette("Rose gold", light = Color(0xFFD7A99B), dark = Color(0xFFD7A99B))
    val Ice = Palette("Ice", light = Color(0xFFA8C3DA), dark = Color(0xFFA8C3DA))
    val all = listOf(Champagne, Silver, RoseGold, Ice)
}

/** Every colour the UI draws with: black, greys and hairlines, plus one accent. */
@Immutable
data class BuddyColors(
    val background: Color,
    val surface: Color,
    val line: Color,
    val lineStrong: Color,
    val text: Color,
    val textDim: Color,
    val textFaint: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
)

private fun colors(accent: Color) = BuddyColors(
    background = Color(0xFF050505),
    surface = Color(0xFF101010),
    line = Color(0xFF1C1C1C),
    lineStrong = Color(0xFF2E2E2E),
    text = Color(0xFFF2F0EC),
    textDim = Color(0xFF8E8C88),
    textFaint = Color(0xFF55534F),
    accent = accent,
    onAccent = Color(0xFF050505),
    danger = Color(0xFFE5786D),
)

val LocalBuddyColors = staticCompositionLocalOf { colors(Palettes.Champagne.dark) }

object Buddy {
    val colors: BuddyColors
        @Composable get() = LocalBuddyColors.current
}

/** Always dark; accent changes cross-fade. */
@Composable
fun BuddyTheme(palette: Palette = Palettes.Champagne, content: @Composable () -> Unit) {
    val accent by animateColorAsState(palette.dark, tween(500), label = "accent")
    val c = colors(accent)
    val scheme = darkColorScheme(
        background = c.background,
        surface = c.surface,
        surfaceContainerLow = c.surface,
        primary = c.accent,
        onPrimary = c.onAccent,
        onBackground = c.text,
        onSurface = c.text,
        onSurfaceVariant = c.textDim,
        outline = c.line,
    )
    MaterialTheme(colorScheme = scheme, typography = BuddyTypography) {
        CompositionLocalProvider(LocalBuddyColors provides c, LocalContentColor provides c.text, content = content)
    }
}
