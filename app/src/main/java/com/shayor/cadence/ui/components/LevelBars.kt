package com.shayor.cadence.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.shayor.cadence.ui.theme.Cadence
import kotlin.math.roundToInt

/**
 * A stepped level as a row of rising bars, lit up to [level] (from [min] to [max]). Tap a bar or
 * drag across them to set it, with a tick per step. The lit bars glide to a new level; each bar's
 * fill is a small float animation read only while drawing, so nothing runs once it settles.
 */
@Composable
fun LevelBars(level: Int, min: Int, max: Int, onChange: (Int) -> Unit, label: String, modifier: Modifier = Modifier) {
    val c = Cadence.colors
    val haptics = LocalHapticFeedback.current
    val count = (max - min + 1).coerceAtLeast(1)
    val lit = level - min
    val current by rememberUpdatedState(level)
    val fills = List(count) { i ->
        animateFloatAsState(if (i <= lit) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 500f), label = "bar-$i")
    }
    val on = c.accent
    val off = c.well
    fun pick(x: Float, width: Float) {
        val i = ((x / width) * count).toInt().coerceIn(0, count - 1)
        val next = min + i
        if (next != current) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onChange(next)
        }
    }
    Canvas(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .pointerInput(count, min) { detectTapGestures { pick(it.x, size.width.toFloat()) } }
            .pointerInput(count, min) { detectHorizontalDragGestures { change, _ -> pick(change.position.x, size.width.toFloat()) } }
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(level.toFloat(), min.toFloat()..max.toFloat(), steps = (count - 2).coerceAtLeast(0))
                setProgress { v -> onChange(v.roundToInt().coerceIn(min, max)); true }
            },
    ) {
        val gap = 5.dp.toPx()
        val w = (size.width - gap * (count - 1)) / count
        for (i in 0 until count) {
            val h = size.height * (0.32f + 0.68f * i / (count - 1).coerceAtLeast(1))
            val left = i * (w + gap)
            val top = size.height - h
            val r = CornerRadius(w.coerceAtMost(8.dp.toPx()) / 2f)
            drawRoundRect(off, Offset(left, top), Size(w, h), r)
            val f = fills[i].value
            if (f > 0f) drawRoundRect(on, Offset(left, top), Size(w, h), r, alpha = f)
        }
    }
}
