package com.shayor.buddy.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shayor.buddy.ui.components.bounceClick
import com.shayor.buddy.ui.theme.Buddy
import com.shayor.buddy.ui.theme.LocalPalette
import com.shayor.buddy.ui.theme.Palette
import com.shayor.buddy.ui.theme.Palettes
import kotlin.math.cos
import kotlin.math.sin

/** Pick a colour mood; the whole app cross-fades to it live behind the sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaletteSheet(current: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val haptics = LocalHapticFeedback.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = lerp(LocalPalette.current.base, Color.White, 0.06f),
        contentColor = Buddy.Text,
        scrimColor = Color.Black.copy(alpha = 0.35f),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .background(Buddy.HairlineStrong, CircleShape),
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Colours", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Palettes.all.forEachIndexed { i, palette ->
                    Swatch(palette, selected = i == current) {
                        if (i != current) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(i)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Swatch(palette: Palette, selected: Boolean, onClick: () -> Unit) {
    val ring = animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "swatch")
    Column(
        Modifier
            .semantics {
                this.selected = selected
                role = Role.RadioButton
            }
            .bounceClick(pressedScale = 0.92f, onClickLabel = palette.name, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(84.dp)
                .drawWithCache {
                    val r = size.minDimension / 2f
                    val inner = r - 7.dp.toPx()
                    val c = Offset(size.width / 2f, size.height / 2f)
                    // A tiny still of that palette's aurora.
                    val fields = palette.blobs.mapIndexed { i, color ->
                        val angle = i * 1.6f
                        val at = Offset(c.x + inner * 0.45f * cos(angle), c.y + inner * 0.45f * sin(angle))
                        Brush.radialGradient(listOf(color, Color.Transparent), center = at, radius = inner * 0.95f)
                    }
                    onDrawBehind {
                        drawCircle(Color.White, radius = r - 1.dp.toPx(), alpha = ring.value, style = Stroke(2.dp.toPx()))
                        drawCircle(palette.base, radius = inner)
                        fields.forEach { drawCircle(it, radius = inner, center = c, alpha = 0.9f) }
                        drawCircle(palette.brush, radius = inner * 0.32f, center = c)
                    }
                },
        )
        Spacer(Modifier.height(10.dp))
        Text(palette.name, style = MaterialTheme.typography.bodyMedium, color = if (selected) Buddy.Text else Buddy.TextDim)
    }
}
