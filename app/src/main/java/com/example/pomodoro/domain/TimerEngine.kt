package com.example.pomodoro.domain

import com.example.pomodoro.data.TimerSnapshot
import com.example.pomodoro.data.WorkLog
import com.example.pomodoro.model.SessionMode
import com.example.pomodoro.model.TimerState

/**
 * タイマーの状態遷移。Android に依存しない純粋関数だけを置き、時刻は必ず引数で受け取る。
 *
 * 残り時間は「満了予定時刻 − 現在」から毎回求める。tick の遅れや Doze で
 * 呼び出しが飛んでも誤差が溜まらない。[nowElapsed] は elapsedRealtime 基準なので、
 * 端末の時計を変更しても影響を受けない。
 */
object TimerEngine {

    fun start(state: TimerState, nowElapsed: Long): TimerState =
        if (state.isRunning) state
        else state.copy(
            isRunning = true,
            endAtElapsedMillis = nowElapsed + state.remainingSeconds * 1000L
        )

    /** 現在時刻に合わせて残り秒数を進める。実行中でなければ何もしない。 */
    fun tick(state: TimerState, nowElapsed: Long): TimerState {
        val end = state.endAtElapsedMillis ?: return state
        val remaining = secondsUntil(end, nowElapsed).coerceAtMost(state.totalSeconds)
        return if (remaining == state.remainingSeconds) state else state.copy(remainingSeconds = remaining)
    }

    fun pause(state: TimerState, nowElapsed: Long): TimerState =
        tick(state, nowElapsed).copy(isRunning = false, endAtElapsedMillis = null)

    fun reset(state: TimerState): TimerState =
        state.copy(remainingSeconds = state.totalSeconds, isRunning = false, endAtElapsedMillis = null)

    /** 表示中の秒が次に変わるまでのミリ秒。tick をこの間隔で行うと秒の切り替わりが揺れない。 */
    fun millisToNextTick(state: TimerState, nowElapsed: Long): Long {
        val left = (state.endAtElapsedMillis ?: return 1000L) - nowElapsed
        if (left <= 0) return 0L
        return ((left - 1) % 1000L) + 1
    }

    /** 満了後の次のセッション。自動開始の判断は呼び出し側で行う。 */
    fun next(state: TimerState): TimerState {
        val wasWork = state.isWorkMode
        val pomos = if (wasWork) state.pomodorosInCycle + 1 else state.pomodorosInCycle
        val takeLongBreak = wasWork && pomos >= state.longBreakInterval
        val minutes = when {
            !wasWork      -> state.preferredWorkDurationMinutes
            takeLongBreak -> state.preferredLongBreakDurationMinutes
            else          -> state.preferredBreakDurationMinutes
        }
        return state.copy(
            isRunning             = false,
            endAtElapsedMillis    = null,
            completedLaps         = state.completedLaps + if (wasWork) 1 else 0,
            totalWorkSecondsToday = state.totalWorkSecondsToday + if (wasWork) state.totalSeconds else 0L,
            isWorkMode            = !wasWork,
            isLongBreak           = takeLongBreak,
            totalSeconds          = minutes * 60L,
            remainingSeconds      = minutes * 60L,
            currentLap            = state.currentLap + if (wasWork) 0 else 1,
            pomodorosInCycle      = if (takeLongBreak) 0 else pomos
        )
    }

    /** 最後まで終えたセッションの記録。 */
    fun completedLog(state: TimerState, atMillis: Long): WorkLog =
        log(state, actualSeconds = state.totalSeconds, completed = true, atMillis = atMillis)

    /** 途中でやめたセッションの記録。1秒も進んでいなければ null。 */
    fun interruptedLog(state: TimerState, atMillis: Long): WorkLog? {
        val actual = state.totalSeconds - state.remainingSeconds
        return if (actual <= 0L) null else log(state, actual, completed = false, atMillis = atMillis)
    }

    private fun log(state: TimerState, actualSeconds: Long, completed: Boolean, atMillis: Long) = WorkLog(
        timestamp      = atMillis,
        sessionType    = state.mode.dbValue,
        plannedSeconds = state.totalSeconds,
        actualSeconds  = actualSeconds,
        completed      = completed,
        lapNumber      = state.currentLap,
        taskName       = if (state.isWorkMode) state.currentTaskName else null
    )

    /**
     * 作業時間の変更。未開始の作業モードを表示している間だけタイマーへ即時反映し、
     * 進行中・一時停止中・休憩中は次の作業から使う（進行中のセッションを壊さない）。
     */
    fun withWorkDuration(state: TimerState, minutes: Int): TimerState {
        val updated = state.copy(preferredWorkDurationMinutes = minutes)
        return if (state.isWorkMode && state.isUntouched) {
            updated.copy(totalSeconds = minutes * 60L, remainingSeconds = minutes * 60L)
        } else updated
    }

    sealed interface Restored {
        /** 停止中の状態に戻す。 */
        data class Idle(val state: TimerState) : Restored
        /** 実行中だった。残り時間を計算し直した状態から再開する。 */
        data class Resume(val state: TimerState) : Restored
        /**
         * プロセスが無い間に満了した。[onTime] が true なら満了直後
         * （アラームがプロセスを起こした場合）なので、通常の満了と同じく音を鳴らしてよい。
         */
        data class Expired(val state: TimerState, val endedAtMillis: Long, val onTime: Boolean) : Restored
    }

    fun restore(snapshot: TimerSnapshot, nowMillis: Long): Restored {
        val base = snapshot.state.copy(isRunning = false, isAlarmPlaying = false, endAtElapsedMillis = null)
        if (!snapshot.state.isRunning) return Restored.Idle(base)
        val left = snapshot.endAtMillis - nowMillis
        return if (left > 0) {
            Restored.Resume(base.copy(remainingSeconds = secondsUntil(snapshot.endAtMillis, nowMillis).coerceAtMost(base.totalSeconds)))
        } else {
            Restored.Expired(base.copy(remainingSeconds = 0L), snapshot.endAtMillis, onTime = -left <= ON_TIME_GRACE_MILLIS)
        }
    }

    private fun secondsUntil(end: Long, now: Long): Long = ((end - now + 999L) / 1000L).coerceAtLeast(0L)

    /** 正確なアラームでも数秒遅れることがあるため、その範囲は「時間どおり」とみなす。 */
    const val ON_TIME_GRACE_MILLIS = 60_000L
}
