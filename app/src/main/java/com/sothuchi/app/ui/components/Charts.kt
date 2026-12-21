package com.sothuchi.app.ui.components

import com.sothuchi.app.ui.MASKED
import com.sothuchi.app.ui.LocalHideAmounts
import com.sothuchi.app.ui.money
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sothuchi.app.domain.formatCompact
import com.sothuchi.app.ui.LocalVi

/** Ring chart. [slices] are (color, share); shares need not sum to 1. Shows [center] in the hole. */
@Composable
fun DonutChart(
    slices: List<Pair<Color, Float>>,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    thickness: Dp = 26.dp,
    center: @Composable () -> Unit = {},
) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val progress = remember { Animatable(0f) }
    LaunchedEffect(slices) { progress.snapTo(0f); progress.animateTo(1f, tween(650)) }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = thickness.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            val total = slices.sumOf { it.second.toDouble() }.toFloat()
            if (total <= 0f) return@Canvas
            val gap = if (slices.size > 1) 1.6f else 0f
            var start = -90f
            for ((color, v) in slices) {
                val sweep = v / total * 360f * progress.value
                if (sweep > gap) drawArc(color, start + gap / 2, sweep - gap, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                start += sweep
            }
        }
        center()
    }
}

/**
 * One bar per day; [highlight] (0-based) marks today. Tap a bar, or slide across the chart, to read that day's amount.
 * Labels on days 1, 5, 10, ... sit under their own bar.
 */
@Composable
fun DailyBars(values: LongArray, color: Color, modifier: Modifier = Modifier, highlight: Int = -1) {
    val vi = LocalVi.current
    val cur = com.sothuchi.app.ui.LocalCurrency.current
    val dec = com.sothuchi.app.domain.fractionDigits(cur)
    val haptic = LocalHapticFeedback.current
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val muted = MaterialTheme.colorScheme.surfaceVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val progress = remember { Animatable(0f) }
    var picked by remember(values.contentHashCode()) { mutableIntStateOf(-1) }
    LaunchedEffect(values.contentHashCode()) { progress.snapTo(0f); progress.animateTo(1f, tween(600)) }
    val n = values.size
    fun pick(x: Float, width: Int) {
        val i = (x / width * n).toInt().coerceIn(0, n - 1)
        if (i != picked) { picked = i; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }
    Column(modifier) {
        AnimatedContent(picked, transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(90)) }, label = "day") { i ->
            Text(
                if (i in values.indices) com.sothuchi.app.l10n.L10n.pick("Day ", "Ngày ") + (i + 1) + ": " + money(values[i])
                else if (LocalHideAmounts.current) MASKED else formatCompact(values.maxOrNull() ?: 0L, vi, dec),
                fontSize = if (i >= 0) 13.sp else 11.sp, fontWeight = if (i >= 0) FontWeight.SemiBold else null,
                color = if (i >= 0) MaterialTheme.colorScheme.onSurface else labelColor,
            )
        }
        Canvas(
            Modifier.fillMaxWidth().height(120.dp)
                .pointerInput(n) { detectTapGestures { pick(it.x, size.width) } }
                .pointerInput(n) { detectHorizontalDragGestures { change, _ -> pick(change.position.x, size.width) } },
        ) {
            val slot = size.width / n
            val barW = (slot * 0.62f).coerceAtLeast(2f)
            values.forEachIndexed { i, v ->
                val x = i * slot + (slot - barW) / 2
                val focus = if (picked >= 0) picked else highlight
                if (v == 0L) {
                    drawRoundRect(if (i == picked) color else muted, Offset(x, size.height - 3.dp.toPx()), Size(barW, 3.dp.toPx()), CornerRadius(2f))
                } else {
                    val h = (v.toFloat() / max * size.height * progress.value).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(
                        if (i == focus || focus < 0) color else color.copy(alpha = 0.45f),
                        Offset(x, size.height - h), Size(barW, h), CornerRadius(barW / 2.5f),
                    )
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            val slot = maxWidth / n
            for (d in listOf(1, 5, 10, 15, 20, 25, n).distinct()) {
                if (d > n) continue
                Text(
                    "$d", fontSize = 10.sp, color = labelColor, textAlign = TextAlign.Center, maxLines = 1,
                    modifier = Modifier.offset(x = slot * (d - 0.5f) - 10.dp).width(20.dp),
                )
            }
        }
    }
}
