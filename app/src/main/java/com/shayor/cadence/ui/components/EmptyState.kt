package com.shayor.cadence.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shayor.cadence.ui.theme.Cadence

/** What an empty or waiting state shows above its words. */
enum class EmptyArt {
    /** The pair, facing each other: welcome, add earbuds. */
    Pair,
    /** The pair, softened: Bluetooth off, controls unreachable, not supported. */
    PairQuiet,
    /** The closed case: not connected. */
    Case,
}

/**
 * The shared look for every "nothing here yet" moment: an illustration over a soft accent
 * glow, a calm title, one line of help, one main action and an optional quiet one. The buds
 * swing into place once on arrival (graphics layer only), then everything is still.
 */
@Composable
fun EmptyState(
    art: EmptyArt,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
    secondary: String? = null,
    onSecondary: () -> Unit = {},
    busy: Boolean = false,
    artSize: Dp = 150.dp,
) {
    val c = Cadence.colors
    Column(
        modifier.fillMaxWidth().reveal().padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Illustration(art, artSize)
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyLarge,
            color = c.textDim,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp),
        )
        if (busy) {
            Spacer(Modifier.height(22.dp))
            LinearProgressIndicator(
                Modifier.width(120.dp).height(4.dp).clip(CircleShape),
                color = c.accent,
                trackColor = c.muted,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(26.dp))
            CadenceButton(action, onAction, Modifier.widthIn(min = 220.dp))
        }
        if (secondary != null) {
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onSecondary) {
                Text(secondary, style = MaterialTheme.typography.labelLarge, color = c.accent)
            }
        }
    }
}

@Composable
private fun Illustration(art: EmptyArt, size: Dp) {
    val c = Cadence.colors
    // One-time arrival: the buds swing in from slightly apart and settle.
    val arrive = remember { Animatable(0f) }
    LaunchedEffect(Unit) { arrive.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 170f)) }
    val glow = c.accent
    Box(Modifier.size(width = size * 1.6f, height = size), contentAlignment = Alignment.BottomCenter) {
        // Soft pool of accent light, fading to nothing at every edge.
        Canvas(Modifier.fillMaxWidth().height(size * 0.42f)) {
            val r = this.size.width / 2f
            scale(scaleX = 1f, scaleY = this.size.height / this.size.width, pivot = center) {
                drawCircle(
                    Brush.radialGradient(
                        listOf(glow.copy(alpha = 0.22f), glow.copy(alpha = 0.08f), glow.copy(alpha = 0f)),
                        center = center,
                        radius = r,
                    ),
                    radius = r,
                    center = center,
                )
            }
        }
        when (art) {
            EmptyArt.Pair, EmptyArt.PairQuiet -> {
                val presence = if (art == EmptyArt.Pair) 1f else 0.55f
                Row(
                    Modifier.padding(bottom = size * 0.08f),
                    horizontalArrangement = Arrangement.spacedBy(size * 0.06f),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    listOf(false, true).forEach { right ->
                        val dir = if (right) 1f else -1f
                        BudArt(
                            right = right,
                            modifier = Modifier
                                .size(width = size * 0.5f, height = size * 0.8f)
                                .graphicsLayer {
                                    val p = arrive.value
                                    // The drawing already carries the icon's pose; arrive from a slight
                                    // outward lean (pivot at the stem's foot) and settle exactly on it.
                                    rotationZ = dir * 14f * (1f - p)
                                    translationX = dir * (1f - p) * size.toPx() * 0.12f
                                    transformOrigin = TransformOrigin(0.5f, 1f)
                                    alpha = (p * 1.6f).coerceIn(0f, 1f)
                                },
                            presence = presence,
                        )
                    }
                }
            }
            EmptyArt.Case -> CaseArt(
                Modifier
                    .padding(bottom = size * 0.1f)
                    .size(width = size, height = size * 0.62f)
                    .graphicsLayer {
                        val p = arrive.value
                        translationY = (1f - p) * 18.dp.toPx()
                        alpha = (p * 1.6f).coerceIn(0f, 1f)
                    },
            )
        }
    }
}
