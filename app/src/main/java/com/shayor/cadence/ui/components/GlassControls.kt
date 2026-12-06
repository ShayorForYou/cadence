package com.shayor.cadence.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shayor.cadence.ui.theme.Cadence
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Cadence's own controls, in place of the platform defaults: a toggle, a capsule slider, a
 * hairline, a spinner, a text field and a dialog. Each draws itself with a few shapes and animates
 * only when its value changes (the spinner runs only while it's on screen).
 */

/**
 * The on/off switch: a glass track that fills with the accent and a thumb that springs across,
 * stretching a little on the way. Purely visual; the row around it handles the tap.
 */
@Composable
fun GlassToggle(checked: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = Cadence.colors
    val t by animateFloatAsState(if (checked) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 520f), label = "toggle")
    val off = c.text.copy(alpha = if (c.dark) 0.16f else 0.12f)
    val on = c.accent
    val rim = c.rim
    val thumb = if (c.dark) Color(0xFFF4F6F5) else Color.White
    Canvas(modifier.size(width = 50.dp, height = 30.dp).graphicsLayer { alpha = if (enabled) 1f else 0.45f }) {
        val r = size.height / 2f
        val p = t.coerceIn(0f, 1f)
        drawRoundRect(lerp(off, on, p), cornerRadius = CornerRadius(r))
        drawRoundRect(rim, cornerRadius = CornerRadius(r), style = Stroke(1.dp.toPx()))
        val pad = 3.dp.toPx()
        val d = size.height - pad * 2
        // The thumb stretches while it travels, then settles round at either end.
        val stretch = 1f + 0.22f * (1f - abs(p - 0.5f) * 2f)
        val w = d * stretch
        val x = pad + (size.width - pad * 2 - w) * p
        drawRoundRect(Color.Black.copy(alpha = 0.18f), Offset(x, pad + 1.dp.toPx()), Size(w, d), CornerRadius(d / 2f))
        drawRoundRect(thumb, Offset(x, pad), Size(w, d), CornerRadius(d / 2f))
    }
}

/** A fine separator line, in the theme's hairline colour. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    val color = Cadence.colors.hairline
    Box(modifier.fillMaxWidth().height(1.dp).drawBehind { drawRect(color) })
}

/** A thin turning arc for "working on it". It animates only while it's on screen. */
@Composable
fun Spinner(modifier: Modifier = Modifier, size: Dp = 20.dp, color: Color = Cadence.colors.accent) {
    val turn = rememberInfiniteTransition(label = "spin").animateFloat(
        0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "spin-t",
    )
    val track = color.copy(alpha = 0.18f)
    Canvas(modifier.size(size)) {
        val stroke = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round)
        val inset = stroke.width / 2f
        val box = Size(this.size.width - inset * 2, this.size.height - inset * 2)
        drawArc(track, 0f, 360f, false, Offset(inset, inset), box, style = stroke)
        drawArc(color, turn.value, 100f, false, Offset(inset, inset), box, style = stroke)
    }
}

/**
 * A capsule slider with no thumb: the fill is the value. It swells while held and follows the
 * finger; a tap jumps to the spot.
 */
@Composable
fun CapsuleSlider(value: Int, max: Int, onChange: (Int) -> Unit, label: String, modifier: Modifier = Modifier) {
    val c = Cadence.colors
    val top = max.coerceAtLeast(1)
    var held by remember { mutableStateOf(false) }
    val height by animateDpAsState(if (held) 14.dp else 8.dp, spring(dampingRatio = 0.55f, stiffness = 500f), label = "slider-h")
    val fraction by animateFloatAsState(value.coerceIn(0, top) / top.toFloat(), spring(stiffness = 700f), label = "slider-f")
    var widthPx by remember { mutableFloatStateOf(1f) }
    val set = { x: Float -> onChange((x / widthPx * top).roundToInt().coerceIn(0, top)) }
    val fill = c.accent
    val track = c.text.copy(alpha = 0.12f)
    Box(
        modifier
            .height(30.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(top) {
                detectTapGestures(onPress = {
                    held = true
                    set(it.x)
                    tryAwaitRelease()
                    held = false
                })
            }
            .pointerInput(top) {
                detectHorizontalDragGestures(
                    onDragStart = { held = true; set(it.x) },
                    onDragEnd = { held = false },
                    onDragCancel = { held = false },
                ) { change, _ -> set(change.position.x) }
            }
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..top.toFloat(), steps = (top - 1).coerceAtLeast(0))
                setProgress { v -> onChange(v.roundToInt().coerceIn(0, top)); true }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .clip(CircleShape)
                .background(track)
                .drawBehind {
                    drawRoundRect(fill, size = Size(size.width * fraction, size.height), cornerRadius = CornerRadius(size.height / 2f))
                },
        )
    }
}

/** A single-line text field on a glass well, with the accent cursor and a soft accent rim. */
@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    onDone: () -> Unit = {},
) {
    val c = Cadence.colors
    val shape = RoundedCornerShape(16.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
        cursorBrush = SolidColor(c.accent),
        keyboardOptions = KeyboardOptions(capitalization = capitalization, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.well)
            .border(1.dp, c.accent.copy(alpha = 0.5f), shape),
        decorationBox = { inner ->
            Box(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.textDim)
                inner()
            }
        },
    )
}

/**
 * A dialog on a glass card: title, content, and actions on the right. It scales and fades in
 * gently when it opens.
 */
@Composable
fun GlassDialog(
    title: String,
    onDismiss: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Cadence.colors
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val enter = remember { Animatable(0f) }
        LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 380f)) }
        Box(Modifier.fillMaxWidth().padding(horizontal = 28.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = enter.value
                        alpha = p.coerceIn(0f, 1f)
                        val s = 0.92f + 0.08f * p
                        scaleX = s
                        scaleY = s
                    }
                    .glass(RoundedCornerShape(30.dp), fill = c.surface, elevation = 24.dp)
                    .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 16.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = c.text)
                Spacer(Modifier.height(10.dp))
                content()
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                    actions()
                }
            }
        }
    }
}

/** A dialog action: the main one is a filled accent pill, the others quiet text pills. */
@Composable
fun DialogAction(text: String, onClick: () -> Unit, primary: Boolean = false, enabled: Boolean = true) {
    val c = Cadence.colors
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .pressScale(source)
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .then(if (primary) Modifier.accentFill(CircleShape) else Modifier)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (primary) c.onAccent else c.textDim)
    }
}

/**
 * An indeterminate progress line: a soft band of the accent gliding along a hairline track. It
 * animates only while it's on screen.
 */
@Composable
fun SweepBar(modifier: Modifier = Modifier) {
    val c = Cadence.colors
    val t = rememberInfiniteTransition(label = "sweep").animateFloat(
        -0.35f, 1f, infiniteRepeatable(tween(1_300, easing = LinearEasing)), label = "sweep-t",
    )
    val track = c.text.copy(alpha = 0.10f)
    val band = c.accent
    Canvas(modifier.height(4.dp)) {
        val r = CornerRadius(size.height / 2f)
        drawRoundRect(track, cornerRadius = r)
        val w = size.width * 0.35f
        val x = t.value * size.width
        val left = x.coerceAtLeast(0f)
        val right = (x + w).coerceAtMost(size.width)
        if (right > left) drawRoundRect(band, Offset(left, 0f), Size(right - left, size.height), r)
    }
}
