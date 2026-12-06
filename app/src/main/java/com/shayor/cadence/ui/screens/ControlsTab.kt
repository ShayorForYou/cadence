package com.shayor.cadence.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.SwipeVertical
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapVert
import com.shayor.cadence.ui.components.CadenceButton
import com.shayor.cadence.ui.components.CheckBubble
import com.shayor.cadence.ui.components.Segmented
import com.shayor.cadence.ui.components.SheetHeader
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer as layer
import com.shayor.cadence.data.AudioDevice
import com.shayor.cadence.data.oneplus.NoiseMode
import com.shayor.cadence.data.oneplus.Gesture
import com.shayor.cadence.data.oneplus.OnePlusState
import com.shayor.cadence.data.oneplus.Pod
import com.shayor.cadence.data.oneplus.TouchAction
import com.shayor.cadence.ui.CadenceViewModel
import com.shayor.cadence.ui.components.ChoiceRow
import com.shayor.cadence.ui.components.NavRow
import com.shayor.cadence.ui.components.Panel
import com.shayor.cadence.ui.components.SectionLabel
import com.shayor.cadence.ui.components.BudArt
import com.shayor.cadence.ui.components.reveal
import com.shayor.cadence.ui.components.SheetHandle
import com.shayor.cadence.ui.theme.Cadence
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import com.shayor.cadence.ui.components.Placeholder
import com.shayor.cadence.ui.components.glass
import com.shayor.cadence.ui.components.pressScale
import kotlinx.coroutines.launch

private fun Gesture.icon(): ImageVector = when (this) {
    Gesture.SingleTap, Gesture.DoubleTap, Gesture.TripleTap -> Icons.Rounded.TouchApp
    Gesture.Slide -> Icons.Rounded.SwipeVertical
    Gesture.Hold -> Icons.Rounded.BackHand
    Gesture.CallDoubleTap -> Icons.Rounded.Call
    Gesture.CallHold -> Icons.Rounded.CallEnd
}

private fun Pod.word() = if (this == Pod.Left) "left" else "right"

private fun TouchAction.icon(): ImageVector = when (this) {
    TouchAction.PlayPause -> Icons.Rounded.PlayArrow
    TouchAction.Next -> Icons.Rounded.SkipNext
    TouchAction.Previous -> Icons.Rounded.SkipPrevious
    TouchAction.Voice -> Icons.Rounded.Mic
    TouchAction.Noise -> Icons.Rounded.NoiseAware
    TouchAction.Volume -> Icons.AutoMirrored.Rounded.VolumeUp
    TouchAction.SwitchTrack -> Icons.Rounded.SwapVert
    TouchAction.AnswerEnd -> Icons.Rounded.Call
    TouchAction.Decline -> Icons.Rounded.CallEnd
    TouchAction.None -> Icons.Rounded.Block
}

