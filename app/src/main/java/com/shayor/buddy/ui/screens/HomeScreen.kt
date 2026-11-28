package com.shayor.buddy.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shayor.buddy.data.AudioDevice
import com.shayor.buddy.data.LinkState
import com.shayor.buddy.data.oneplus.ControlLink
import com.shayor.buddy.data.oneplus.OnePlusState
import com.shayor.buddy.data.oneplus.Pod
import com.shayor.buddy.ui.BuddyViewModel
import com.shayor.buddy.ui.components.AppTile
import com.shayor.buddy.ui.components.BatteryReading
import com.shayor.buddy.ui.components.Caps
import com.shayor.buddy.ui.components.ChipButton
import com.shayor.buddy.ui.components.IconBadge
import com.shayor.buddy.ui.components.IconTap
import com.shayor.buddy.ui.components.ListRow
import com.shayor.buddy.ui.components.PillButton
import com.shayor.buddy.ui.components.Section
import com.shayor.buddy.ui.components.StepSlider
import com.shayor.buddy.ui.components.bounceClick
import com.shayor.buddy.ui.components.rememberLoopClock
import com.shayor.buddy.ui.components.reveal
import com.shayor.buddy.ui.theme.Buddy
import com.shayor.buddy.ui.theme.Type
import kotlin.math.roundToInt

private val Gutter = 24.dp

@Composable
fun HomeScreen(vm: BuddyViewModel, onPair: () -> Unit, onOpenSettings: () -> Unit) {
    val c = Buddy.colors
    val devices by vm.devices.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val onePlus by vm.onePlusState.collectAsStateWithLifecycle()
    val connected = selected?.link == LinkState.Connected
    val vendor = connected && selected?.onePlus == true
    val vendorReady = vendor && onePlus.link == ControlLink.Ready
    var showPalettes by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()

    Box(Modifier.fillMaxSize().background(c.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = Gutter)
                .padding(bottom = 80.dp),
        ) {
            val device = selected
            TopBar(device, onPalette = { showPalettes = true }, onOpenSettings = onOpenSettings, modifier = Modifier.reveal(0))

            if (device == null) {
                EmptyState(onPair, Modifier.reveal(1))
            } else {
                Batteries(device, onePlus.takeIf { vendorReady }, Modifier.padding(top = 30.dp).reveal(1))
                ConnectButton(
                    device,
                    onConnect = { if (!vm.connect(device)) onOpenSettings() },
                    onDisconnect = { if (!vm.disconnect(device)) onOpenSettings() },
                    modifier = Modifier.padding(top = 22.dp).reveal(2),
                )
                Spacer(Modifier.height(32.dp))

                if (vendor && !vendorReady && onePlus.link != ControlLink.Idle) {
                    ControlLinkNote(onePlus.link, vm::retryControls, Modifier.reveal(3))
                }
                if (vendorReady) NoiseSection(vm, onePlus, Modifier.reveal(3))
                PlaybackSection(vm, Modifier.reveal(4))
                if (vendorReady) {
                    SoundSection(vm, onePlus, Modifier.reveal(5))
                    FindBudsSection(vm, Modifier.reveal(6))
                } else {
                    ChimeSection(vm, enabled = connected, modifier = Modifier.reveal(5))
                }
                DevicesSection(devices, device.address, vm::select, onPair, Modifier.reveal(7))
            }
        }

        // Content scrolling under the status bar is masked by a strip of black.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .graphicsLayer { alpha = (scroll.value / 80f).coerceIn(0f, 1f) }
                .background(c.background),
        )

        NoticeHost(vm, Modifier.align(Alignment.BottomCenter))

        if (showPalettes) {
            PaletteSheet(
                current = vm.palette.collectAsStateWithLifecycle().value,
                onSelect = vm::setPalette,
                onDismiss = { showPalettes = false },
            )
        }
    }
}

// --- Top ------------------------------------------------------------------------------------------

