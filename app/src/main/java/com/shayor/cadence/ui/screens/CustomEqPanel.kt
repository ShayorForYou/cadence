package com.shayor.cadence.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import com.shayor.cadence.ui.components.pressScale
import androidx.compose.material3.ripple
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shayor.cadence.data.oneplus.CustomEq
import com.shayor.cadence.data.oneplus.OnePlusState
import com.shayor.cadence.ui.CadenceViewModel
import com.shayor.cadence.ui.SavedEq
import com.shayor.cadence.ui.components.CadenceButton
import com.shayor.cadence.ui.components.EqEditor
import com.shayor.cadence.ui.components.MiniCurve
import com.shayor.cadence.ui.components.Panel
import com.shayor.cadence.ui.theme.Cadence

@Composable
fun CustomEqPanel(vm: CadenceViewModel, op: OnePlusState) {
    val c = Cadence.colors
    val saved by vm.savedEqs.collectAsStateWithLifecycle()
    val profile = op.customEq
    val freqs = profile?.freqs ?: CustomEq.DEFAULT_FREQS
    val gains = profile?.gains ?: List(freqs.size) { 0 }
    val min = profile?.min ?: CustomEq.DEFAULT_MIN
    val max = profile?.max ?: CustomEq.DEFAULT_MAX
    var naming by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Pair<Int, String>?>(null) }

    Panel(padding = 16.dp) {
        // What's playing, named.
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Now playing", style = MaterialTheme.typography.labelMedium, color = c.textDim)
                Text(curveName(gains, saved, profile), style = MaterialTheme.typography.titleLarge, color = c.text)
            }
            MiniCurve(gains, min, max, active = true)
        }
        if (op.customEqs.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("Saved on your earbuds", style = MaterialTheme.typography.labelMedium, color = c.textDim, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(8.dp))
            val labels = profileLabels(op.customEqs)
            ChipRow {
                op.customEqs.forEach { p ->
                    val label = labels[p.id] ?: p.name
                    EqChip(
                        label, p.id == profile?.id,
                        onClick = { vm.selectCustomProfile(p.id) },
                        onRemove = { deleting = p.id to label },
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Drag a point up to boost that range, or down to soften it.",
            style = MaterialTheme.typography.bodySmall,
            color = c.textDim,
            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
        )
        EqEditor(freqs, gains, min, max, onChange = vm::setCustomEq)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CadenceButton("Reset", { vm.setCustomEq(List(freqs.size) { 0 }) }, Modifier.weight(1f), filled = false, icon = Icons.Rounded.Refresh)
            CadenceButton("Save", { naming = true }, Modifier.weight(1f), icon = Icons.Rounded.BookmarkAdd)
        }

        if (saved.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("Your saved sounds", style = MaterialTheme.typography.labelMedium, color = c.textDim, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(8.dp))
            ChipRow {
                saved.forEach { p ->
                    EqChip(p.name, matches(p.gains, gains), onClick = { vm.setCustomEq(p.gains) }, onRemove = { vm.deleteSavedEq(p) })
                }
            }
        }
    }

    deleting?.let { (id, label) ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = c.surface,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Delete \u201c$label\u201d?", style = MaterialTheme.typography.titleLarge, color = c.text) },
            text = {
                Text(
                    "This removes the profile from your earbuds, so it's gone in HeyMelody too.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textDim,
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.deleteCustomProfile(id); deleting = null }) {
                    Text("Delete", color = c.accent, style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text("Cancel", color = c.textDim, style = MaterialTheme.typography.labelLarge) }
            },
        )
    }

    if (naming) {
        SaveDialog(
            suggested = "My sound ${saved.size + 1}",
            onSave = { vm.saveEq(it, gains); naming = false },
            onDismiss = { naming = false },
        )
    }
}

private fun matches(a: List<Int>, b: List<Int>) = a.size == b.size && a.indices.all { a[it] == b[it] }

/**
 * A friendly name for what's playing: a saved sound it matches, else the
 * profile's own name from the earbuds.
 */
internal fun curveName(gains: List<Int>, saved: List<SavedEq>, profile: CustomEq?): String =
    saved.firstOrNull { matches(it.gains, gains) }?.name
        ?: profile?.name?.takeIf { it.isNotBlank() && it != "Cadence" }
        ?: "Your own curve"

/** Profile names for chips; repeats get a number ("Custom1", "Custom1 · 2"). */
private fun profileLabels(list: List<CustomEq>): Map<Int, String> {
    val seen = HashMap<String, Int>()
    return list.associate { p ->
        val n = (seen[p.name] ?: 0) + 1
        seen[p.name] = n
        p.id to (p.name.ifBlank { "Profile" } + if (n > 1) " · $n" else "")
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
private fun EqChip(label: String, selected: Boolean, onClick: () -> Unit, onRemove: (() -> Unit)? = null) {
    val c = Cadence.colors
    val on by animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "chip")
    val bg = lerp(c.accentSoft, c.accent, on)
    val fg = lerp(c.text, c.onAccent, on)
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier
            .pressScale(source)
            .clip(CircleShape)
            .background(bg)
            // On a filled (chosen) chip the accent ripple would vanish; ripple in its text colour.
            .clickable(source, indication = ripple(color = fg), role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = if (onRemove != null) 6.dp else 16.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = fg)
        if (onRemove != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Delete $label",
                tint = fg.copy(alpha = 0.7f),
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, indication = ripple(color = fg, bounded = true), interactionSource = null, onClick = onRemove)
                    .padding(3.dp),
            )
        }
    }
}

@Composable
private fun SaveDialog(suggested: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val c = Cadence.colors
    var name by rememberSaveable { mutableStateOf(suggested) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Save this sound", style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(24) },
                singleLine = true,
                placeholder = { Text("Name") },
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onSave(name) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.muted,
                    cursorColor = c.accent,
                    focusedTextColor = c.text,
                    unfocusedTextColor = c.text,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) {
                Text("Save", color = c.accent, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.textDim, style = MaterialTheme.typography.labelLarge) }
        },
    )
}
