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

    val ready = controlsReady(device, op)
    val live = budsLive(device, op)
    val earbudSwitches = listOf(Feature.InEarDetection, Feature.DualConnection)
        .filter { it in op.switches || (op.loading && op.switches.isEmpty()) }
    if (live) {
        SectionLabel("Earbuds")
        Panel(padding = 16.dp) {
            val alert by vm.alertVolume.collectAsStateWithLifecycle()
            AlertVolume(op.promptVolume ?: alert, loading = false, vm::setPromptVolume)
            if (earbudSwitches.isNotEmpty()) HorizontalDivider(color = c.muted, modifier = Modifier.padding(vertical = 4.dp))
            earbudSwitches.forEachIndexed { i, f ->
                if (i > 0) HorizontalDivider(color = c.muted, modifier = Modifier.padding(vertical = 4.dp))
                val on = op.switches[f]
                if (on == null) SwitchRowPlaceholder(f.title, f.caption)
                else SwitchRow(f.title, on, { vm.setSwitch(f, it) }, f.caption)
            }
        }
    }

    SectionLabel("Notifications")
    NotificationsPanel(vm)

    SectionLabel("Appearance")
    AppearancePanel(vm)

    var renaming by rememberSaveable { mutableStateOf(false) }
    val rename = rememberRenamer { renamed, message ->
        vm.refresh()
        when {
            renamed -> vm.notify("Renamed", com.shayor.cadence.ui.Notice.Tone.Done)
            message != null -> vm.notify(message)
        }
    }
    SectionLabel("Device")
    Panel(padding = 16.dp) {
        NavRow(
            title = device?.name ?: "No device",
            value = null,
            caption = device?.let { linkLabel(it.link) } ?: "Add your earbuds to get started",
            icon = device?.let { kindIcon(it.kind) },
            onClick = if (device == null) onPair else onChooseDevice,
        )
        if (device != null) {
            HorizontalDivider(color = c.muted)
            NavRow(
                title = "Name",
                value = device.name,
                caption = "Shown everywhere on this phone",
                icon = Icons.Rounded.Edit,
                onClick = { renaming = true },
            )
        }
        Spacer(Modifier.height(8.dp))
        CadenceButton("Add a device", onPair, Modifier.fillMaxWidth(), filled = false, icon = Icons.Rounded.Add)
    }
    if (renaming && device != null) {
        RenameDialog(
            current = device.name,
            onSave = { name -> renaming = false; rename(device.address, name.trim()) },
            onDismiss = { renaming = false },
        )
    }

    SectionLabel("About")
    Panel(padding = 16.dp) {
        if (live) {
            InfoRow("Model", "OnePlus Buds 4")
            if (op.firmware != null || op.loading) {
                HorizontalDivider(color = c.muted)
                InfoRow("Firmware", op.firmware, loading = op.firmware == null)
            }
            HorizontalDivider(color = c.muted)
        }
        val ctx = LocalContext.current
        val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull()
        InfoRow("Cadence", version ?: "–")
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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Rename earbuds", style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(32) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (valid) onSave(name) }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.muted,
                        cursorColor = c.accent,
                        focusedTextColor = c.text,
                        unfocusedTextColor = c.text,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Shows in Bluetooth settings and every app on this phone. Other phones still see the factory name.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textDim,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = valid) {
                Text("Rename", color = if (valid) c.accent else c.textDim, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.textDim, style = MaterialTheme.typography.labelLarge) }
        },
    )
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
            title = "Summary when earbuds connect",
            checked = wanted && allowed,
            onChange = { on ->
                if (on && !allowed && Build.VERSION.SDK_INT >= 33) {
                    ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    vm.setConnectNotice(on)
                }
            },
            caption = "Battery and noise mode for a few seconds, then it tidies itself away.",
        )
    }
}

/** The earbuds' own alert sounds (connected, battery low and so on): soft to loud. */
@Composable
private fun AlertVolume(level: Int?, loading: Boolean, onChange: (Int) -> Unit) {
    val c = Cadence.colors
    if (level == null && !loading) return
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text("Alert volume", style = MaterialTheme.typography.bodyLarge, color = c.text)
        Spacer(Modifier.height(2.dp))
        Text(
            "Sounds the earbuds play, like connected or battery low. The earbuds can't report this level, so it shows what you last set in Cadence.",
            style = MaterialTheme.typography.bodySmall,
            color = c.textDim,
        )
        if (level == null) {
            Placeholder(260.dp, 18.dp, Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 22.dp), shape = androidx.compose.foundation.shape.CircleShape)
        } else {
            val min = com.shayor.cadence.data.oneplus.OnePlusProtocol.PROMPT_MIN
            val max = com.shayor.cadence.data.oneplus.OnePlusProtocol.PROMPT_MAX
            androidx.compose.material3.Slider(
                value = level.toFloat(),
                onValueChange = { onChange(Math.round(it)) },
                valueRange = min.toFloat()..max.toFloat(),
                steps = (max - min - 1).coerceAtLeast(0),
                colors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = c.accent,
                    activeTrackColor = c.accent,
                    inactiveTrackColor = c.muted,
                    activeTickColor = c.onAccent.copy(alpha = 0.5f),
                    inactiveTickColor = c.textDim.copy(alpha = 0.4f),
                ),
            )
            Row(Modifier.fillMaxWidth()) {
                Text("Soft", style = MaterialTheme.typography.bodySmall, color = c.textDim, modifier = Modifier.weight(1f))
                Text("Loud", style = MaterialTheme.typography.bodySmall, color = c.textDim)
            }
        }
    }
}
