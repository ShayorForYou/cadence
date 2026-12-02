package com.shayor.cadence.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shayor.cadence.ui.components.MiniCurve
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shayor.cadence.data.AudioDevice
import com.shayor.cadence.data.oneplus.EqPreset
import com.shayor.cadence.data.oneplus.Feature
import com.shayor.cadence.data.oneplus.OnePlusState
import com.shayor.cadence.ui.CadenceViewModel
import com.shayor.cadence.ui.components.ChoiceRow
import com.shayor.cadence.ui.components.Panel
import com.shayor.cadence.ui.components.Placeholder
import com.shayor.cadence.ui.components.SwitchRowPlaceholder
import com.shayor.cadence.ui.components.SectionLabel
import com.shayor.cadence.ui.components.SwitchRow
import com.shayor.cadence.ui.theme.Cadence

private fun EqPreset.caption() = when (this) {
    EqPreset.Balanced -> "Natural and even, as the artist intended."
    EqPreset.Serenade -> "Warm and smooth, with clear vocals."
    EqPreset.Bass -> "A fuller, punchier low end."
    EqPreset.Custom -> "Shape your own sound, band by band."
}

@Composable
fun ColumnScope.SoundTab(vm: CadenceViewModel, device: AudioDevice?, op: OnePlusState) {
    PageTitle("Sound", "Shape how your music feels.")
    if (!budsLive(device, op)) {
        NeedsBuds(vm, device, op, "tune the sound")
        return
    }
    val loading = op.loading

    SectionLabel("Equalizer")
    val saved by vm.savedEqs.collectAsStateWithLifecycle()
    Panel(padding = 8.dp) {
        EqPreset.entries.forEach { p ->
            if (p == EqPreset.Custom) {
                val profile = op.customEq
                val isOn = op.eq == EqPreset.Custom
                ChoiceRow(
                    p.title, isOn, { vm.setEq(p) },
                    caption = if (isOn && profile != null) "Playing · ${curveName(profile.gains, saved, profile)}" else p.caption(),
                    trailing = profile?.let { pr -> { MiniCurve(pr.gains, pr.min, pr.max, active = isOn) } },
                )
            } else {
                ChoiceRow(p.title, op.eq == p, { vm.setEq(p) }, caption = p.caption())
            }
        }
    }
    AnimatedVisibility(visible = op.eq == EqPreset.Custom) {
        Column {
            SectionLabel("Your sound")
            CustomEqPanel(vm, op)
        }
    }

    val bassOn = op.switches[Feature.BassWave]
    val bass = op.bass
    if (bassOn != null || bass != null || loading) {
        SectionLabel("BassWave")
        Panel {
            if (bassOn != null) {
                SwitchRow(Feature.BassWave.title, bassOn, { vm.setSwitch(Feature.BassWave, it) }, Feature.BassWave.caption)
            } else if (loading) {
                SwitchRowPlaceholder(Feature.BassWave.title, Feature.BassWave.caption)
            }
            if (bass == null && loading) {
                Placeholder(280.dp, 18.dp, Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 26.dp), shape = androidx.compose.foundation.shape.CircleShape)
            }
            AnimatedVisibility(visible = bass != null && bassOn != false) {
                if (bass != null) {
                    Column(Modifier.padding(top = 8.dp)) {
                        Slider(
                            value = bass.level.toFloat(),
                            onValueChange = { vm.setBassLevel(Math.round(it)) },
                            valueRange = bass.min.toFloat()..bass.max.toFloat(),
                            steps = (bass.max - bass.min - 1).coerceAtLeast(0),
                            colors = SliderDefaults.colors(
                                thumbColor = Cadence.colors.accent,
                                activeTrackColor = Cadence.colors.accent,
                                inactiveTrackColor = Cadence.colors.muted,
                                activeTickColor = Cadence.colors.onAccent.copy(alpha = 0.5f),
                                inactiveTickColor = Cadence.colors.textDim.copy(alpha = 0.4f),
                            ),
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Subtle", style = MaterialTheme.typography.bodySmall, color = Cadence.colors.textDim)
                            Text("Deep", style = MaterialTheme.typography.bodySmall, color = Cadence.colors.textDim)
                        }
                    }
                }
            }
        }
    }

    val listening = listOf(Feature.HighQuality, Feature.GameMode).filter { it in op.switches || (loading && op.switches.isEmpty()) }
    if (listening.isNotEmpty()) {
        SectionLabel("Listening")
        Panel(padding = 16.dp) {
            listening.forEachIndexed { i, f ->
                if (i > 0) HorizontalDivider(color = Cadence.colors.muted, modifier = Modifier.padding(vertical = 4.dp))
                val on = op.switches[f]
                if (on == null) SwitchRowPlaceholder(f.title, f.caption)
                else if (f == Feature.HighQuality && f in op.refused) SwitchRow(
                    f.title, false, {},
                    "Your phone doesn't support LHDC, the codec this uses. It works with OnePlus, OPPO and some Xiaomi phones.",
                    enabled = false,
                )
                else SwitchRow(f.title, on, { vm.setSwitch(f, it) }, f.caption)
            }
        }
    }
}
