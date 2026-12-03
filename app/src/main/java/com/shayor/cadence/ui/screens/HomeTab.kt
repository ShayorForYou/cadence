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
            Spacer(Modifier.height(40.dp))
            EmptyState(
                art = EmptyArt.Pair,
                title = "Let's find your earbuds",
                body = "Open the case near your phone and Cadence will pair them in a moment.",
                action = "Add earbuds",
                onAction = onPair,
            )
        }
        device.link == LinkState.Disconnected -> {
            Spacer(Modifier.height(40.dp))
            EmptyState(
                art = EmptyArt.Case,
                title = "Resting in the case",
                body = "Open the case or take your earbuds out, and they'll connect on their own.",
                action = "Connect",
                onAction = { if (!vm.connect(device)) onOpenSettings() },
                secondary = "Choose another device",
                onSecondary = onChooseDevice,
            )
        }
        else -> {
            if (budsLive(device, op)) {
                // Full layout straight away; values fill in where their placeholders sit.
                SectionLabel("Battery")
                BatteryPanel(op, op.loading)
                SectionLabel("Noise control")
                NoisePanel(op.noise, vm::setNoise, op.loading)
                op.links?.filter { it.connected }?.takeIf { it.size >= 2 }?.let { links ->
                    SectionLabel("Audio source")
                    SourcePanel(vm, device, links)
                }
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
            SectionLabel("Check your earbuds")
            FindPanel(vm, ready)
        }
    }
}

// --- Battery --------------------------------------------------------------------------------------

@Composable
private fun BatteryPanel(op: OnePlusState, loading: Boolean) {
    val case = op.battery[Pod.Case]
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            BatteryCell("Left", op.battery[Pod.Left], wearLabel(op.wear[Pod.Left]), loading, Modifier.weight(1f)) {
                BudArt(right = false, modifier = Modifier.size(width = 58.dp, height = 92.dp), presence = presence(op.wear[Pod.Left]))
            }
            BatteryCell("Right", op.battery[Pod.Right], wearLabel(op.wear[Pod.Right]), loading, Modifier.weight(1f)) {
                BudArt(right = true, modifier = Modifier.size(width = 58.dp, height = 92.dp), presence = presence(op.wear[Pod.Right]))
            }
            BatteryCell("Case", case, if (case == null && !loading) "Closed" else null, loading, Modifier.weight(1f)) {
                CaseArt(Modifier.size(width = 84.dp, height = 54.dp), charging = case?.charging == true, presence = if (case == null) 0.45f else 1f, level = case?.percent)
            }
        }
    }
}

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

@Composable
private fun BatteryCell(label: String, level: Level?, note: String?, loading: Boolean, modifier: Modifier = Modifier, art: @Composable () -> Unit) {
    val c = Cadence.colors
    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.BottomCenter) { art() }
        Spacer(Modifier.height(12.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.textDim)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.height(30.dp), contentAlignment = Alignment.CenterStart) {
            if (level == null && loading) {
                Placeholder(52.dp, 22.dp)
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    // Counts up to the reading; only this Text recomposes while it runs.
                    val shown by animateIntAsState(level?.percent ?: 0, tween(700), label = "battery")
                    Text(if (level == null) "–" else shown.toString(), style = MaterialTheme.typography.headlineSmall, color = c.text)
                    if (level != null) {
                        Text("%", style = MaterialTheme.typography.bodyMedium, color = c.textDim, modifier = Modifier.padding(start = 1.dp, bottom = 3.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Meter((level?.percent ?: 0) / 100f, Modifier.fillMaxWidth(), low = level != null && level.percent <= 20)
        Spacer(Modifier.height(8.dp))
        val sub = if (level?.charging == true) "Charging" else note.orEmpty()
        Text(sub, style = MaterialTheme.typography.bodySmall, color = c.textDim, maxLines = 1)
    }
}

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
                    link.here && selected -> "This phone · Music plays from here"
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
            Slider(
                value = volume.toFloat(),
                onValueChange = { vm.setVolume(it.toInt()) },
                valueRange = 0f..vm.maxVolume.toFloat().coerceAtLeast(1f),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                colors = SliderDefaults.colors(
                    thumbColor = c.accent,
                    activeTrackColor = c.accent,
                    inactiveTrackColor = c.muted,
                ),
            )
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
            .clip(CircleShape)
            .background(if (filled) c.accent else c.accentSoft)
            .clickable(source, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (filled) c.onAccent else c.accent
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
private fun FindPanel(vm: CadenceViewModel, ready: Boolean) {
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
        HorizontalDivider(color = c.muted, modifier = Modifier.padding(vertical = 16.dp))
        Text(
            if (ready) "Ring an earbud to find it. It's loud, so take it out of your ear first."
            else "Play a chime through whatever is connected.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.textDim,
        )
        Spacer(Modifier.height(14.dp))
        if (ready) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CadenceButton("Ring left", { vm.ringBud(Pod.Left) }, Modifier.weight(1f), filled = false, icon = Icons.Rounded.NotificationsActive, wiggleIcon = true)
                CadenceButton("Ring right", { vm.ringBud(Pod.Right) }, Modifier.weight(1f), filled = false, icon = Icons.Rounded.NotificationsActive, wiggleIcon = true)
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
