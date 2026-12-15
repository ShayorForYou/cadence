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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import androidx.compose.ui.unit.Density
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.shayor.cadence.ui.components.liquidPress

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
    val caseCharging = shownCase?.charging == true
    val c = Cadence.colors
    Panel(padding = 16.dp) {
        // Left, the case, right, standing on one glass floor the way they'd sit on a table.
        Row(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    val y = FloorY.toPx()
                    // The floor: a fine line of light, brightest in the middle.
                    drawLine(
                        Brush.horizontalGradient(listOf(Color.Transparent, c.text.copy(alpha = if (c.dark) 0.16f else 0.12f), Color.Transparent)),
                        Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                    )
                },
        ) {
            BatteryStand("Left", op.battery[Pod.Left], wearLabel(op.wear[Pod.Left]), loading, 0L, Modifier.weight(1f)) { lift ->
                BudArt(right = false, modifier = Modifier.offset(y = 9.dp).size(width = 54.dp, height = 76.dp).graphicsLayer { translationY = lift() }, presence = presence(op.wear[Pod.Left]))
            }
            BatteryStand(
                "Case", shownCase, if (caseCharging && caseNote !in CaseStates) "Charging" else caseNote, loading, 120L, Modifier.weight(1.1f),
            ) { lift ->
                CaseArt(
                    Modifier.offset(y = 4.dp).size(width = 88.dp, height = 56.dp).graphicsLayer { translationY = lift() },
                    charging = caseCharging, presence = if (case == null) 0.45f else 1f, level = case?.percent, open = caseNote == "Open",
                )
            }
            BatteryStand("Right", op.battery[Pod.Right], wearLabel(op.wear[Pod.Right]), loading, 240L, Modifier.weight(1f)) { lift ->
                BudArt(right = true, modifier = Modifier.offset(y = 9.dp).size(width = 54.dp, height = 76.dp).graphicsLayer { translationY = lift() }, presence = presence(op.wear[Pod.Right]))
            }
        }
    }
}

/** Height of the stage the earbuds and case stand on, and where its floor runs. */
private val StageHeight = 118.dp
private val FloorY = 94.dp

/** Bar colour for a level: green while charging, warm when low, else the accent. */
@Composable
private fun levelTone(level: Level?): Color = when {
    level?.charging == true -> ChargeGreen
    level != null && level.percent <= 20 -> LowWarm
    else -> Cadence.colors.accent
}

/**
 * One battery: its earbud (or the case) standing on the glass floor with a soft reflection, and
 * under it the reading, a slim glass level bar and a quiet line of status.
 *
 * While charging, and only then, it comes alive: a pool of green light breathes on the floor
 * beneath it, the art floats a little above its reflection, and a sheen runs along the bar. A tap
 * makes the art hop and the bar refill. Every moving value is read in a graphics layer or the draw
 * phase, so nothing recomposes per frame, and at rest nothing runs.
 */
