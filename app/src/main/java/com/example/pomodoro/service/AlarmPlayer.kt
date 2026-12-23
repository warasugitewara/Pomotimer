package com.example.pomodoro.service

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.getSystemService

/** セッション終了時のアラーム音と振動。 */
class AlarmPlayer(private val context: Context) {

    private var player: MediaPlayer? = null

    /**
     * 既定のアラーム音を1回鳴らす。鳴り終えたら [onComplete] を呼ぶ（[stop] した場合は呼ばない）。
     * 再生できなければ通知音で代用して false を返す。
     */
    fun play(onComplete: () -> Unit): Boolean {
        stop()
        val next = MediaPlayer()
        return try {
            next.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            next.setDataSource(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
            next.setOnCompletionListener {
                stop()
                onComplete()
            }
            next.prepare()
            next.start()
            player = next
            true
        } catch (_: Exception) {
            next.release()
            playNotificationSound()
            false
        }
    }

    private fun playNotificationSound() {
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            RingtoneManager.getRingtone(context, uri)?.play()
        } catch (_: Exception) {
            // 音が出せない端末でも、終了の通知と振動は続ける
        }
    }

    fun stop() {
        // release() は再生中でも安全に止めて解放する
        player?.release()
        player = null
    }

    fun vibrate() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService<VibratorManager>()?.defaultVibrator
        } else {
            context.getSystemService<Vibrator>()
        }
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 150, 400, 150, 700), -1))
    }
}
