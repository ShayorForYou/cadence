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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shayor.buddy.ui.components.bounceClick
import com.shayor.buddy.ui.theme.Buddy
import com.shayor.buddy.ui.theme.Palette
import com.shayor.buddy.ui.theme.Palettes

/** Pick an accent; the app cross-fades to it live behind the sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaletteSheet(current: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    val c = Buddy.colors
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val haptics = LocalHapticFeedback.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = c.surface,
        contentColor = c.text,
        scrimColor = Color.Black.copy(alpha = 0.3f),
        dragHandle = { SheetHandle() },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Finish", style = MaterialTheme.typography.headlineSmall, color = c.text)
            Spacer(Modifier.height(28.dp))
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
fun SheetHandle() {
    Box(
        Modifier
            .padding(top = 12.dp, bottom = 4.dp)
            .size(width = 32.dp, height = 4.dp)
            .background(Buddy.colors.lineStrong, CircleShape),
    )
}

@Composable
private fun Swatch(palette: Palette, selected: Boolean, onClick: () -> Unit) {
    val c = Buddy.colors
    val ring = animateFloatAsState(if (selected) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 600f), label = "swatch")
    val color = palette.dark
    val ringColor = c.text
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
                .size(56.dp)
                .drawBehind {
                    val r = size.minDimension / 2f
                    drawCircle(ringColor, radius = r - 0.75.dp.toPx(), alpha = ring.value, style = Stroke(1.5.dp.toPx()))
                    drawCircle(color, radius = r - 6.dp.toPx())
                },
        )
        Spacer(Modifier.height(10.dp))
        Text(palette.name, style = MaterialTheme.typography.labelMedium, color = if (selected) c.text else c.textDim)
    }
}
