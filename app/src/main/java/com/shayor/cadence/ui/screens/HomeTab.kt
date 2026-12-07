package com.shayor.cadence.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shayor.cadence.data.AudioDevice
import com.shayor.cadence.data.LinkState
import com.shayor.cadence.data.oneplus.BudsLink
import com.shayor.cadence.data.oneplus.ControlLink
import com.shayor.cadence.data.oneplus.Level
import com.shayor.cadence.data.oneplus.NoiseMode
import com.shayor.cadence.data.oneplus.OnePlusState
import com.shayor.cadence.data.oneplus.Pod
import com.shayor.cadence.data.oneplus.RingWay
import com.shayor.cadence.data.oneplus.anyInEar
import com.shayor.cadence.data.oneplus.budInEar
import com.shayor.cadence.data.oneplus.caseState
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import com.shayor.cadence.data.oneplus.ringWay
import com.shayor.cadence.ui.CadenceViewModel
import com.shayor.cadence.ui.components.BudArt
import com.shayor.cadence.ui.components.CadenceButton
import com.shayor.cadence.ui.components.CaseArt
import com.shayor.cadence.ui.components.ChoiceRow
import com.shayor.cadence.ui.components.EmptyArt
import com.shayor.cadence.ui.components.EmptyState
import com.shayor.cadence.ui.components.Meter
import com.shayor.cadence.ui.components.Placeholder
import com.shayor.cadence.ui.components.Panel
import com.shayor.cadence.ui.components.Pill
import com.shayor.cadence.ui.components.SectionLabel
import com.shayor.cadence.ui.components.Segmented
import com.shayor.cadence.ui.components.pressScale
import com.shayor.cadence.ui.theme.Cadence
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.math.PI
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.border
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.rounded.Bolt
import com.shayor.cadence.ui.components.accentFill
import com.shayor.cadence.ui.components.glassChip

@Composable
fun ColumnScope.HomeTab(
    vm: CadenceViewModel,
    device: AudioDevice?,
    op: OnePlusState,
    onChooseDevice: () -> Unit,
    onPair: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val ready = controlsReady(device, op)
    val status = when {
        device == null -> "Tap to add your earbuds"
        device.link != LinkState.Connected -> linkLabel(device.link)
        !device.onePlus -> "Connected" + (device.battery?.let { " · $it%" } ?: "")
        op.link == ControlLink.Ready -> "Connected"
        op.link == ControlLink.Unavailable -> "Connected · controls unavailable"
        else -> "Connected · getting ready…"
    }
    DeviceHeader(device, status, onClick = if (device == null) onPair else onChooseDevice)

    when {
        device == null -> {
            Spacer(Modifier.weight(1f))
            EmptyState(
                art = EmptyArt.Pair,
                title = "Let's find your earbuds",
                body = "Open the case near your phone and Cadence will pair them in a moment.",
                action = "Add earbuds",
                onAction = onPair,
            )
            Spacer(Modifier.weight(1f))
        }
        device.link == LinkState.Disconnected -> {
            Spacer(Modifier.weight(1f))
            EmptyState(
                art = EmptyArt.Case,
                title = "Resting in the case",
                body = "Open the case or take your earbuds out, and they'll connect on their own.",
                action = "Connect",
                onAction = { if (!vm.connect(device)) onOpenSettings() },
                secondary = "Choose another device",
                onSecondary = onChooseDevice,
            )
            Spacer(Modifier.weight(1f))
        }
        else -> {
            if (budsLive(device, op)) {
                // Full layout straight away; values fill in where their placeholders sit.
                SectionLabel("Battery")
                BatteryPanel(op, op.loading)
                SectionLabel("Noise control")
                NoisePanel(op.noise, vm::setNoise, op.loading)
            } else if (device.onePlus && op.link == ControlLink.Unavailable) {
                Spacer(Modifier.height(20.dp))
                EmptyState(
                    art = EmptyArt.PairQuiet,
                    title = "Couldn't reach your earbuds",
                    body = "Music still plays as usual. Close other earbud apps, then try again.",
                    action = "Try again",
                    onAction = vm::retryControls,
                    artSize = 120.dp,
                )
            }
            SectionLabel("Now playing")
            PlaybackPanel(vm)
            // Where it's playing follows what's playing; only with the buds live and two devices connected.
            if (budsLive(device, op)) {
                op.links?.filter { it.connected }?.takeIf { it.size >= 2 }?.let { links ->
                    SectionLabel("Audio source", tag = "Experimental", tagIcon = Icons.Rounded.Science)
                    SourcePanel(vm, device, links)
                }
            }
            SectionLabel("Check your earbuds")
            FindPanel(vm, ready, op)
        }
    }
}

