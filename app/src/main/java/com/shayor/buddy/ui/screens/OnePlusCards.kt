package com.shayor.buddy.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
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
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.shayor.buddy.data.oneplus.BassWave
import com.shayor.buddy.data.oneplus.ControlLink
import com.shayor.buddy.data.oneplus.EqPreset
import com.shayor.buddy.data.oneplus.Level
import com.shayor.buddy.data.oneplus.NoiseMode
import com.shayor.buddy.data.oneplus.OnePlusState
import com.shayor.buddy.data.oneplus.Pod
import com.shayor.buddy.ui.BuddyViewModel
import com.shayor.buddy.ui.components.BatteryRing
import com.shayor.buddy.ui.components.GlassCard
import com.shayor.buddy.ui.components.MorphButton
import com.shayor.buddy.ui.components.SectionLabel
import com.shayor.buddy.ui.components.Segmented
import com.shayor.buddy.ui.components.StepSlider
import com.shayor.buddy.ui.components.bounceClick
import com.shayor.buddy.ui.components.rememberLoopClock
import com.shayor.buddy.ui.theme.Buddy
import com.shayor.buddy.ui.theme.LocalPalette
import kotlinx.coroutines.delay

/** Battery per bud and noise control: what you reach for first. */
@Composable
fun OnePlusPrimary(vm: BuddyViewModel, state: OnePlusState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GlassCard(Modifier.fillMaxWidth()) {
            SectionLabel("Battery")
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                PodGauge("Left", state.battery[Pod.Left], wearCaption(state.wear[Pod.Left]))
                PodGauge("Right", state.battery[Pod.Right], wearCaption(state.wear[Pod.Right]))
                PodGauge("Case", state.battery[Pod.Case], if (state.battery[Pod.Case] == null) "Not in view" else null)
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            SectionLabel("Noise control")
            Spacer(Modifier.height(14.dp))
            ModeGrid(state.noise, vm::setNoise)
            Spacer(Modifier.height(14.dp))
            AnimatedContent(
                targetState = state.noise,
                transitionSpec = {
                    (fadeIn(tween(380, delayMillis = 60)) + slideInVertically(tween(480)) { it / 3 }) togetherWith fadeOut(tween(140))
                },
                label = "noise-caption",
            ) { mode ->
                Text(mode?.caption ?: "Reading from your buds…", style = MaterialTheme.typography.bodyMedium, color = Buddy.TextDim)
            }
        }
    }
}

/** Sound shaping and find: less frequent, so they sit below playback. */
@Composable
fun OnePlusSecondary(vm: BuddyViewModel, state: OnePlusState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SoundCard(state.eq, state.bass, state.bassWaveOn, vm::setEq, vm::setBassLevel)
        GlassCard(Modifier.fillMaxWidth()) {
            SectionLabel("Find")
            Spacer(Modifier.height(8.dp))
            Text(
                "Rings loudly for a few seconds. Take them out of your ears first.",
                style = MaterialTheme.typography.bodyMedium,
                color = Buddy.TextDim,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RingButton("Ring left") { vm.ringBud(Pod.Left) }
                RingButton("Ring right") { vm.ringBud(Pod.Right) }
            }
        }
    }
}

/** A small card while the control channel opens, or a retry if it couldn't. */
@Composable
fun ControlLinkNote(link: ControlLink, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val pulse = rememberLoopClock(active = link == ControlLink.Connecting, periodMillis = 1_100)
    GlassCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (link == ControlLink.Unavailable) {
                Column(Modifier.weight(1f)) {
                    Text("Controls unavailable", style = MaterialTheme.typography.titleMedium)
                    Text("Close HeyMelody, then try again.", style = MaterialTheme.typography.bodyMedium, color = Buddy.TextDim)
                }
                MorphButton("Try again", fill = 1f, onClick = onRetry)
            } else {
                Box(
                    Modifier
                        .size(8.dp)
                        .drawBehind { drawCircle(palette.accent2, alpha = 0.3f + 0.7f * (1f - pulse.value)) },
                )
                Spacer(Modifier.width(12.dp))
                Text("Reaching your Buds 4…", style = MaterialTheme.typography.bodyMedium, color = Buddy.TextDim)
            }
        }
    }
}

// --- Battery ------------------------------------------------------------------------------------

@Composable
private fun PodGauge(label: String, level: Level?, caption: String?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        BatteryRing(level?.percent, Modifier.size(88.dp), compact = true, charging = level?.charging == true)
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Buddy.Text)
        Text(caption ?: " ", style = MaterialTheme.typography.bodyMedium, color = Buddy.TextFaint)
    }
}

/** Wear flags: 0x02 in ear, 0x01 out of case, 0x04 present. */
private fun wearCaption(flags: Int?): String? = when {
    flags == null -> null
    flags and 0x02 != 0 -> "In ear"
    flags and 0x01 != 0 -> "Out"
    flags and 0x04 != 0 -> "In case"
    else -> "Away"
}

// --- Noise --------------------------------------------------------------------------------------

