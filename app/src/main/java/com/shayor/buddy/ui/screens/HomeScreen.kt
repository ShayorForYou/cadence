package com.shayor.buddy.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SettingsBluetooth
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shayor.buddy.data.AudioDevice
import com.shayor.buddy.data.LinkState
import com.shayor.buddy.data.oneplus.ControlLink
import com.shayor.buddy.ui.BuddyViewModel
import com.shayor.buddy.ui.components.AmbientBackground
import com.shayor.buddy.ui.components.BatteryRing
import com.shayor.buddy.ui.components.EarbudsArt
import com.shayor.buddy.ui.components.GlassCard
import com.shayor.buddy.ui.components.GlassCircle
import com.shayor.buddy.ui.components.MorphButton
import com.shayor.buddy.ui.components.PillButton
import com.shayor.buddy.ui.components.SectionLabel
import com.shayor.buddy.ui.components.StepSlider
import com.shayor.buddy.ui.components.bounceClick
import com.shayor.buddy.ui.components.rememberLoopClock
import com.shayor.buddy.ui.components.reveal
import com.shayor.buddy.ui.theme.Buddy
import com.shayor.buddy.ui.theme.LocalPalette
import kotlin.math.roundToInt

private val Gutter = 20.dp

@Composable
fun HomeScreen(vm: BuddyViewModel, onPair: () -> Unit, onOpenSettings: () -> Unit) {
    val devices by vm.devices.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val onePlus by vm.onePlusState.collectAsStateWithLifecycle()
    val connected = selected?.link == LinkState.Connected
    val vendor = connected && selected?.onePlus == true
    val vendorReady = vendor && onePlus.link == ControlLink.Ready
    var showPalettes by rememberSaveable { mutableStateOf(false) }

    val scroll = rememberScrollState()
    val breath = rememberLoopClock(active = connected, periodMillis = 7_000)
    val glow = animateFloatAsState(if (connected) 1f else 0.3f, tween(1_600), label = "glow")
    val base = LocalPalette.current.base

    Box(Modifier.fillMaxSize().background(base)) {
        AmbientBackground(
            glow = glow,
            breath = breath,
            modifier = Modifier.graphicsLayer { translationY = -scroll.value * 0.3f },
        )

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 72.dp),
        ) {
            TopBar(
                onPalette = { showPalettes = true },
                onPair = onPair,
                onOpenSettings = onOpenSettings,
                modifier = Modifier.padding(horizontal = Gutter).reveal(0),
            )
            Hero(selected, breath, scroll, Modifier.padding(horizontal = Gutter).reveal(1))

            if (devices.size > 1) {
                DeviceChips(devices, selected?.address, vm::select, Modifier.padding(top = 18.dp).reveal(2))
            }

            val device = selected
            if (device == null) {
                EmptyState(onPair, Modifier.padding(horizontal = Gutter).padding(top = 28.dp).reveal(2))
            } else {
                ConnectButton(
                    device = device,
                    onConnect = { if (!vm.connect(device)) onOpenSettings() },
                    onDisconnect = { if (!vm.disconnect(device)) onOpenSettings() },
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 20.dp).reveal(2),
                )
                Spacer(Modifier.height(28.dp))
                Column(
                    Modifier.padding(horizontal = Gutter),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (vendorReady) {
                        OnePlusPrimary(vm, onePlus, Modifier.reveal(3))
                    } else {
                        if (vendor && onePlus.link != ControlLink.Idle) {
                            ControlLinkNote(onePlus.link, vm::retryControls, Modifier.reveal(3))
                        }
                        Row(Modifier.reveal(3), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            BatteryCard(device, Modifier.weight(1f).height(196.dp))
                            ChimeCard(vm, enabled = connected, modifier = Modifier.weight(1f).height(196.dp))
                        }
                    }
                    PlaybackCard(vm, Modifier.reveal(4))
                    if (vendorReady) OnePlusSecondary(vm, onePlus, Modifier.reveal(5))
                }
            }
        }

        // Once content scrolls under the status bar it dissolves there; at rest the aurora runs
        // edge to edge with nothing drawn over it.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .padding(bottom = 0.dp)
                .graphicsLayer { alpha = (scroll.value / 240f).coerceIn(0f, 1f) }
                .background(Brush.verticalGradient(listOf(base.copy(alpha = 0.85f), base.copy(alpha = 0.55f)))),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(28.dp)
                .graphicsLayer { alpha = (scroll.value / 240f).coerceIn(0f, 1f) }
                .background(Brush.verticalGradient(listOf(base.copy(alpha = 0.55f), Color.Transparent))),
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
private fun TopBar(onPalette: () -> Unit, onPair: () -> Unit, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Buddy", style = MaterialTheme.typography.titleMedium, color = Buddy.Text)
        Spacer(Modifier.weight(1f))
        BarIcon(Icons.Rounded.Palette, "Colours", onPalette)
        Spacer(Modifier.width(8.dp))
        BarIcon(Icons.Rounded.Add, "Pair new earbuds", onPair)
        Spacer(Modifier.width(8.dp))
        BarIcon(Icons.Rounded.SettingsBluetooth, "Bluetooth settings", onOpenSettings)
    }
}

