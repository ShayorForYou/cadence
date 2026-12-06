package com.shayor.cadence.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shayor.cadence.data.AudioDevice
import com.shayor.cadence.data.oneplus.BassWave
import com.shayor.cadence.data.oneplus.EqPreset
import com.shayor.cadence.data.oneplus.Feature
import com.shayor.cadence.data.oneplus.OnePlusState
import com.shayor.cadence.ui.CadenceViewModel
import com.shayor.cadence.ui.components.LevelBars
import com.shayor.cadence.ui.components.Panel
import com.shayor.cadence.ui.components.Placeholder
import com.shayor.cadence.ui.components.SectionLabel
import com.shayor.cadence.ui.components.Segmented
import com.shayor.cadence.ui.components.SwitchRow
import com.shayor.cadence.ui.components.SwitchRowPlaceholder
import com.shayor.cadence.ui.theme.Cadence
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.shayor.cadence.data.oneplus.CustomEq
import com.shayor.cadence.ui.components.Pill
import com.shayor.cadence.ui.components.DialogAction
import com.shayor.cadence.ui.components.GlassDialog
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private fun EqPreset.caption() = when (this) {
    EqPreset.Balanced -> "Natural and even, as the artist intended."
    EqPreset.Serenade -> "Warm and smooth, with clear vocals."
    EqPreset.Bass -> "A fuller, punchier low end."
    EqPreset.Custom -> "Shape your own sound, band by band."
}

/**
 * The shape each preset gives the sound, low to high across six bands, for the curve at the top.
 * It shows the character of each preset, not its exact tuning (the earbuds don't report that).
 */
private fun EqPreset.shape(): List<Float> = when (this) {
    EqPreset.Balanced -> listOf(0f, 0f, 0f, 0f, 0f, 0f)
    EqPreset.Serenade -> listOf(1f, 2f, 1.5f, 2.5f, 1.5f, 0.5f)
    EqPreset.Bass -> listOf(5f, 4f, 1.5f, 0f, -0.5f, 0f)
    EqPreset.Custom -> listOf(0f, 0f, 0f, 0f, 0f, 0f)
}

/** The preset's shape as whole-dB gains within the slot's range: where fine-tuning starts. */
internal fun EqPreset.seed(min: Int, max: Int): List<Int> = shape().map { it.roundToInt().coerceIn(min, max) }

internal fun sameCurve(a: List<Int>, b: List<Int>) = a.size == b.size && a.indices.all { a[it] == b[it] }

