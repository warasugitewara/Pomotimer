package com.example.pomodoro.ui.worklog

import com.example.pomodoro.domain.WorkLogStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartAxisTest {
    @Test
    fun `目盛りはきりのよい整数で最大値を覆う`() {
        assertEquals(listOf(0, 1), axisTicks(0))
        assertEquals(listOf(0, 1), axisTicks(1))
        assertEquals(listOf(0, 1, 2, 3), axisTicks(3))
        assertEquals(listOf(0, 2, 4, 6), axisTicks(5))
        assertEquals(listOf(0, 5, 10, 15), axisTicks(12))
        for (max in 0..2000) {
            val ticks = axisTicks(max)
            assertTrue("$max: $ticks", ticks.last() >= max && ticks.size in 2..5)
        }
    }

    @Test
    fun `間引いたラベルは右端を内側へ寄せても重ならない`() {
        val gap = 6f
        for (count in listOf(7, 30)) for (plotWidth in 150..1400 step 25) for (label in 10..120 step 10) {
            val slot = plotWidth / count.toFloat()
            val step = labelStep(slot, label.toFloat(), gap)
            val lefts = (0 until count step step).map { index ->
                (plotWidth - (index + 0.5f) * slot - label / 2f).coerceAtMost(plotWidth - label.toFloat())
            }
            for ((right, left) in lefts.zipWithNext()) {
                assertTrue("count=$count width=$plotWidth label=$label", left + label + gap <= right + 0.01f)
            }
        }
    }

    @Test
    fun `幅に余裕があれば全部のラベルを出す`() {
        assertEquals(1, labelStep(slotWidth = 40f, labelWidth = 30f, gap = 6f))
        assertEquals(1, labelStep(slotWidth = 0f, labelWidth = 30f, gap = 6f))
    }

    @Test
    fun `読み上げの要約`() {
        val bars = listOf(WorkLogStats.Bar("a", "12/23", 2), WorkLogStats.Bar("b", "12/24", 5))
        assertEquals("12/23から12/24のポモドーロ数の棒グラフ。合計7、最多は12/24の5", chartDescription(bars))
        assertEquals("まだデータがありません", chartDescription(emptyList()))
    }
}
