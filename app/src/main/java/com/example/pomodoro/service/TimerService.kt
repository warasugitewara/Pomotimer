package com.example.pomodoro.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.example.pomodoro.MainActivity
import com.example.pomodoro.R
import com.example.pomodoro.data.AppDatabase
import com.example.pomodoro.data.SettingsRepository
import com.example.pomodoro.data.WorkLog
import com.example.pomodoro.model.TimerState
import androidx.glance.appwidget.updateAll
import com.example.pomodoro.ui.widget.PomotimerWidget
import com.example.pomodoro.util.DiscordRpcReporter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class TimerService : LifecycleService() {

    companion object {
        const val ACTION_START              = "com.example.pomodoro.START"
        const val ACTION_PAUSE              = "com.example.pomodoro.PAUSE"
        const val ACTION_STOP               = "com.example.pomodoro.STOP"
        const val ACTION_RESET              = "com.example.pomodoro.RESET"
        const val ACTION_STOP_ALARM         = "com.example.pomodoro.STOP_ALARM"
        const val ACTION_SET_WORK           = "com.example.pomodoro.SET_WORK"
        const val ACTION_SET_BREAK          = "com.example.pomodoro.SET_BREAK"
        const val ACTION_SET_LONG_BREAK     = "com.example.pomodoro.SET_LONG_BREAK"
        const val ACTION_SET_LB_INTERVAL    = "com.example.pomodoro.SET_LB_INTERVAL"
        const val ACTION_SET_TASK_NAME      = "com.example.pomodoro.SET_TASK_NAME"
        const val ACTION_ALARM_FIRED        = "com.example.pomodoro.ALARM_FIRED"

        const val CHANNEL_TIMER  = "timer_progress"
        const val CHANNEL_ALERT  = "timer_alert"
        const val NOTIF_ID_TIMER = 1
        const val NOTIF_ID_ALERT = 2

        private val _uiState = MutableStateFlow(TimerState())
        val uiState: StateFlow<TimerState> = _uiState.asStateFlow()

        fun startTimer(ctx: Context)       = androidx.core.content.ContextCompat.startForegroundService(ctx, svc(ctx, ACTION_START))
        fun pauseTimer(ctx: Context)       = ctx.startService(svc(ctx, ACTION_PAUSE))
        fun stopService(ctx: Context)      = ctx.startService(svc(ctx, ACTION_STOP))
        fun resetTimer(ctx: Context)       = ctx.startService(svc(ctx, ACTION_RESET))
        fun stopAlarm(ctx: Context)        = ctx.startService(svc(ctx, ACTION_STOP_ALARM))
        fun setWorkDuration(ctx: Context, minutes: Int) =
            ctx.startService(svc(ctx, ACTION_SET_WORK).putExtra("minutes", minutes))
        fun setBreakDuration(ctx: Context, minutes: Int) =
            ctx.startService(svc(ctx, ACTION_SET_BREAK).putExtra("minutes", minutes))
        fun setLongBreakDuration(ctx: Context, minutes: Int) =
            ctx.startService(svc(ctx, ACTION_SET_LONG_BREAK).putExtra("minutes", minutes))
        fun setLongBreakInterval(ctx: Context, count: Int) =
            ctx.startService(svc(ctx, ACTION_SET_LB_INTERVAL).putExtra("count", count))
        fun setTaskName(ctx: Context, taskName: String?) =
            ctx.startService(svc(ctx, ACTION_SET_TASK_NAME).putExtra("taskName", taskName))

        private fun svc(ctx: Context, action: String) =
            Intent(ctx, TimerService::class.java).apply { this.action = action }
    }

    private lateinit var notifManager: NotificationManager
    private lateinit var alarmManager: AlarmManager
    private lateinit var settings: SettingsRepository
    private lateinit var db: AppDatabase
    private var timerJob: Job? = null
    private var lastTickTime = 0L
    private var sessionStartTime = 0L
    private var sessionStartRemaining = 0L
    private var alarmPlayer: MediaPlayer? = null

    override fun onCreate() {
        super.onCreate()
        notifManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
        settings = SettingsRepository(this)
        db = AppDatabase.getInstance(this)
        createNotificationChannels()
        restorePersistedState()
        lifecycleScope.launch { rpcKeepaliveLoop() }
    }

    /**
     * タイマー状態はプロセスのメモリ上にしか存在しないため、バックグラウンドで
     * プロセスが回収されると（別アプリ閲覧中など）タイマーが初期状態に戻ってしまう。
     * 節目ごとに保存したスナップショットから復元することでこれを防ぐ。
     * 実行中だった場合は満了予定時刻から残り時間を再計算して継続、
     * 停止中に満了していた場合はログ記録と次モードへの遷移だけを行う。
     */
    private fun restorePersistedState() {
        // プロセスが生きたままのサービス再生成では companion の状態が残っているため何もしない
        if (_uiState.value != TimerState()) return
        // onStartCommand のアクションが復元前の状態に作用しないよう同期的に読む（小さなファイル1つ）
        val snap = runBlocking { settings.readTimerSnapshot() } ?: return
        sessionStartRemaining = snap.sessionStartRemaining
        if (snap.state.isRunning) {
            val remaining = (snap.endAtMillis - System.currentTimeMillis()) / 1000
            if (remaining >= 1) {
                _uiState.value = snap.state.copy(isRunning = false, remainingSeconds = remaining)
                startTimer()
                // startTimer は再開時点を開始点にするため、ログ実績が欠けないよう元の開始点へ戻す
                sessionStartRemaining = snap.sessionStartRemaining
                persistState()
            } else {
                _uiState.value = snap.state.copy(isRunning = false, remainingSeconds = 0)
                onTimerFinished(fromRestore = true)
            }
        } else {
            _uiState.value = snap.state
        }
    }

    /** 現在状態を保存する。実行中は満了予定時刻も保存し、復元時に経過を再計算できるようにする。 */
    private fun persistState() {
        val s = _uiState.value.copy(isAlarmPlaying = false)
        val endAt = if (s.isRunning) System.currentTimeMillis() + s.remainingSeconds * 1000L else 0L
        val startRemaining = sessionStartRemaining
        lifecycleScope.launch { settings.saveTimerSnapshot(s, endAt, startRemaining) }
    }

    /**
     * 一時停止中はタイマー tick が止まり presence 送信も止まるため、ブリッジ側の
     * TTL(既定 30 秒)で Discord 表示が消えてしまう。セッションが生きている間は
     * 20 秒ごとに再送して TTL を維持する(実行中の毎秒 tick 送信とは
     * DiscordRpcReporter 側の最短 15 秒間隔制御で重複が吸収される)。
     */
    private suspend fun rpcKeepaliveLoop() {
        while (true) {
            delay(20_000L)
            val s = _uiState.value
            val sessionActive = s.isRunning || s.isAlarmPlaying || s.remainingSeconds != s.totalSeconds
            if (sessionActive) DiscordRpcReporter.notifyState(settings, s)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START           -> startTimer()
            ACTION_PAUSE           -> pauseTimer()
            ACTION_STOP            -> stopAll()
            ACTION_RESET           -> resetTimer()
            ACTION_STOP_ALARM      -> stopAlarm()
            ACTION_ALARM_FIRED     -> handleFinishAlarm()
            ACTION_SET_WORK        -> setWorkDuration(intent.getIntExtra("minutes", 25))
            ACTION_SET_BREAK       -> setBreakDuration(intent.getIntExtra("minutes", 5))
            ACTION_SET_LONG_BREAK  -> { _uiState.update { it.copy(preferredLongBreakDurationMinutes = intent.getIntExtra("minutes", 15)) }; persistState() }
            ACTION_SET_LB_INTERVAL -> { _uiState.update { it.copy(longBreakInterval = intent.getIntExtra("count", 4)) }; persistState() }
            ACTION_SET_TASK_NAME   -> { _uiState.update { it.copy(currentTaskName = intent.getStringExtra("taskName")) }; persistState() }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent): IBinder? { super.onBind(intent); return null }

    override fun onDestroy() {
        // ここで presence を送ると stopAll の clear を追い越し、停止後も表示が残る
        releaseAlarm()
        super.onDestroy()
    }

    // ────────────── Timer control ──────────────

    private fun startTimer() {
        val s = _uiState.value
        if (s.isRunning) return
        sessionStartTime = System.currentTimeMillis()
        // 一時停止からの再開では開始点を動かさない（動かすと一時停止前の実績が消える）
        if (s.remainingSeconds == s.totalSeconds) {
            sessionStartRemaining = s.remainingSeconds
        }
        _uiState.update { it.copy(isRunning = true) }
        persistState()
        reportRpc(force = true)
        scheduleFinishAlarm(s.remainingSeconds)
        lastTickTime = System.currentTimeMillis()
        try {
            startForeground(NOTIF_ID_TIMER, buildTimerNotification())
        } catch (_: Exception) {
            // プロセス再生成直後などバックグラウンドからの FGS 昇格が拒否されても計測は続行する
            notifManager.notify(NOTIF_ID_TIMER, buildTimerNotification())
        }
        timerJob = lifecycleScope.launch {
            while (_uiState.value.remainingSeconds > 0) {
                delay(500L)
                val now = System.currentTimeMillis()
                val elapsed = (now - lastTickTime) / 1000
                if (elapsed >= 1) {
                    _uiState.update { s ->
                        s.copy(remainingSeconds = (s.remainingSeconds - elapsed).coerceAtLeast(0L))
                    }
                    lastTickTime += elapsed * 1000
                    notifManager.notify(NOTIF_ID_TIMER, buildTimerNotification())
                    reportRpc()
                }
                if (_uiState.value.remainingSeconds <= 0L) break
            }
            if (_uiState.value.isRunning) onTimerFinished()
        }
    }

    private fun pauseTimer() {
        timerJob?.cancel()
        cancelFinishAlarm()
        _uiState.update { it.copy(isRunning = false) }
        persistState()
        reportRpc(force = true)
        notifManager.notify(NOTIF_ID_TIMER, buildTimerNotification())
    }

    private fun resetTimer() {
        timerJob?.cancel()
        cancelFinishAlarm()
        releaseAlarm()
        buildInterruptedWorkLogOrNull()?.let { log -> lifecycleScope.launch { db.workLogDao().insert(log) } }
        _uiState.update { s -> s.copy(remainingSeconds = s.totalSeconds, isRunning = false) }
        persistState()
        // 未開始状態に戻るため、一時停止表示ではなく表示自体を消す
        DiscordRpcReporter.notifyClear(settings)
        lifecycleScope.launch { PomotimerWidget().updateAll(this@TimerService) }
        notifManager.notify(NOTIF_ID_TIMER, buildTimerNotification())
    }

    /** Doze中でも確実にセッション終了を検知できるよう、満了予定時刻ちょうどに自分自身を起こす。 */
    private fun scheduleFinishAlarm(remainingSeconds: Long) {
        val triggerAt = System.currentTimeMillis() + remainingSeconds * 1000L
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, actionIntent(ACTION_ALARM_FIRED))
    }

    private fun cancelFinishAlarm() {
        alarmManager.cancel(actionIntent(ACTION_ALARM_FIRED))
    }

    /** [ACTION_ALARM_FIRED] のハンドラ。tick ループが Doze で止まっていた場合のフォールバック。 */
    private fun handleFinishAlarm() {
        // tick ループが既に処理済み（isRunning=false）なら二重処理しない
        if (!_uiState.value.isRunning) return
        timerJob?.cancel()
        _uiState.update { it.copy(remainingSeconds = 0L) }
        onTimerFinished()
    }

    /** 中断（リセット/停止）時点までの経過を「未完了」セッションとして記録する。進捗ゼロなら記録しない。 */
    private fun buildInterruptedWorkLogOrNull(): WorkLog? {
        val state = _uiState.value
        val actual = state.totalSeconds - state.remainingSeconds
        if (actual <= 0L) return null
        return WorkLog(
            sessionType    = if (state.isWorkMode) "WORK" else if (state.isLongBreak) "LONG_BREAK" else "BREAK",
            plannedSeconds = state.totalSeconds,
            actualSeconds  = actual,
            completed      = false,
            lapNumber      = state.currentLap,
            taskName       = if (state.isWorkMode) state.currentTaskName else null
        )
    }

    /** Discord RPCブリッジへ現在状態を通知する（無効時/未設定時は内部で何もしない）。 */
    private fun reportRpc(force: Boolean = false) {
        DiscordRpcReporter.notifyState(settings, _uiState.value, force)
        // ウィジェットの updateAll は毎秒呼ぶと再コンポーズ+Binder IPCのコストが大きいため、
        // 状態の節目（force）か1分ごとの目盛りだけに絞って更新する
        val s = _uiState.value
        if (force || s.remainingSeconds % 60 == 0L) {
            lifecycleScope.launch { PomotimerWidget().updateAll(this@TimerService) }
        }
    }

    private fun setWorkDuration(minutes: Int) {
        val secs = minutes * 60L
        _uiState.update { s ->
            // セッション未開始の作業モード表示中だけタイマーへ即時反映する。
            // 進行中・一時停止中・休憩中は好みの値のみ更新し、次の作業セッションから適用する
            // （以前はここで進行中タイマーを破棄していたため、意図しないリセットが起きていた）
            val idleWork = s.isWorkMode && !s.isRunning && s.remainingSeconds == s.totalSeconds
            if (idleWork) s.copy(preferredWorkDurationMinutes = minutes, totalSeconds = secs, remainingSeconds = secs)
            else s.copy(preferredWorkDurationMinutes = minutes)
        }
        persistState()
        notifManager.notify(NOTIF_ID_TIMER, buildTimerNotification())
    }

    private fun setBreakDuration(minutes: Int) {
        _uiState.update { it.copy(preferredBreakDurationMinutes = minutes) }
        persistState()
    }

    private fun stopAll() {
        timerJob?.cancel()
        cancelFinishAlarm()
        releaseAlarm()
        val interruptedLog = buildInterruptedWorkLogOrNull()
        DiscordRpcReporter.notifyClear(settings)
        _uiState.value = TimerState()
        // lifecycleScope は stopSelf で終了するため、消し漏れ・描画漏れがないよう同期的に処理する
        runBlocking {
            interruptedLog?.let { db.workLogDao().insert(it) }
            settings.clearTimerSnapshot()
            PomotimerWidget().updateAll(this@TimerService)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun stopAlarm() {
        releaseAlarm()
        reportRpc(force = true)
    }

    /** アラームの停止のみ行う（Discord へは通知しない）。停止・リセット・サービス破棄用。 */
    private fun releaseAlarm() {
        try { alarmPlayer?.let { if (it.isPlaying) it.stop(); it.release() } } catch (_: Exception) {}
        alarmPlayer = null
        _uiState.update { it.copy(isAlarmPlaying = false) }
        notifManager.cancel(NOTIF_ID_ALERT)
    }

    // ────────────── Timer finished ──────────────

    /** [fromRestore] はプロセス停止中に満了していたセッションの復元処理。音・振動・自動開始は行わない。 */
    private fun onTimerFinished(fromRestore: Boolean = false) {
        cancelFinishAlarm()
        val state = _uiState.value
        val wasWork = state.isWorkMode
        val actual  = sessionStartRemaining - state.remainingSeconds

        lifecycleScope.launch {
            db.workLogDao().insert(WorkLog(
                sessionType    = if (wasWork) "WORK" else if (state.isLongBreak) "LONG_BREAK" else "BREAK",
                plannedSeconds = state.totalSeconds,
                actualSeconds  = actual,
                completed      = true,
                lapNumber      = state.currentLap,
                taskName       = if (wasWork) state.currentTaskName else null
            ))
        }

        // 次モードを計算
        val newPomosInCycle = if (wasWork) state.pomodorosInCycle + 1 else state.pomodorosInCycle
        val takeLongBreak   = wasWork && (newPomosInCycle >= state.longBreakInterval)
        val nextIsWork      = !wasWork
        val nextIsLongBreak = !nextIsWork && takeLongBreak
        val nextPomosInCycle = if (takeLongBreak) 0 else newPomosInCycle
        val nextDurMin = when {
            nextIsWork      -> state.preferredWorkDurationMinutes
            nextIsLongBreak -> state.preferredLongBreakDurationMinutes
            else            -> state.preferredBreakDurationMinutes
        }

        _uiState.update { s ->
            s.copy(
                isRunning             = false,
                completedLaps         = if (wasWork) s.completedLaps + 1 else s.completedLaps,
                totalWorkSecondsToday = if (wasWork) s.totalWorkSecondsToday + s.totalSeconds else s.totalWorkSecondsToday,
                isWorkMode            = nextIsWork,
                isLongBreak           = nextIsLongBreak,
                totalSeconds          = nextDurMin * 60L,
                remainingSeconds      = nextDurMin * 60L,
                currentLap            = if (nextIsWork) s.currentLap + 1 else s.currentLap,
                pomodorosInCycle      = nextPomosInCycle
            )
        }
        persistState()
        reportRpc(force = true)

        lifecycleScope.launch {
            val notifOn = settings.notificationEnabled.first()
            val soundOn = settings.soundEnabled.first()
            val vibOn   = settings.vibrationEnabled.first()
            val autoStart = !fromRestore &&
                (if (nextIsWork) settings.autoStartWork.first() else settings.autoStartBreak.first())

            if (!fromRestore && soundOn) playAlarmSound()
            if (!fromRestore && vibOn)   vibrate()

            if (autoStart) {
                startTimer()
            } else if (notifOn) {
                val label = when {
                    wasWork && takeLongBreak -> "お疲れ様！長休憩の時間です 🌙"
                    wasWork                  -> "作業時間終了！休憩しましょう ☕"
                    else                     -> "休憩終了！作業を再開しましょう 🍅"
                }
                notifManager.notify(NOTIF_ID_ALERT,
                    NotificationCompat.Builder(this@TimerService, CHANNEL_ALERT)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setContentTitle(label)
                        .setContentText("タップして確認")
                        .setAutoCancel(false)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setContentIntent(openAppIntent())
                        .addAction(android.R.drawable.ic_delete, "アラームを停止",
                            actionIntent(ACTION_STOP_ALARM))
                        .build()
                )
            }
            notifManager.notify(NOTIF_ID_TIMER, buildTimerNotification())
        }
    }

    // ────────────── Notification ──────────────

    private fun createNotificationChannels() {
        val timerCh = NotificationChannel(CHANNEL_TIMER, "タイマー進行", NotificationManager.IMPORTANCE_LOW)
            .apply {
                description = "タイマーの残り時間を表示します"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

        val alertUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val alertCh  = NotificationChannel(CHANNEL_ALERT, "タイマー終了通知", NotificationManager.IMPORTANCE_HIGH)
            .apply {
                description = "作業・休憩の終了を通知します"
                setSound(alertUri, AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build())
                enableVibration(true)
            }

        notifManager.createNotificationChannel(timerCh)
        notifManager.createNotificationChannel(alertCh)
    }

    private fun buildTimerNotification(): Notification {
        val state    = _uiState.value
        val mins     = state.remainingSeconds / 60
        val secs     = state.remainingSeconds % 60
        val timeStr  = "%02d:%02d".format(mins, secs)
        val modeStr  = when {
            state.isWorkMode   -> "🍅 作業中"
            state.isLongBreak  -> "🌙 長休憩中"
            else               -> "☕ 休憩中"
        }
        val progress = ((state.totalSeconds - state.remainingSeconds).toFloat() /
                        state.totalSeconds.coerceAtLeast(1L) * 100).toInt()
        val lapStr   = "ラップ ${state.currentLap}  ／  完了 ${state.completedLaps} ポモドーロ"

        val pauseOrStart = if (state.isRunning)
            NotificationCompat.Action(android.R.drawable.ic_media_pause, "一時停止", actionIntent(ACTION_PAUSE))
        else
            NotificationCompat.Action(android.R.drawable.ic_media_play, "スタート", actionIntent(ACTION_START))
        val stopAction = NotificationCompat.Action(android.R.drawable.ic_delete, "停止", actionIntent(ACTION_STOP))

        return NotificationCompat.Builder(this, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$modeStr  $timeStr")
            .setContentText(lapStr)
            .setProgress(100, progress, false)
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText("$timeStr\n$lapStr")
                .setBigContentTitle(modeStr))
            .addAction(pauseOrStart)
            .addAction(stopAction)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openAppIntent())
            .build()
    }

    private fun actionIntent(action: String): PendingIntent {
        val intent = Intent(this, TimerService::class.java).apply { this.action = action }
        return PendingIntent.getService(this, action.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP }
        return PendingIntent.getActivity(this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    // ────────────── Sound & Vibration ──────────────

    private fun playAlarmSound() {
        stopAlarm()
        _uiState.update { it.copy(isAlarmPlaying = true) }
        reportRpc(force = true)
        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            alarmPlayer = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build())
                setDataSource(applicationContext, uri)
                isLooping = false
                prepare()
                start()
                setOnCompletionListener {
                    release()
                    alarmPlayer = null
                    _uiState.update { it.copy(isAlarmPlaying = false) }
                    notifManager.cancel(NOTIF_ID_ALERT)
                    reportRpc(force = true)
                }
            }
        } catch (e: Exception) {
            try {
                RingtoneManager.getRingtone(applicationContext,
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play()
            } catch (_: Exception) {}
            _uiState.update { it.copy(isAlarmPlaying = false) }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrate() {
        val pattern = longArrayOf(0, 400, 150, 400, 150, 700)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager)
                .defaultVibrator
                .vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
            val v = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                v.vibrate(VibrationEffect.createWaveform(pattern, -1))
            else
                v.vibrate(pattern, -1)
        }
    }
}