// --- Battery --------------------------------------------------------------------------------------

@Composable
private fun BatteryPanel(op: OnePlusState, loading: Boolean) {
    val case = op.battery[Pod.Case]
    // The earbuds can't see the lid, and only report the case's charge while a bud is in it:
    // with both out, the level shown is the last one they sent.
    // The lid itself they do give away: a bud in the case that goes quiet has had it shut on it.
    val caseNote = when {
        loading -> null
        else -> caseState(op.wear, op.shut) ?: if (case == null) "Unknown" else "Last checked"
    }
    val shownCase = if (!anyBudInCase(op)) case?.copy(charging = false) else case
    Panel(padding = 18.dp) {
        SplitDial(op, loading)
        com.shayor.cadence.ui.components.Hairline(Modifier.padding(top = 16.dp, bottom = 14.dp))
        CaseRow(shownCase, caseNote, loading, art = {
            CaseArt(Modifier.size(width = 34.dp, height = 22.dp), charging = case?.charging == true, presence = if (case == null) 0.45f else 1f, level = case?.percent)
        })
    }
}

/** Arc colour for a level: green while charging, warm when low, else the accent. */
@Composable
private fun levelTone(level: Level?): Color = when {
    level?.charging == true -> ChargeGreen
    level != null && level.percent <= 20 -> LowWarm
    else -> Cadence.colors.accent
}

/** One fill that sweeps in the first time (after [delayMs]) and glides between readings. */
@Composable
private fun rememberFill(level: Level?, delayMs: Long): Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val fill = remember { Animatable(0f) }
    LaunchedEffect(level?.percent) {
        if (fill.value == 0f) kotlinx.coroutines.delay(delayMs)
        fill.animateTo((level?.percent ?: 0) / 100f, spring(dampingRatio = 0.88f, stiffness = 45f))
    }
    return fill
}

