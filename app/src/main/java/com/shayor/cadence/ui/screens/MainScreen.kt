package com.shayor.cadence.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shayor.cadence.data.AudioDevice
import com.shayor.cadence.data.DeviceKind
import com.shayor.cadence.data.LinkState
import com.shayor.cadence.data.oneplus.ControlLink
import com.shayor.cadence.data.oneplus.OnePlusState
import com.shayor.cadence.ui.CadenceViewModel
import com.shayor.cadence.ui.components.NoticeCard
import com.shayor.cadence.ui.components.CadenceButton
import com.shayor.cadence.ui.components.EmptyArt
import com.shayor.cadence.ui.components.EmptyState
import com.shayor.cadence.ui.components.IconBadge
import com.shayor.cadence.ui.components.LocalReveal
import com.shayor.cadence.ui.components.RevealOrder
import com.shayor.cadence.ui.components.reveal
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.shayor.cadence.ui.components.Panel
import com.shayor.cadence.ui.components.SheetHandle
import com.shayor.cadence.ui.theme.Cadence

private enum class Tab(val title: String, val icon: ImageVector) {
    Home("Home", Icons.Rounded.Home),
    Sound("Sound", Icons.Rounded.GraphicEq),
    Controls("Controls", Icons.Rounded.TouchApp),
    Settings("Settings", Icons.Rounded.Settings),
}

@Composable
fun MainScreen(vm: CadenceViewModel, onPair: () -> Unit, onOpenSettings: () -> Unit) {
    val c = Cadence.colors
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var showDevices by rememberSaveable { mutableStateOf(false) }
    val selected by vm.selected.collectAsStateWithLifecycle()
    val op by vm.onePlusState.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    val chooseDevice = { showDevices = true }

    if (showDevices) {
        DeviceSheet(
            vm = vm,
            selected = selected,
            onDismiss = { showDevices = false },
            onPair = { showDevices = false; onPair() },
        )
    }

    Scaffold(
        containerColor = c.background,
        contentWindowInsets = WindowInsets(0),
        bottomBar = { CadenceNavBar(tab, onSelect = { tab = it }) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            AnimatedContent(
                targetState = tab,
                // Content staggers in by itself (see reveal()), so the tab change is a quick fade.
                transitionSpec = { fadeIn(tween(180, delayMillis = 40)) togetherWith fadeOut(tween(110)) },
                label = "tab",
            ) { t ->
                CompositionLocalProvider(LocalReveal provides remember { RevealOrder() }) {
                // The status bar inset sits outside the scroll, so content stops below it.
                Column(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .clipToBounds()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                        .padding(top = 12.dp, bottom = 28.dp),
                ) {
                    when (t) {
                        Tab.Home -> HomeTab(vm, selected, op, chooseDevice, onPair, onOpenSettings)
                        Tab.Sound -> SoundTab(vm, selected, op)
                        Tab.Controls -> ControlsTab(vm, selected, op)
                        Tab.Settings -> SettingsTab(vm, selected, op, chooseDevice, onPair)
                    }
                }
                }
            }

            // Scrolled content softens out under the status bar instead of being cut hard.
            Box(
                Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .height(12.dp)
                    .background(Brush.verticalGradient(listOf(c.background, c.background.copy(alpha = 0f)))),
            )

            // Notices float just above the nav bar; a new one replaces the last in place.
            AnimatedContent(
                targetState = notice,
                transitionSpec = {
                    (
                        fadeIn(tween(220)) +
                            slideInVertically(androidx.compose.animation.core.spring(dampingRatio = 0.78f, stiffness = 420f)) { it / 2 } +
                            androidx.compose.animation.scaleIn(initialScale = 0.94f)
                        ) togetherWith (fadeOut(tween(140)) + androidx.compose.animation.scaleOut(targetScale = 0.96f)) using
                        androidx.compose.animation.SizeTransform(clip = false)
                },
                contentAlignment = Alignment.BottomCenter,
                modifier = Modifier.align(Alignment.BottomCenter).padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                label = "notice",
            ) { n ->
                if (n != null) NoticeCard(n, onDismiss = vm::dismissNotice) else Box(Modifier)
            }
        }
    }
}

/** Large page title with an optional quiet line beneath. */
@Composable
fun PageTitle(title: String, subtitle: String? = null) {
    Column(Modifier.reveal().padding(start = 6.dp, top = 8.dp, bottom = 4.dp)) {
        Text(title, style = MaterialTheme.typography.displaySmall, color = Cadence.colors.text)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Cadence.colors.textDim)
        }
    }
}

/**
 * True while a OnePlus Buds 4 is connected and its controls are reachable or on their way: the
 * tabs then show their full layout straight away, with placeholders until the values arrive.
 */
fun budsLive(device: AudioDevice?, op: OnePlusState): Boolean =
    device != null && device.onePlus && device.link == LinkState.Connected && op.link != ControlLink.Unavailable

/** Values are still arriving: show placeholders in their places. */
val OnePlusState.loading: Boolean get() = !(link == ControlLink.Ready && synced)

/** True when the selected device is a OnePlus Buds 4 whose control channel is talking. */
fun controlsReady(device: AudioDevice?, op: OnePlusState): Boolean =
    device != null && device.onePlus && device.link == LinkState.Connected && op.link == ControlLink.Ready