@Composable
private fun BarIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    GlassCircle(40.dp, onClick) {
        Icon(icon, contentDescription = label, tint = Buddy.Text, modifier = Modifier.size(19.dp))
    }
}

// --- Hero -----------------------------------------------------------------------------------------

@Composable
private fun Hero(device: AudioDevice?, breath: State<Float>, scroll: ScrollState, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        EarbudsArt(
            lifted = device?.link == LinkState.Connected,
            breath = breath,
            modifier = Modifier
                .fillMaxWidth()
                .height(244.dp)
                .graphicsLayer {
                    // Parallax: the buds drift slower than the page and recede as you scroll.
                    val s = scroll.value.toFloat()
                    val k = (s / 640f).coerceIn(0f, 1f)
                    translationY = s * 0.42f
                    alpha = 1f - (s / 380f).coerceIn(0f, 1f)
                    scaleX = 1f - k * 0.1f
                    scaleY = 1f - k * 0.1f
                },
        )
        AnimatedContent(
            targetState = device?.name ?: "Buddy",
            transitionSpec = {
                (fadeIn(tween(500, delayMillis = 90)) + slideInVertically(tween(600)) { it / 4 }) togetherWith
                    fadeOut(tween(180))
            },
            label = "name",
        ) { name ->
            Text(
                name,
                style = MaterialTheme.typography.displayMedium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(10.dp))
        StatusChip(device)
    }
}

@Composable
private fun StatusChip(device: AudioDevice?) {
    val palette = LocalPalette.current
    val link = device?.link
    val on = animateFloatAsState(if (link == LinkState.Connected) 1f else 0f, tween(600), label = "dot")
    val transitional = link?.isTransitional == true
    val pulse = rememberLoopClock(active = transitional || link == LinkState.Connected, periodMillis = 2_200)
    val text = when (link) {
        null -> "No earbuds paired"
        LinkState.Connected -> "Connected"
        LinkState.Connecting -> "Connecting"
        LinkState.Disconnecting -> "Disconnecting"
        LinkState.Disconnected -> "Not connected"
    }
    Row(
        Modifier
            .background(Buddy.Glass, CircleShape)
            .border(1.dp, Buddy.Hairline, CircleShape)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .drawBehind {
                    val p = pulse.value
                    val dot = lerp(Buddy.TextFaint, palette.accent2, on.value)
                    if (on.value > 0f || transitional) {
                        // A ring that radiates from the dot, like a heartbeat.
                        drawCircle(dot, radius = size.minDimension / 2f * (1f + 1.6f * p), alpha = 0.45f * (1f - p))
                    }
                    drawCircle(dot)
                },
        )
        Spacer(Modifier.width(9.dp))
        AnimatedContent(
            targetState = text,
            transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(180)) },
            label = "status",
        ) { Text(it, style = MaterialTheme.typography.bodyMedium, color = Buddy.TextDim) }
    }
}

