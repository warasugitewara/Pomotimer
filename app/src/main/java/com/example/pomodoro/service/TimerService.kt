package com.example.pomodoro.service

import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.example.pomodoro.appContainer
import com.example.pomodoro.data.TimerSnapshot
import com.example.pomodoro.domain.TimerEngine
import com.example.pomodoro.domain.TimerEngine.Restored
import com.example.pomodoro.model.SessionMode
import com.example.pomodoro.model.TimerState
import com.example.pomodoro.ui.widget.PomotimerWidget
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * タイマー本体。状態遷移は [TimerEngine]、通知・音・アラームは同じパッケージの各クラスに任せ、
 * ここでは「いつ何をするか」の順序だけを扱う。
 */
class TimerService : LifecycleService() {

    private val container by lazy { appContainer }
    private val workLogDao by lazy { container.database.workLogDao() }
    private val notifications by lazy { TimerNotifications(this) }
    private val finishAlarm by lazy { FinishAlarm(this) }
    private val alarmPlayer by lazy { AlarmPlayer(this) }

    private var tickJob: Job? = null

    /** 進行中通知を出しているか。出していない間に設定だけ変えても通知は出さない。 */
    private var timerNotificationShown = false

    override fun onCreate() {
        super.onCreate()
        notifications.createChannels()
        restoreState()
        isRestored = true
        lifecycleScope.launch { rpcKeepaliveLoop() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_START           -> start()
            ACTION_PAUSE           -> pause()
            ACTION_STOP            -> stopAll()
            ACTION_RESET           -> reset()
            ACTION_STOP_ALARM      -> { releaseAlarm(); publish() }
            ACTION_ALARM_FIRED     -> finishByAlarm()
            ACTION_SET_WORK        -> change { TimerEngine.withWorkDuration(it, intent.getIntExtra(EXTRA_MINUTES, 25)) }
            ACTION_SET_BREAK       -> change { it.copy(preferredBreakDurationMinutes = intent.getIntExtra(EXTRA_MINUTES, 5)) }
            ACTION_SET_LONG_BREAK  -> change { it.copy(preferredLongBreakDurationMinutes = intent.getIntExtra(EXTRA_MINUTES, 15)) }
            ACTION_SET_LB_INTERVAL -> change { it.copy(longBreakInterval = intent.getIntExtra(EXTRA_COUNT, 4)) }
            ACTION_SET_TASK_NAME   -> change { it.copy(currentTaskName = intent.getStringExtra(EXTRA_TASK_NAME)) }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent): IBinder? { super.onBind(intent); return null }

    override fun onDestroy() {
        // ここで presence を送ると stopAll の clear を追い越し、停止後も表示が残る
        releaseAlarm()
        super.onDestroy()
    }

    // ────────────── 復元と保存 ──────────────

    /**
     * プロセスが回収されていた場合に、保存済みの状態から続きへ戻す。
     * onStartCommand の操作が復元前の状態に作用しないよう同期的に読む（小さなファイル1つ）。
     */
    private fun restoreState() {
        if (_uiState.value != TimerState()) {
            // プロセスは生きていてサービスだけ作り直された。止まっている tick を張り直す
            if (_uiState.value.isRunning) launchTicker()
            return
        }
        val snapshot = runBlocking { container.timerSnapshots.read() } ?: return
        when (val restored = TimerEngine.restore(snapshot, System.currentTimeMillis())) {
            is Restored.Idle    -> _uiState.value = restored.state
            is Restored.Resume  -> { _uiState.value = restored.state; start() }
            is Restored.Expired -> {
                _uiState.value = restored.state
                // 満了直後ならアラームに起こされている。音を鳴らし切れるようフォアグラウンドにする
                if (restored.onTime) showInForeground()
                finish(endedAtMillis = restored.endedAtMillis, silent = !restored.onTime)
            }
        }
    }

    private fun persist() {
        val s = _uiState.value.copy(isAlarmPlaying = false)
        val endAt = s.endAtElapsedMillis
            ?.let { System.currentTimeMillis() + (it - SystemClock.elapsedRealtime()) } ?: 0L
        lifecycleScope.launch { container.timerSnapshots.save(TimerSnapshot(s, endAt)) }
    }

    /** 設定値だけを変える操作。 */
    private fun change(transform: (TimerState) -> TimerState) {
        val before = _uiState.value
        _uiState.update(transform)
        persist()
        if (timerNotificationShown) notifications.showTimer(_uiState.value)
        if (_uiState.value.totalSeconds != before.totalSeconds) updateWidget()
    }

    // ────────────── 操作 ──────────────

    private fun start() {
        val wasRunning = _uiState.value.isRunning
        if (!wasRunning) {
            _uiState.update { TimerEngine.start(it, SystemClock.elapsedRealtime()) }
            persist()
            publish()
            _uiState.value.endAtElapsedMillis?.let(finishAlarm::schedule)
        }
        // startForegroundService で呼ばれるため、実行中に重ねて押されても必ず昇格する
        showInForeground()
        if (!wasRunning) launchTicker()
    }

    private fun showInForeground() {
        val notification = notifications.timer(_uiState.value)
        try {
            startForeground(TimerNotifications.ID_TIMER, notification)
        } catch (_: Exception) {
            // バックグラウンドからの昇格が拒否されても計測は続ける
            notifications.showTimer(_uiState.value)
        }
        timerNotificationShown = true
    }

    private fun launchTicker() {
        tickJob?.cancel()
        tickJob = lifecycleScope.launch {
            while (_uiState.value.remainingSeconds > 0) {
                delay(TimerEngine.millisToNextTick(_uiState.value, SystemClock.elapsedRealtime()))
                _uiState.update { TimerEngine.tick(it, SystemClock.elapsedRealtime()) }
                if (_uiState.value.remainingSeconds > 0) {
                    showTimerNotification()
                    publish(force = false)
                }
            }
            finish()
        }
    }

    private fun pause() {
        if (!_uiState.value.isRunning) return
        tickJob?.cancel()
        finishAlarm.cancel()
        _uiState.update { TimerEngine.pause(it, SystemClock.elapsedRealtime()) }
        if (_uiState.value.remainingSeconds == 0L) return finish()
        persist()
        publish()
        showTimerNotification()
    }

    private fun reset() {
        tickJob?.cancel()
        finishAlarm.cancel()
        releaseAlarm()
        val log = TimerEngine.interruptedLog(_uiState.value, System.currentTimeMillis())
        if (log != null) lifecycleScope.launch { workLogDao.insert(log) }
        _uiState.update(TimerEngine::reset)
        persist()
        // 未開始状態に戻るため、一時停止表示ではなく表示自体を消す
        container.discordRpc.clear()
        updateWidget()
        showTimerNotification()
    }

    private fun stopAll() {
        tickJob?.cancel()
        finishAlarm.cancel()
        releaseAlarm()
        val log = TimerEngine.interruptedLog(_uiState.value, System.currentTimeMillis())
        container.discordRpc.clear()
        _uiState.value = TimerState()
        // lifecycleScope は stopSelf で終了するため、消し漏れ・描画漏れがないよう同期的に処理する
        runBlocking {
            log?.let { workLogDao.insert(it) }
            container.timerSnapshots.clear()
            PomotimerWidget().updateAll(this@TimerService)
        }
        timerNotificationShown = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    // ────────────── 満了 ──────────────

    /**
     * Doze などで tick より先にアラームが届いた場合。tick 側が処理済みなら何もしない。
     * 自動開始で次のセッションがもう始まっていることもあるため、いま動いている分が満了したかを見る。
     */
    private fun finishByAlarm() {
        val endAt = _uiState.value.endAtElapsedMillis ?: return
        if (endAt - SystemClock.elapsedRealtime() > ALARM_EARLY_TOLERANCE_MILLIS) return
        tickJob?.cancel()
        _uiState.update { it.copy(remainingSeconds = 0L) }
        finish()
    }

    /** [silent] はプロセス停止中に満了していた分の後処理。音・振動・自動開始は行わない。 */
    private fun finish(endedAtMillis: Long = System.currentTimeMillis(), silent: Boolean = false) {
        finishAlarm.cancel()
        val finished = _uiState.value
        val next = TimerEngine.next(finished)
        lifecycleScope.launch { workLogDao.insert(TimerEngine.completedLog(finished, endedAtMillis)) }
        _uiState.value = next
        persist()
        publish()

        lifecycleScope.launch {
            val settings = container.settings.current()
            val autoStart = !silent &&
                if (next.mode == SessionMode.WORK) settings.autoStartWork else settings.autoStartBreak

            if (!silent && settings.soundEnabled) playAlarm()
            if (!silent && settings.vibrationEnabled) alarmPlayer.vibrate()

            if (autoStart) start()
            else if (settings.notificationEnabled) notifications.showFinished(finished.mode, next.mode, silent)
            if (!silent || timerNotificationShown) showTimerNotification()
        }
    }

    private fun playAlarm() {
        releaseAlarm()
        val playing = alarmPlayer.play(onComplete = { releaseAlarm(); publish() })
        _uiState.update { it.copy(isAlarmPlaying = playing) }
        publish()
    }

    /** アラームを止める（Discord へは通知しない）。 */
    private fun releaseAlarm() {
        alarmPlayer.stop()
        _uiState.update { it.copy(isAlarmPlaying = false) }
        notifications.cancelFinished()
    }

    // ────────────── 表示先への反映 ──────────────

    private fun showTimerNotification() {
        notifications.showTimer(_uiState.value)
        timerNotificationShown = true
    }

    /**
     * Discord とウィジェットへ現在状態を伝える。節目では [force] = true。
     * ウィジェットの再描画は重いので、節目以外は1分ごとに絞る。
     */
    private fun publish(force: Boolean = true) {
        val s = _uiState.value
        container.discordRpc.report(s, force)
        if (force || s.remainingSeconds % 60 == 0L) updateWidget()
    }

    private fun updateWidget() {
        lifecycleScope.launch { PomotimerWidget().updateAll(this@TimerService) }
    }

    /**
     * 一時停止中は tick が無く、ブリッジ側の有効期限(既定30秒)で Discord 表示が消えてしまう。
     * セッションがある間は20秒ごとに送り直す（重複は送信側で吸収される）。
     */
    private suspend fun rpcKeepaliveLoop() {
        while (true) {
            delay(20_000L)
            val s = _uiState.value
            if (s.isAlarmPlaying || !s.isUntouched) container.discordRpc.report(s)
        }
    }

    companion object {
        const val ACTION_START           = "com.example.pomodoro.START"
        const val ACTION_PAUSE           = "com.example.pomodoro.PAUSE"
        const val ACTION_STOP            = "com.example.pomodoro.STOP"
        const val ACTION_RESET           = "com.example.pomodoro.RESET"
        const val ACTION_STOP_ALARM      = "com.example.pomodoro.STOP_ALARM"
        const val ACTION_ALARM_FIRED     = "com.example.pomodoro.ALARM_FIRED"
        private const val ACTION_SET_WORK        = "com.example.pomodoro.SET_WORK"
        private const val ACTION_SET_BREAK       = "com.example.pomodoro.SET_BREAK"
        private const val ACTION_SET_LONG_BREAK  = "com.example.pomodoro.SET_LONG_BREAK"
        private const val ACTION_SET_LB_INTERVAL = "com.example.pomodoro.SET_LB_INTERVAL"
        private const val ACTION_SET_TASK_NAME   = "com.example.pomodoro.SET_TASK_NAME"
        private const val ALARM_EARLY_TOLERANCE_MILLIS = 1_000L
        private const val EXTRA_MINUTES = "minutes"
        private const val EXTRA_COUNT = "count"
        private const val EXTRA_TASK_NAME = "taskName"

        private val _uiState = MutableStateFlow(TimerState())
        val uiState: StateFlow<TimerState> = _uiState.asStateFlow()

        /** このプロセスで保存済みの状態を読み終えたか。false の間 [uiState] は初期値のままで当てにならない。 */
        @Volatile var isRestored = false
            private set

        fun intent(context: Context, action: String): Intent =
            Intent(context, TimerService::class.java).setAction(action)

        /** ウィジェットなどバックグラウンドからも始められるよう、フォアグラウンドサービスとして起動する。 */
        fun startTimer(context: Context) {
            ContextCompat.startForegroundService(context, intent(context, ACTION_START))
        }

        fun pauseTimer(context: Context) = send(context, ACTION_PAUSE)
        fun resetTimer(context: Context) = send(context, ACTION_RESET)
        fun stopAlarm(context: Context) = send(context, ACTION_STOP_ALARM)
        fun setWorkDuration(context: Context, minutes: Int) = send(context, ACTION_SET_WORK) { putExtra(EXTRA_MINUTES, minutes) }
        fun setBreakDuration(context: Context, minutes: Int) = send(context, ACTION_SET_BREAK) { putExtra(EXTRA_MINUTES, minutes) }
        fun setLongBreakDuration(context: Context, minutes: Int) = send(context, ACTION_SET_LONG_BREAK) { putExtra(EXTRA_MINUTES, minutes) }
        fun setLongBreakInterval(context: Context, count: Int) = send(context, ACTION_SET_LB_INTERVAL) { putExtra(EXTRA_COUNT, count) }
        fun setTaskName(context: Context, name: String?) = send(context, ACTION_SET_TASK_NAME) { putExtra(EXTRA_TASK_NAME, name) }

        private fun send(context: Context, action: String, extras: Intent.() -> Unit = {}) {
            context.startService(intent(context, action).apply(extras))
        }
    }
}
