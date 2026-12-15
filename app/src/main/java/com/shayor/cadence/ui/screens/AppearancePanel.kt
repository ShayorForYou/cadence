package com.shayor.cadence.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shayor.cadence.ui.CadenceViewModel
import com.shayor.cadence.ui.components.CadenceButton
import com.shayor.cadence.ui.components.Panel
import com.shayor.cadence.ui.components.Segmented
import com.shayor.cadence.ui.components.SheetHandle
import com.shayor.cadence.ui.theme.Accents
import com.shayor.cadence.ui.theme.Cadence
import com.shayor.cadence.ui.theme.CadenceColors
import com.shayor.cadence.ui.theme.ThemeMode
import com.shayor.cadence.ui.theme.buildColors

private fun ThemeMode.icon() = when (this) {
    ThemeMode.Light -> Icons.Rounded.LightMode
    ThemeMode.Dark -> Icons.Rounded.DarkMode
    ThemeMode.Auto -> Icons.Rounded.BrightnessAuto
}

private val Rainbow = listOf(
    Color(0xFFE57373), Color(0xFFFFB74D), Color(0xFFFFF176), Color(0xFF81C784),
    Color(0xFF4FC3F7), Color(0xFF7986CB), Color(0xFFBA68C8), Color(0xFFE57373),
)

private fun hslColor(h: Float, s: Float, l: Float) = Color(ColorUtils.HSLToColor(floatArrayOf(h, s, l)))

@Composable
fun AppearancePanel(vm: CadenceViewModel) {
    val c = Cadence.colors
    val mode by vm.themeMode.collectAsStateWithLifecycle()
    val accent by vm.accent.collectAsStateWithLifecycle()
    var picking by rememberSaveable { mutableStateOf(false) }
    val isPreset = Accents.presets.any { it.color.toArgb() == accent }

    Panel(padding = 16.dp) {
        Segmented(ThemeMode.entries, mode, { it.title }, vm::setThemeMode, icon = { it.icon() })
        Spacer(Modifier.height(20.dp))
        Text("Accent", style = MaterialTheme.typography.labelMedium, color = c.textDim, modifier = Modifier.padding(start = 4.dp))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Accents.presets.forEach { a ->
                Swatch(a.color.toArgb() == accent, a.name, { vm.setAccent(a.color.toArgb()) }) { size ->
                    if (a.color == Accents.Pearl) {
                        // Pearl is two-faced: pearl on dark screens, graphite on light ones.
                        Box(
                            Modifier
                                .size(size)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(0f to Color(0xFFF4F6F8), 0.5f to Color(0xFFD9DDE3), 0.5f to Color(0xFF3A3F47), 1f to Color(0xFF1E2126)))
                                .border(1.dp, c.hairline, CircleShape),
                        )
                    } else {
                        Box(Modifier.size(size).clip(CircleShape).background(a.color))
                    }
                }
            }
            Swatch(!isPreset, "Custom colour", { picking = true }) { size ->
                Box(
                    Modifier
                        .size(size)
                        .clip(CircleShape)
                        .background(if (isPreset) Brush.sweepGradient(Rainbow) else Brush.linearGradient(listOf(Color(accent), Color(accent)))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Colorize, null, tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
    }

    if (picking) {
        ColorPickerSheet(
            initial = Color(accent),
            onPick = { vm.setAccent(it.toArgb()); picking = false },
            onDismiss = { picking = false },
        )
    }
}

@Composable
private fun Swatch(selected: Boolean, label: String, onClick: () -> Unit, content: @Composable (Dp) -> Unit) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val inner by animateDpAsState(if (selected) 32.dp else 36.dp, label = "swatch")
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .border(if (selected) 2.dp else 0.dp, c.text.copy(alpha = 0.85f), CircleShape)
            .selectable(selected, role = Role.RadioButton) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        content(inner)
    }
}

