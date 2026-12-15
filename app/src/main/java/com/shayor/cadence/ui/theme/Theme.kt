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

val Manrope = FontFamily(manrope(300), manrope(400), manrope(450), manrope(500), manrope(550), manrope(600), manrope(650), manrope(700), manrope(750), manrope(800))

private val CadenceTypography = Typography(
    // A large, heavy page title, as iOS sets them; everything else stays calm.
    displaySmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(750), fontSize = 33.sp, lineHeight = 40.sp, letterSpacing = (-0.9).sp),
    headlineSmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(700), fontSize = 23.sp, lineHeight = 29.sp, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(700), fontSize = 19.sp, lineHeight = 24.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(650), fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = (-0.1).sp),
    bodyLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(550), fontSize = 15.sp, lineHeight = 21.sp),
    bodyMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(450), fontSize = 13.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(450), fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(650), fontSize = 14.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(600), fontSize = 12.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight(600), fontSize = 11.sp, letterSpacing = 0.6.sp),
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
    /** Glass cards: translucent, so the backdrop's tint shows through. */
    val glass: Color,
    /** Raised glass: chosen rows, tonal buttons, icon chips. */
    val glassStrong: Color,
    /** Glass that floats over content (tab bar, notices). Nearly opaque, as there's no live blur. */
    val glassFloat: Color,
    /** The sliding lens in segmented controls and the tab bar. */
    val lens: Color,
    /** The light edge of glass, bright where light hits and faint on the far side. */
    val rim: Color,
    val rimLow: Color,
    /** Soft corner sheen on glass. */
    val sheen: Color,
    /** Inset tracks under segmented controls and meters. */
    val well: Color,
    val hairline: Color,
    val shadow: Color,
    /** The backdrop's two soft glows, tinted from the accent. */
    val glow1: Color,
    val glow2: Color,
)

enum class ThemeMode(val title: String) { Light("Light"), Dark("Dark"), Auto("Auto") }

@Immutable
data class Accent(val name: String, val color: Color)

object Accents {
    /**
     * The app icon's pearl: white glass on dark screens, its graphite on light ones (white would
     * vanish there). With it the whole app goes neutral, the backdrop graphite or soft silver.
     */
    val Pearl = Color(0xFFE9ECF0)

    val presets = listOf(
        Accent("Pearl", Pearl),
        Accent("Sage", Color(0xFF5E9073)),
        Accent("Ocean", Color(0xFF4F80B3)),
        Accent("Lavender", Color(0xFF8B79CF)),
        Accent("Rose", Color(0xFFC86E86)),
        Accent("Clay", Color(0xFFB97A50)),
    )
    val Default = Pearl
}

private fun hsl(h: Float, s: Float, l: Float) = Color(ColorUtils.HSLToColor(floatArrayOf(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))))

/**
 * The palette for one accent. Backgrounds, surfaces and text are fixed neutrals, so the app
 * looks the same whatever colour is picked; the accent only colours what it should: buttons,
 * selections, meters and highlights. Its lightness is set per mode so any pick stays readable.
 */
fun buildColors(accent: Color, dark: Boolean): CadenceColors {
    if (accent.toArgb() == Accents.Pearl.toArgb()) return pearlColors(dark)
    val out = FloatArray(3)
    ColorUtils.colorToHSL(accent.toArgb(), out)
    val h = out[0]
    // Greys stay grey; muted picks get enough colour to read as an accent.
    val s = if (out[1] < 0.08f) out[1] else out[1].coerceIn(0.32f, 0.75f)
    // Greys keep a grey backdrop; any other accent tints it, softly.
    val gs = if (s < 0.08f) s else 1f
    return if (dark) {
        val a = hsl(h, s, 0.68f)
        val surface = Color(0xFF1D2023)
        CadenceColors(
            background = hsl(h, 0.07f * gs, 0.085f),
            surface = surface,
            muted = Color(0xFF2C3034),
            text = Color(0xFFECEDEF),
            textDim = Color(0xFF9A9DA4),
            accent = a,
            accentSoft = androidx.compose.ui.graphics.lerp(surface, a, 0.16f),
            onAccent = hsl(h, s * 0.5f, 0.10f),
            dark = true,
            glass = Color(0xB31F2226),
            glassStrong = Color.White.copy(alpha = 0.07f),
            glassFloat = Color(0xFF1F2225),
            lens = Color.White.copy(alpha = 0.11f),
            rim = Color.White.copy(alpha = 0.11f),
            rimLow = Color.White.copy(alpha = 0.03f),
            sheen = Color.White.copy(alpha = 0.035f),
            well = Color.Black.copy(alpha = 0.20f),
            hairline = Color.White.copy(alpha = 0.07f),
            shadow = Color.Black.copy(alpha = 0.25f),
            glow1 = hsl(h, 0.42f * gs, 0.30f).copy(alpha = 0.42f),
            glow2 = hsl(h + 40f, 0.40f * gs, 0.26f).copy(alpha = 0.34f),
        )
    } else {
        val a = hsl(h, s, 0.42f)
        CadenceColors(
            background = hsl(h, 0.10f * gs, 0.945f),
            surface = Color(0xFFFFFFFF),
            muted = Color(0xFFE8E8E5),
            text = Color(0xFF18191B),
            textDim = Color(0xFF6B6E74),
            accent = a,
            accentSoft = androidx.compose.ui.graphics.lerp(Color.White, a, 0.13f),
            onAccent = Color.White,
            dark = false,
            glass = Color.White.copy(alpha = 0.66f),
            glassStrong = Color.White.copy(alpha = 0.95f),
            glassFloat = Color.White,
            lens = Color.White,
            rim = Color.White.copy(alpha = 0.95f),
            rimLow = Color.White.copy(alpha = 0.40f),
            sheen = Color.White.copy(alpha = 0.50f),
            well = hsl(h, 0.3f * gs, 0.15f).copy(alpha = 0.06f),
            hairline = Color(0xFF18191B).copy(alpha = 0.07f),
            shadow = hsl(h, 0.3f * gs, 0.22f).copy(alpha = 0.10f),
            glow1 = hsl(h, 0.50f * gs, 0.78f).copy(alpha = 0.62f),
            glow2 = hsl(h + 40f, 0.45f * gs, 0.84f).copy(alpha = 0.55f),
        )
    }
}

