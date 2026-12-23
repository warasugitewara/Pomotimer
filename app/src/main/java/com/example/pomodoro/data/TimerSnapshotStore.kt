package com.example.pomodoro.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.pomodoro.model.TimerState
import kotlinx.coroutines.flow.first

/**
 * タイマー状態の保存用スナップショット。
 * [endAtMillis] は実行中セッションの満了予定時刻（epoch ミリ秒、停止中は 0）。
 * 端末を再起動しても使えるよう、ここだけは実時刻で持つ。
 */
data class TimerSnapshot(val state: TimerState, val endAtMillis: Long)

/**
 * タイマー状態を設定と同じ DataStore に保存する。プロセスがシステムに回収されても続きから戻せる。
 * キーの文字列は保存済みデータを読むためのものなので変えない。
 */
class TimerSnapshotStore(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.settingsDataStore)

    private object Keys {
        val TOTAL           = longPreferencesKey("timer_total_seconds")
        val REMAINING       = longPreferencesKey("timer_remaining_seconds")
        val RUNNING         = booleanPreferencesKey("timer_is_running")
        val IS_WORK         = booleanPreferencesKey("timer_is_work_mode")
        val IS_LONG_BREAK   = booleanPreferencesKey("timer_is_long_break")
        val LAP             = intPreferencesKey("timer_current_lap")
        val COMPLETED_LAPS  = intPreferencesKey("timer_completed_laps")
        val POMOS_IN_CYCLE  = intPreferencesKey("timer_pomos_in_cycle")
        val WORK_SECS_TODAY = longPreferencesKey("timer_work_seconds_today")
        val PREF_WORK       = intPreferencesKey("timer_pref_work_minutes")
        val PREF_BREAK      = intPreferencesKey("timer_pref_break_minutes")
        val PREF_LONG_BREAK = intPreferencesKey("timer_pref_long_break_minutes")
        val LB_INTERVAL     = intPreferencesKey("timer_long_break_interval")
        val TASK_NAME       = stringPreferencesKey("timer_task_name")
        val END_AT          = longPreferencesKey("timer_end_at_millis")

        /** v1.8.2 以前が実績の計算に使っていた値。前の版に戻しても壊れないよう書き続ける。 */
        val SESSION_START_REMAINING = longPreferencesKey("timer_session_start_remaining")

        val all = listOf(
            TOTAL, REMAINING, RUNNING, IS_WORK, IS_LONG_BREAK, LAP, COMPLETED_LAPS, POMOS_IN_CYCLE,
            WORK_SECS_TODAY, PREF_WORK, PREF_BREAK, PREF_LONG_BREAK, LB_INTERVAL, TASK_NAME, END_AT,
            SESSION_START_REMAINING
        )
    }

    suspend fun save(snapshot: TimerSnapshot) {
        val s = snapshot.state
        dataStore.write { p ->
            p[Keys.TOTAL]           = s.totalSeconds
            p[Keys.REMAINING]       = s.remainingSeconds
            p[Keys.RUNNING]         = s.isRunning
            p[Keys.IS_WORK]         = s.isWorkMode
            p[Keys.IS_LONG_BREAK]   = s.isLongBreak
            p[Keys.LAP]             = s.currentLap
            p[Keys.COMPLETED_LAPS]  = s.completedLaps
            p[Keys.POMOS_IN_CYCLE]  = s.pomodorosInCycle
            p[Keys.WORK_SECS_TODAY] = s.totalWorkSecondsToday
            p[Keys.PREF_WORK]       = s.preferredWorkDurationMinutes
            p[Keys.PREF_BREAK]      = s.preferredBreakDurationMinutes
            p[Keys.PREF_LONG_BREAK] = s.preferredLongBreakDurationMinutes
            p[Keys.LB_INTERVAL]     = s.longBreakInterval
            s.currentTaskName?.let { p[Keys.TASK_NAME] = it } ?: p.remove(Keys.TASK_NAME)
            p[Keys.END_AT]          = snapshot.endAtMillis
            p[Keys.SESSION_START_REMAINING] = s.totalSeconds
        }
    }

    /** 保存済みスナップショットを読む。一度も保存されていなければ null。 */
    suspend fun read(): TimerSnapshot? {
        val p = dataStore.data.first()
        val total = p[Keys.TOTAL] ?: return null
        val d = TimerState()
        return TimerSnapshot(
            state = TimerState(
                remainingSeconds  = p[Keys.REMAINING] ?: total,
                totalSeconds      = total,
                isRunning         = p[Keys.RUNNING] ?: false,
                isWorkMode        = p[Keys.IS_WORK] ?: true,
                isLongBreak       = p[Keys.IS_LONG_BREAK] ?: false,
                currentLap        = p[Keys.LAP] ?: d.currentLap,
                completedLaps     = p[Keys.COMPLETED_LAPS] ?: d.completedLaps,
                pomodorosInCycle  = p[Keys.POMOS_IN_CYCLE] ?: d.pomodorosInCycle,
                totalWorkSecondsToday = p[Keys.WORK_SECS_TODAY] ?: d.totalWorkSecondsToday,
                preferredWorkDurationMinutes      = p[Keys.PREF_WORK] ?: d.preferredWorkDurationMinutes,
                preferredBreakDurationMinutes     = p[Keys.PREF_BREAK] ?: d.preferredBreakDurationMinutes,
                preferredLongBreakDurationMinutes = p[Keys.PREF_LONG_BREAK] ?: d.preferredLongBreakDurationMinutes,
                longBreakInterval = p[Keys.LB_INTERVAL] ?: d.longBreakInterval,
                currentTaskName   = p[Keys.TASK_NAME]
            ),
            endAtMillis = p[Keys.END_AT] ?: 0L
        )
    }

    suspend fun clear() {
        dataStore.write { p -> Keys.all.forEach { p.remove(it) } }
    }
}
