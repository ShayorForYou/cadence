package com.shayor.cadence.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.shayor.cadence.data.rememberRenamer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.shayor.cadence.notify.ConnectNotifier
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shayor.cadence.data.AudioDevice
import com.shayor.cadence.data.oneplus.Feature
import com.shayor.cadence.data.oneplus.OnePlusState
import com.shayor.cadence.ui.CadenceViewModel
import com.shayor.cadence.ui.components.CadenceButton
import com.shayor.cadence.ui.components.NavRow
import com.shayor.cadence.ui.components.Panel
import com.shayor.cadence.ui.components.Placeholder
import com.shayor.cadence.ui.components.SwitchRowPlaceholder
import com.shayor.cadence.ui.components.SectionLabel
import com.shayor.cadence.ui.components.SwitchRow
import com.shayor.cadence.ui.theme.Cadence
import com.shayor.cadence.ui.components.DialogAction
import com.shayor.cadence.ui.components.GlassDialog
import com.shayor.cadence.ui.components.GlassTextField
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextOverflow
import com.shayor.cadence.ui.components.glassChip
import com.shayor.cadence.ui.components.pressScale

@Composable
fun ColumnScope.SettingsTab(
    vm: CadenceViewModel,
    device: AudioDevice?,
    op: OnePlusState,
    onChooseDevice: () -> Unit,
    onPair: () -> Unit,
) {
    val c = Cadence.colors
    PageTitle("Settings")

    val live = budsLive(device, op)
    val earbudSwitches = listOf(Feature.InEarDetection, Feature.DualConnection)
        .filter { it in op.switches || (op.loading && op.switches.isEmpty()) }

    var renaming by rememberSaveable { mutableStateOf(false) }
    val rename = rememberRenamer { renamed, message ->
        vm.refresh()
        when {
            renamed -> vm.notify("Renamed", com.shayor.cadence.ui.Notice.Tone.Done)
            message != null -> vm.notify(message)
        }
    }
    Spacer(Modifier.height(14.dp))
    DeviceCard(device, onChoose = if (device == null) onPair else onChooseDevice, onPair = onPair, onRename = { renaming = true })
    if (renaming && device != null) {
        RenameDialog(
            current = device.name,
            onSave = { name -> renaming = false; rename(device.address, name.trim()) },
            onDismiss = { renaming = false },
        )
    }

    if (live) {
        SectionLabel("Earbuds")
        Panel(padding = 16.dp) {
            val alert by vm.alertVolume.collectAsStateWithLifecycle()
            AlertVolume(op.promptVolume ?: alert, loading = false, vm::setPromptVolume)
            if (earbudSwitches.isNotEmpty()) com.shayor.cadence.ui.components.Hairline(Modifier.padding(vertical = 4.dp))
            earbudSwitches.forEachIndexed { i, f ->
                if (i > 0) com.shayor.cadence.ui.components.Hairline(Modifier.padding(vertical = 4.dp))
                val on = op.switches[f]
                val icon = if (f == Feature.InEarDetection) Icons.Rounded.Hearing else Icons.Rounded.Devices
                if (on == null) SwitchRowPlaceholder(f.title, f.caption)
                else SwitchRow(f.title, on, { vm.setSwitch(f, it) }, f.caption, icon = icon)
            }
        }
    }

    SectionLabel("Notifications")
    NotificationsPanel(vm)

    SectionLabel("Appearance")
    AppearancePanel(vm)

    SectionLabel("About")
    Panel(padding = 16.dp) {
        if (live) {
            InfoRow("Model", "OnePlus Buds 4")
            if (op.firmware != null || op.loading) {
                com.shayor.cadence.ui.components.Hairline()
                InfoRow("Firmware", op.firmware, loading = op.firmware == null)
            }
            com.shayor.cadence.ui.components.Hairline()
        }
        val ctx = LocalContext.current
        val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull()
        InfoRow("Cadence", version ?: "–")
    }
}

/**
 * The earbuds at the top of Settings: icon, name and status, tap to switch device, with rename and
 * add as quiet glass buttons beneath.
 */