@Composable
private fun ConnectButton(
    device: AudioDevice,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val link = device.link
    val label = when (link) {
        LinkState.Connected -> "Disconnect"
        LinkState.Disconnected -> "Connect"
        LinkState.Connecting -> "Connecting…"
        LinkState.Disconnecting -> "Disconnecting…"
    }
    MorphButton(
        text = label,
        fill = if (link == LinkState.Disconnected) 1f else 0f,
        enabled = !link.isTransitional,
        modifier = modifier,
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            if (link == LinkState.Connected) onDisconnect() else onConnect()
        },
    )
}

// --- Device switcher ------------------------------------------------------------------------------

@Composable
private fun DeviceChips(
    devices: List<AudioDevice>,
    selectedAddress: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    LazyRow(
        modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = Gutter),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        items(devices, key = { it.address }) { d ->
            val selected = d.address == selectedAddress
            val t = animateFloatAsState(if (selected) 1f else 0f, tween(320), label = "chip")
            Row(
                Modifier
                    .animateItem()
                    .bounceClick(pressedScale = 0.95f) { onSelect(d.address) }
                    .drawBehind {
                        val r = CornerRadius(size.height / 2f)
                        drawRoundRect(Buddy.Glass, cornerRadius = r)
                        drawRoundRect(Buddy.Hairline, cornerRadius = r, style = Stroke(1.dp.toPx()), alpha = 1f - t.value)
                        if (t.value > 0f) {
                            drawRoundRect(palette.brush, cornerRadius = r, style = Stroke(1.5.dp.toPx()), alpha = t.value)
                            drawRoundRect(palette.accent, cornerRadius = r, alpha = 0.12f * t.value)
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (d.link == LinkState.Connected) {
                    Box(Modifier.size(6.dp).background(palette.accent2, CircleShape))
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    d.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = lerp(Buddy.TextDim, Buddy.Text, t.value),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 160.dp),
                )
            }
        }
    }
}

// --- Cards ----------------------------------------------------------------------------------------

@Composable
private fun BatteryCard(device: AudioDevice, modifier: Modifier = Modifier) {
    val connected = device.link == LinkState.Connected
    val level = if (connected) device.battery else null
    GlassCard(modifier) {
        SectionLabel("Battery")
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            BatteryRing(level, Modifier.size(112.dp))
        }
        Text(
            when {
                !connected -> "Connect to see"
                level == null -> "Not shared"
                level <= 20 -> "Time to charge"
                else -> "Earbuds"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Buddy.TextDim,
            maxLines = 1,
        )
    }
}

@Composable
private fun ChimeCard(vm: BuddyViewModel, enabled: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val finding by vm.finding.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val rings = rememberLoopClock(active = finding, periodMillis = 1_700)
    val lit = animateFloatAsState(if (finding) 1f else 0f, tween(400), label = "chime")
    GlassCard(
        modifier
            .graphicsLayer { alpha = if (enabled || finding) 1f else 0.5f }
            .bounceClick(enabled = enabled || finding, onClickLabel = if (finding) "Stop chime" else "Play chime") {
                haptics.performHapticFeedback(if (finding) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                vm.toggleFind()
            },
    ) {
        SectionLabel("Find")
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(62.dp)
                    .drawBehind {
                        if (finding) {
                            for (i in 0 until 3) {
                                val p = (rings.value + i / 3f) % 1f
                                drawCircle(
                                    palette.accent2,
                                    radius = size.minDimension / 2f * (1f + p * 0.95f),
                                    alpha = 0.4f * (1f - p),
                                    style = Stroke(1.5.dp.toPx()),
                                )
                            }
                        }
                        drawCircle(Buddy.Glass)
                        drawCircle(Buddy.Hairline, style = Stroke(1.dp.toPx()))
                        if (lit.value > 0f) drawCircle(palette.brush, alpha = lit.value)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = lerp(palette.accent2, palette.onAccent, lit.value),
                    modifier = Modifier.size(25.dp),
                )
            }
        }
        Text(if (finding) "Tap to stop" else "Play a chime", style = MaterialTheme.typography.bodyMedium, color = Buddy.TextDim)
    }
}

