package com.shayor.buddy.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shayor.buddy.ui.theme.Buddy

/**
 * The Buddy mark: three concentric arcs on faint tracks, the battery dial distilled. Same geometry
 * as the launcher icon (radii 22 / 15 / 8, stroke 5, in a 49-unit box).
 */
@Composable
fun BuddyMark(modifier: Modifier = Modifier, color: Color = Buddy.colors.text) {
    Spacer(
        modifier.drawBehind {
            val u = size.minDimension / 49f
            val w = 5f * u
            val center = Offset(size.width / 2f, size.height / 2f)
            listOf(22f to 300f, 15f to 240f, 8f to 180f).forEachIndexed { i, (r, sweep) ->
                val radius = r * u
                val topLeft = Offset(center.x - radius, center.y - radius)
                val box = Size(radius * 2, radius * 2)
                drawArc(color, 0f, 360f, false, topLeft, box, style = Stroke(w), alpha = 0.12f)
                drawArc(color, -90f, sweep, false, topLeft, box, style = Stroke(w, cap = StrokeCap.Round), alpha = 1f - 0.28f * i)
            }
        },
    )
}

/** The app icon as a tile, for screens that introduce the app. */
@Composable
fun AppTile(modifier: Modifier = Modifier, size: Dp = 76.dp) {
    Box(
        modifier
            .size(size)
            .background(
                Brush.linearGradient(listOf(Color(0xFF26241F), Color(0xFF050505))),
                RoundedCornerShape(size * 0.28f),
            ),
        contentAlignment = Alignment.Center,
    ) {
        BuddyMark(Modifier.fillMaxSize().padding(size * 0.22f), color = Color(0xFFCDB68C))
    }
}