@Composable
private fun BatteryStand(
    label: String,
    level: Level?,
    note: String?,
    loading: Boolean,
    delayMs: Long,
    modifier: Modifier = Modifier,
    art: @Composable (lift: Density.() -> Float) -> Unit,
) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val tone by animateColorAsState(levelTone(level), tween(500), label = "stand-tone")
    val fill = remember { Animatable(0f) }
    val hop = remember { Animatable(1f) }
    LaunchedEffect(level?.percent) {
        val target = (level?.percent ?: 0) / 100f
        if (fill.value == 0f && target > 0f) kotlinx.coroutines.delay(delayMs)
        fill.animateTo(target, spring(dampingRatio = 0.85f, stiffness = 60f))
    }
    val charging = level?.charging == true
    val live = if (charging) rememberInfiniteTransition(label = "charging") else null
    val breath = live?.animateFloat(0f, 1f, infiniteRepeatable(tween(1_700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    val sheen = live?.animateFloat(0f, 1f, infiniteRepeatable(tween(1_800, easing = LinearEasing)), label = "sheen")
    val low = level != null && level.percent <= 20 && !charging
    val source = remember { MutableInteractionSource() }
    val describe = buildString {
        append(label)
        if (level != null) append(", ${level.percent} percent")
        if (charging) append(", charging") else if (note != null) append(", $note")
    }
    // How far the art rises: a slow float while charging, a hop when tapped.
    val lift: Density.() -> Float = {
        val h = hop.value
        val jump = if (h < 1f) -sin(h * PI.toFloat()) * 9.dp.toPx() * (1f - h * 0.3f) else 0f
        val float = breath?.value?.let { -(2.dp.toPx() + 3.dp.toPx() * it) } ?: 0f
        jump + float
    }

    Column(
        modifier
            .clickable(source, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                scope.launch {
                    hop.snapTo(0f)
                    hop.animateTo(1f, tween(640, easing = LinearEasing))
                }
                scope.launch {
                    val to = fill.targetValue
                    fill.snapTo(0f)
                    fill.animateTo(to, spring(dampingRatio = 0.85f, stiffness = 90f))
                }
            }
            .semantics(mergeDescendants = true) { contentDescription = describe },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(StageHeight)
                .clipToBounds()
                .liquidPress(source, to = 1.04f)
                .drawBehind {
                    // A pool of charging light on the floor, breathing.
                    val b = breath?.value ?: return@drawBehind
                    val y = FloorY.toPx()
                    val rx = size.width * 0.5f
                    scale(1f, 0.22f, pivot = Offset(size.width / 2f, y)) {
                        drawCircle(
                            Brush.radialGradient(listOf(ChargeGreen.copy(alpha = 0.35f + 0.3f * b), Color.Transparent), Offset(size.width / 2f, y), rx),
                            rx, Offset(size.width / 2f, y),
                        )
                    }
                },
        ) {
            // The art, standing on the floor…
            Box(Modifier.align(Alignment.TopCenter).height(FloorY).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                art(lift)
            }
            // …and its reflection in the glass, flipped and fading away.
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = FloorY)
                    .height(FloorY)
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleY = -1f
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        translationY = FloorY.toPx()
                        alpha = if (c.dark) 0.16f else 0.22f
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = size.height * 0.72f, endY = size.height),
                            blendMode = BlendMode.DstIn,
                        )
                    },
                contentAlignment = Alignment.BottomCenter,
            ) {
                art(lift)
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.height(32.dp), contentAlignment = Alignment.Center) {
            if (level == null && loading) {
                Placeholder(52.dp, 24.dp)
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    // Counts up to the reading; only this Text recomposes while it runs.
                    val shown by animateIntAsState(level?.percent ?: 0, tween(1_100), label = "battery")
                    Text(
                        if (level == null) "–" else shown.toString(),
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 27.sp, fontWeight = FontWeight(650), letterSpacing = (-0.8).sp),
                        color = if (low) LowWarm else c.text,
                    )
                    if (level != null) {
                        Text("%", style = MaterialTheme.typography.bodyMedium, color = c.textDim, modifier = Modifier.padding(start = 1.dp, bottom = 5.dp))
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = charging,
                        enter = androidx.compose.animation.scaleIn(spring(dampingRatio = 0.5f, stiffness = 500f)) + androidx.compose.animation.fadeIn(),
                        exit = androidx.compose.animation.scaleOut(tween(160)) + androidx.compose.animation.fadeOut(tween(160)),
                    ) {
                        Icon(Icons.Rounded.Bolt, null, tint = ChargeGreen, modifier = Modifier.padding(start = 2.dp, bottom = 6.dp).size(15.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        // A slim glass bar: a recessed track, the level in the tone with a lit top edge.
        Spacer(
            Modifier
                .width(64.dp)
                .height(5.dp)
                .drawWithCache {
                    val r = CornerRadius(size.height / 2f)
                    val track = c.text.copy(alpha = if (c.dark) 0.09f else 0.08f)
                    onDrawBehind {
                        drawRoundRect(track, cornerRadius = r)
                        val f = fill.value.coerceIn(0f, 1f)
                        if (f > 0.005f) {
                            val w = (size.width * f).coerceAtLeast(size.height)
                            drawRoundRect(
                                Brush.horizontalGradient(listOf(lerp(tone, Color.White, if (c.dark) 0.0f else 0.25f).copy(alpha = 0.75f), tone), endX = w),
                                size = Size(w, size.height), cornerRadius = r,
                            )
                            sheen?.value?.let { t ->
                                val x = -w * 0.4f + w * 1.8f * t
                                clipRect(right = w) {
                                    drawRect(
                                        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.8f), Color.Transparent), startX = x - 14.dp.toPx(), endX = x + 14.dp.toPx()),
                                    )
                                }
                            }
                        }
                    }
                },
        )
        Spacer(Modifier.height(10.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = c.text, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        val status = if (charging) "Charging" else note
        androidx.compose.animation.AnimatedContent(
            targetState = status,
            transitionSpec = {
                (androidx.compose.animation.fadeIn(tween(240)) + androidx.compose.animation.slideInVertically(tween(240)) { it / 2 }) togetherWith
                    (androidx.compose.animation.fadeOut(tween(140)) + androidx.compose.animation.slideOutVertically(tween(140)) { -it / 2 })
            },
            label = "stand-status",
        ) { s ->
            Text(
                s ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = when (s) {
                    "Charging" -> ChargeGreen
                    "In ear", "Open" -> c.text.copy(alpha = 0.82f)
                    else -> c.textDim
                },
                maxLines = 1,
            )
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

/** Full pearl whether worn or in the case (the status line says which); faint only when away. */
private fun presence(flags: Int?): Float = when {
    flags == null -> 1f
    flags and 0x04 == 0 -> 0.35f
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
                modifier = Modifier.size(width = 40.dp, height = 56.dp).graphicsLayer {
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

internal fun NoiseMode.glyph(): com.shayor.cadence.ui.icons.Glyph = when (this) {
    NoiseMode.Off -> com.shayor.cadence.ui.icons.Glyph.Off
    NoiseMode.Transparency -> com.shayor.cadence.ui.icons.Glyph.Transparency
    NoiseMode.Adaptive -> com.shayor.cadence.ui.icons.Glyph.Adaptive
    NoiseMode.Cancelling -> com.shayor.cadence.ui.icons.Glyph.Cancelling
}

private val noiseOrder = listOf(NoiseMode.Cancelling, NoiseMode.Adaptive, NoiseMode.Transparency, NoiseMode.Off)

@Composable
private fun NoisePanel(mode: NoiseMode?, onSelect: (NoiseMode) -> Unit, loading: Boolean) {
    val c = Cadence.colors
    Panel(padding = 14.dp) {
        Segmented(noiseOrder, mode, { it.short() }, onSelect, glyph = { it.glyph() })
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
            .liquidPress(source, to = if (filled) 1.08f else 1.1f)
            .size(size)
            .then(if (filled) Modifier.accentFill(CircleShape) else Modifier.glassChip())
            .clickable(source, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button) {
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
