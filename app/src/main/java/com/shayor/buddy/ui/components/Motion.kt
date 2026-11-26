package com.shayor.buddy.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

val EaseOutExpo = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** True when the user switched animations off in developer / accessibility settings. */
@Composable
fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * A 0..1 phase that loops while [active]. Read it only inside draw/layer lambdas so ticking never
 * triggers recomposition, and it costs nothing at all while inactive (no frames are requested).
 */
@Composable
fun rememberLoopClock(active: Boolean, periodMillis: Int): State<Float> {
    val phase = remember { mutableFloatStateOf(0f) }
    val reduced = rememberReducedMotion()
    LaunchedEffect(active, reduced, periodMillis) {
        if (!active || reduced) return@LaunchedEffect
        val resumeFrom = (phase.floatValue * periodMillis).toLong()
        val start = withInfiniteAnimationFrameMillis { it } - resumeFrom
        while (true) {
            withInfiniteAnimationFrameMillis { now ->
                phase.floatValue = ((now - start) % periodMillis) / periodMillis.toFloat()
            }
        }
    }
    return phase
}

/** Fades and lifts content in on first appearance, staggered by [index]. Layer-only: no relayout. */
@Composable
fun Modifier.reveal(index: Int): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(70L * index)
        progress.animateTo(1f, tween(durationMillis = 900, easing = EaseOutExpo))
    }
    return graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * 16.dp.toPx()
    }
}

/** Click with a soft spring "give" instead of a ripple. */
@Composable
fun Modifier.bounceClick(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    onClickLabel: String? = null,
    onClick: () -> Unit,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 700f),
        label = "press",
    )
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }.clickable(
        interactionSource = interaction,
        indication = null,
        enabled = enabled,
        onClickLabel = onClickLabel,
        role = Role.Button,
        onClick = onClick,
    )
}
