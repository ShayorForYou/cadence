package com.shayor.cadence.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.shayor.cadence.R
import com.shayor.cadence.ui.theme.Cadence
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The launch screen's second half. Android's own splash shows the earbud pair swinging into place;
 * this picks up from there on the same background: the pair rises a little, "Cadence" draws its
 * letters together beneath it, a quiet line fades in, then the whole intro lifts away to reveal the
 * app. About 1.2 s, once per launch; a tap skips it. It's all graphics-layer animation, and the
 * caller removes it entirely when [onDone] runs.
 */
@Composable
fun Intro(onDone: () -> Unit) {
    val c = Cadence.colors
    val scope = rememberCoroutineScope()
    val rise = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val tagline = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    // Finishing runs once, whether by the timeline or a tap.
    val finished = remember { AtomicBoolean(false) }
    val finish: () -> Unit = {
        if (finished.compareAndSet(false, true)) {
            scope.launch {
                leave.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
                onDone()
            }
        }
    }
    LaunchedEffect(Unit) {
        launch { rise.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 220f)) }
        delay(140)
        launch { title.animateTo(1f, tween(620, easing = FastOutSlowInEasing)) }
        delay(260)
        launch { tagline.animateTo(1f, tween(420)) }
        delay(700)
        finish()
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - leave.value }
            .background(colorResource(R.color.ink))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = finish),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                // Rises from where the system splash left the pair, and lifts and opens up slightly
                // as it leaves, so the app seems to come forward.
                val l = leave.value
                val s = 1f + 0.06f * l
                scaleX = s
                scaleY = s
                translationY = -18.dp.toPx() * rise.value - 12.dp.toPx() * l
            },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                BudArt(right = false, modifier = Modifier.size(width = 50.dp, height = 70.dp))
                BudArt(right = true, modifier = Modifier.size(width = 50.dp, height = 70.dp))
            }
            Spacer(Modifier.height(26.dp))
            Text(
                "Cadence",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight(700),
                    fontSize = 34.sp,
                    // The letters draw together as the word appears.
                    letterSpacing = (0.35f * (1f - title.value) - 0.02f).em,
                ),
                color = c.text,
                modifier = Modifier.graphicsLayer {
                    alpha = title.value
                    translationY = (1f - title.value) * 10.dp.toPx()
                },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Your earbuds, beautifully in tune",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textDim,
                modifier = Modifier.graphicsLayer {
                    alpha = tagline.value
                    translationY = (1f - tagline.value) * 6.dp.toPx()
                },
            )
        }
    }
}