@Composable
private fun DeviceCard(device: AudioDevice?, onChoose: () -> Unit, onPair: () -> Unit, onRename: () -> Unit) {
    val c = Cadence.colors
    Panel(padding = 16.dp) {
        val source = remember { MutableInteractionSource() }
        Row(
            Modifier
                .fillMaxWidth()
                .pressScale(source)
                .clip(RoundedCornerShape(18.dp))
                .clickable(source, indication = null, role = Role.Button, onClick = onChoose)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(56.dp).glassChip(RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                Icon(device?.let { kindIcon(it.kind) } ?: Icons.Rounded.Earbuds, null, tint = c.accent, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(device?.name ?: "No earbuds yet", style = MaterialTheme.typography.titleLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    device?.let { linkLabel(it.link) + (it.battery?.let { b -> " · $b%" } ?: "") } ?: "Add your earbuds to get started",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textDim,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, if (device == null) "Add earbuds" else "Switch device", tint = c.textDim, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (device != null) CadenceButton("Rename", onRename, Modifier.weight(1f), filled = false, icon = Icons.Rounded.Edit)
            CadenceButton("Add a device", onPair, Modifier.weight(1f), filled = false, icon = Icons.Rounded.Add)
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String?, loading: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Cadence.colors.text, modifier = Modifier.weight(1f))
        if (loading) Placeholder(48.dp, 14.dp)
        else Text(value.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Cadence.colors.textDim)
    }
}


@Composable
private fun RenameDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val c = Cadence.colors
    var name by rememberSaveable { mutableStateOf(current) }
    val valid = name.isNotBlank() && name.trim() != current
    GlassDialog(
        title = "Rename earbuds",
        onDismiss = onDismiss,
        actions = {
            DialogAction("Cancel", onDismiss)
            DialogAction("Rename", { onSave(name) }, primary = true, enabled = valid)
        },
    ) {
        GlassTextField(
            value = name,
            onValueChange = { name = it.take(32) },
            capitalization = KeyboardCapitalization.Words,
            onDone = { if (valid) onSave(name) },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Shows in Bluetooth settings and every app on this phone. Other phones still see the factory name.",
            style = MaterialTheme.typography.bodySmall,
            color = c.textDim,
        )
    }
}

/** The short summary when the earbuds connect; asks for notification permission when needed. */
@Composable
private fun NotificationsPanel(vm: CadenceViewModel) {
    val ctx = LocalContext.current
    val wanted by vm.connectNotice.collectAsStateWithLifecycle()
    var allowed by remember { mutableStateOf(ConnectNotifier.canPost(ctx)) }
    LifecycleResumeEffect(Unit) {
        allowed = ConnectNotifier.canPost(ctx)
        onPauseOrDispose { }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = ConnectNotifier.canPost(ctx)
        vm.setConnectNotice(granted)
    }
    Panel(padding = 16.dp) {
        SwitchRow(
            title = "Earbuds in your notifications",
            checked = wanted && allowed,
            onChange = { on ->
                if (on && !allowed && Build.VERSION.SDK_INT >= 33) {
                    ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    vm.setConnectNotice(on)
                }
            },
            caption = "Battery and noise control while they're connected. Swipe it away any time.",
            icon = Icons.Rounded.NotificationsActive,
        )
        val live by vm.liveBattery.collectAsStateWithLifecycle()
        com.shayor.cadence.ui.components.Hairline(Modifier.padding(vertical = 6.dp))
        SwitchRow(
            title = "Live battery",
            checked = live && wanted && allowed,
            onChange = vm::setLiveBattery,
            enabled = wanted && allowed,
            caption = "Keeps the notification's levels current as they change. Uses very little battery, but other earbud apps can't connect while it's on.",
            icon = Icons.Rounded.Bolt,
        )
    }
}

/** The earbuds' own alert sounds (connected, battery low and so on): soft to loud. */
@Composable
private fun AlertVolume(level: Int?, loading: Boolean, onChange: (Int) -> Unit) {
    val c = Cadence.colors
    if (level == null && !loading) return
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.shayor.cadence.ui.components.IconBadge(Icons.AutoMirrored.Rounded.VolumeUp, size = 36.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                Text("Alert volume", style = MaterialTheme.typography.bodyLarge, color = c.text)
                Text("Connected, battery low and other alerts.", style = MaterialTheme.typography.bodySmall, color = c.textDim)
            }
        }
        if (level == null) {
            Placeholder(260.dp, 18.dp, Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 22.dp), shape = androidx.compose.foundation.shape.CircleShape)
        } else {
            val min = com.shayor.cadence.data.oneplus.OnePlusProtocol.PROMPT_MIN
            val max = com.shayor.cadence.data.oneplus.OnePlusProtocol.PROMPT_MAX
            Spacer(Modifier.height(16.dp))
            com.shayor.cadence.ui.components.LevelBars(level, min, max, onChange, "Alert volume")
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Text("Soft", style = MaterialTheme.typography.bodySmall, color = c.textDim, modifier = Modifier.weight(1f))
                Text("Loud", style = MaterialTheme.typography.bodySmall, color = c.textDim)
            }
            // The earbuds can't report this level, so say what the bars show.
            Text(
                "Shows what you last set in Cadence; the earbuds can't report it.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textDim.copy(alpha = 0.75f),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
