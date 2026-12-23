package com.example.pomodoro.ui.worklog

import com.example.pomodoro.domain.WorkLogStats
import kotlin.math.ceil

private const val MAX_INTERVALS = 4

/**
 * グラフの目盛りと横軸ラベル。棒もラベルも**右端（最新）から**数える。
 * 7日 ↔ 30日で同じ日の棒が同じ番号のまま残り、本数の差は左端の出入りだけで済む。
 */
internal data class ChartAxis(val ticks: List<Int>, val labels: List<String>) {
    val max: Int get() = ticks.last()
    val count: Int get() = labels.size

    companion object {
        val Empty = ChartAxis(listOf(0, 1), emptyList())

        fun of(bars: List<WorkLogStats.Bar>) = ChartAxis(
            ticks = axisTicks(bars.maxOfOrNull { it.pomodoros } ?: 0),
            labels = bars.asReversed().map { it.label }
        )
    }
}

/** 0 から [max] 以上までの整数目盛り。間隔は 1・2・5 とその10倍ずつで、最低でも 0..1 になる。 */
internal fun axisTicks(max: Int): List<Int> {
    val top = max.coerceAtLeast(1)
    val step = generateSequence(1) { it * 10 }
        .flatMap { sequenceOf(it, it * 2, it * 5) }
        .first { ceil(top.toDouble() / it) <= MAX_INTERVALS }
    return (0..ceil(top.toDouble() / step).toInt()).map { it * step }
}

/**
 * 何本おきにラベルを出せば重ならないか（1 なら全部）。
 * 右端のラベルは枠からはみ出さないよう内側へ寄せるので、その隣との間隔も見る。
 */
internal fun labelStep(slotWidth: Float, labelWidth: Float, gap: Float): Int {
    if (slotWidth <= 0f) return 1
    val between = (labelWidth + gap) / slotWidth
    val besideLast = if (labelWidth > slotWidth) (labelWidth * 1.5f + gap) / slotWidth - 0.5f else 0f
    return ceil(maxOf(between, besideLast)).toInt().coerceAtLeast(1)
}

/** 読み上げ用の要約。 */
internal fun chartDescription(bars: List<WorkLogStats.Bar>): String {
    val best = bars.maxByOrNull { it.pomodoros }?.takeIf { it.pomodoros > 0 } ?: return "まだデータがありません"
    return "${bars.first().label}から${bars.last().label}のポモドーロ数の棒グラフ。" +
        "合計${bars.sumOf { it.pomodoros }}、最多は${best.label}の${best.pomodoros}"
}
