package com.example.pomodoro.model

/** 1セッションの種類。[dbValue] は作業ログに保存済みの文字列なので変えない。 */
enum class SessionMode(val dbValue: String) {
    WORK("WORK"),
    BREAK("BREAK"),
    LONG_BREAK("LONG_BREAK")
}

data class TimerState(
    val remainingSeconds: Long = 25 * 60L,
    val totalSeconds: Long = 25 * 60L,
    val isRunning: Boolean = false,
    val isWorkMode: Boolean = true,
    val isLongBreak: Boolean = false,
    val isAlarmPlaying: Boolean = false,
    val currentLap: Int = 1,
    val completedLaps: Int = 0,
    val pomodorosInCycle: Int = 0,
    val totalWorkSecondsToday: Long = 0L,
    val preferredWorkDurationMinutes: Int = 25,
    val preferredBreakDurationMinutes: Int = 5,
    val preferredLongBreakDurationMinutes: Int = 15,
    val longBreakInterval: Int = 4,
    val currentTaskName: String? = null,
    /**
     * 満了予定時刻（SystemClock.elapsedRealtime 基準のミリ秒）。実行中だけ非 null。
     * 秒単位の [remainingSeconds] より細かい進捗が要る UI（リング）はここから直接求める。
     */
    val endAtElapsedMillis: Long? = null
) {
    val mode: SessionMode
        get() = when {
            isWorkMode  -> SessionMode.WORK
            isLongBreak -> SessionMode.LONG_BREAK
            else        -> SessionMode.BREAK
        }

    /** まだ1秒も進めていない状態。 */
    val isUntouched: Boolean
        get() = !isRunning && remainingSeconds == totalSeconds
}
