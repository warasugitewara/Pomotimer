package com.example.pomodoro.discord

import com.example.pomodoro.model.TimerState
import org.json.JSONObject
import kotlin.math.abs

private const val SOURCE_ID = "pomotimer-android"
private const val SOURCE_NAME = "Pomotimer"
/** 実行中の終了予定時刻(end_ms)の揺れをこの範囲なら同一とみなし、送信内容を安定させる。 */
private const val END_TOLERANCE_MILLIS = 3_000L
/** 実行中 presence の有効期限(expires_at_ms)。画面オフで再送が止まっても end_ms + この値までは表示を保つ。 */
private const val EXPIRE_GRACE_MILLIS = 30_000L
/** details / state の上限。超えるとブリッジが 400 を返す。 */
private const val MAX_TEXT_LENGTH = 128

/**
 * PROTOCOL.md の kind="generic" presence の中身。
 *
 * 実行中は残り時間を文字列で送らず [endMillis]（終了予定時刻）を送る。Discord 側が
 * カウントダウンを描画するため、毎秒の tick では内容が変わらず再送も起きない。
 */
data class Presence(val details: String, val state: String, val endMillis: Long?) {

    fun toJson(): String = JSONObject().apply {
        put("kind", "generic")
        put("source_id", SOURCE_ID)
        put("source_name", SOURCE_NAME)
        endMillis?.let { put("expires_at_ms", it + EXPIRE_GRACE_MILLIS) }
        put("data", JSONObject().apply {
            put("details", details)
            put("state", state)
            put("activity_type", "playing")
            endMillis?.let { put("end_ms", it) }
        })
    }.toString()

    companion object {
        fun clearJson(): String = JSONObject().put("source_id", SOURCE_ID).toString()

        /** [previousEnd] は直前に送った [endMillis]。わずかな揺れなら同じ値を使い続ける。 */
        fun of(state: TimerState, nowMillis: Long, previousEnd: Long?): Presence {
            val cycle = "Cycle ${state.pomodorosInCycle}/${state.longBreakInterval}"
            val label = when {
                state.isAlarmPlaying -> "⏰ Time's up"
                state.isWorkMode     -> state.currentTaskName?.let { "🍅 $it" } ?: "🍅 Focusing"
                state.isLongBreak    -> "🌴 Long Break"
                else                 -> "☕ Short Break"
            }
            if (state.isRunning) {
                val candidate = nowMillis + state.remainingSeconds * 1000L
                val end = previousEnd?.takeIf { abs(candidate - it) <= END_TOLERANCE_MILLIS } ?: candidate
                return Presence(truncate(label), truncate(cycle), end)
            }
            val left = "${state.remainingSeconds / 60}m ${state.remainingSeconds % 60}s"
            val suffix = if (state.isAlarmPlaying) "" else " (Paused)"
            // 長いタスク名でも (Paused) が切り落とされないよう、ラベル側だけを縮める
            return Presence(
                details   = truncate(label, MAX_TEXT_LENGTH - suffix.length) + suffix,
                state     = truncate("Remaining: $left · $cycle"),
                endMillis = null
            )
        }

        /** [maxLength] 文字(UTF-16)以内に切り詰める。サロゲートペアの途中では切らない。 */
        internal fun truncate(text: String, maxLength: Int = MAX_TEXT_LENGTH): String {
            if (text.length <= maxLength) return text
            val end = if (text[maxLength - 1].isHighSurrogate()) maxLength - 1 else maxLength
            return text.substring(0, end)
        }
    }
}
