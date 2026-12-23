package com.example.pomodoro.ui.worklog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.pomodoro.data.TaskStat
import com.example.pomodoro.data.WorkLog
import com.example.pomodoro.data.WorkLogDao
import com.example.pomodoro.domain.WorkLogStats
import com.example.pomodoro.ui.appViewModelFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** 作業ログ画面からの操作。 */
interface WorkLogActions {
    fun selectDate(date: String)
    fun setRange(days: Int)
    fun setGroupByWeekday(enabled: Boolean)
    fun deleteLog(id: Long)
    fun deleteDay(date: String)
    fun deleteAll()
}

/** 累計・期間別の数字とタスク別の内訳。 */
data class WorkLogSummary(
    val periods: WorkLogStats.PeriodTotals = WorkLogStats.PeriodTotals(0, 0, 0),
    val totalPomodoros: Int = 0,
    val totalWorkSeconds: Long = 0,
    val longestFocusSeconds: Long = 0,
    val streak: Int = 0,
    val tasks: List<TaskStat> = emptyList()
)

data class WorkLogChart(
    val rangeDays: Int = 7,
    val groupByWeekday: Boolean = false,
    val bars: List<WorkLogStats.Bar> = emptyList()
)

/** 選んだ1日の記録。[previousDate] / [nextDate] は記録のある隣の日。 */
data class WorkLogDay(
    val date: String,
    val logs: List<WorkLog> = emptyList(),
    val previousDate: String? = null,
    val nextDate: String? = null,
    val hasAnyLogs: Boolean = false
)

data class WorkLogUiState(
    val summary: WorkLogSummary = WorkLogSummary(),
    val chart: WorkLogChart = WorkLogChart(),
    val day: WorkLogDay
)

@OptIn(ExperimentalCoroutinesApi::class)
class WorkLogViewModel(
    private val dao: WorkLogDao,
    today: Flow<LocalDate> = currentDate()
) : ViewModel(), WorkLogActions {

    private val today = today.distinctUntilChanged()
        .shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    /** null は「今日」。日付が変わっても今日を指し続ける。 */
    private val selectedDate = MutableStateFlow<String?>(null)
    private val rangeDays = MutableStateFlow(7)
    private val groupByWeekday = MutableStateFlow(false)

    private val last30Days = this.today.flatMapLatest { date ->
        val since = date.minusDays(MAX_RANGE_DAYS - 1L).atStartOfDay(ZoneId.systemDefault())
        dao.getDailyStatsSince(since.toInstant().toEpochMilli()).map { date to it }
    }.shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private val totals = combine(
        dao.getTotalPomodoros(), dao.getTotalWorkSeconds(), dao.getLongestFocusSeconds(), dao.getTaskStats()
    ) { pomodoros, seconds, longest, tasks ->
        WorkLogSummary(
            totalPomodoros = pomodoros, totalWorkSeconds = seconds, longestFocusSeconds = longest, tasks = tasks
        )
    }

    private val summary = combine(totals, last30Days, dao.getPomodoroDates()) { totals, (date, stats), dates ->
        totals.copy(
            periods = WorkLogStats.periodTotals(stats, date),
            streak = WorkLogStats.streak(dates, date)
        )
    }

    private val chart = combine(last30Days, rangeDays, groupByWeekday) { (date, stats), days, weekday ->
        WorkLogChart(
            rangeDays = days,
            groupByWeekday = weekday,
            bars = if (weekday) WorkLogStats.weekdayBars(stats, days, date) else WorkLogStats.dailyBars(stats, days, date)
        )
    }

    private val day = combine(this.today, selectedDate) { date, selected -> selected ?: date.toString() }
        .distinctUntilChanged()
        .flatMapLatest { date ->
            combine(dao.getLogsForDate(date), dao.getDistinctDates()) { logs, dates ->
                val (previous, next) = WorkLogStats.adjacentDates(date, dates)
                WorkLogDay(date, logs, previous, next, hasAnyLogs = dates.isNotEmpty())
            }
        }

    /** 最初の読み込みが終わるまで null。 */
    val state: StateFlow<WorkLogUiState?> = combine(summary, chart, day, ::WorkLogUiState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    override fun selectDate(date: String) {
        selectedDate.value = date.takeIf { it != LocalDate.now().toString() }
    }
    override fun setRange(days: Int) { rangeDays.value = days }
    override fun setGroupByWeekday(enabled: Boolean) { groupByWeekday.value = enabled }
    override fun deleteLog(id: Long) { viewModelScope.launch { dao.deleteById(id) } }
    override fun deleteDay(date: String) { viewModelScope.launch { dao.deleteForDate(date) } }
    override fun deleteAll() { viewModelScope.launch { dao.deleteAll() } }

    companion object {
        private const val MAX_RANGE_DAYS = 30

        val Factory: ViewModelProvider.Factory = appViewModelFactory {
            WorkLogViewModel(it.container.database.workLogDao())
        }

        /** 今日の日付。0時をまたぐと新しい日付を流す。 */
        private fun currentDate(): Flow<LocalDate> = flow {
            while (true) {
                val now = LocalDateTime.now()
                emit(now.toLocalDate())
                delay(Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMillis() + 1)
            }
        }
    }
}