@Composable
private fun PlaybackCard(vm: BuddyViewModel, modifier: Modifier = Modifier) {
    val volume by vm.volume.collectAsStateWithLifecycle()
    val max = vm.maxVolume
    GlassCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Playback")
            Spacer(Modifier.weight(1f))
            Text(
                if (max > 0) "${(volume * 100f / max).roundToInt()}%" else "—",
                style = MaterialTheme.typography.bodyMedium,
                color = Buddy.TextDim,
            )
        }
        Spacer(Modifier.height(14.dp))
        Transport(vm)
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.VolumeDown, null, tint = Buddy.TextFaint, modifier = Modifier.size(18.dp))
            StepSlider(volume, 0..max, vm::setVolume, "Volume", Modifier.weight(1f).padding(horizontal = 6.dp))
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Buddy.TextFaint, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun Transport(vm: BuddyViewModel) {
    val palette = LocalPalette.current
    val playing by vm.playing.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    val beat = rememberLoopClock(active = playing, periodMillis = 2_400)
    val lit = animateFloatAsState(if (playing) 1f else 0f, tween(500), label = "lit")
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassCircle(50.dp, onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
            vm.previous()
        }) { Icon(Icons.Rounded.SkipPrevious, "Previous track", tint = Buddy.Text, modifier = Modifier.size(24.dp)) }

        Box(
            Modifier
                .size(70.dp)
                .bounceClick(pressedScale = 0.9f, onClickLabel = if (playing) "Pause" else "Play") {
                    haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    vm.togglePlay()
                }
                .drawBehind {
                    // A soft glow that breathes while music plays.
                    val b = 0.5f + 0.5f * kotlin.math.sin(beat.value * 2f * Math.PI.toFloat())
                    if (lit.value > 0f) {
                        drawCircle(palette.accent, radius = size.minDimension / 2f * (1.22f + 0.14f * b), alpha = (0.16f + 0.14f * b) * lit.value)
                    }
                    drawCircle(palette.brush)
                },
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = playing,
                transitionSpec = {
                    (scaleIn(initialScale = 0.6f) + fadeIn(tween(220))) togetherWith (scaleOut(targetScale = 0.6f) + fadeOut(tween(140)))
                },
                label = "play",
            ) { isPlaying ->
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = palette.onAccent,
                    modifier = Modifier.size(32.dp),
                )
            }
        }

        GlassCircle(50.dp, onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
            vm.next()
        }) { Icon(Icons.Rounded.SkipNext, "Next track", tint = Buddy.Text, modifier = Modifier.size(24.dp)) }
    }
}

// --- Empty & notices ------------------------------------------------------------------------------

@Composable
private fun EmptyState(onPair: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Open the case near your phone, then pair. Buddy takes it from there.",
            style = MaterialTheme.typography.bodyMedium,
            color = Buddy.TextDim,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 300.dp),
        )
        Spacer(Modifier.height(24.dp))
        PillButton("Pair earbuds", onPair)
    }
}

@Composable
private fun NoticeHost(vm: BuddyViewModel, modifier: Modifier = Modifier) {
    val notice by vm.notice.collectAsStateWithLifecycle()
    AnimatedContent(
        targetState = notice,
        transitionSpec = {
            (fadeIn(tween(300)) + slideInVertically(tween(450)) { it }) togetherWith
                (fadeOut(tween(200)) + slideOutVertically(tween(300)) { it })
        },
        modifier = modifier.navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 20.dp),
        label = "notice",
    ) { message ->
        if (message != null) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = Buddy.Text,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .background(Buddy.SurfaceHigh, CircleShape)
                    .border(1.dp, Buddy.Hairline, CircleShape)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            )
        } else {
            Spacer(Modifier.size(0.dp))
        }
    }
}
