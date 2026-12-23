package com.example.pomodoro.domain

import com.example.pomodoro.data.DailyStat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** 作業ログ画面の集計。DB の日付は "yyyy-MM-dd"（端末のローカル日付）。 */
object WorkLogStats {

    data class PeriodTotals(val today: Int, val week: Int, val month: Int)

    /** 棒グラフの1本。[key] は並べ替えや切り替えのアニメーションで同じ棒を対応付けるために使う。 */
    data class Bar(val key: String, val label: String, val pomodoros: Int)

    private val shortDate = DateTimeFormatter.ofPattern("M/d")
    private val longDate = DateTimeFormatter.ofPattern("yyyy年M月d日(E)", Locale.JAPAN)

    /** 今日・直近7日・直近30日の完了数。[stats] には直近30日分を渡す。 */
    fun periodTotals(stats: List<DailyStat>, today: LocalDate): PeriodTotals {
        val byDate = stats.toDateMap()
        fun lastDays(n: Int) = (0L until n).sumOf { byDate[today.minusDays(it)]?.pomodoros ?: 0 }
        return PeriodTotals(today = lastDays(1), week = lastDays(7), month = lastDays(30))
    }

    /** 直近 [days] 日を古い順に。記録のない日も0本として含める。 */
    fun dailyBars(stats: List<DailyStat>, days: Int, today: LocalDate): List<Bar> {
        val byDate = stats.toDateMap()
        return (days - 1 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            Bar(date.toString(), shortDate.format(date), byDate[date]?.pomodoros ?: 0)
        }
    }

    /** 直近 [days] 日を月〜日の曜日ごとに合算する。 */
    fun weekdayBars(stats: List<DailyStat>, days: Int, today: LocalDate): List<Bar> {
        val from = today.minusDays(days - 1L)
        val totals = stats.toDateMap()
            .filterKeys { it in from..today }
            .entries.groupBy({ it.key.dayOfWeek }, { it.value.pomodoros })
        return DayOfWeek.entries.map { day ->
            Bar(day.name, day.getDisplayName(TextStyle.SHORT, Locale.JAPAN), totals[day]?.sum() ?: 0)
        }
    }

    /** 今日（まだ記録が無ければ昨日）から遡って連続で記録した日数。 */
    fun streak(dates: Collection<String>, today: LocalDate): Int {
        val recorded = dates.toHashSet()
        val start = if (today.toString() in recorded) today else today.minusDays(1)
        return generateSequence(start) { it.minusDays(1) }.takeWhile { it.toString() in recorded }.count()
    }

    /** [selected] の前後にある、記録のある日。 */
    fun adjacentDates(selected: String, available: Collection<String>): Pair<String?, String?> =
        available.filter { it < selected }.maxOrNull() to available.filter { it > selected }.minOrNull()

    /** "2026年12月24日(木)"。日付として読めない値はそのまま返す。 */
    fun displayDate(dateKey: String): String = parse(dateKey)?.let(longDate::format) ?: dateKey

    /** "1h 5m"。1時間未満は "25m"。 */
    fun duration(seconds: Long): String {
        val minutes = seconds / 60
        return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
    }

    private fun List<DailyStat>.toDateMap(): Map<LocalDate, DailyStat> =
        mapNotNull { stat -> parse(stat.date)?.let { it to stat } }.toMap()

    private fun parse(dateKey: String): LocalDate? = runCatching { LocalDate.parse(dateKey) }.getOrNull()
}