/** A soft breathing value while charging; null otherwise, so nothing runs at rest. */
@Composable
private fun rememberBreath(charging: Boolean): androidx.compose.runtime.State<Float>? =
    if (charging) {
        rememberInfiniteTransition(label = "charge").animateFloat(
            0.35f, 1f, infiniteRepeatable(tween(1_200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "charge-t",
        )
    } else null

/**
 * The earbuds as one wide gauge split down the middle: the left earbud fills the left half and the
 * right earbud the right, each sweeping up from the bottom to its level with a glowing bead at the
 * tip, over faint quarter ticks. The pair sits in the arc; each number sits under its half.
 */
@Composable
private fun SplitDial(op: OnePlusState, loading: Boolean) {
    val c = Cadence.colors
    val left = op.battery[Pod.Left]
    val right = op.battery[Pod.Right]
    val lf = rememberFill(left, 0)
    val rf = rememberFill(right, 140)
    val lTone = levelTone(left)
    val rTone = levelTone(right)
    val lBreath = rememberBreath(left?.charging == true)
    val rBreath = rememberBreath(right?.charging == true)
    val track = c.text.copy(alpha = if (c.dark) 0.08f else 0.07f)
    val tick = c.text.copy(alpha = if (c.dark) 0.22f else 0.18f)
    Box(Modifier.fillMaxWidth().height(150.dp)) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = 11.dp.toPx()
            val r = minOf(size.width / 2f - stroke, size.height - stroke / 2f - 2.dp.toPx())
            val center = Offset(size.width / 2f, size.height - stroke / 2f)
            val box = Rect(center, r)
            val gap = 7f // degrees, each side of the top
            val half = 90f - gap
            val cap = Stroke(stroke, cap = StrokeCap.Round)
            // Tracks.
            drawArc(track, 180f, half, false, box.topLeft, box.size, style = cap)
            drawArc(track, 360f, -half, false, box.topLeft, box.size, style = cap)
            // Quarter ticks along the inside of each half.
            for (q in 1..3) {
                for (side in 0..1) {
                    val deg = if (side == 0) 180f + half * q / 4f else 360f - half * q / 4f
                    val a = Math.toRadians(deg.toDouble())
                    val rr = r - stroke * 1.25f
                    drawCircle(tick, 1.6.dp.toPx(), Offset(center.x + (rr * kotlin.math.cos(a)).toFloat(), center.y + (rr * kotlin.math.sin(a)).toFloat()))
                }
            }
            fun half(fill: Float, tone: Color, breath: Float?, leftSide: Boolean) {
                if (fill <= 0f) return
                val sweep = half * fill
                val start = if (leftSide) 180f else 360f
                val signed = if (leftSide) sweep else -sweep
                drawArc(
                    // Brighter toward the top, softer at the base: the same on both halves.
                    Brush.verticalGradient(listOf(tone, tone.copy(alpha = 0.6f)), startY = center.y - r, endY = center.y),
                    start, signed, false, box.topLeft, box.size, style = cap,
                )
                // The glowing bead at the tip.
                val endDeg = start + signed
                val a = Math.toRadians(endDeg.toDouble())
                val tip = Offset(center.x + (r * kotlin.math.cos(a)).toFloat(), center.y + (r * kotlin.math.sin(a)).toFloat())
                // A faint halo and a small soft bead: a highlight, not a glow.
                val glow = 0.18f * (breath ?: 0.7f)
                drawCircle(Brush.radialGradient(listOf(tone.copy(alpha = glow), Color.Transparent), center = tip, radius = stroke * 1.15f), stroke * 1.15f, tip)
                drawCircle(Color.White.copy(alpha = 0.7f), stroke * 0.16f, tip)
            }
            half(lf.value, lTone, lBreath?.value, leftSide = true)
            half(rf.value, rTone, rBreath?.value, leftSide = false)
        }
        // The pair, resting in the arc.
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BudArt(right = false, modifier = Modifier.size(width = 40.dp, height = 64.dp), presence = presence(op.wear[Pod.Left]))
            BudArt(right = true, modifier = Modifier.size(width = 40.dp, height = 64.dp), presence = presence(op.wear[Pod.Right]))
        }
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth()) {
        DialReadout("Left", left, wearLabel(op.wear[Pod.Left]), loading, Alignment.Start, Modifier.weight(1f))
        DialReadout("Right", right, wearLabel(op.wear[Pod.Right]), loading, Alignment.End, Modifier.weight(1f))
    }
}

@Composable
private fun DialReadout(label: String, level: Level?, note: String?, loading: Boolean, align: Alignment.Horizontal, modifier: Modifier) {
    val c = Cadence.colors
    val low = level != null && level.percent <= 20 && !level.charging
    Column(modifier, horizontalAlignment = align) {
        Box(Modifier.height(32.dp), contentAlignment = Alignment.BottomStart) {
            if (level == null && loading) {
                Placeholder(52.dp, 22.dp)
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    if (level?.charging == true) Icon(Icons.Rounded.Bolt, "Charging", tint = ChargeGreen, modifier = Modifier.padding(end = 2.dp, bottom = 4.dp).size(16.dp))
                    // Counts up to the reading; only this Text recomposes while it runs.
                    val shown by animateIntAsState(level?.percent ?: 0, tween(1_100), label = "battery")
                    Text(if (level == null) "–" else shown.toString(), style = MaterialTheme.typography.headlineSmall.copy(fontSize = 26.sp), color = if (low) LowWarm else c.text)
                    if (level != null) {
                        Text("%", style = MaterialTheme.typography.bodyMedium, color = c.textDim, modifier = Modifier.padding(start = 1.dp, bottom = 4.dp))
                    }
                }
            }
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.textDim, maxLines = 1)
        Spacer(Modifier.height(6.dp))
        StatusChip(if (level?.charging == true) "Charging" else note)
    }
}