// --- Custom colour --------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColorPickerSheet(initial: Color, onPick: (Color) -> Unit, onDismiss: () -> Unit) {
    val c = Cadence.colors
    val start = remember { FloatArray(3).also { ColorUtils.colorToHSL(initial.toArgb(), it) } }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1].coerceIn(0f, 1f)) }
    // Lightness is fixed: each theme mode sets its own so any pick stays readable.
    val picked = hslColor(hue, sat, 0.5f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp),
        scrimColor = Color.Black.copy(alpha = 0.32f),
        dragHandle = { SheetHandle() },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text("Custom colour", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(18.dp))

            // Live preview in both modes.
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Preview(buildColors(picked, dark = false), Modifier.weight(1f))
                Preview(buildColors(picked, dark = true), Modifier.weight(1f))
            }

            Spacer(Modifier.height(24.dp))
            Text("Hue", style = MaterialTheme.typography.labelMedium, color = c.textDim, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(10.dp))
            GradientSlider(
                value = hue / 360f,
                onValueChange = { hue = it * 360f },
                brush = Brush.horizontalGradient(List(13) { hslColor(it * 30f, 0.65f, 0.55f) }),
                thumb = hslColor(hue, 0.65f, 0.55f),
            )
            Spacer(Modifier.height(20.dp))
            Text("Intensity", style = MaterialTheme.typography.labelMedium, color = c.textDim, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(10.dp))
            GradientSlider(
                value = sat,
                onValueChange = { sat = it },
                brush = Brush.horizontalGradient(listOf(hslColor(hue, 0f, 0.5f), hslColor(hue, 1f, 0.5f))),
                thumb = picked,
            )
            Spacer(Modifier.height(24.dp))
            CadenceButton("Use this colour", { onPick(picked) }, Modifier.fillMaxWidth())
        }
    }
}

/** A tiny mock of the app in one mode. */
@Composable
private fun Preview(p: CadenceColors, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(p.background)
            .border(1.dp, p.muted, RoundedCornerShape(20.dp))
            .padding(12.dp),
    ) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.surface).padding(10.dp)) {
            Box(Modifier.width(56.dp).height(8.dp).clip(CircleShape).background(p.text))
            Spacer(Modifier.height(6.dp))
            Box(Modifier.width(84.dp).height(6.dp).clip(CircleShape).background(p.textDim.copy(alpha = 0.6f)))
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(p.muted)) {
                Box(Modifier.fillMaxWidth(0.62f).height(6.dp).clip(CircleShape).background(p.accent))
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.fillMaxWidth().height(26.dp).clip(CircleShape).background(p.accent),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.width(40.dp).height(6.dp).clip(CircleShape).background(p.onAccent.copy(alpha = 0.85f)))
        }
    }
}

/** A thick rounded track painted with [brush] and a ringed thumb; drag or tap anywhere. */
@Composable
private fun GradientSlider(value: Float, onValueChange: (Float) -> Unit, brush: Brush, thumb: Color) {
    val c = Cadence.colors
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(36.dp)
            .pointerInput(Unit) {
                detectTapGestures { o -> onValueChange((o.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectDragGestures { ch, _ -> onValueChange((ch.position.x / size.width).coerceIn(0f, 1f)) }
            },
    ) {
        val r = size.height / 2f
        val trackH = 14.dp.toPx()
        drawRoundRect(brush, topLeft = Offset(0f, r - trackH / 2f), size = Size(size.width, trackH), cornerRadius = CornerRadius(trackH / 2f))
        val x = r + (size.width - 2 * r) * value
        drawCircle(c.surface, radius = r - 2.dp.toPx(), center = Offset(x, r))
        drawCircle(thumb, radius = r - 6.dp.toPx(), center = Offset(x, r))
        drawCircle(c.text.copy(alpha = 0.15f), radius = r - 2.dp.toPx(), center = Offset(x, r), style = Stroke(1.dp.toPx()))
    }
}