/** The pearl palette: neutral graphite and silver throughout, the accent pearl (dark) or graphite (light). */
private fun pearlColors(dark: Boolean): CadenceColors = if (dark) {
    val a = Color(0xFFE9ECF0)
    val surface = Color(0xFF1C1E21)
    CadenceColors(
        background = Color(0xFF0F1012),
        surface = surface,
        muted = Color(0xFF2B2E32),
        text = Color(0xFFEDEEF0),
        textDim = Color(0xFF999CA3),
        accent = a,
        accentSoft = androidx.compose.ui.graphics.lerp(surface, a, 0.12f),
        onAccent = Color(0xFF16181B),
        dark = true,
        glass = Color(0xB31E2023),
        glassStrong = Color.White.copy(alpha = 0.07f),
        glassFloat = Color(0xFF1E2023),
        lens = Color.White.copy(alpha = 0.12f),
        rim = Color.White.copy(alpha = 0.12f),
        rimLow = Color.White.copy(alpha = 0.03f),
        sheen = Color.White.copy(alpha = 0.04f),
        well = Color.Black.copy(alpha = 0.22f),
        hairline = Color.White.copy(alpha = 0.07f),
        shadow = Color.Black.copy(alpha = 0.3f),
        glow1 = Color(0xFF4A5260).copy(alpha = 0.42f),
        glow2 = Color(0xFF39404B).copy(alpha = 0.38f),
    )
} else {
    val a = Color(0xFF2A2E35)
    CadenceColors(
        background = Color(0xFFF0F1F3),
        surface = Color.White,
        muted = Color(0xFFE6E7EA),
        text = Color(0xFF17181B),
        textDim = Color(0xFF686C73),
        accent = a,
        accentSoft = androidx.compose.ui.graphics.lerp(Color.White, a, 0.08f),
        onAccent = Color.White,
        dark = false,
        glass = Color.White.copy(alpha = 0.66f),
        glassStrong = Color.White.copy(alpha = 0.95f),
        glassFloat = Color.White,
        lens = Color.White,
        rim = Color.White.copy(alpha = 0.95f),
        rimLow = Color.White.copy(alpha = 0.40f),
        sheen = Color.White.copy(alpha = 0.50f),
        well = Color(0xFF1C2026).copy(alpha = 0.06f),
        hairline = Color(0xFF17181B).copy(alpha = 0.07f),
        shadow = Color(0xFF1C2230).copy(alpha = 0.10f),
        glow1 = Color(0xFFC9D0DB).copy(alpha = 0.70f),
        glow2 = Color(0xFFDCDDE2).copy(alpha = 0.60f),
    )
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
        // Glass answers a touch with light under the finger rather than a ripple.
        val touch = remember(c.accent, c.dark) { com.shayor.cadence.ui.components.TouchLight((if (c.dark) androidx.compose.ui.graphics.lerp(c.accent, Color.White, 0.3f) else c.accent).copy(alpha = if (c.dark) 0.20f else 0.16f)) }
        CompositionLocalProvider(LocalCadenceColors provides c, LocalContentColor provides c.text, LocalRippleConfiguration provides ripple, androidx.compose.foundation.LocalIndication provides touch) {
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