/**
 * A small tinted pill for a battery's state ("In ear", "Charging", "Last checked"…), with an icon.
 * Live states take a colour; the rest stay quiet. A new state crossfades in with a slight scale.
 */
@Composable
private fun StatusChip(status: String?) {
    val c = Cadence.colors
    androidx.compose.animation.AnimatedContent(
        targetState = status,
        transitionSpec = {
            (androidx.compose.animation.fadeIn(tween(220)) + androidx.compose.animation.scaleIn(spring(dampingRatio = 0.7f, stiffness = 500f), initialScale = 0.85f)) togetherWith
                androidx.compose.animation.fadeOut(tween(120))
        },
        label = "status-chip",
    ) { s ->
        if (s.isNullOrEmpty()) {
            Spacer(Modifier.height(24.dp))
            return@AnimatedContent
        }
        val (icon, tone) = when (s) {
            "In ear" -> Icons.Rounded.Hearing to c.accent
            "Charging" -> Icons.Rounded.Bolt to ChargeGreen
            "In case" -> Icons.Rounded.Inventory2 to c.text
            "Out" -> Icons.Rounded.BackHand to c.text
            "Last checked" -> Icons.Rounded.History to c.text
            "Open" -> Icons.Rounded.Inventory2 to c.accent
            "Closed" -> Icons.Rounded.Lock to c.text
            "Empty" -> Icons.Rounded.CheckBoxOutlineBlank to c.text
            "Away" -> Icons.Rounded.LinkOff to c.textDim
            else -> Icons.Rounded.QuestionMark to c.textDim
        }
        val live = tone == c.accent || tone == ChargeGreen
        Row(
            Modifier
                .height(24.dp)
                .clip(CircleShape)
                .background(tone.copy(alpha = if (live) (if (c.dark) 0.16f else 0.13f) else (if (c.dark) 0.08f else 0.06f)))
                .border(1.dp, tone.copy(alpha = if (live) 0.28f else 0.10f), CircleShape)
                .padding(start = 7.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = if (live) tone else c.textDim, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(5.dp))
            Text(s, style = MaterialTheme.typography.labelMedium, color = if (live) tone else c.text.copy(alpha = 0.8f), maxLines = 1)
        }
    }
}

/** The case below the dial: drawing, name and state, a fine bar, and its percentage. */
@Composable
private fun CaseRow(level: Level?, note: String?, loading: Boolean, art: @Composable () -> Unit) {
    val c = Cadence.colors
    val fill = rememberFill(level, 280)
    val tone = levelTone(level)
    val breath = rememberBreath(level?.charging == true)
    val track = c.text.copy(alpha = if (c.dark) 0.08f else 0.07f)
    val charging = level?.charging == true
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 44.dp, height = 36.dp), contentAlignment = Alignment.Center) { art() }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            // Name, state and number on one line, centred together; the bar beneath, aligned with the name.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Case", style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1)
                Spacer(Modifier.width(10.dp))
                // Where the case is, when that can be told; else whether it's charging.
                StatusChip(if (charging && note !in CaseStates) "Charging" else note)
                Spacer(Modifier.weight(1f))
                if (level == null && loading) {
                    Placeholder(40.dp, 18.dp)
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        val shown by animateIntAsState(level?.percent ?: 0, tween(1_100), label = "case")
                        Text(if (level == null) "–" else shown.toString(), style = MaterialTheme.typography.titleMedium, color = c.text)
                        if (level != null) Text("%", style = MaterialTheme.typography.bodySmall, color = c.textDim, modifier = Modifier.padding(start = 1.dp, bottom = 2.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                // Same stroke, track, fill and tip as the earbuds' dial, laid flat.
                val h = 11.dp.toPx()
                val top = (size.height - h) / 2f
                val r = androidx.compose.ui.geometry.CornerRadius(h / 2f)
                drawRoundRect(track, Offset(0f, top), androidx.compose.ui.geometry.Size(size.width, h), r)
                val w = size.width * fill.value
                if (w > 0f) {
                    drawRoundRect(Brush.horizontalGradient(listOf(tone.copy(alpha = 0.6f), tone), startX = 0f, endX = w), Offset(0f, top), androidx.compose.ui.geometry.Size(w.coerceAtLeast(h), h), r)
                    val tip = Offset((w - h / 2f).coerceAtLeast(h / 2f), size.height / 2f)
                    val glow = 0.18f * (breath?.value ?: 0.7f)
                    drawCircle(Brush.radialGradient(listOf(tone.copy(alpha = glow), Color.Transparent), center = tip, radius = h * 1.15f), h * 1.15f, tip)
                    drawCircle(Color.White.copy(alpha = 0.7f), h * 0.16f, tip)
                }
            }
        }
    }
}

