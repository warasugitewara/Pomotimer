package com.example.pomodoro.ui.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.example.pomodoro.appContainer
import com.example.pomodoro.domain.TimerEngine
import com.example.pomodoro.domain.formatClock
import com.example.pomodoro.model.TimerState
import com.example.pomodoro.service.TimerService
import kotlinx.coroutines.flow.distinctUntilChangedBy

/**
 * ホーム画面ウィジェット。TimerService.uiState を直接読み、状態変化時は
 * TimerService 側から PomotimerWidget().updateAll(context) で再描画を要求する。
 */
class PomotimerWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(
        setOf(
            DpSize(90.dp, 50.dp),
            DpSize(180.dp, 60.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // プロセス死亡直後はサービスが未起動で uiState が既定値のままのため、
        // 保存されたスナップショットを使って「25:00」誤表示を防ぐ
        val saved = savedState(context)
        // Glance は数十秒間セッションを使い回し、その間 provideGlance を呼び直さない。
        // 中で監視しないと、開始直後の一時停止などが反映されない
        val updates = TimerService.uiState.distinctUntilChangedBy(::widgetKey)
        val current = TimerService.uiState.value
        provideContent {
            val live by updates.collectAsState(current)
            GlanceTheme {
                WidgetContent(if (TimerService.isRestored) live else saved)
            }
        }
    }

    /** 毎秒描き直すと重いため、実行中は残り時間が1分減るごとにだけ更新する。 */
    private fun widgetKey(s: TimerState): Any =
        listOf(s.mode, s.isRunning, s.isAlarmPlaying, if (s.isRunning) (s.remainingSeconds + 59) / 60 else s.remainingSeconds)

    private suspend fun savedState(context: Context): TimerState {
        val snapshot = context.appContainer.timerSnapshots.read() ?: return TimerState()
        return when (val restored = TimerEngine.restore(snapshot, System.currentTimeMillis())) {
            is TimerEngine.Restored.Idle    -> restored.state
            is TimerEngine.Restored.Resume  -> restored.state
            is TimerEngine.Restored.Expired -> restored.state
        }
    }
}

@Composable
private fun WidgetContent(state: TimerState) {
    val modeLabel = when {
        state.isAlarmPlaying -> "⏰ 終了"
        state.isWorkMode     -> "🍅 作業中"
        state.isLongBreak    -> "🌴 長休憩"
        else                  -> "☕ 休憩中"
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.background)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = modeLabel,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Medium)
        )
        Text(
            text = formatClock(state.remainingSeconds),
            style = TextStyle(
                color = GlanceTheme.colors.primary,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp
            )
        )
        Row {
            Text(
                text = if (state.isRunning) "⏸ 一時停止" else "▶ 開始",
                modifier = GlanceModifier
                    .padding(4.dp)
                    .clickable(actionRunCallback<ToggleTimerAction>()),
                style = TextStyle(color = GlanceTheme.colors.primary)
            )
            Text(
                text = "⟲ リセット",
                modifier = GlanceModifier
                    .padding(4.dp)
                    .clickable(actionRunCallback<ResetTimerAction>()),
                style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant)
            )
        }
    }
}

class ToggleTimerAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val state = TimerService.uiState.value
        if (state.isRunning) TimerService.pauseTimer(context) else TimerService.startTimer(context)
    }
}

class ResetTimerAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        TimerService.resetTimer(context)
    }
}