@Composable
fun ColumnScope.ControlsTab(vm: CadenceViewModel, device: AudioDevice?, op: OnePlusState) {
    PageTitle("Controls", "Choose what each touch does.")
    if (!budsLive(device, op)) {
        NeedsBuds(vm, device, op, "customise the controls")
        return
    }

    var side by rememberSaveable { mutableStateOf(Pod.Left) }
    var editing by rememberSaveable { mutableStateOf<Gesture?>(null) }

    Spacer(Modifier.height(14.dp))
    Panel(padding = 8.dp) {
        BudPicker(side, onSelect = { side = it })
        Text(
            "Tap an earbud to set up its gestures.",
            style = MaterialTheme.typography.bodySmall,
            color = Cadence.colors.textDim,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }

    AnimatedContent(
        targetState = side,
        transitionSpec = {
            val dir = if (targetState == Pod.Right) 1 else -1
            (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { dir * it / 12 }) togetherWith fadeOut(tween(120))
        },
        label = "side",
    ) { pod ->
        Column {
            // While the table is on its way, show every control the Buds 4 has, values shimmering.
            val loadingRows = op.touch.isEmpty() && op.loading
            val all = if (loadingRows) Gesture.entries else op.gestures(pod)
            val music = all.filterNot { it.onCall }
            val calls = all.filter { it.onCall }
            if (music.isNotEmpty()) {
                SectionLabel("When not on a call")
                GestureList(music, pod, op, loadingRows) { editing = it }
            }
            if (calls.isNotEmpty()) {
                SectionLabel("On a call")
                GestureList(calls, pod, op, loadingRows) { editing = it }
            }
        }
    }

    Text(
        "Changes are saved on the earbuds, so they work with any phone.",
        style = MaterialTheme.typography.bodySmall,
        color = Cadence.colors.textDim,
        modifier = Modifier.padding(start = 6.dp, top = 14.dp),
    )

    editing?.let { gesture ->
        ActionSheet(
            title = gesture.title,
            subtitle = "${side.word().replaceFirstChar { it.uppercase() }} earbud · ${gesture.hint}",
            icon = gesture.icon(),
            options = gesture.actions,
            current = op.action(side, gesture),
            onPick = { vm.setGesture(side, gesture, it) },
            onDismiss = { editing = null },
            noiseCycle = op.noiseCycle,
            onNoiseCycle = vm::setNoiseCycle,
        )
    }
}

/** The gestures as a two-column grid of glass tiles; an odd last one spans the full width. */
@Composable
private fun GestureList(gestures: List<Gesture>, pod: Pod, op: OnePlusState, loading: Boolean, onEdit: (Gesture) -> Unit) {
    Column(Modifier.reveal(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        gestures.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { g ->
                    GestureTile(g, op.action(pod, g), op.noiseCycle, loading, Modifier.weight(1f).fillMaxHeight()) { if (!loading) onEdit(g) }
                }
            }
        }
    }
}

/**
 * One gesture: its icon, name and how to do it, with what it does now in the accent at the foot.
 * The whole tile presses in when tapped; a new action slides into place.
 */
@Composable
private fun GestureTile(
    gesture: Gesture,
    action: TouchAction?,
    noiseCycle: Set<NoiseMode>?,
    loading: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = Cadence.colors
    val source = remember { MutableInteractionSource() }
    Column(
        modifier
            .pressScale(source)
            .glass(RoundedCornerShape(22.dp))
            .clickable(source, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick)
            .padding(16.dp),
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(c.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(gesture.icon(), null, tint = c.accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(gesture.title, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1)
        Text(gesture.hint, style = MaterialTheme.typography.bodySmall, color = c.textDim, maxLines = 2)
        // Pushes the action to the foot, so tiles side by side line up.
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(12.dp))
        if (loading) {
            Placeholder(86.dp, 14.dp)
        } else {
            AnimatedContent(
                targetState = action,
                transitionSpec = {
                    (fadeIn(tween(220, 60)) + androidx.compose.animation.slideInVertically(tween(220)) { it / 2 }) togetherWith fadeOut(tween(100))
                },
                label = "tile-action",
            ) { a ->
                if (a == TouchAction.Noise && noiseCycle != null) {
                    CycleIcons(noiseCycle)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (a != null) Icon(a.icon(), null, tint = c.accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            a?.title ?: "Custom",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.accent,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActionSheet(
    title: String,
    subtitle: String,
    icon: ImageVector,
    options: List<TouchAction>,
    current: TouchAction?,
    onPick: (TouchAction) -> Unit,
    onDismiss: () -> Unit,
    noiseCycle: Set<NoiseMode>? = null,
    onNoiseCycle: (Set<NoiseMode>) -> Unit = {},
) {
    val c = Cadence.colors
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = c.surface,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        scrimColor = Color.Black.copy(alpha = 0.32f),
        dragHandle = { SheetHandle() },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
            SheetHeader(title, subtitle, icon)
            val close = { scope.launch { state.hide() }.invokeOnCompletion { onDismiss() }; Unit }
            // The row tapped shows as chosen at once, before the buds' table catches up.
            var picked by remember { mutableStateOf<TouchAction?>(null) }
            val shown = picked ?: current
            // Once the sheet starts closing, its layout is frozen: the mode picker stays open
            // while the sheet slides away, instead of folding up under it mid-animation.
            var frozen by remember { mutableStateOf<Boolean?>(null) }
            val expanded = frozen ?: (shown == TouchAction.Noise && noiseCycle != null)
            options.forEach { a ->
                val cycles = a == TouchAction.Noise && noiseCycle != null
                ChoiceRow(a.title, a == shown, {
                    if (frozen != null) return@ChoiceRow
                    if (cycles) {
                        // The noise switch keeps the sheet open, so its modes can be chosen.
                        picked = a
                        onPick(a)
                    } else {
                        frozen = expanded
                        picked = a
                        onPick(a)
                        // Let the check land on the new row first, then slide the sheet away, so
                        // two rows never look chosen at once while it closes.
                        scope.launch { kotlinx.coroutines.delay(220); close() }
                    }
                }, caption = if (cycles) cycleSummary(noiseCycle!!) else a.caption, icon = a.icon())
                Spacer(Modifier.height(4.dp))
                if (cycles) {
                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 420f)) + fadeIn(tween(220, 60)),
                        exit = shrinkVertically(tween(200)) + fadeOut(tween(120)),
                    ) {
                        NoiseCyclePicker(noiseCycle!!, onNoiseCycle)
                    }
                }
            }
            // Picking modes keeps the sheet open, so it gets its own way out at the bottom.
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 420f)) + fadeIn(tween(220, 60)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(120)),
            ) {
                CadenceButton("Done", { frozen = expanded; close() }, Modifier.fillMaxWidth().padding(top = 12.dp))
            }
        }
    }
}