/** True when at least one bud sits in the case (present, not out), so the case's level is live. */
private fun anyBudInCase(op: OnePlusState): Boolean =
    listOf(Pod.Left, Pod.Right).any { pod -> op.wear[pod]?.let { it and 0x04 != 0 && it and 0x01 == 0 } == true }

/** Wear flags: 0x04 present, 0x01 out of case, 0x02 in ear. */
private fun wearLabel(flags: Int?): String? = when {
    flags == null -> null
    flags and 0x04 == 0 -> "Away"
    flags and 0x02 != 0 -> "In ear"
    flags and 0x01 != 0 -> "Out"
    else -> "In case"
}

/** Full strength when out of the case; softened in the case; faint when away. */
private fun presence(flags: Int?): Float = when {
    flags == null -> 1f
    flags and 0x04 == 0 -> 0.3f
    flags and 0x01 == 0 -> 0.6f
    else -> 1f
}

/**
 * One earbud you can ring to find it. Idle, it shows the earbud and a Ring button. Ringing, soft
 * rings pulse out around the earbud, it gives a small wiggle now and then, the tile takes the
 * accent, and the button becomes Stop. The pulse and wiggle run only while it's ringing.
 */
@Composable
private fun RingTile(pod: Pod, ringing: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier, blocked: String? = null, idle: String = "Ready to ring") {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val on by animateFloatAsState(if (ringing) 1f else 0f, tween(260), label = "ring-on")
    val pulse = if (ringing) {
        rememberInfiniteTransition(label = "ring").animateFloat(0f, 1f, infiniteRepeatable(tween(1_400, easing = LinearEasing)), label = "ring-t")
    } else null
    val accent = c.accent
    val shape = RoundedCornerShape(22.dp)
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        modifier
            .pressScale(source)
            .clip(shape)
            // Raised glass like the rest of Home; the accent tint takes over while it rings.
            .background(androidx.compose.ui.graphics.lerp(c.glassStrong, accent.copy(alpha = if (c.dark) 0.14f else 0.12f), on))
            .border(
                1.dp,
                Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(c.rim, accent.copy(alpha = 0.5f), on), androidx.compose.ui.graphics.lerp(Color.Transparent, accent.copy(alpha = 0.25f), on))),
                shape,
            )
            // Can't be rung just now (see [blocked]); one already ringing can still be stopped.
            .graphicsLayer { alpha = if (blocked != null && !ringing) 0.5f else 1f }
            .clickable(source, enabled = blocked == null || ringing, indication = null, role = androidx.compose.ui.semantics.Role.Button, onClickLabel = if (ringing) "Stop ringing" else "Ring") {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onToggle()
            }
            .padding(vertical = 14.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(84.dp).drawBehind {
                val p = pulse?.value ?: return@drawBehind
                // Two soft rings spreading out from the earbud, half a beat apart.
                for (k in 0..1) {
                    val t = (p + k * 0.5f) % 1f
                    drawCircle(accent.copy(alpha = 0.35f * (1f - t)), radius = size.minDimension * (0.28f + 0.30f * t), style = Stroke(1.5.dp.toPx()))
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            BudArt(
                right = pod == Pod.Right,
                modifier = Modifier.size(width = 34.dp, height = 54.dp).graphicsLayer {
                    val p = pulse?.value ?: return@graphicsLayer
                    // A little ring-shake at the start of each pulse, still in between.
                    rotationZ = if (p < 0.25f) sin(p / 0.25f * 4f * PI.toFloat()) * 7f * (1f - p / 0.25f) else 0f
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.2f)
                },
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(if (pod == Pod.Left) "Left" else "Right", style = MaterialTheme.typography.titleMedium, color = c.text)
        androidx.compose.animation.AnimatedContent(
            targetState = if (ringing) "Ringing…" else blocked ?: idle,
            transitionSpec = { androidx.compose.animation.fadeIn(tween(200)) togetherWith androidx.compose.animation.fadeOut(tween(120)) },
            label = "ring-state",
        ) { label ->
            Text(label, style = MaterialTheme.typography.bodySmall, color = if (label == "Ringing…") accent else c.textDim)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier
                .height(36.dp)
                .clip(CircleShape)
                .then(if (ringing) Modifier.background(accent) else Modifier.background(c.glassStrong))
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (ringing) Icons.Rounded.Stop else Icons.Rounded.NotificationsActive, null, tint = if (ringing) c.onAccent else accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (ringing) "Stop" else "Ring", style = MaterialTheme.typography.labelLarge, color = if (ringing) c.onAccent else c.text)
        }
    }
}

