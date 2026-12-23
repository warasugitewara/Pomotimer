package com.example.pomodoro.ui.timer

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.pomodoro.appContainer
import com.example.pomodoro.model.TimerState
import com.example.pomodoro.service.TimerService
import com.example.pomodoro.ui.appViewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** タイマー画面からの操作。 */
interface TimerActions {
    fun start()
    fun pause()
    fun reset()
    fun stopAlarm()
    fun setWorkDuration(minutes: Int)
    fun setBreakDuration(minutes: Int)
    fun setLongBreakDuration(minutes: Int)
    fun setLongBreakInterval(count: Int)
    fun selectTask(name: String?)
    fun addTask(name: String)
    fun removeTask(name: String)
}

/** 状態の持ち主は [TimerService]。ここは画面とサービスの橋渡しだけを行う。 */
class TimerViewModel(private val app: Application) : AndroidViewModel(app), TimerActions {

    private val settings = app.appContainer.settings

    val state: StateFlow<TimerState> = TimerService.uiState

    val taskNames: StateFlow<List<String>> = settings.settings.map { it.taskNames }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    override fun start() = TimerService.startTimer(app)
    override fun pause() = TimerService.pauseTimer(app)
    override fun reset() = TimerService.resetTimer(app)
    override fun stopAlarm() = TimerService.stopAlarm(app)
    override fun setWorkDuration(minutes: Int) = TimerService.setWorkDuration(app, minutes)
    override fun setBreakDuration(minutes: Int) = TimerService.setBreakDuration(app, minutes)
    override fun setLongBreakDuration(minutes: Int) = TimerService.setLongBreakDuration(app, minutes)
    override fun setLongBreakInterval(count: Int) = TimerService.setLongBreakInterval(app, count)
    override fun selectTask(name: String?) = TimerService.setTaskName(app, name)
    override fun addTask(name: String) { viewModelScope.launch { settings.addTaskName(name) } }
    override fun removeTask(name: String) { viewModelScope.launch { settings.removeTaskName(name) } }

    companion object {
        val Factory: ViewModelProvider.Factory = appViewModelFactory { TimerViewModel(it) }
    }
}
