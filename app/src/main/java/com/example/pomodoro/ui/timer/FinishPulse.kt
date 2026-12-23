package com.example.pomodoro.ui.timer

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.pomodoro.model.SessionMode
import com.example.pomodoro.model.TimerState
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 画面を見ている間にセッションが終わったことを検出する。終了では「次のセッションへ切り替わる」と
 * 「アラームが鳴り始める」が続けて届くので、同じ終了を二度返さない。
 */
internal class FinishDetector(private var previous: TimerState) {
    private var reported: Int? = null

    /** [state] でセッションが終わったなら、その種類を返す。 */
    fun finishedMode(state: TimerState): SessionMode? {
        val before = previous
        previous = state
        // 「停止」で最初に戻ったら、同じ番号の終了がもう一度来る
        if (state.sessionNumber < before.sessionNumber) reported = null
        // 保存済みの状態へ復元されたときも回数は増えるため、直前まで動いていたことを条件にする
        val advanced = before.isRunning && state.sessionNumber == before.sessionNumber + 1
        val alarmStarted = !before.isAlarmPlaying && state.isAlarmPlaying
        if (!advanced && !alarmStarted || reported == state.sessionNumber) return null
        reported = state.sessionNumber
        return when {
            advanced         -> before.mode
            state.isWorkMode -> SessionMode.BREAK
            else             -> SessionMode.WORK
        }
    }

    /** 作業が終わると completedLaps、休憩が終わると currentLap が1つ進む。 */
    private val TimerState.sessionNumber: Int get() = completedLaps + currentLap
}

/** 終了を知らせる、一度だけ広がって消える輪。 */
@Stable
internal class FinishPulse {
    var mode by mutableStateOf(SessionMode.WORK)
        private set

    /** 0 で出始め、1 で消えている。 */
    val progress = Animatable(1f)

    suspend fun play(finished: SessionMode) {
        mode = finished
        progress.snapTo(0f)
        progress.animateTo(1f, PulseSpec)
    }

    private companion object {
        // 余韻として見せたいので motionScheme の最も遅いバネよりさらに遅くする
        val PulseSpec = spring<Float>(Spring.DampingRatioNoBouncy, Spring.StiffnessVeryLow)
    }
}

@Composable
internal fun rememberFinishPulse(states: StateFlow<TimerState>): FinishPulse {
    val pulse = remember { FinishPulse() }
    val haptics = LocalHapticFeedback.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(states, haptics, lifecycle) {
        // 画面に戻るたびに基準を取り直し、裏で終わっていた分を今さら祝わない
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            pulse.progress.snapTo(1f)
            val detector = FinishDetector(states.value)
            states.collect { state ->
                detector.finishedMode(state)?.let { finished ->
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    launch { pulse.play(finished) }
                }
            }
        }
    }
    return pulse
}

@Composable
internal fun FinishPulseRing(pulse: FinishPulse, modifier: Modifier = Modifier) {
    val color = pulse.mode.color
    Spacer(
        modifier.size(RingDiameter).drawBehind {
            val p = pulse.progress.value
            if (p >= 1f) return@drawBehind
            drawCircle(
                color = color,
                radius = size.minDimension / 2f * (1f + 0.22f * p),
                alpha = 0.6f * (1f - p),
                style = Stroke(RingStroke.toPx() * (1f - 0.7f * p))
            )
        }
    )
}
