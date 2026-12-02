package com.shayor.cadence.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.shayor.cadence.R

// --- Type -----------------------------------------------------------------------------------------

private fun manrope(weight: Int) = Font(
    R.font.manrope,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Manrope = FontFamily(manrope(300), manrope(400), manrope(500), manrope(600), manrope(700))

private val CadenceTypography = Typography(
    displaySmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(500), fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp),
    headlineSmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(600), fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(600), fontSize = 18.sp, lineHeight = 24.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(600), fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(500), fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(400), fontSize = 13.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(400), fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(600), fontSize = 14.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(600), fontSize = 12.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(600), fontSize = 11.sp, letterSpacing = 0.8.sp),
)

// --- Colour ---------------------------------------------------------------------------------------

/** Every colour the UI draws with. Soft, low-contrast surfaces and one calm accent. */
@Immutable
data class CadenceColors(
    val background: Color,
    val surface: Color,
    /** Tracks, inactive chips, dividers. */
    val muted: Color,
    val text: Color,
    val textDim: Color,
    val accent: Color,
    /** Tinted fill behind selected items. */
    val accentSoft: Color,
    val onAccent: Color,
    val dark: Boolean,
)

enum class ThemeMode(val title: String) { Light("Light"), Dark("Dark"), Auto("Auto") }

@Immutable
data class Accent(val name: String, val color: Color)

object Accents {
    val presets = listOf(
        Accent("Sage", Color(0xFF5E9073)),
        Accent("Ocean", Color(0xFF4F80B3)),
        Accent("Lavender", Color(0xFF8B79CF)),
        Accent("Rose", Color(0xFFC86E86)),
        Accent("Clay", Color(0xFFB97A50)),
        Accent("Slate", Color(0xFF6B7C8F)),
    )
    val Default = presets.first().color
}

private fun hsl(h: Float, s: Float, l: Float) = Color(ColorUtils.HSLToColor(floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))))

/**
 * The palette for one accent. Backgrounds, surfaces and text are fixed neutrals, so the app
 * looks the same whatever colour is picked; the accent only colours what it should: buttons,
 * selections, meters and highlights. Its lightness is set per mode so any pick stays readable.
 */
fun buildColors(accent: Color, dark: Boolean): CadenceColors {
    val out = FloatArray(3)
    ColorUtils.colorToHSL(accent.toArgb(), out)
    val h = out[0]
    // Greys stay grey; muted picks get enough colour to read as an accent.
    val s = if (out[1] < 0.08f) out[1] else out[1].coerceIn(0.32f, 0.75f)
    return if (dark) {
        val a = hsl(h, s, 0.68f)
        val surface = Color(0xFF1A1B1F)
        CadenceColors(
            background = Color(0xFF111215),
            surface = surface,
            muted = Color(0xFF27292E),
            text = Color(0xFFECEDEF),
            textDim = Color(0xFF9A9DA4),
            accent = a,
            accentSoft = androidx.compose.ui.graphics.lerp(surface, a, 0.16f),
            onAccent = hsl(h, s * 0.5f, 0.10f),
            dark = true,
        )
    } else {
        val a = hsl(h, s, 0.42f)
        CadenceColors(
            background = Color(0xFFF4F4F2),
            surface = Color(0xFFFFFFFF),
            muted = Color(0xFFE8E8E5),
            text = Color(0xFF18191B),
            textDim = Color(0xFF6B6E74),
            accent = a,
            accentSoft = androidx.compose.ui.graphics.lerp(Color.White, a, 0.13f),
            onAccent = Color.White,
            dark = false,
        )
    }
}

val LocalCadenceColors = staticCompositionLocalOf { buildColors(Accents.Default, dark = false) }

object Cadence {
    val colors: CadenceColors
        @Composable get() = LocalCadenceColors.current
}

/**
 * Theme changes apply in one recomposition (animating every colour would recompose the whole
 * tree each frame). A veil in the previous background then fades out on top, in the draw phase
 * only, so the switch feels soft without any jank.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CadenceTheme(accent: Color = Accents.Default, dark: Boolean = false, content: @Composable () -> Unit) {
    val c = remember(accent, dark) { buildColors(accent, dark) }
    val veil = remember { Animatable(0f) }
    var veilColor by remember { mutableStateOf(c.background) }
    // The theme the screen last settled on. While it differs from [c], the first frame of the
    // new theme is covered by the old background, so nothing flashes before the fade starts.
    var settled by remember { mutableStateOf(c) }
    val pending = settled != c
    LaunchedEffect(c) {
        if (settled != c) {
            veilColor = settled.background
            veil.snapTo(if (veilColor == c.background) 0f else 1f)
            settled = c
            veil.animateTo(0f, tween(320))
        }
    }
    val coverColor = if (pending) settled.background else veilColor
    val base = if (c.dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        background = c.background,
        surface = c.surface,
        surfaceContainer = c.surface,
        surfaceContainerLow = c.surface,
        surfaceContainerHigh = c.surface,
        surfaceContainerHighest = c.muted,
        primary = c.accent,
        onPrimary = c.onAccent,
        primaryContainer = c.accentSoft,
        onPrimaryContainer = c.text,
        secondaryContainer = c.accentSoft,
        onSecondaryContainer = c.text,
        onBackground = c.text,
        onSurface = c.text,
        onSurfaceVariant = c.textDim,
        outline = c.muted,
        outlineVariant = c.muted,
    )
    MaterialTheme(colorScheme = scheme, typography = CadenceTypography) {
        // One ripple for the whole app: a soft wash of the accent instead of the platform's grey,
        // so a press reads as part of the design rather than a flash on top of it.
        val ripple = remember(c.accent) {
            RippleConfiguration(
                color = c.accent,
                rippleAlpha = RippleAlpha(draggedAlpha = 0.10f, focusedAlpha = 0.10f, hoveredAlpha = 0.06f, pressedAlpha = 0.16f),
            )
        }
        CompositionLocalProvider(LocalCadenceColors provides c, LocalContentColor provides c.text, LocalRippleConfiguration provides ripple) {
            Box(
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        drawContent()
                        val a = if (pending) 1f else veil.value
                        if (a > 0f) drawRect(coverColor, alpha = a)
                    },
            ) { content() }
        }
    }
}
