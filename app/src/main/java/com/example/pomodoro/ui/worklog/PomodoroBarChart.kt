package com.example.pomodoro.ui.worklog

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pomodoro.domain.WorkLogStats
import com.example.pomodoro.ui.theme.JetBrainsMono
import com.example.pomodoro.ui.theme.PomotimerTheme

private val AxisTextStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = 10.sp)
private val ValueTextStyle = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp, fontWeight = FontWeight.Bold)

/** ポモドーロ数の縦棒グラフ。棒をタップすると、その上に値を出す。 */
@Composable
internal fun PomodoroBarChart(
    bars: List<WorkLogStats.Bar>,
    state: BarChartState,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(state, bars) { state.show(bars) }

    val measurer = rememberTextMeasurer(cacheSize = 64)
    val density = LocalDensity.current
    // 桁数が変わっても描画領域が横にずれないよう、最低2桁分は空けておく
    val widestTick = state.axis.max.toString().padStart(2, '0')
    val plotLeft = remember(measurer, density, widestTick) {
        measurer.measure(widestTick, AxisTextStyle).size.width + with(density) { 8.dp.toPx() }
    }

    val currentBars by rememberUpdatedState(bars)
    var selectedKey by remember { mutableStateOf<String?>(null) }
    val valueAlpha = remember { Animatable(0f) }
    val valueSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    LaunchedEffect(selectedKey) {
        valueAlpha.snapTo(0f)
        valueAlpha.animateTo(1f, valueSpec)
    }

    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    Canvas(
        contentDescription = chartDescription(bars),
        modifier = modifier.pointerInput(state, plotLeft) {
            detectTapGestures { tap ->
                val slotPx = (size.width - plotLeft) * state.slotWidth
                val slot = if (tap.x < plotLeft || slotPx <= 0f) -1 else ((size.width - tap.x) / slotPx).toInt()
                val key = currentBars.getOrNull(currentBars.lastIndex - slot)?.key
                selectedKey = key.takeIf { it != selectedKey }
                if (selectedKey != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
        }
    ) {
        val textHeight = measurer.measure("0", AxisTextStyle).size.height
        // 上の余白は、最も高い棒の値表示とバネの行き過ぎのため
        val plot = Plot(left = plotLeft, top = textHeight + 6.dp.toPx(), bottom = size.height - textHeight - 6.dp.toPx())
        if (plot.bottom <= plot.top || size.width <= plot.left) return@Canvas

        state.crossfade({ it.ticks }) { ticks, alpha ->
            drawTicks(ticks, state, plot, measurer, colors.onSurfaceVariant, colors.outlineVariant, alpha)
        }
        state.crossfade({ it.labels }) { labels, alpha ->
            drawLabels(labels, state, plot, measurer, colors.onSurfaceVariant, alpha)
        }
        drawBars(state, plot, colors.primary)

        val selected = bars.indexOfFirst { it.key == selectedKey }
        if (selected >= 0) {
            drawValue(
                bars[selected], bars.lastIndex - selected, state, plot, measurer,
                textColor = colors.inverseOnSurface, background = colors.inverseSurface, alpha = valueAlpha.value
            )
        }
    }
}

private class Plot(val left: Float, val top: Float, val bottom: Float) {
    val height get() = bottom - top
}

private fun DrawScope.slotPx(state: BarChartState, plot: Plot) = (size.width - plot.left) * state.slotWidth

/** 変わった方だけを、古いものを消してから新しいものを出す。重なって読めなくなる時間を作らない。 */
private inline fun <T> BarChartState.crossfade(part: (ChartAxis) -> T, draw: (T, alpha: Float) -> Unit) {
    val current = part(axis)
    val previous = previousAxis?.let(part)
    if (previous == null || previous == current) return draw(current, 1f)
    val progress = axisProgress.coerceIn(0f, 1f)
    if (progress < 0.5f) draw(previous, 1f - progress * 2) else draw(current, progress * 2 - 1f)
}

private fun DrawScope.drawTicks(
    ticks: List<Int>,
    state: BarChartState,
    plot: Plot,
    measurer: TextMeasurer,
    textColor: Color,
    lineColor: Color,
    alpha: Float
) {
    ticks.forEach { tick ->
        val y = plot.bottom - plot.height * tick / state.scaleMax
        if (y < plot.top - 1f) return@forEach
        drawLine(lineColor, Offset(plot.left, y), Offset(size.width, y), strokeWidth = 1.dp.toPx(), alpha = alpha)
        val text = measurer.measure(tick.toString(), AxisTextStyle)
        drawText(
            text, textColor, Offset(plot.left - 8.dp.toPx() - text.size.width, y - text.size.height / 2f), alpha = alpha
        )
    }
}

private fun DrawScope.drawLabels(
    labels: List<String>,
    state: BarChartState,
    plot: Plot,
    measurer: TextMeasurer,
    color: Color,
    alpha: Float
) {
    // 間引き方は動いている途中の幅ではなく行き先の幅で決める。途中でラベルがちらつかない
    val longest = labels.maxByOrNull { it.length } ?: return
    val step = labelStep(
        slotWidth = (size.width - plot.left) / labels.size,
        labelWidth = measurer.measure(longest, AxisTextStyle).size.width.toFloat(),
        gap = 6.dp.toPx()
    )
    val slotPx = slotPx(state, plot)
    for (slot in labels.indices step step) {
        val center = size.width - (slot + 0.5f) * slotPx
        if (center < plot.left) break
        val text = measurer.measure(labels[slot], AxisTextStyle)
        val x = (center - text.size.width / 2f).coerceAtMost(size.width - text.size.width)
        drawText(text, color, Offset(x, size.height - text.size.height), alpha = alpha)
    }
}

private fun DrawScope.drawBars(state: BarChartState, plot: Plot, color: Color) {
    val slotPx = slotPx(state, plot)
    val barWidth = (slotPx * 0.62f).coerceAtMost(28.dp.toPx())
    val radius = (barWidth / 2f).coerceAtMost(6.dp.toPx())
    clipRect(left = plot.left, top = 0f, right = size.width, bottom = plot.bottom) {
        for (slot in 0 until state.slotCount) {
            val center = size.width - (slot + 0.5f) * slotPx
            if (center + barWidth / 2f < plot.left) break
            val height = plot.height * state.height(slot)
            if (height <= 0f) continue
            // 下の角丸は基線の下へはみ出させ、切り落として上だけを丸く見せる
            drawRoundRect(
                color = color,
                topLeft = Offset(center - barWidth / 2f, plot.bottom - height),
                size = Size(barWidth, height + radius),
                cornerRadius = CornerRadius(radius)
            )
        }
    }
}

private fun DrawScope.drawValue(
    bar: WorkLogStats.Bar,
    slot: Int,
    state: BarChartState,
    plot: Plot,
    measurer: TextMeasurer,
    textColor: Color,
    background: Color,
    alpha: Float
) {
    val center = size.width - (slot + 0.5f) * slotPx(state, plot)
    if (center < plot.left) return
    // 30日表示では間引かれてラベルの無い棒が多いので、日付も添える
    val text = measurer.measure("${bar.label} ${bar.pomodoros}", ValueTextStyle)
    val padding = 4.dp.toPx()
    val box = Size(text.size.width + padding * 2, text.size.height.toFloat())
    // 隣の高い棒に重なっても読めるよう、地の色を敷く
    val topLeft = Offset(
        x = (center - box.width / 2f).coerceAtMost(size.width - box.width).coerceAtLeast(plot.left),
        y = (plot.bottom - plot.height * state.height(slot) - box.height - 2.dp.toPx()).coerceAtLeast(0f)
    )
    drawRoundRect(background, topLeft, box, CornerRadius(padding), alpha = alpha)
    drawText(text, textColor, topLeft + Offset(padding, 0f), alpha = alpha)
}

@Preview(showBackground = true)
@Composable
private fun PomodoroBarChartPreview() = PomotimerTheme {
    val bars = List(30) { WorkLogStats.Bar("$it", "12/${it + 1}", it * 7 % 9) }
    PomodoroBarChart(bars, rememberBarChartState(), Modifier.fillMaxWidth().height(200.dp))
}