private val ChargeGreen = Color(0xFF4FC27E)
private val CaseStates = setOf("Open", "Closed", "Empty")
private val LowWarm = Color(0xFFD9826F)

// --- Noise ----------------------------------------------------------------------------------------

private fun NoiseMode.short() = title

internal fun NoiseMode.icon(): ImageVector = when (this) {
    NoiseMode.Off -> Icons.Rounded.PowerSettingsNew
    NoiseMode.Transparency -> Icons.Rounded.Hearing
    NoiseMode.Adaptive -> Icons.Rounded.AutoAwesome
    NoiseMode.Cancelling -> Icons.Rounded.NoiseControlOff
}

private val noiseOrder = listOf(NoiseMode.Cancelling, NoiseMode.Adaptive, NoiseMode.Transparency, NoiseMode.Off)

@Composable
private fun NoisePanel(mode: NoiseMode?, onSelect: (NoiseMode) -> Unit, loading: Boolean) {
    val c = Cadence.colors
    Panel(padding = 14.dp) {
        Segmented(noiseOrder, mode, { it.short() }, onSelect, icon = { it.icon() })
        AnimatedContent(
            targetState = mode,
            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(120)) },
            label = "noise-caption",
        ) { m ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp).padding(top = 14.dp, bottom = 4.dp)) {
                if (m == null && loading) {
                    Placeholder(120.dp, 16.dp, Modifier.padding(vertical = 2.dp))
                    Spacer(Modifier.height(5.dp))
                    Placeholder(190.dp, 12.dp)
                } else {
                    Text(m?.title ?: "Noise control", style = MaterialTheme.typography.titleMedium, color = c.text)
                    Text(m?.caption ?: "Choose a mode above.", style = MaterialTheme.typography.bodySmall, color = c.textDim)
                }
            }
        }
    }
}

// --- Dual connection --------------------------------------------------------------------------

/**
 * The devices the earbuds are connected to. Tapping one moves the music there; both stay connected
 * (only this phone's media link is dropped or restored), so the selection is that link's real state.
 */
