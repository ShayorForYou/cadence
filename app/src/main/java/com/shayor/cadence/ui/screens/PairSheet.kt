package com.shayor.cadence.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shayor.cadence.data.DeviceKind
import com.shayor.cadence.data.NearbyDevice
import com.shayor.cadence.data.PairState
import com.shayor.cadence.ui.CadenceViewModel
import com.shayor.cadence.ui.components.CadenceButton
import com.shayor.cadence.ui.components.IconBadge
import com.shayor.cadence.ui.components.SheetHandle
import com.shayor.cadence.ui.theme.Cadence
import kotlinx.coroutines.delay

/** Cadence's own pairing sheet: scans for audio outputs only and pairs with a tap. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PairSheet(vm: CadenceViewModel, onDismiss: () -> Unit, onOpenSettings: () -> Unit) {
    val c = Cadence.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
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
            delay(900) // let the check mark land before the sheet leaves
            sheetState.hide()
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.surface,
        scrimColor = Color.Black.copy(alpha = 0.32f),
        dragHandle = { SheetHandle() },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
        ) {
            Text("Add a device", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(4.dp))
            AnimatedContent(
                targetState = hint(scanning, nearby.isEmpty()),
                transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(150)) },
                label = "pair-hint",
            ) {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = c.textDim, modifier = Modifier.padding(start = 4.dp))
            }
            Spacer(Modifier.height(14.dp))
            if (scanning) {
                LinearProgressIndicator(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(2.dp)),
                    color = c.accent,
                    trackColor = c.muted,
                )
            } else {
                Spacer(Modifier.height(4.dp))
            }
            Spacer(Modifier.height(10.dp))

            if (nearby.isNotEmpty()) {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(nearby, key = { it.address }) { device ->
                        NearbyRow(device, Modifier.animateItem()) {
                            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            vm.pairNearby(device.address)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CadenceButton("Bluetooth settings", onOpenSettings, Modifier.weight(1f), filled = false)
                if (!scanning) CadenceButton("Scan again", vm::startScan, Modifier.weight(1f))
            }
        }
    }
}

private fun hint(scanning: Boolean, empty: Boolean): String = when {
    scanning && empty -> "Open the case and hold its button until the light pulses."
    scanning -> "Tap yours to pair."
    empty -> "Nothing found. Put them in pairing mode, then scan again."
    else -> "Tap yours to pair, or scan again."
}

@Composable
private fun NearbyRow(device: NearbyDevice, modifier: Modifier = Modifier, onPair: () -> Unit) {
    val c = Cadence.colors
    val busy = device.pair == PairState.Pairing || device.pair == PairState.Paired
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !busy, onClickLabel = "Pair ${device.name}", onClick = onPair)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(kindIcon(device.kind))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(device.name, style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle(device), style = MaterialTheme.typography.bodySmall, color = c.textDim, maxLines = 1)
        }
        when (device.pair) {
            PairState.Pairing -> CircularProgressIndicator(Modifier.size(20.dp), color = c.accent, trackColor = c.muted, strokeWidth = 2.dp)
            PairState.Paired -> Icon(Icons.Rounded.Check, contentDescription = "Paired", tint = c.accent)
            else -> Unit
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
