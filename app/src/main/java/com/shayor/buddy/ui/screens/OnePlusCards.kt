package com.shayor.buddy.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.shayor.buddy.data.oneplus.ControlLink
import com.shayor.buddy.data.oneplus.EqPreset
import com.shayor.buddy.data.oneplus.NoiseMode
import com.shayor.buddy.data.oneplus.OnePlusState
import com.shayor.buddy.data.oneplus.Pod
import com.shayor.buddy.ui.BuddyViewModel
import com.shayor.buddy.ui.components.ChipButton
import com.shayor.buddy.ui.components.Section
import com.shayor.buddy.ui.components.Segmented
import com.shayor.buddy.ui.components.StepSlider
import com.shayor.buddy.ui.components.rememberLoopClock
import com.shayor.buddy.ui.theme.Buddy
import kotlinx.coroutines.delay

@Composable
fun NoiseSection(vm: BuddyViewModel, state: OnePlusState, modifier: Modifier = Modifier) {
    Section("Noise control", modifier) {
        Segmented(
            options = listOf(NoiseMode.Cancelling, NoiseMode.Adaptive, NoiseMode.Transparency, NoiseMode.Off),
            selected = state.noise,
            icon = { it.icon },
            label = { it.shortLabel },
            onSelect = vm::setNoise,
        )
        Spacer(Modifier.height(16.dp))
        AnimatedContent(
            targetState = state.noise,
            transitionSpec = { fadeIn(tween(300, delayMillis = 50)) togetherWith fadeOut(tween(120)) },
            label = "noise-caption",
        ) { mode ->
            Text(
                mode?.caption ?: "Reading from your buds…",
                style = MaterialTheme.typography.bodySmall,
                color = Buddy.colors.textDim,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
fun SoundSection(vm: BuddyViewModel, state: OnePlusState, modifier: Modifier = Modifier) {
    val c = Buddy.colors
    val eq = state.eq
    val bass = state.bass
    val presets = remember(eq) {
        buildList {
            add(EqPreset.Balanced); add(EqPreset.Serenade); add(EqPreset.Bass)
            if (eq == EqPreset.Custom) add(EqPreset.Custom) // only offered once one has been saved
        }
    }
    Section("Sound", modifier) {
        Segmented(options = presets, selected = eq, label = { it.title }, onSelect = vm::setEq)
        if (bass != null) {
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("BassWave", style = MaterialTheme.typography.titleMedium, color = c.text)
                Spacer(Modifier.weight(1f))
                Text(if (bass.level > 0) "+${bass.level}" else "${bass.level}", style = MaterialTheme.typography.labelLarge, color = c.textDim)
            }
            StepSlider(
                value = bass.level,
                range = bass.min..bass.max,
                onValueChange = vm::setBassLevel,
                label = "BassWave",
                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = if (state.bassWaveOn == false) 0.4f else 1f },
            )
            if (state.bassWaveOn == false) {
                Text("Off in HeyMelody. Your level is kept for when it's on.", style = MaterialTheme.typography.bodySmall, color = c.textFaint)
            }
        }
    }
}

@Composable
fun FindBudsSection(vm: BuddyViewModel, modifier: Modifier = Modifier) {
    Section("Find", modifier) {
        Text(
            "Plays a loud tone for a few seconds. Take them out of your ears first.",
            style = MaterialTheme.typography.bodySmall,
            color = Buddy.colors.textDim,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RingButton("Left") { vm.ringBud(Pod.Left) }
            RingButton("Right") { vm.ringBud(Pod.Right) }
        }
    }
}

/** A slim panel while the control channel opens, or a retry if it couldn't. */
@Composable
fun ControlLinkNote(link: ControlLink, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val c = Buddy.colors
    val dot = c.accent
    val pulse = rememberLoopClock(active = link == ControlLink.Connecting, periodMillis = 1_100)
    Column(modifier.fillMaxWidth().padding(bottom = 32.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (link == ControlLink.Unavailable) {
                Column(Modifier.weight(1f)) {
                    Text("Controls unavailable", style = MaterialTheme.typography.titleMedium, color = c.text)
                    Text("Close HeyMelody, then try again.", style = MaterialTheme.typography.bodySmall, color = c.textDim)
                }
                ChipButton("Try again", onClick = onRetry)
            } else {
                Box(Modifier.size(6.dp).drawBehind { drawCircle(dot, alpha = 0.3f + 0.7f * (1f - pulse.value)) })
                Spacer(Modifier.width(12.dp))
                Text("Reaching your Buds 4…", style = MaterialTheme.typography.bodyMedium, color = c.textDim)
            }
        }
    }
}

private val NoiseMode.icon: ImageVector
    get() = when (this) {
        NoiseMode.Off -> Icons.Rounded.NoiseControlOff
        NoiseMode.Transparency -> Icons.Rounded.Hearing
        NoiseMode.Adaptive -> Icons.Rounded.AutoAwesome
        NoiseMode.Cancelling -> Icons.Rounded.NoiseAware
    }

private val NoiseMode.shortLabel: String
    get() = when (this) {
        NoiseMode.Off -> "Off"
        NoiseMode.Transparency -> "Aware"
        NoiseMode.Adaptive -> "Adaptive"
        NoiseMode.Cancelling -> "ANC"
    }

/** The buds can't be told to stop, so the button just reads "Ringing" for as long as the tone lasts. */
@Composable
private fun RingButton(side: String, modifier: Modifier = Modifier, onRing: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    var ringing by remember { mutableStateOf(false) }
    LaunchedEffect(ringing) {
        if (ringing) {
            delay(6_000)
            ringing = false
        }
    }
    ChipButton(
        text = if (ringing) "Ringing" else "Ring $side",
        fill = if (ringing) 1f else 0f,
        enabled = !ringing,
        icon = Icons.AutoMirrored.Rounded.VolumeUp,
        modifier = modifier,
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            ringing = true
            onRing()
        },
    )
}
