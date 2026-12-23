package com.example.pomodoro.service

import android.app.AlarmManager
import android.content.Context
import androidx.core.content.getSystemService

/**
 * Doze 中は tick が止まるため、満了時刻ちょうどに [TimerService] を起こすアラームも必ず張る。
 * tick 側が先に処理していれば、届いたアラームは何もしない。
 */
class FinishAlarm(private val context: Context) {

    private val manager = context.getSystemService<AlarmManager>()!!
    private val intent get() = servicePendingIntent(context, TimerService.ACTION_ALARM_FIRED)

    fun schedule(endAtElapsedMillis: Long) {
        try {
            manager.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, endAtElapsedMillis, intent)
        } catch (_: SecurityException) {
            // Android 12/12L には USE_EXACT_ALARM が無い。多少ずれても鳴る方を選ぶ
            manager.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, endAtElapsedMillis, intent)
        }
    }

    fun cancel() = manager.cancel(intent)
}
