package com.shayor.cadence.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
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
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.sp
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.shayor.cadence.ui.components.GlassBackdrop
import com.shayor.cadence.ui.components.drawLensBody
import com.shayor.cadence.ui.components.Lens
import com.shayor.cadence.ui.components.LiftSpring
import com.shayor.cadence.ui.components.liquidLens
import com.shayor.cadence.ui.components.liquidPick
import com.shayor.cadence.ui.components.rememberLiquidPicker
import com.shayor.cadence.ui.icons.Glyph
import com.shayor.cadence.ui.icons.GlyphIcon
import androidx.compose.ui.unit.Density
import com.shayor.cadence.ui.components.glass
import com.shayor.cadence.ui.components.glassChip
import com.shayor.cadence.ui.components.liquidPress
import androidx.compose.animation.core.animateFloat

private enum class Tab(val title: String, val glyph: Glyph) {
    Home("Home", Glyph.Home),
    Sound("Sound", Glyph.Sound),
    Controls("Controls", Glyph.Controls),
    Settings("Settings", Glyph.Settings),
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

    // The page is drawn into a layer of its own, so the tab bar can show it again, blurred, as
    // the frost behind its glass.
    val backdrop = rememberBackdrop()
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
                .drawWithContent {
                    backdrop.layer.record { this@drawWithContent.drawContent() }
                    drawLayer(backdrop.layer)
                },
        ) {
        GlassBackdrop(phase = tab.ordinal)
        Box(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = tab,
                // Content staggers in by itself (see reveal()), so the tab change is a quick fade. The
                // fade is applied to each draw (not fadeIn/fadeOut, which put both whole pages through
                // offscreen buffers for every frame of the change).
                transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
                label = "tab",
            ) { t ->
                val fade by transition.animateFloat(
                    transitionSpec = { if (targetState == EnterExitState.Visible) tween(180, delayMillis = 40) else tween(110) },
                    label = "tab-fade",
                ) { if (it == EnterExitState.Visible) 1f else 0f }
                CompositionLocalProvider(LocalReveal provides remember { RevealOrder() }) {
                // The status bar inset sits outside the scroll, so content stops below it. The page
                // is at least one screen tall, so an empty state can centre itself with weighted spacers.
                androidx.compose.foundation.layout.BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = fade
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                        }
                        .statusBarsPadding(),
                ) {
                val screen = maxHeight
                Column(
                    Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .verticalScroll(rememberScrollState())
                        .heightIn(min = screen)
                        .padding(horizontal = 20.dp)
                        .padding(top = 12.dp)
                        // Room for the floating tab bar, so the last card clears it.
                        .navigationBarsPadding()
                        .padding(bottom = NavBarHeight + 34.dp),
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
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = NavBarHeight + 24.dp),
                label = "notice",
            ) { n ->
                if (n != null) NoticeCard(n, onDismiss = vm::dismissNotice) else Box(Modifier)
            }
        }
        }
        BottomFrost(backdrop, Modifier.align(Alignment.BottomCenter))
        CadenceNavBar(tab, onSelect = { tab = it }, backdrop = backdrop, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

/**
 * The page's bottom edge, frosted, as iOS does under its tab bar: content passing behind and below
 * the bar is blurred and veiled instead of running sharp underneath it. It begins at the bar's top
 * edge, so nothing above the bar is touched. On Android 12+
 * it's the page layer again, blurred and faded in by a gradient mask; before that, a soft veil.
 * It only draws, so taps still reach the page through it.
 */
@Composable
private fun BottomFrost(backdrop: Backdrop, modifier: Modifier = Modifier) {
    val c = Cadence.colors
    val frosted = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.fillMaxWidth().onGloballyPositioned { origin = it.positionInRoot() }) {
        if (frosted) {
            // Starts at the bar's top edge (nothing above it), firming up by the bar's middle.
            val fade = remember { Brush.verticalGradient(0f to Color.Transparent, 0.35f to Color.Black, 1f to Color.Black) }
            Box(Modifier.matchParentSize().frost(backdrop, 14.dp, { origin }, fade))
        }
        // A veil of the background over it, deepening toward the bottom.
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to c.background.copy(alpha = 0f),
                        0.4f to c.background.copy(alpha = if (frosted) 0.35f else 0.7f),
                        1f to c.background.copy(alpha = if (frosted) 0.6f else 0.92f),
                    ),
                ),
        )
        Column {
            Spacer(Modifier.height(NavBarHeight + 12.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}

/** Frost is rendered at 1/[FrostScale] resolution: after a blur this wide it looks the same, at a sixteenth of the pixels. */
private const val FrostScale = 4f

/**
 * The page behind ([backdrop], as last drawn), blurred by [radius] and drawn in this element's
 * place, whose top-left is at [origin] on screen: glass frost. [fade], if given, masks it (opaque
 * where the brush is). It takes one small offscreen pass, and redraws only when the page does.
 */
@Composable
private fun Modifier.frost(backdrop: Backdrop, radius: androidx.compose.ui.unit.Dp, origin: () -> Offset, fade: Brush? = null): Modifier {
    val layer = rememberGraphicsLayer()
    val blurPx = with(LocalDensity.current) { radius.toPx() } / FrostScale
    val blur = remember(blurPx) { BlurEffect(blurPx, blurPx, TileMode.Clamp) }
    return drawBehind {
        val small = androidx.compose.ui.unit.IntSize(
            kotlin.math.ceil(size.width / FrostScale).toInt().coerceAtLeast(1),
            kotlin.math.ceil(size.height / FrostScale).toInt().coerceAtLeast(1),
        )
        layer.renderEffect = blur
        layer.clip = true
        val shift = backdrop.origin - origin()
        layer.record(small) {
            scale(1f / FrostScale, 1f / FrostScale, pivot = Offset.Zero) {
                translate(shift.x, shift.y) { drawLayer(backdrop.layer) }
            }
            if (fade != null) drawRect(fade, blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
        }
        scale(FrostScale, FrostScale, pivot = Offset.Zero) { drawLayer(layer) }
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
    // Centred in the space under the title: equal flexible space above and below.
    Spacer(Modifier.weight(1f))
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
    Spacer(Modifier.weight(1f))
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

/**
 * The current device as the page's large title, with its state beside a small light (lit when
 * connected, breathing while it connects), and a glass button to switch devices. Tapping the name
 * switches too.
 */
@Composable
fun DeviceHeader(device: AudioDevice?, status: String, onClick: () -> Unit) {
    val c = Cadence.colors
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier
            .reveal()
            .fillMaxWidth()
            .padding(start = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClickLabel = "Switch device", onClick = onClick),
        ) {
            Text(
                device?.name ?: "No device",
                style = MaterialTheme.typography.displaySmall,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusLight(device?.link)
                Spacer(Modifier.width(8.dp))
                AnimatedContent(
                    targetState = status,
                    transitionSpec = { (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 3 }) togetherWith fadeOut(tween(140)) },
                    label = "status",
                ) { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.textDim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        Spacer(Modifier.width(12.dp))
        // A glass capsule: the device's icon and a chevron side by side, on one centre line.
        Row(
            Modifier
                .liquidPress(source, to = 1.08f)
                .height(44.dp)
                .glassChip(CircleShape)
                .clickable(source, indication = androidx.compose.foundation.LocalIndication.current, role = Role.Button, onClickLabel = "Switch device", onClick = onClick)
                .padding(start = 13.dp, end = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(device?.let { kindIcon(it.kind) } ?: Icons.Rounded.Earbuds, null, tint = c.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.KeyboardArrowDown, null, tint = c.textDim, modifier = Modifier.size(18.dp))
        }
    }
}

/** A small light for the link: green and steady when connected, breathing while it connects, grey otherwise. */
@Composable
private fun StatusLight(link: LinkState?) {
    val c = Cadence.colors
    val color = when (link) {
        LinkState.Connected -> Color(0xFF4FC27E)
        LinkState.Connecting, LinkState.Disconnecting -> Color(0xFFE0A84F)
        else -> c.textDim.copy(alpha = 0.6f)
    }
    val busy = link == LinkState.Connecting || link == LinkState.Disconnecting
    val breath = if (busy) {
        androidx.compose.animation.core.rememberInfiniteTransition(label = "light").animateFloat(
            0.3f, 1f,
            androidx.compose.animation.core.infiniteRepeatable(tween(900), androidx.compose.animation.core.RepeatMode.Reverse),
            label = "light-t",
        )
    } else null
    Box(
        Modifier.size(14.dp).drawBehind {
            val b = breath?.value ?: 1f
            if (link == LinkState.Connected || busy) {
                drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.45f * b), Color.Transparent)), size.minDimension / 2f)
            }
            drawCircle(color, 3.5.dp.toPx())
        },
    )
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
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 38.dp, topEnd = 38.dp),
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

private val NavBarHeight = 64.dp

/** The page as last drawn, and where it sits on screen, for glass that floats above it. */
private class Backdrop(val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

@Composable
private fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

/**
 * The floating tab bar, after iOS: a capsule of frosted glass (the page behind shows through
 * blurred, on Android 12+) with the chosen tab marked by a lens of liquid glass. Choosing another tab,
 * the lens glides over, stretching on the way; pressed, it lifts into clear glass that magnifies the
 * icon beneath; and it can be dragged along the bar, ticking past each tab, to drop on one. Each tab's
 * icon does its own small move when it's chosen. All of it is drawn from Animatables read in the
 * draw phase: a change costs a redraw per frame and nothing at rest.
 */
@Composable
private fun CadenceNavBar(current: Tab, onSelect: (Tab) -> Unit, backdrop: Backdrop, modifier: Modifier = Modifier) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val tabs = Tab.entries
    val index = tabs.indexOf(current)
    val picker = rememberLiquidPicker(index)
    val lift by animateFloatAsState(if (picker.held) 1f else 0f, LiftSpring, label = "tab-lift")
    val shape = RoundedCornerShape(NavBarHeight / 2)
    val frosted = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    val tint = if (frosted) c.glassFloat.copy(alpha = if (c.dark) 0.66f else 0.7f) else c.glassFloat
    val lensTint = if (c.dark) Color.White.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.92f)
    val inset = 5.dp
    var barOrigin by remember { mutableStateOf(Offset.Zero) }

    fun Density.lens(size: Size): Lens {
        val pad = inset.toPx()
        val slot = (size.width - 2 * pad) / tabs.size
        val stretch = picker.stretch.coerceAtMost(1.5f)
        val raised = maxOf(lift, (stretch * 2f).coerceAtMost(1f) * 0.75f)
        val h = size.height - 2 * pad
        return Lens(
            center = Offset(pad + slot * (picker.middle + 0.5f), size.height / 2f),
            half = Size(slot / 2f + picker.stretch * slot / 2f + 3.dp.toPx() * raised, h / 2f * (1f - 0.12f * stretch.coerceAtMost(1f)) + 1.5.dp.toPx() * raised),
            lift = raised,
        )
    }

    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(NavBarHeight)
                .shadow(16.dp, shape, clip = false, ambientColor = c.shadow, spotColor = c.shadow)
                .clip(shape)
                .onGloballyPositioned { barOrigin = it.positionInRoot() },
        ) {
            // The page, drawn again in the bar's place and blurred: the frost.
            if (frosted) Box(Modifier.matchParentSize().frost(backdrop, 30.dp, { barOrigin }))
            val density = LocalDensity.current
            Row(
                Modifier
                    .fillMaxSize()
                    .liquidPick(
                        picker, tabs.size,
                        current = { index },
                        slotAt = { x, w -> with(density) { (x - inset.toPx()) / ((w - 2 * inset.toPx()) / tabs.size) - 0.5f } },
                        onTick = { haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) },
                        onPick = { i -> haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onSelect(tabs[i]) },
                    )
                    .liquidLens(c) { lens(it) }
                    .glass(shape, fill = tint)
                    // Light themes: a fine dark hairline, so the bar never melts into a white card.
                    .then(if (c.dark) Modifier else Modifier.border(1.dp, Color.Black.copy(alpha = 0.06f), shape))
                    .drawBehind { drawLensBody(lens(size), lensTint, c, clear = 0.10f) }
                    .padding(horizontal = inset),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { t ->
                    val selected = t == current
                    val on by animateFloatAsState(if (selected) 1f else 0f, tween(240), label = "tab-on")
                    val source = remember { MutableInteractionSource() }
                    val pressed by source.collectIsPressedAsState()
                    val press by animateFloatAsState(if (pressed) 0.92f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "tab-press")
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(selected, interactionSource = source, indication = null, role = Role.Tab) {
                                if (!selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelect(t)
                            }
                            .graphicsLayer {
                                scaleX = press
                                scaleY = press
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        GlyphIcon(t.glyph, selected, lerp(c.textDim, c.accent, on), size = 24.dp)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            t.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = androidx.compose.ui.text.font.FontWeight(if (selected) 650 else 500),
                                letterSpacing = 0.2.sp,
                            ),
                            color = lerp(c.textDim, c.text, on),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
