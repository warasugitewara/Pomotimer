package com.example.pomodoro.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import com.example.pomodoro.MainActivity
import com.example.pomodoro.R
import com.example.pomodoro.domain.formatClock
import com.example.pomodoro.model.SessionMode
import com.example.pomodoro.model.TimerState

/** 通知チャンネルと、進行中・終了の2種類の通知。 */
class TimerNotifications(private val context: Context) {

    private val manager = context.getSystemService<NotificationManager>()!!

    fun createChannels() {
        val progress = NotificationChannel(CHANNEL_TIMER, "タイマー進行", NotificationManager.IMPORTANCE_LOW).apply {
            description = "タイマーの残り時間を表示します"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        val alert = NotificationChannel(CHANNEL_ALERT, "タイマー終了通知", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "作業・休憩の終了を通知します"
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            enableVibration(true)
        }
        manager.createNotificationChannels(listOf(progress, alert))
    }

    fun showTimer(state: TimerState) = manager.notify(ID_TIMER, timer(state))

    /** [silent] はずっと前に終わっていた分の後追い通知。音を鳴らさない。 */
    fun showFinished(finished: SessionMode, next: SessionMode, silent: Boolean = false) =
        manager.notify(ID_ALERT, alert(finished, next, silent))

    fun cancelFinished() = manager.cancel(ID_ALERT)

    fun timer(state: TimerState): Notification {
        val time = formatClock(state.remainingSeconds)
        val mode = when (state.mode) {
            SessionMode.WORK       -> "🍅 作業中"
            SessionMode.LONG_BREAK -> "🌙 長休憩中"
            SessionMode.BREAK      -> "☕ 休憩中"
        }
        val total = state.totalSeconds.coerceAtLeast(1L)
        val progress = ((total - state.remainingSeconds) * 100 / total).toInt()
        val laps = "ラップ ${state.currentLap}  ／  完了 ${state.completedLaps} ポモドーロ"

        return NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$mode  $time")
            .setContentText(laps)
            .setProgress(100, progress, false)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$time\n$laps").setBigContentTitle(mode))
            .addAction(
                if (state.isRunning) action(android.R.drawable.ic_media_pause, "一時停止", TimerService.ACTION_PAUSE)
                else action(android.R.drawable.ic_media_play, "スタート", TimerService.ACTION_START)
            )
            .addAction(action(android.R.drawable.ic_delete, "停止", TimerService.ACTION_STOP))
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openApp())
            .build()
    }

    private fun alert(finished: SessionMode, next: SessionMode, silent: Boolean): Notification {
        val title = when {
            finished != SessionMode.WORK   -> "休憩終了！作業を再開しましょう 🍅"
            next == SessionMode.LONG_BREAK -> "お疲れ様！長休憩の時間です 🌙"
            else                           -> "作業時間終了！休憩しましょう ☕"
        }
        return NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText("タップして確認")
            .setAutoCancel(false)
            .setSilent(silent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openApp())
            .addAction(action(android.R.drawable.ic_delete, "アラームを停止", TimerService.ACTION_STOP_ALARM))
            .build()
    }

    private fun action(icon: Int, title: String, action: String) =
        NotificationCompat.Action(icon, title, servicePendingIntent(context, action))

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    companion object {
        const val CHANNEL_TIMER = "timer_progress"
        const val CHANNEL_ALERT = "timer_alert"
        const val ID_TIMER = 1
        const val ID_ALERT = 2
    }
}

/** [TimerService] の操作を行う PendingIntent。 */
internal fun servicePendingIntent(context: Context, action: String): PendingIntent =
    PendingIntent.getService(
        context, action.hashCode(), TimerService.intent(context, action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