@Composable
private fun TopBar(device: AudioDevice?, onPalette: () -> Unit, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val c = Buddy.colors
    Column(modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (device != null) StatusLine(device.link) else Caps("Buddy")
            Spacer(Modifier.weight(1f))
            // Nudged right so the last glyph, not its touch target, lines up with the gutter.
            Row(Modifier.offset(x = 12.dp)) {
                IconTap(Icons.Outlined.Palette, "Accent colour", onPalette, size = 40.dp, iconSize = 18.dp, tint = c.textDim)
                IconTap(Icons.Outlined.Settings, "Bluetooth settings", onOpenSettings, size = 40.dp, iconSize = 18.dp, tint = c.textDim)
            }
        }
        if (device != null) {
            Spacer(Modifier.height(6.dp))
            AnimatedContent(
                targetState = device.name,
                transitionSpec = { fadeIn(tween(400, delayMillis = 60)) togetherWith fadeOut(tween(150)) },
                label = "name",
            ) { name -> Text(name, style = Type.Title, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
private fun StatusLine(link: LinkState) {
    val c = Buddy.colors
    val transitional = link.isTransitional
    val pulse = rememberLoopClock(active = transitional, periodMillis = 1_400)
    val dot by animateColorAsState(if (link == LinkState.Connected) c.accent else c.textFaint, tween(400), label = "dot")
    val text = when (link) {
        LinkState.Connected -> "Connected"
        LinkState.Connecting -> "Connecting"
        LinkState.Disconnecting -> "Disconnecting"
        LinkState.Disconnected -> "Not connected"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(5.dp).drawBehind { drawCircle(dot, alpha = if (transitional) 0.3f + 0.7f * (1f - pulse.value) else 1f) })
        Spacer(Modifier.width(10.dp))
        AnimatedContent(
            targetState = text,
            transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(120)) },
            label = "status",
        ) { Caps(it) }
    }
}

// --- Batteries ------------------------------------------------------------------------------------

@Composable
private fun Batteries(device: AudioDevice, vendor: OnePlusState?, modifier: Modifier = Modifier) {
    val connected = device.link == LinkState.Connected
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        if (vendor != null) {
            val l = vendor.battery[Pod.Left]
            val r = vendor.battery[Pod.Right]
            val case = vendor.battery[Pod.Case]
            BatteryReading("Left", l?.percent, l?.charging == true, wearCaption(vendor.wear[Pod.Left]), Modifier.weight(1f))
            BatteryReading("Right", r?.percent, r?.charging == true, wearCaption(vendor.wear[Pod.Right]), Modifier.weight(1f))
            BatteryReading("Case", case?.percent, case?.charging == true, if (case == null) "Not in view" else if (case.charging) "Charging" else null, Modifier.weight(1f))
        } else {
            BatteryReading(
                "Battery",
                if (connected) device.battery else null,
                charging = false,
                caption = when {
                    !connected -> "Not connected"
                    device.battery == null -> "Not shared by this device"
                    else -> null
                },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.weight(1f))
        }
    }
}

/** Wear flags: 0x02 in ear, 0x01 out of case, 0x04 present. */
private fun wearCaption(flags: Int?): String? = when {
    flags == null -> null
    flags and 0x02 != 0 -> "In ear"
    flags and 0x01 != 0 -> "Out of case"
    flags and 0x04 != 0 -> "In case"
    else -> null
}

@Composable
private fun ConnectButton(device: AudioDevice, onConnect: () -> Unit, onDisconnect: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val link = device.link
    ChipButton(
        text = when (link) {
            LinkState.Connected -> "Disconnect"
            LinkState.Disconnected -> "Connect"
            LinkState.Connecting -> "Connecting"
            LinkState.Disconnecting -> "Disconnecting"
        },
        fill = if (link == LinkState.Disconnected) 1f else 0f,
        enabled = !link.isTransitional,
        modifier = modifier,
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            if (link == LinkState.Connected) onDisconnect() else onConnect()
        },
    )
}

// --- Sections -------------------------------------------------------------------------------------