/**
 * The modes a noise gesture cycles through as small icons (the ones Home's noise control uses),
 * so the row stays one line however many are chosen. Read aloud as the mode names.
 */
@Composable
private fun CycleIcons(modes: Set<NoiseMode>) {
    val c = Cadence.colors
    val chosen = CYCLE_ORDER.filter { it in modes }
    Row(
        Modifier.semantics(mergeDescendants = true) { contentDescription = "Cycles: " + cycleSummary(modes) },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chosen.forEach { m ->
            Box(Modifier.size(22.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) {
                Icon(m.icon(), null, tint = c.accent, modifier = Modifier.size(13.dp))
            }
        }
    }
}

/** "ANC on · Transparency · ANC off", in the order Home shows the modes. */
private fun cycleSummary(modes: Set<NoiseMode>): String =
    if (modes.size == CYCLE_ORDER.size) "All four modes"
    else CYCLE_ORDER.filter { it in modes }.joinToString(" · ") { it.title }

/** Same order as Home's noise control. */
private val CYCLE_ORDER = listOf(NoiseMode.Cancelling, NoiseMode.Adaptive, NoiseMode.Transparency, NoiseMode.Off)

/**
 * What the noise gesture steps through: every mode, or a set the person picks. Choosing reveals
 * the four modes as tiles; at least two must stay on (the buds need something to switch between),
 * and trying to drop below that nudges the tile and says why instead of ignoring the tap.
 */
@Composable
private fun NoiseCyclePicker(selected: Set<NoiseMode>, onChange: (Set<NoiseMode>) -> Unit) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val all = selected.size == CYCLE_ORDER.size
    var choosing by rememberSaveable { mutableStateOf(!all) }
    var refused by remember { mutableStateOf<NoiseMode?>(null) }
    var refusals by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 8.dp)) {
        // Two ways to set it up, in the same segmented control as Home's noise modes.
        Segmented(
            options = listOf(false, true),
            selected = choosing,
            label = { if (it) "Choose modes" else "All four modes" },
            onSelect = { pick ->
                choosing = pick
                refused = null
                if (!pick) onChange(CYCLE_ORDER.toSet())
            },
        )
        AnimatedVisibility(
            visible = choosing,
            enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = 420f)) + fadeIn(tween(200, 60)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(120)),
        ) {
            Column(Modifier.padding(top = 12.dp)) {
                CYCLE_ORDER.chunked(2).forEachIndexed { row, pair ->
                    if (row > 0) Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { mode ->
                            ModeTile(
                                mode = mode,
                                on = mode in selected,
                                nudge = if (refused == mode) refusals else 0,
                                modifier = Modifier.weight(1f),
                            ) { wantOn ->
                                if (!wantOn && selected.size <= 2) {
                                    haptics.performHapticFeedback(HapticFeedbackType.Reject)
                                    refused = mode; refusals++
                                } else {
                                    haptics.performHapticFeedback(if (wantOn) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                                    refused = null
                                    onChange(if (wantOn) selected + mode else selected - mode)
                                }
                            }
                        }
                    }
                }
            }
        }
        val warn by animateFloatAsState(if (refused != null) 1f else 0f, tween(200), label = "cycle-warn")
        Text(
            when {
                refused != null -> "Keep at least two, so there's something to switch between."
                // The buds keep one list (the setter has no side), so say what that means here.
                else -> "The earbuds keep one list for both sides, so a noise gesture on either earbud uses it."
            },
            style = MaterialTheme.typography.bodySmall,
            color = lerp(c.textDim, c.accent, warn),
            modifier = Modifier.padding(start = 8.dp, top = 12.dp),
        )
    }
}

