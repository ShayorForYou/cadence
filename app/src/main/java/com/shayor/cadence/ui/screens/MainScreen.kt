package com.shayor.cadence.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import com.shayor.cadence.ui.components.drawLens
import com.shayor.cadence.ui.components.glass
import com.shayor.cadence.ui.components.glassChip

private enum class Tab(val title: String, val icon: ImageVector) {
    Home("Home", Icons.Rounded.Home),
    Sound("Sound", Icons.Rounded.GraphicEq),
    Controls("Controls", Icons.Rounded.TouchApp),
    Settings("Settings", Icons.Rounded.Settings),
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
        GlassBackdrop()
        Box(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = tab,
                // Content staggers in by itself (see reveal()), so the tab change is a quick fade.
                transitionSpec = { fadeIn(tween(180, delayMillis = 40)) togetherWith fadeOut(tween(110)) },
                label = "tab",
            ) { t ->
                CompositionLocalProvider(LocalReveal provides remember { RevealOrder() }) {
                // The status bar inset sits outside the scroll, so content stops below it. The page
                // is at least one screen tall, so an empty state can centre itself with weighted spacers.
                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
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
        CadenceNavBar(tab, onSelect = { tab = it }, backdrop = backdrop, modifier = Modifier.align(Alignment.BottomCenter))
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

/** Name of the current device; tap to switch. */
@Composable
fun DeviceHeader(device: AudioDevice?, status: String, onClick: () -> Unit) {
    val c = Cadence.colors
    Row(
        Modifier
            .reveal()
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).glassChip(), contentAlignment = Alignment.Center) {
            Icon(device?.let { kindIcon(it.kind) } ?: Icons.Rounded.Earbuds, null, tint = c.accent, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    device?.name ?: "No device",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Rounded.KeyboardArrowDown, "Switch device", tint = c.textDim, modifier = Modifier.size(22.dp))
            }
            AnimatedContent(
                targetState = status,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(140)) },
                label = "status",
            ) { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.textDim) }
        }
    }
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
        shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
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
 * The floating tab bar: a capsule of frosted glass, lit from behind. The page behind it shows
 * through blurred (a live blur needs Android 12; older phones get the same capsule in solid
 * glass), under a thin tint and a light rim. Every tab keeps its icon and name.
 *
 * The chosen tab has no container. A pool of accent light glows up through the frost beneath it,
 * brightest in a small soft core on the bar's lower edge, like a lamp under the glass. Moving to
 * another tab, the light travels there: its leading edge goes first, the tail follows, so the
 * glow smears across the bar and gathers again, and the light blooms once as it
 * lands. A tab dips under the finger. All of the motion is drawn from three Animatables read in
 * the draw phase: a change costs a redraw per frame for about half a second and nothing at rest.
 */