@Composable
fun ColumnScope.SoundTab(vm: CadenceViewModel, device: AudioDevice?, op: OnePlusState) {
    PageTitle("Sound", "Shape how your music feels.")
    if (!budsLive(device, op)) {
        NeedsBuds(vm, device, op, "tune the sound")
        return
    }
    val loading = op.loading
    val saved by vm.savedEqs.collectAsStateWithLifecycle()
    val tuning by vm.tuning.collectAsStateWithLifecycle()
    // Fine-tuning would overwrite the custom slot; when it holds a curve kept nowhere else, ask.
    var confirmTune by remember { mutableStateOf<EqPreset?>(null) }
    val start = { from: EqPreset ->
        val profile = op.customEq
        val seed = from.seed(profile?.min ?: CustomEq.DEFAULT_MIN, profile?.max ?: CustomEq.DEFAULT_MAX)
        val unsaved = profile != null && profile.gains.any { it != 0 } &&
            saved.none { sameCurve(it.gains, profile.gains) } && !sameCurve(profile.gains, seed)
        if (unsaved) confirmTune = from else vm.startTuning(from, seed)
    }

    SectionLabel("Equalizer")
    Panel(padding = 16.dp) {
        val preset = op.eq
        val profile = op.customEq
        // The curve: the preset's shape, or the real custom gains when Custom is on.
        val gains = when {
            preset == EqPreset.Custom && profile != null -> profile.gains.map { it.toFloat() * 6f / profile.max.coerceAtLeast(1) }
            preset != null -> preset.shape()
            else -> EqPreset.Balanced.shape()
        }
        SoundCurve(gains, Modifier.fillMaxWidth().height(116.dp))
        Spacer(Modifier.height(14.dp))
        AnimatedContent(
            targetState = preset,
            transitionSpec = { (fadeIn(tween(240, 60)) + slideInVertically(tween(240)) { it / 4 }) togetherWith fadeOut(tween(100)) },
            label = "preset-caption",
        ) { p ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                if (p == null && loading) {
                    Placeholder(110.dp, 16.dp)
                    Spacer(Modifier.height(6.dp))
                    Placeholder(200.dp, 12.dp)
                } else {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p?.title ?: "Equalizer", style = MaterialTheme.typography.titleMedium, color = Cadence.colors.text)
                            Text(
                                when {
                                    p == EqPreset.Custom && tuning != null -> "Playing · Your ${tuning!!.title}"
                                    p == EqPreset.Custom && profile != null -> "Playing · ${curveName(profile.gains, saved, profile)}"
                                    else -> p?.caption() ?: "Choose a sound below."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Cadence.colors.textDim,
                            )
                        }
                        // Any preset can be the start of your own sound.
                        if (p != null && p != EqPreset.Custom && tuning == null) {
                            Spacer(Modifier.width(12.dp))
                            Pill("Fine-tune", { start(p) }, icon = Icons.Rounded.Tune)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Segmented(EqPreset.entries, preset, { it.title }, { vm.endTuning(); vm.setEq(it) })
    }
    // While fine-tuning, the editor stays open even as the original preset plays for comparison.
    AnimatedVisibility(visible = op.eq == EqPreset.Custom || tuning != null) {
        Column {
            SectionLabel("Your sound")
            CustomEqPanel(vm, op)
        }
    }

    confirmTune?.let { from ->
        val profile = op.customEq
        val name = profile?.let { curveName(it.gains, saved, it) } ?: "Your own curve"
        val seed = from.seed(profile?.min ?: CustomEq.DEFAULT_MIN, profile?.max ?: CustomEq.DEFAULT_MAX)
        GlassDialog(
            title = "Replace \u201c$name\u201d?",
            onDismiss = { confirmTune = null },
            actions = {
                DialogAction("Cancel", { confirmTune = null })
                DialogAction("Replace", { confirmTune = null; vm.startTuning(from, seed) })
                DialogAction("Save first", {
                    confirmTune = null
                    profile?.let { vm.saveEq(name.takeIf { it != "Your own curve" } ?: "My sound ${saved.size + 1}", it.gains) }
                    vm.startTuning(from, seed)
                }, primary = true)
            },
        ) {
            Text(
                "Fine-tuning ${from.title} uses your earbuds' custom sound, which holds a curve that isn't saved in Cadence yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = Cadence.colors.textDim,
            )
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
                Placeholder(280.dp, 44.dp, Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 8.dp))
            }
            AnimatedVisibility(visible = bass != null && bassOn != false) {
                if (bass != null) {
                    Column(Modifier.padding(top = 14.dp)) {
                        LevelBars(bass.level, bass.min, bass.max, vm::setBassLevel, "BassWave level")
                        Spacer(Modifier.height(8.dp))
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
                if (i > 0) com.shayor.cadence.ui.components.Hairline(Modifier.padding(vertical = 4.dp))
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

/**
 * A smooth curve of the sound, low to high, over a faint zero line, with a soft fill beneath. When
 * the gains change it morphs to the new shape: each band springs to its value, read only in the
 * draw phase, so the morph costs a redraw per frame and nothing once it settles.
 */
@Composable
private fun SoundCurve(gains: List<Float>, modifier: Modifier = Modifier) {
    val c = Cadence.colors
    val bands = remember { List(6) { Animatable(0f) } }
    LaunchedEffect(gains) {
        bands.forEachIndexed { i, a ->
            val target = gains.getOrElse(i) { 0f }
            launch { a.animateTo(target, spring(dampingRatio = 0.72f, stiffness = 140f)) }
        }
    }
    val line = c.accent
    val zero = c.hairline
    val labels = c.textDim
    Canvas(modifier.semantics { contentDescription = "Sound curve" }) {
        val padX = 6.dp.toPx()
        val top = 10.dp.toPx()
        val bottom = size.height - 10.dp.toPx()
        val mid = (top + bottom) / 2f
        val half = (bottom - top) / 2f
        fun x(i: Int) = padX + (size.width - padX * 2) * i / 5f
        fun y(v: Float) = mid - (v / 7f).coerceIn(-1f, 1f) * half
        // Faint guides: the zero line, dashed, and a hairline at each band.
        for (i in 0..5) drawLine(zero, Offset(x(i), top), Offset(x(i), bottom), strokeWidth = 1.dp.toPx())
        drawLine(zero, Offset(padX, mid), Offset(size.width - padX, mid), strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
        val path = Path().apply {
            moveTo(x(0), y(bands[0].value))
            for (i in 1..5) {
                val mx = (x(i - 1) + x(i)) / 2f
                cubicTo(mx, y(bands[i - 1].value), mx, y(bands[i].value), x(i), y(bands[i].value))
            }
        }
        val fill = Path().apply {
            addPath(path)
            lineTo(x(5), bottom)
            lineTo(x(0), bottom)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(line.copy(alpha = 0.22f), line.copy(alpha = 0f)), startY = top, endY = bottom))
        drawPath(path, line, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        for (i in 0..5) drawCircle(line, radius = 3.dp.toPx(), center = Offset(x(i), y(bands[i].value)))
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Bass", style = MaterialTheme.typography.labelSmall, color = labels)
        Text("Mids", style = MaterialTheme.typography.labelSmall, color = labels)
        Text("Treble", style = MaterialTheme.typography.labelSmall, color = labels)
    }
}
