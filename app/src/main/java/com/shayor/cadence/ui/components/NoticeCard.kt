package com.shayor.cadence.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shayor.cadence.ui.Notice
import com.shayor.cadence.ui.theme.Cadence

/** The warm tone used for problems across the app (same as the low-battery meter). */
private val Warm = Color(0xFFD9826F)

/**
 * A short message floating above the content: a compact capsule on the app's own surface with a
 * small solid mark for its kind, and a hairline along the bottom that drains while it's up.
 * Tap to dismiss.
 */
@Composable
fun NoticeCard(notice: Notice, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val c = Cadence.colors
    val tint = if (notice.tone == Notice.Tone.Problem) Warm else c.accent
    val twoLines = notice.detail != null
    val shape = RoundedCornerShape(if (twoLines) 24.dp else 50.dp)
    val fill = if (c.dark) Color.White.copy(alpha = 0.06f).compositeOver(c.surface) else c.surface

    // Time left, drawn as a hairline that shrinks from both ends toward the middle.
    val left = remember(notice) { Animatable(1f) }
    LaunchedEffect(notice) { left.animateTo(0f, tween(notice.durationMs.toInt(), easing = LinearEasing)) }

    Row(
        modifier
            .widthIn(max = 480.dp)
            .shadow(24.dp, shape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.3f))
            .clip(shape)
            .background(fill)
            .then(if (c.dark) Modifier.border(1.dp, Color.White.copy(alpha = 0.07f), shape) else Modifier)
            .drawWithContent {
                drawContent()
                val w = size.width * 0.5f * left.value
                if (w > 0f) {
                    val y = size.height - 1.5.dp.toPx()
                    drawLine(
                        tint.copy(alpha = 0.55f),
                        Offset(center.x - w, y), Offset(center.x + w, y),
                        strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round,
                    )
                }
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = 10.dp, end = 20.dp, top = if (twoLines) 12.dp else 10.dp, bottom = if (twoLines) 13.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(26.dp).clip(CircleShape).background(tint),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                when (notice.tone) {
                    Notice.Tone.Done -> Icons.Rounded.Check
                    Notice.Tone.Info -> InfoMark
                    Notice.Tone.Problem -> Icons.Rounded.PriorityHigh
                },
                contentDescription = null,
                tint = if (notice.tone == Notice.Tone.Problem) Color.White else c.onAccent,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                notice.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = c.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (notice.detail != null) {
                Text(
                    notice.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textDim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

/** A lowercase "i", for information. */
private val InfoMark = androidx.compose.ui.graphics.vector.ImageVector.Builder(
    name = "InfoMark", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
).apply {
    addPath(
        pathData = androidx.compose.ui.graphics.vector.PathParser().parsePathString(
            "M12,5.5a1.6,1.6 0,1 1,0 3.2a1.6,1.6 0,1 1,0 -3.2z M10.6,10.5h2.8v8h-2.8z",
        ).toNodes(),
        fill = androidx.compose.ui.graphics.SolidColor(Color.Black),
    )
}.build()