@Composable
private fun ModeTile(mode: NoiseMode, on: Boolean, nudge: Int, modifier: Modifier = Modifier, onToggle: (Boolean) -> Unit) {
    val c = Cadence.colors
    val t by animateFloatAsState(if (on) 1f else 0f, tween(220), label = "tile")
    // A short side-to-side shake each time a refused tap comes in.
    val shake = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(nudge) {
        if (nudge > 0) {
            for (x in listOf(10f, -8f, 6f, -4f, 0f)) shake.animateTo(x, tween(45))
        }
    }
    val shape = RoundedCornerShape(14.dp)
    // One slim line per mode: icon, name, check. Quiet when off, accent-tinted when on.
    Row(
        modifier
            .layer { translationX = shake.value }
            .clip(shape)
            .background(lerp(c.muted.copy(alpha = 0.3f), c.accentSoft, t))
            .border(1.dp, lerp(Color.Transparent, c.accent.copy(alpha = 0.45f), t), shape)
            .toggleable(on, role = Role.Checkbox, onValueChange = onToggle)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(mode.icon(), null, tint = lerp(c.textDim, c.accent, t), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            mode.title,
            style = MaterialTheme.typography.bodyMedium,
            color = lerp(c.textDim, c.text, 0.4f + 0.6f * t),
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        CheckBubble(t, size = 18.dp)
    }
}

/**
 * The two earbuds as the side switch. The chosen one steps forward: full size, a soft accent
 * glow beneath, and its stem's touch area lit, since that's where the gestures happen.
 */
@Composable
private fun BudPicker(side: Pod, onSelect: (Pod) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Bottom,
    ) {
        listOf(Pod.Left, Pod.Right).forEach { pod ->
            val selected = pod == side
            val t by animateFloatAsState(
                if (selected) 1f else 0f,
                spring(dampingRatio = 0.7f, stiffness = 380f),
                label = "bud-pick",
            )
            val c = Cadence.colors
            // No rectangular ripple: the earbud itself answers the touch by pressing in.
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val press by animateFloatAsState(if (pressed) 0.93f else 1f, spring(stiffness = 600f), label = "bud-press")
            Column(
                Modifier
                    .selectable(selected, interactionSource = source, indication = null, role = Role.Tab) {
                        if (!selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(pod)
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(contentAlignment = Alignment.BottomCenter) {
                    // Accent pool of light under the chosen bud: an oval that fades to nothing,
                    // so it has no edges.
                    val glow = c.accent
                    Canvas(Modifier.size(width = 120.dp, height = 40.dp)) {
                        val a = t
                        if (a > 0f) {
                            // A circular fade squashed into an oval, so it reaches zero at every edge.
                            val r = size.width / 2f
                            scale(scaleX = 1f, scaleY = size.height / size.width, pivot = center) {
                                drawCircle(
                                    Brush.radialGradient(
                                        listOf(glow.copy(alpha = 0.34f * a), glow.copy(alpha = 0.12f * a), glow.copy(alpha = 0f)),
                                        center = center,
                                        radius = r,
                                    ),
                                    radius = r,
                                    center = center,
                                )
                            }
                        }
                    }
                    BudArt(
                        right = pod == Pod.Right,
                        modifier = Modifier
                            .size(width = 76.dp, height = 122.dp)
                            .graphicsLayer {
                                val sc = (0.8f + 0.2f * t) * press
                                scaleX = sc; scaleY = sc
                                transformOrigin = TransformOrigin(0.5f, 1f)
                            },
                        stemGlow = t,
                        presence = 0.45f + 0.55f * t,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (pod == Pod.Left) "Left" else "Right",
                    style = MaterialTheme.typography.labelLarge,
                    color = lerp(c.textDim, c.text, t),
                )
            }
        }
    }
}
