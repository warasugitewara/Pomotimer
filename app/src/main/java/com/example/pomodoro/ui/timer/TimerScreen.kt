package com.example.pomodoro.ui.timer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pomodoro.model.TimerState
import com.example.pomodoro.ui.theme.PomotimerTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

@Composable
fun TimerScreen(onOpenStats: () -> Unit) {
    val vm: TimerViewModel = viewModel(factory = TimerViewModel.Factory)
    val taskNames by vm.taskNames.collectAsStateWithLifecycle()
    TimerContent(states = vm.state, taskNames = taskNames, actions = vm, onOpenStats = onOpenStats)
}

@Composable
internal fun TimerContent(
    states: StateFlow<TimerState>,
    taskNames: List<String>,
    actions: TimerActions,
    onOpenStats: () -> Unit
) {
    val live = states.collectAsStateWithLifecycle()
    // 毎秒変わる値を除いた状態。tick ではここが変わらないので、桁以外は再コンポーズされない
    val state by remember(live) { derivedStateOf { live.value.withoutTick() } }
    val pulse = rememberFinishPulse(states)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AlarmBanner(isPlaying = state.isAlarmPlaying, onStop = actions::stopAlarm)
        Spacer(Modifier.height(24.dp))

        TaskSection(
            visible = state.isWorkMode,
            selected = state.currentTaskName,
            options = taskNames,
            enabled = !state.isRunning,
            actions = actions
        )

        TimerRing(anchor = state.ringAnchor(), mode = state.mode, isRunning = state.isRunning) {
            FinishPulseRing(pulse)
            TimerReadout(
                mode = state.mode,
                remainingSeconds = { live.value.remainingSeconds },
                currentLap = state.currentLap,
                completedLaps = state.completedLaps
            )
        }
        Spacer(Modifier.height(24.dp))

        CycleIndicator(interval = state.longBreakInterval, done = state.pomodorosInCycle, mode = state.mode)
        Spacer(Modifier.height(40.dp))

        TimerControls(isRunning = state.isRunning, mode = state.mode, actions = actions, onOpenStats = onOpenStats)
        Spacer(Modifier.height(40.dp))

        QuickSettings(
            workMinutes = state.preferredWorkDurationMinutes,
            breakMinutes = state.preferredBreakDurationMinutes,
            longBreakMinutes = state.preferredLongBreakDurationMinutes,
            longBreakInterval = state.longBreakInterval,
            actions = actions
        )
        Spacer(Modifier.height(24.dp))
    }
}

/** 実行中は残り秒数を伏せる。リングは満了予定時刻から、桁は元の状態から直接求める。 */
internal fun TimerState.withoutTick(): TimerState = if (isRunning) copy(remainingSeconds = 0L) else this

/** タスク選択は作業のときだけ出す。 */
@Composable
private fun TaskSection(
    visible: Boolean,
    selected: String?,
    options: List<String>,
    enabled: Boolean,
    actions: TimerActions
) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(motion.defaultEffectsSpec()) + expandVertically(motion.defaultSpatialSpec()),
        exit = fadeOut(motion.defaultEffectsSpec()) + shrinkVertically(motion.defaultSpatialSpec())
    ) {
        TaskSelector(selected, options, enabled, actions, Modifier.padding(bottom = 16.dp))
    }
}

@Preview(showBackground = true, widthDp = 411, heightDp = 891)
@Composable
private fun TimerContentPreview() {
    val states = remember { MutableStateFlow(TimerState(pomodorosInCycle = 2, currentLap = 3, completedLaps = 2)) }
    PomotimerTheme { TimerContent(states, listOf("数学の勉強"), NoActions, onOpenStats = {}) }
}

private object NoActions : TimerActions {
    override fun start() = Unit
    override fun pause() = Unit
    override fun reset() = Unit
    override fun stopAlarm() = Unit
    override fun setWorkDuration(minutes: Int) = Unit
    override fun setBreakDuration(minutes: Int) = Unit
    override fun setLongBreakDuration(minutes: Int) = Unit
    override fun setLongBreakInterval(count: Int) = Unit
    override fun selectTask(name: String?) = Unit
    override fun addTask(name: String) = Unit
    override fun removeTask(name: String) = Unit
}