@Composable
private fun CadenceNavBar(current: Tab, onSelect: (Tab) -> Unit, backdrop: Backdrop, modifier: Modifier = Modifier) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val tabs = Tab.entries
    val index = tabs.indexOf(current)
    val lead = remember { Animatable(index.toFloat()) }
    val tail = remember { Animatable(index.toFloat()) }
    val bloom = remember { Animatable(0f) }
    LaunchedEffect(index) {
        if (lead.targetValue == index.toFloat() && tail.targetValue == index.toFloat()) return@LaunchedEffect
        launch { lead.animateTo(index.toFloat(), spring(dampingRatio = 0.82f, stiffness = 480f)) }
        launch { tail.animateTo(index.toFloat(), spring(dampingRatio = 0.9f, stiffness = 190f)) }
        launch {
            delay(140)
            bloom.snapTo(1f)
            bloom.animateTo(0f, tween(700, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
        }
    }
    val shape = RoundedCornerShape(NavBarHeight / 2)
    val frosted = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    val tint = if (frosted) c.glassFloat.copy(alpha = if (c.dark) 0.62f else 0.66f) else c.glassFloat
    val glowCore = c.accent.copy(alpha = if (c.dark) 0.24f else 0.18f)
    val glowEdge = c.accent.copy(alpha = if (c.dark) 0.07f else 0.06f)
    val lamp = (if (c.dark) lerp(c.accent, Color.White, 0.35f) else c.accent).copy(alpha = if (c.dark) 0.36f else 0.30f)
    var barOrigin by remember { mutableStateOf(Offset.Zero) }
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
                .shadow(14.dp, shape, clip = false, ambientColor = c.shadow, spotColor = c.shadow)
                .clip(shape)
                .onGloballyPositioned { barOrigin = it.positionInRoot() },
        ) {
            if (frosted) {
                val radius = with(LocalDensity.current) { 26.dp.toPx() }
                val blur = remember(radius) { BlurEffect(radius, radius, TileMode.Clamp) }
                // The page, drawn again in the bar's place and blurred: the frost.
                Box(
                    Modifier
                        .matchParentSize()
                        .graphicsLayer { renderEffect = blur; clip = true }
                        .drawBehind {
                            val shift = backdrop.origin - barOrigin
                            translate(shift.x, shift.y) { drawLayer(backdrop.layer) }
                        },
                )
            }
            Row(
                Modifier
                    .fillMaxSize()
                    .glass(shape, fill = tint)
                    // Light themes: a fine dark hairline, so the bar never melts into a white card.
                    .then(if (c.dark) Modifier else Modifier.border(1.dp, Color.Black.copy(alpha = 0.06f), shape))
                    .drawBehind {
                        val inset = 6.dp.toPx()
                        val slot = (size.width - inset * 2) / tabs.size
                        fun cx(p: Float) = inset + slot * (p + 0.5f)
                        val a = cx(minOf(lead.value, tail.value))
                        val b = cx(maxOf(lead.value, tail.value))
                        val mid = (a + b) / 2f
                        val span = b - a
                        val lift = bloom.value
                        // The pool of light: an ellipse rising from the bar's lower edge, wider
                        // while the light is spread between two tabs, brighter for a beat on landing.
                        val ry = size.height * (1.05f + 0.12f * lift)
                        val rx = slot * 0.66f + span / 2f
                        val source = Offset(mid, size.height * 1.04f)
                        withTransform({ scale(rx / ry, 1f, source) }) {
                            drawCircle(
                                Brush.radialGradient(
                                    0f to glowCore,
                                    0.45f to glowEdge,
                                    1f to Color.Transparent,
                                    center = source,
                                    radius = ry,
                                ),
                                ry, source,
                                alpha = ((1f + 0.3f * lift) * (1f - 0.25f * (span / slot).coerceIn(0f, 1f))).coerceIn(0f, 1f),
                            )
                        }
                        // The lamp itself: a small bright core on the lower edge, soft all round,
                        // so the light has a source without any hard shape.
                        val coreY = 12.dp.toPx() * (1f + 0.2f * lift)
                        val coreX = 26.dp.toPx() + span / 2f
                        val edge = Offset(mid, size.height)
                        withTransform({ scale(coreX / coreY, 1f, edge) }) {
                            drawCircle(
                                Brush.radialGradient(
                                    0f to lamp,
                                    0.5f to lamp.copy(alpha = lamp.alpha * 0.3f),
                                    1f to Color.Transparent,
                                    center = edge,
                                    radius = coreY,
                                ),
                                coreY, edge,
                            )
                        }
                    }
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { t ->
                    val selected = t == current
                    val on by animateFloatAsState(if (selected) 1f else 0f, tween(240), label = "tab-on")
                    val source = remember { MutableInteractionSource() }
                    val pressed by source.collectIsPressedAsState()
                    val press by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.6f, stiffness = 600f), label = "tab-press")
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(selected, interactionSource = source, indication = null, role = Role.Tab) {
                                if (!selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSelect(t)
                            }
                            .graphicsLayer {
                                // Dips under the finger; the chosen tab stands a touch taller.
                                val scale = press * (0.96f + 0.04f * on)
                                scaleX = scale
                                scaleY = scale
                            }
                            // A little room for the light's source on the lower edge.
                            .padding(bottom = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        // Icon and name sit close together, centred in the bar.
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(t.icon, null, tint = lerp(c.textDim, c.accent, on), modifier = Modifier.size(22.dp))
                        Spacer(Modifier.height(1.dp))
                        Text(
                            t.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = androidx.compose.ui.text.font.FontWeight(if (selected) 600 else 500),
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