@Composable
private fun SourcePanel(vm: CadenceViewModel, device: AudioDevice, links: List<BudsLink>) {
    val c = Cadence.colors
    val others = links.filterNot { it.here }
    val switchingTo by vm.switchingTo.collectAsStateWithLifecycle()
    Panel(padding = 8.dp) {
        // The earbuds never report which device they're playing, and from here "nothing is playing"
        // and "the other device is playing" look the same. So this phone stays the source by default
        // (the other device only after a switch), and its caption says only what Android knows:
        // whether this phone is streaming to the earbuds right now.
        links.sortedByDescending { it.here }.forEach { link ->
            val selected = if (link.here) device.media else !device.media && link == others.firstOrNull()
            val busy = switchingTo == link.address
            ChoiceRow(
                title = link.name,
                selected = selected,
                onClick = { if (selected) Unit else if (link.here) vm.switchHere() else vm.switchTo(link) },
                busy = busy,
                enabled = switchingTo == null,
                caption = when {
                    busy -> "Switching…"
                    link.here && selected && device.streaming -> "This phone · Playing"
                    link.here && selected -> "This phone · Not playing"
                    link.here -> "This phone · Tap to switch here"
                    selected -> "Music plays from here"
                    else -> "Connected · Tap to switch"
                },
                icon = if (link.computer) Icons.Rounded.Laptop else Icons.Rounded.Smartphone,
            )
        }
        Text(
            "Switching moves your music. Both stay connected for calls.",
            style = MaterialTheme.typography.bodySmall,
            color = c.textDim,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 8.dp),
        )
        // Said plainly, once, where the switching happens: the earbuds don't always go along.
        com.shayor.cadence.ui.components.Hairline(Modifier.padding(horizontal = 16.dp))
        Row(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(Icons.Rounded.Science, null, tint = c.accent, modifier = Modifier.padding(top = 1.dp).size(16.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "Still being worked out. Your earbuds don't always follow a switch. If the music stays where it was, tap again, or pick the earbuds on the other device.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textDim,
            )
        }
    }
}

// --- Playback -------------------------------------------------------------------------------------

