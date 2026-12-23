package com.example.pomodoro.domain

import com.example.pomodoro.data.DailyStat
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WorkLogStatsTest {
    private val today = LocalDate.of(2026, 12, 24) // 木曜日

    private fun stat(daysAgo: Long, pomodoros: Int) =
        DailyStat(today.minusDays(daysAgo).toString(), pomodoros, pomodoros * 1500L)

    private fun dates(vararg daysAgo: Long) = daysAgo.map { today.minusDays(it).toString() }

    @Test
    fun `連続日数は今日から途切れるまで数える`() {
        assertEquals(3, WorkLogStats.streak(dates(0, 1, 2, 4), today))
    }

    @Test
    fun `今日の記録がまだ無くても昨日までの連続は切れない`() {
        assertEquals(2, WorkLogStats.streak(dates(1, 2), today))
    }

    @Test
    fun `昨日も今日も無ければ連続は0`() {
        assertEquals(0, WorkLogStats.streak(dates(2, 3), today))
        assertEquals(0, WorkLogStats.streak(emptyList(), today))
    }

    @Test
    fun `前後の日は記録のある最も近い日`() {
        val available = listOf("2026-12-24", "2026-12-20", "2026-12-10", "2026-11-30")
        assertEquals("2026-12-10" to "2026-12-24", WorkLogStats.adjacentDates("2026-12-20", available))
        assertEquals("2026-12-20" to null, WorkLogStats.adjacentDates("2026-12-24", available))
        assertEquals(null to "2026-12-10", WorkLogStats.adjacentDates("2026-11-30", available))
    }

    @Test
    fun `記録の無い日を選んでいても次の日は最新ではなく直後の日`() {
        val available = listOf("2026-12-24", "2026-12-20", "2026-12-10")
        assertEquals("2026-12-10" to "2026-12-20", WorkLogStats.adjacentDates("2026-12-15", available))
        assertEquals(null to null, WorkLogStats.adjacentDates("2026-12-15", emptyList()))
    }

    @Test
    fun `日別の棒は古い順で記録の無い日も0として並ぶ`() {
        val bars = WorkLogStats.dailyBars(listOf(stat(0, 4), stat(2, 1), stat(9, 7)), days = 7, today = today)
        assertEquals(listOf("12/18", "12/19", "12/20", "12/21", "12/22", "12/23", "12/24"), bars.map { it.label })
        assertEquals(listOf(0, 0, 0, 0, 1, 0, 4), bars.map { it.pomodoros })
        assertEquals("2026-12-24", bars.last().key)
    }

    @Test
    fun `曜日別は範囲内の同じ曜日を月曜始まりで合算する`() {
        val stats = listOf(stat(0, 2), stat(7, 3), stat(3, 1), stat(30, 100))
        val bars = WorkLogStats.weekdayBars(stats, days = 30, today = today)
        assertEquals(listOf("月", "火", "水", "木", "金", "土", "日"), bars.map { it.label })
        assertEquals(listOf(1, 0, 0, 5, 0, 0, 0), bars.map { it.pomodoros })
        assertEquals(2, WorkLogStats.weekdayBars(stats, days = 7, today = today)[3].pomodoros)
    }

    @Test
    fun `今週は直近7日で今月は直近30日`() {
        val stats = listOf(stat(0, 1), stat(6, 10), stat(7, 100), stat(29, 1000), stat(30, 10000))
        assertEquals(WorkLogStats.PeriodTotals(today = 1, week = 11, month = 1111), WorkLogStats.periodTotals(stats, today))
    }

    @Test
    fun `時間は1時間未満なら分だけ`() {
        assertEquals("0m", WorkLogStats.duration(59))
        assertEquals("59m", WorkLogStats.duration(3599))
        assertEquals("1h 0m", WorkLogStats.duration(3600))
        assertEquals("26h 5m", WorkLogStats.duration(26 * 3600L + 300))
    }

    @Test
    fun `日付の表示`() {
        assertEquals("2026年12月24日(木)", WorkLogStats.displayDate("2026-12-24"))
        assertEquals("壊れた値", WorkLogStats.displayDate("壊れた値"))
    }
}