@Composable
private fun PlaybackSection(vm: BuddyViewModel, modifier: Modifier = Modifier) {
    val c = Buddy.colors
    val volume by vm.volume.collectAsStateWithLifecycle()
    val playing by vm.playing.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val max = vm.maxVolume
    Section("Playback", modifier, trailing = if (max > 0) "${(volume * 100f / max).roundToInt()}%" else null) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTap(Icons.Rounded.SkipPrevious, "Previous track", {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                vm.previous()
            }, size = 44.dp, iconSize = 20.dp, tint = c.textDim)
            Box(
                Modifier
                    .size(50.dp)
                    .bounceClick(pressedScale = 0.92f, onClickLabel = if (playing) "Pause" else "Play") {
                        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        vm.togglePlay()
                    }
                    .border(1.dp, c.accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedContent(
                    targetState = playing,
                    transitionSpec = { (scaleIn(initialScale = 0.7f) + fadeIn(tween(160))) togetherWith (scaleOut(targetScale = 0.7f) + fadeOut(tween(100))) },
                    label = "play",
                ) { isPlaying ->
                    Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = c.accent, modifier = Modifier.size(20.dp))
                }
            }
            IconTap(Icons.Rounded.SkipNext, "Next track", {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                vm.next()
            }, size = 44.dp, iconSize = 20.dp, tint = c.textDim)
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.VolumeDown, null, tint = c.textFaint, modifier = Modifier.size(15.dp))
            StepSlider(volume, 0..max, vm::setVolume, "Volume", Modifier.weight(1f).padding(horizontal = 10.dp))
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = c.textFaint, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun ChimeSection(vm: BuddyViewModel, enabled: Boolean, modifier: Modifier = Modifier) {
    val finding by vm.finding.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    Section("Find", modifier) {
        ListRow(
            title = "Play a chime",
            subtitle = if (enabled || finding) "Plays through your earbuds" else "Connect first",
            first = true,
            leading = { IconBadge(Icons.Rounded.NotificationsNone) },
        ) {
            ChipButton(
                text = if (finding) "Stop" else "Play",
                fill = if (finding) 1f else 0f,
                enabled = enabled || finding,
                onClick = {
                    haptics.performHapticFeedback(if (finding) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                    vm.toggleFind()
                },
            )
        }
    }
}

@Composable
private fun DevicesSection(
    devices: List<AudioDevice>,
    selected: String,
    onSelect: (String) -> Unit,
    onPair: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Buddy.colors
    Section("Devices", modifier) {
        devices.forEachIndexed { i, d ->
            ListRow(
                title = d.name,
                subtitle = when (d.link) {
                    LinkState.Connected -> "Connected"
                    LinkState.Connecting -> "Connecting…"
                    LinkState.Disconnecting -> "Disconnecting…"
                    LinkState.Disconnected -> "Not connected"
                },
                first = i == 0,
                onClick = { onSelect(d.address) },
                leading = { IconBadge(d.kind.icon, tint = if (d.address == selected) c.accent else c.textDim) },
            ) {
                if (d.address == selected) Icon(Icons.Rounded.Check, "Selected", tint = c.accent, modifier = Modifier.size(15.dp))
            }
        }
        ListRow(
            title = "Add a device",
            titleColor = c.textDim,
            onClick = onPair,
            leading = { IconBadge(Icons.Rounded.Add) },
        )
    }
}

// --- Empty & notices ------------------------------------------------------------------------------

@Composable
private fun EmptyState(onPair: () -> Unit, modifier: Modifier = Modifier) {
    val c = Buddy.colors
    Column(modifier.fillMaxWidth().padding(top = 120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AppTile()
        Spacer(Modifier.height(36.dp))
        Text("No earbuds yet", style = MaterialTheme.typography.displayMedium, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(
            "Open the case near your phone and hold its button until the light pulses.",
            style = MaterialTheme.typography.bodyLarge,
            color = c.textDim,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        Spacer(Modifier.height(40.dp))
        PillButton("Pair earbuds", onPair)
    }
}

@Composable
private fun NoticeHost(vm: BuddyViewModel, modifier: Modifier = Modifier) {
    val c = Buddy.colors
    val notice by vm.notice.collectAsStateWithLifecycle()
    AnimatedContent(
        targetState = notice,
        transitionSpec = {
            (fadeIn(tween(250)) + slideInVertically(tween(350)) { it / 2 }) togetherWith
                (fadeOut(tween(180)) + slideOutVertically(tween(250)) { it / 2 })
        },
        modifier = modifier.navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 20.dp),
        label = "notice",
    ) { message ->
        if (message != null) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = c.text,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .background(c.surface, CircleShape)
                    .border(1.dp, c.lineStrong, CircleShape)
                    .padding(horizontal = 22.dp, vertical = 13.dp),
            )
        } else {
            Spacer(Modifier.size(0.dp))
        }
    }
}