@Composable
private fun PlaybackPanel(vm: CadenceViewModel) {
    val c = Cadence.colors
    val ctx = LocalContext.current
    val sessionPlaying by vm.playing.collectAsStateWithLifecycle()
    val track by vm.track.collectAsStateWithLifecycle()
    val access by vm.trackAccess.collectAsStateWithLifecycle()
    val volume by vm.volume.collectAsStateWithLifecycle()
    val playing = track?.playing ?: sessionPlaying
    Panel {
        // What's playing: artwork, title, artist · app. Or a quiet line asking for access.
        AnimatedContent(
            targetState = track,
            contentKey = { it?.title to it?.artist },
            transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(140)) },
            label = "track",
        ) { t ->
            val asking = t == null && !access
            Column(Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(c.accentSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    val art = t?.art
                    if (art != null) {
                        Image(art.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, tint = c.accent, modifier = Modifier.size(24.dp))
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    when {
                        t != null -> {
                            Text(t.title, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val sub = listOfNotNull(t.artist, t.app).joinToString(" · ")
                            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = c.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        access -> {
                            Text("Nothing playing", style = MaterialTheme.typography.titleMedium, color = c.text)
                            Text("Start something and it'll show here.", style = MaterialTheme.typography.bodySmall, color = c.textDim)
                        }
                        else -> {
                            Text("See what's playing", style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1)
                            Text("Song, artist and app, right here.", style = MaterialTheme.typography.bodySmall, color = c.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (asking) {
                    Spacer(Modifier.width(12.dp))
                    Pill("Allow", { runCatching { ctx.startActivity(vm.trackAccessIntent()) } })
                }
            }
            // Why it's asked, said once and quietly, aligned under the text.
            if (asking) {
                Row(
                    Modifier.padding(start = 66.dp, top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Lock, null, tint = c.textDim.copy(alpha = 0.8f), modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Private. Only reads the song that's playing.",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        color = c.textDim.copy(alpha = 0.8f),
                    )
                }
            }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIcon(Icons.Rounded.SkipPrevious, "Previous", vm::previous, 52.dp, filled = false)
            RoundIcon(
                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (playing) "Pause" else "Play",
                vm::togglePlay, 68.dp, filled = true, morph = true,
            )
            RoundIcon(Icons.Rounded.SkipNext, "Next", vm::next, 52.dp, filled = false)
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.VolumeDown, null, tint = c.textDim, modifier = Modifier.size(20.dp))
            com.shayor.cadence.ui.components.CapsuleSlider(volume, vm.maxVolume, vm::setVolume, "Volume", Modifier.weight(1f).padding(horizontal = 12.dp))
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = c.textDim, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit, size: Dp, filled: Boolean, morph: Boolean = false) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .pressScale(source)
            .size(size)
            .then(if (filled) Modifier.accentFill(CircleShape) else Modifier.glassChip())
            .clickable(source, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (filled) c.onAccent else c.text
        if (morph) {
            AnimatedContent(
                targetState = icon,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = 0.55f, stiffness = 500f), initialScale = 0.4f) + fadeIn(tween(150))) togetherWith
                        (scaleOut(tween(120), targetScale = 0.4f) + fadeOut(tween(120)))
                },
                label = "play",
            ) { Icon(it, label, tint = tint, modifier = Modifier.size(size * 0.46f)) }
        } else {
            Icon(icon, label, tint = tint, modifier = Modifier.size(size * 0.46f))
        }
    }
}

// --- Find -----------------------------------------------------------------------------------------

@Composable
private fun FindPanel(vm: CadenceViewModel, ready: Boolean, op: OnePlusState) {
    val c = Cadence.colors
    val finding by vm.finding.collectAsStateWithLifecycle()
    val check by vm.soundCheck.collectAsStateWithLifecycle()
    Panel {
        // Sound check: a soft chime in the left ear, then the right.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Sound check", style = MaterialTheme.typography.titleMedium, color = c.text)
                AnimatedContent(
                    targetState = check,
                    transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(100)) },
                    label = "check",
                ) { side ->
                    Text(
                        when (side) {
                            true -> "Left earbud…"
                            false -> "Right earbud…"
                            null -> "A soft chime in the left ear, then the right."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (side != null) c.accent else c.textDim,
                    )
                }
            }
            CadenceButton("Play", vm::runSoundCheck, filled = false, icon = Icons.Rounded.GraphicEq, enabled = check == null)
        }
        com.shayor.cadence.ui.components.Hairline(Modifier.padding(vertical = 16.dp))
        // Each tile offers whichever way reaches its earbud just now (see ringWay), or waits.
        val ways = listOf(Pod.Left, Pod.Right).associateWith { ringWay(op.wear, it) }
        val worn = ready && anyInEar(op.wear)
        if (worn) {
            // A warning, not a block: the tiles still ring, and the ring would go off inside an ear.
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(LowWarm.copy(alpha = if (c.dark) 0.14f else 0.12f))
                    .border(1.dp, LowWarm.copy(alpha = 0.32f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Hearing, null, tint = LowWarm, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("An earbud is in your ear", style = MaterialTheme.typography.titleSmall, color = c.text)
                    Text(
                        "A ring now would play in your ear. It stays at your current volume while an earbud is worn.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textDim,
                    )
                }
            }
        } else {
            Text(
                when {
                    !ready -> "Play a chime through whatever is connected."
                    ways.values.any { it == RingWay.InCase } && ways.values.none { it == RingWay.Chime } -> "Take an earbud out of the case to ring it."
                    ways.values.any { it == RingWay.InCase } -> "Ring the earbud that's out to find it. The one in the case can't be rung."
                    ways.values.any { it == RingWay.Away } && ways.values.any { it == RingWay.Chime } -> "Ring the earbud that's out to find it. The other one can't be reached just now."
                    else -> "Ring an earbud to find it. It starts softly and swells to full volume, so keep it away from your ears."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = c.textDim,
            )
        }
        Spacer(Modifier.height(14.dp))
        if (ready) {
            val ringing by vm.ringing.collectAsStateWithLifecycle()
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(Pod.Left, Pod.Right).forEach { pod ->
                    RingTile(
                        pod, pod in ringing, { vm.ringBud(pod) }, Modifier.weight(1f),
                        blocked = when (ways[pod]) {
                            RingWay.Away -> if (pod in op.shut) "In the closed case" else "Not connected"
                            RingWay.InCase -> "In the case"
                            else -> null
                        },
                        idle = if (budInEar(op.wear[pod])) "In your ear" else "Ready to ring",
                    )
                }
            }
        } else {
            CadenceButton(
                if (finding) "Stop chime" else "Play chime",
                vm::toggleFind,
                Modifier.fillMaxWidth(),
                filled = finding,
                icon = Icons.Rounded.NotificationsActive,
                wiggleIcon = !finding,
            )
        }
    }
}