/** Shown in Sound / Controls when there's nothing to adjust yet. */
@Composable
fun ColumnScope.NeedsBuds(vm: CadenceViewModel, device: AudioDevice?, op: OnePlusState, what: String) {
    Spacer(Modifier.height(36.dp))
    when {
        device == null -> EmptyState(
            art = EmptyArt.Pair,
            title = "No earbuds yet",
            body = "Add your OnePlus Buds 4 from Home to $what.",
        )
        !device.onePlus -> EmptyState(
            art = EmptyArt.PairQuiet,
            title = "Made for OnePlus Buds 4",
            body = "${device.name} plays beautifully, but doesn't offer these settings.",
        )
        device.link != LinkState.Connected -> EmptyState(
            art = EmptyArt.Case,
            title = "Not connected",
            body = "Take your earbuds out of the case to $what.",
            action = "Connect",
            onAction = { vm.connect(device) },
        )
        op.link == ControlLink.Unavailable -> EmptyState(
            art = EmptyArt.PairQuiet,
            title = "Couldn't reach your earbuds",
            body = "Make sure they're out of the case and nearby, then try again.",
            action = "Try again",
            onAction = vm::retryControls,
        )
        else -> EmptyState(
            art = EmptyArt.Pair,
            title = "Getting ready",
            body = "Saying hello to your earbuds. This only takes a moment.",
            busy = true,
        )
    }
}

fun kindIcon(kind: DeviceKind): ImageVector = when (kind) {
    DeviceKind.Earbuds -> Icons.Rounded.Earbuds
    DeviceKind.Headphones -> Icons.Rounded.Headphones
    DeviceKind.Speaker -> Icons.Rounded.Speaker
    DeviceKind.Car -> Icons.Rounded.DirectionsCar
    DeviceKind.Other -> Icons.Rounded.BluetoothAudio
}

fun linkLabel(link: LinkState): String = when (link) {
    LinkState.Connected -> "Connected"
    LinkState.Connecting -> "Connecting…"
    LinkState.Disconnecting -> "Disconnecting…"
    LinkState.Disconnected -> "Not connected"
}

/** Name of the current device; tap to switch. */
@Composable
fun DeviceHeader(device: AudioDevice?, status: String, onClick: () -> Unit) {
    val c = Cadence.colors
    Row(
        Modifier
            .reveal()
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(device?.let { kindIcon(it.kind) } ?: Icons.Rounded.Earbuds, size = 48.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    device?.name ?: "No device",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Rounded.KeyboardArrowDown, "Switch device", tint = c.textDim, modifier = Modifier.size(22.dp))
            }
            AnimatedContent(
                targetState = status,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(140)) },
                label = "status",
            ) { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.textDim) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceSheet(vm: CadenceViewModel, selected: AudioDevice?, onDismiss: () -> Unit, onPair: () -> Unit) {
    val c = Cadence.colors
    val devices by vm.devices.collectAsStateWithLifecycle()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        scrimColor = Color.Black.copy(alpha = 0.32f),
        dragHandle = { SheetHandle() },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text("Your devices", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
            if (devices.isEmpty()) {
                Text(
                    "No paired audio devices yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textDim,
                    modifier = Modifier.padding(start = 4.dp, bottom = 12.dp),
                )
            }
            devices.forEach { d ->
                val isSelected = d.address == selected?.address
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (isSelected) c.accentSoft else Color.Transparent)
                        .clickable {
                            vm.select(d.address)
                            if (d.link == LinkState.Disconnected) vm.connect(d)
                            onDismiss()
                        }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconBadge(kindIcon(d.kind))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.name, style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            linkLabel(d.link) + (d.battery?.let { " · $it%" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textDim,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            Spacer(Modifier.height(12.dp))
            CadenceButton("Add a device", onPair, Modifier.fillMaxWidth(), filled = false, icon = Icons.Rounded.Add)
        }
    }
}

/**
 * A floating, rounded tab bar. One soft accent pill glides to the chosen tab (drawn behind the
 * row, so the slide is a redraw per frame and nothing more), and the chosen icon gives a small
 * bounce. No ripples: the pill is the feedback.
 */
@Composable
private fun CadenceNavBar(current: Tab, onSelect: (Tab) -> Unit) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val tabs = Tab.entries
    val index = tabs.indexOf(current)
    val position = remember { Animatable(index.toFloat()) }
    LaunchedEffect(index) { position.animateTo(index.toFloat(), spring(dampingRatio = 0.72f, stiffness = 380f)) }
    val pill = c.accentSoft
    val shape = RoundedCornerShape(30.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .background(c.background)
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(shape)
                .background(c.surface)
                .border(1.dp, c.muted, shape)
                .drawBehind {
                    val inset = 6.dp.toPx()
                    val slot = size.width / tabs.size
                    drawRoundRect(
                        pill,
                        topLeft = Offset(position.value * slot + inset, inset),
                        size = Size(slot - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(size.height / 2f),
                    )
                },
        ) {
            tabs.forEach { t ->
                val selected = t == current
                val on by animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "tab-on")
                val bounce = remember { Animatable(1f) }
                LaunchedEffect(selected) {
                    if (selected) {
                        bounce.snapTo(0.82f)
                        bounce.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 520f))
                    }
                }
                val tint = lerp(c.textDim, c.accent, on)
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(selected, interactionSource = null, indication = null, role = Role.Tab) {
                            if (!selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onSelect(t)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        t.icon, null, tint = tint,
                        modifier = Modifier.size(22.dp).graphicsLayer { scaleX = bounce.value; scaleY = bounce.value },
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(t.title, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
                }
            }
        }
    }
}