private val NoiseMode.icon: ImageVector
    get() = when (this) {
        NoiseMode.Off -> Icons.Rounded.NoiseControlOff
        NoiseMode.Transparency -> Icons.Rounded.Hearing
        NoiseMode.Adaptive -> Icons.Rounded.AutoAwesome
        NoiseMode.Cancelling -> Icons.Rounded.NoiseAware
    }

private val NoiseMode.tileLabel: String
    get() = when (this) {
        NoiseMode.Off -> "Off"
        NoiseMode.Transparency -> "Transparency"
        NoiseMode.Adaptive -> "Adaptive"
        NoiseMode.Cancelling -> "Cancelling"
    }

/** Four tiles; the chosen one fills with the accent gradient and its icon inverts. */
@Composable
private fun ModeGrid(current: NoiseMode?, onSelect: (NoiseMode) -> Unit) {
    val rows = listOf(listOf(NoiseMode.Cancelling, NoiseMode.Adaptive), listOf(NoiseMode.Transparency, NoiseMode.Off))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { mode -> ModeTile(mode, mode == current, Modifier.weight(1f)) { onSelect(mode) } }
            }
        }
    }
}

@Composable
private fun ModeTile(mode: NoiseMode, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val palette = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    val t = animateFloatAsState(if (selected) 1f else 0f, tween(360), label = "tile")
    Row(
        modifier
            .height(58.dp)
            .semantics {
                this.selected = selected
                role = Role.RadioButton
            }
            .bounceClick(pressedScale = 0.95f, onClickLabel = mode.title) {
                if (!selected) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onClick()
                }
            }
            .drawBehind {
                val r = CornerRadius(18.dp.toPx())
                drawRoundRect(Buddy.Glass, cornerRadius = r, alpha = 1f - t.value)
                drawRoundRect(Buddy.Hairline, cornerRadius = r, style = Stroke(1.dp.toPx()), alpha = 1f - t.value)
                if (t.value > 0f) {
                    // A soft outer glow, then the gradient face.
                    val g = 6.dp.toPx() * t.value
                    drawRoundRect(
                        palette.accent,
                        topLeft = Offset(-g, -g),
                        size = Size(size.width + 2 * g, size.height + 2 * g),
                        cornerRadius = CornerRadius(18.dp.toPx() + g),
                        alpha = 0.12f * t.value,
                    )
                    drawRoundRect(palette.brush, cornerRadius = r, alpha = t.value)
                }
            }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val content = lerp(Buddy.Text, palette.onAccent, t.value)
        Icon(mode.icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(mode.tileLabel, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
    }
}

// --- Sound --------------------------------------------------------------------------------------

@Composable
private fun SoundCard(
    eq: EqPreset?,
    bass: BassWave?,
    bassOn: Boolean?,
    onEq: (EqPreset) -> Unit,
    onBass: (Int) -> Unit,
) {
    val presets = remember(eq) {
        buildList {
            add(EqPreset.Balanced); add(EqPreset.Serenade); add(EqPreset.Bass)
            if (eq == EqPreset.Custom) add(EqPreset.Custom) // only offered once one has been saved
        }
    }
    GlassCard(Modifier.fillMaxWidth()) {
        SectionLabel("Sound")
        Spacer(Modifier.height(14.dp))
        Segmented(options = presets, selected = eq, label = { it.title }, onSelect = onEq)
        if (bass != null) {
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("BassWave", style = MaterialTheme.typography.bodyMedium, color = Buddy.TextDim)
                Spacer(Modifier.weight(1f))
                Text(if (bass.level > 0) "+${bass.level}" else "${bass.level}", style = MaterialTheme.typography.bodyMedium, color = Buddy.Text)
            }
            StepSlider(
                value = bass.level,
                range = bass.min..bass.max,
                onValueChange = onBass,
                label = "BassWave",
                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = if (bassOn == false) 0.45f else 1f },
            )
            if (bassOn == false) {
                Text(
                    "Off in HeyMelody. Your level is kept for when it's on.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Buddy.TextFaint,
                )
            }
        }
    }
}

// --- Find ---------------------------------------------------------------------------------------

/** The buds can't be told to stop, so the button just shows rings for as long as the tone lasts. */
@Composable
private fun RingButton(text: String, onRing: () -> Unit) {
    val palette = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    var ringing by remember { mutableStateOf(false) }
    LaunchedEffect(ringing) {
        if (ringing) {
            delay(6_000)
            ringing = false
        }
    }
    val rings = rememberLoopClock(active = ringing, periodMillis = 1_400)
    Box(
        Modifier.drawBehind {
            if (ringing) {
                val p = rings.value
                val grow = 12.dp.toPx() * p
                drawRoundRect(
                    palette.accent2,
                    topLeft = Offset(-grow, -grow),
                    size = Size(size.width + 2 * grow, size.height + 2 * grow),
                    cornerRadius = CornerRadius(size.height / 2f + grow),
                    style = Stroke(1.5.dp.toPx()),
                    alpha = 0.45f * (1f - p),
                )
            }
        },
    ) {
        MorphButton(
            text = if (ringing) "Ringing" else text,
            fill = if (ringing) 1f else 0f,
            enabled = !ringing,
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                ringing = true
                onRing()
            },
        )
    }
}
