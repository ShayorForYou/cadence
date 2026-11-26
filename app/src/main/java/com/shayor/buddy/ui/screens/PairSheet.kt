package com.shayor.buddy.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.BluetoothDrive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shayor.buddy.data.DeviceKind
import com.shayor.buddy.data.NearbyDevice
import com.shayor.buddy.data.PairState
import com.shayor.buddy.ui.BuddyViewModel
import com.shayor.buddy.ui.components.PillButton
import com.shayor.buddy.ui.components.bounceClick
import com.shayor.buddy.ui.components.rememberLoopClock
import com.shayor.buddy.ui.theme.Buddy
import com.shayor.buddy.ui.theme.LocalPalette
import kotlinx.coroutines.delay

/** Buddy's own pairing sheet: scans for audio outputs only and pairs with a tap. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PairSheet(vm: BuddyViewModel, onDismiss: () -> Unit, onOpenSettings: () -> Unit) {
    val sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    val haptics = LocalHapticFeedback.current
    val nearby by vm.nearby.collectAsStateWithLifecycle()
    val scanning by vm.scanning.collectAsStateWithLifecycle()

    // Discovery is battery-hungry: only while the sheet is up and the app is visible.
    LifecycleStartEffect(Unit) {
        vm.startScan()
        onStopOrDispose { vm.stopScan() }
    }

    val paired = nearby.any { it.pair == PairState.Paired }
    LaunchedEffect(paired) {
        if (paired) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            delay(1_000) // let the check mark land before the sheet leaves
            sheetState.hide()
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = lerp(LocalPalette.current.base, Color.White, 0.06f),
        contentColor = Buddy.Text,
        scrimColor = Color.Black.copy(alpha = 0.62f),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .background(Buddy.HairlineStrong, CircleShape),
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Radar(scanning, Modifier.padding(top = 8.dp).size(150.dp))
            Spacer(Modifier.height(8.dp))
            Text("Add earbuds", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            AnimatedContent(
                targetState = hint(scanning, nearby.isEmpty()),
                transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(150)) },
                label = "pair-hint",
            ) {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Buddy.TextDim,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(20.dp))

            if (nearby.isNotEmpty()) {
                LazyColumn(
                    Modifier.fillMaxWidth().heightIn(max = 336.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(nearby, key = { it.address }) { device ->
                        NearbyRow(device, Modifier.animateItem()) {
                            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            vm.pairNearby(device.address)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            AnimatedContent(
                targetState = scanning,
                transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(150)) },
                label = "pair-actions",
            ) { isScanning ->
                if (isScanning) {
                    PillButton("Bluetooth settings", onOpenSettings, Modifier.fillMaxWidth(), filled = false)
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PillButton("Settings", onOpenSettings, Modifier.weight(1f), filled = false)
                        PillButton("Scan again", vm::startScan, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun hint(scanning: Boolean, empty: Boolean): String = when {
    scanning && empty -> "Open the case and hold its button until the light pulses."
    scanning -> "Tap yours to pair."
    empty -> "Nothing nearby. Put them in pairing mode, then scan again."
    else -> "Tap yours to pair, or scan again."
}

/** Expanding champagne rings around a bud while discovery runs. */
@Composable
private fun Radar(scanning: Boolean, modifier: Modifier = Modifier) {
    val accent = LocalPalette.current.accent2
    val clock = rememberLoopClock(active = scanning, periodMillis = 2_400)
    val strength = animateFloatAsState(if (scanning) 1f else 0f, tween(600), label = "radar")
    Box(
        modifier.drawBehind {
            val inner = 32.dp.toPx()
            val outer = size.minDimension / 2f
            val stroke = Stroke(1.2.dp.toPx())
            drawCircle(Buddy.Hairline, radius = outer * 0.72f, style = stroke)
            if (strength.value > 0f) {
                for (i in 0 until 3) {
                    val p = (clock.value + i / 3f) % 1f
                    drawCircle(
                        accent,
                        radius = inner + (outer - inner) * p,
                        alpha = 0.42f * (1f - p) * strength.value,
                        style = stroke,
                    )
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(64.dp)
                .background(Buddy.SurfaceHigh, CircleShape)
                .border(1.dp, Buddy.HairlineStrong, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Earbuds, contentDescription = null, tint = Buddy.Text, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun NearbyRow(device: NearbyDevice, modifier: Modifier = Modifier, onPair: () -> Unit) {
    val busy = device.pair == PairState.Pairing || device.pair == PairState.Paired
    val highlight = animateFloatAsState(if (busy) 1f else 0f, tween(300), label = "row")
    Row(
        modifier
            .fillMaxWidth()
            .height(64.dp)
            .bounceClick(enabled = !busy, pressedScale = 0.98f, onClickLabel = "Pair ${device.name}", onClick = onPair)
            .drawBehind {
                // A soft wash while pairing, and a hairline beneath every row.
                if (highlight.value > 0f) {
                    drawRoundRect(Buddy.Text, cornerRadius = CornerRadius(16.dp.toPx()), alpha = 0.04f * highlight.value)
                }
                val line = 1.dp.toPx()
                drawRect(lerp(Buddy.Hairline, Buddy.HairlineStrong, highlight.value), Offset(0f, size.height - line), Size(size.width, line))
            }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(36.dp).border(1.dp, Buddy.Hairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(device.kind.icon, contentDescription = null, tint = Buddy.Text, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(device.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            AnimatedContent(
                targetState = subtitle(device),
                transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(120)) },
                label = "row-sub",
            ) {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (device.pair == PairState.Failed) Buddy.Danger else Buddy.TextDim,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        AnimatedContent(
            targetState = device.pair,
            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
            label = "row-trail",
        ) { state ->
            when (state) {
                PairState.Pairing -> Spinner(Modifier.size(20.dp))
                PairState.Paired -> Icon(Icons.Rounded.Check, contentDescription = "Paired", tint = Buddy.Text)
                else -> SignalBars(device.rssi, Modifier.size(width = 18.dp, height = 14.dp))
            }
        }
    }
}

private fun subtitle(device: NearbyDevice): String = when (device.pair) {
    PairState.Pairing -> "Pairing…"
    PairState.Paired -> "Paired"
    PairState.Failed -> "Couldn't pair · tap to try again"
    PairState.Idle -> when (device.kind) {
        DeviceKind.Earbuds -> "Earbuds"
        DeviceKind.Headphones -> "Headphones"
        DeviceKind.Speaker -> "Speaker"
        DeviceKind.Car -> "Car audio"
        DeviceKind.Other -> "Audio device"
    }
}

@Composable
private fun Spinner(modifier: Modifier = Modifier) {
    val accent = LocalPalette.current.accent2
    val clock = rememberLoopClock(active = true, periodMillis = 900)
    Box(
        modifier.drawBehind {
            val w = 2.dp.toPx()
            drawCircle(Buddy.Hairline, radius = size.minDimension / 2f - w / 2f, style = Stroke(w))
            drawArc(
                accent,
                startAngle = clock.value * 360f,
                sweepAngle = 100f,
                useCenter = false,
                topLeft = Offset(w / 2f, w / 2f),
                size = Size(size.width - w, size.height - w),
                style = Stroke(w, cap = StrokeCap.Round),
            )
        },
    )
}

/** Three bars from signal strength; a quiet hint at which device is closest. */
@Composable
private fun SignalBars(rssi: Int?, modifier: Modifier = Modifier) {
    val bars = when {
        rssi == null -> 0
        rssi > -60 -> 3
        rssi > -75 -> 2
        else -> 1
    }
    Box(
        modifier
            .graphicsLayer { alpha = if (rssi == null) 0f else 1f }
            .drawBehind {
                val gap = 3.dp.toPx()
                val w = (size.width - gap * 2) / 3f
                for (i in 0 until 3) {
                    val h = size.height * (0.45f + 0.275f * i)
                    drawRoundRect(
                        if (i < bars) Buddy.Text else Buddy.HairlineStrong,
                        topLeft = Offset(i * (w + gap), size.height - h),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(w / 2f),
                    )
                }
            },
    )
}

private val DeviceKind.icon: ImageVector
    get() = when (this) {
        DeviceKind.Earbuds -> Icons.Rounded.Earbuds
        DeviceKind.Headphones -> Icons.Rounded.Headphones
        DeviceKind.Speaker -> Icons.Rounded.Speaker
        DeviceKind.Car -> Icons.Rounded.BluetoothDrive
        DeviceKind.Other -> Icons.Rounded.BluetoothAudio
    }
