package com.example.pomodoro.ui.timer

import android.app.Application
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.example.pomodoro.domain.TimerEngine
import com.example.pomodoro.model.TimerState
import com.example.pomodoro.ui.theme.PomotimerTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class TimerContentTest {
    @get:Rule val rule = createComposeRule()

    private val calls = mutableListOf<String>()
    private val states = MutableStateFlow(TimerState())

    private val actions = object : TimerActions {
        override fun start() { calls += "start"; states.value = TimerEngine.start(states.value, android.os.SystemClock.elapsedRealtime()) }
        override fun pause() { calls += "pause"; states.value = TimerEngine.pause(states.value, android.os.SystemClock.elapsedRealtime()) }
        override fun reset() { calls += "reset"; states.value = TimerEngine.reset(states.value) }
        override fun stopAlarm() { calls += "stopAlarm"; states.value = states.value.copy(isAlarmPlaying = false) }
        override fun setWorkDuration(minutes: Int) { calls += "work $minutes"; states.value = TimerEngine.withWorkDuration(states.value, minutes) }
        override fun setBreakDuration(minutes: Int) { calls += "break $minutes" }
        override fun setLongBreakDuration(minutes: Int) { calls += "longBreak $minutes" }
        override fun setLongBreakInterval(count: Int) { calls += "interval $count" }
        override fun selectTask(name: String?) { calls += "select $name" }
        override fun addTask(name: String) { calls += "add $name" }
        override fun removeTask(name: String) { calls += "remove $name" }
    }

    @Before fun show() = rule.setContent {
        PomotimerTheme { TimerContent(states, listOf("数学"), actions, onOpenStats = { calls += "stats" }) }
    }

    @Test fun `開始と一時停止が切り替わり操作は一度ずつ届く`() {
        rule.onNodeWithContentDescription("開始")
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ToggleableState))
            .performClick()
        rule.onNodeWithText("タスク（任意）").assertIsNotEnabled()
        rule.onNodeWithContentDescription("一時停止").performClick()
        rule.onNodeWithContentDescription("開始").assertIsDisplayed()
        rule.onNodeWithContentDescription("リセット").performClick()
        rule.onNodeWithContentDescription("統計を見る").performClick()
        assertEquals(listOf("start", "pause", "reset", "stats"), calls)
    }

    @Test fun `スライダーは指を離したときに一度だけ確定する`() {
        val slider = rule.onNodeWithContentDescription("作業").performScrollTo()
        slider.performTouchInput {
            down(center)
            repeat(20) { moveBy(androidx.compose.ui.geometry.Offset(width / 50f, 0f)) }
        }
        rule.runOnIdle { assertEquals(emptyList<String>(), calls) }
        slider.performTouchInput { up() }
        rule.runOnIdle { assertEquals(1, calls.size) }
        assertTrue(calls.single().removePrefix("work ").toInt() > 40)
    }

    @Test fun `スライダーは外からの変更に追従する`() {
        states.value = states.value.copy(preferredBreakDurationMinutes = 42)
        rule.onNodeWithContentDescription("42min").performScrollTo().assertIsDisplayed()
        assertEquals(emptyList<String>(), calls)
    }

    @Test fun `スライダーの読み上げ操作も一度だけ確定する`() {
        rule.onNodeWithContentDescription("長休憩までの回数").performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { setProgress -> assertTrue(setProgress(6.2f)) }
        rule.runOnIdle { assertEquals(listOf("interval 6"), calls) }
    }

    @Test fun `休憩に入るとタスク選択が消えアラームを止められる`() {
        states.value = TimerEngine.next(states.value).copy(isAlarmPlaying = true)
        rule.mainClock.autoAdvance = false
        rule.mainClock.advanceTimeBy(3_000)
        rule.onNodeWithText("BREAK").assertExists()
        rule.onNodeWithText("タスク（任意）").assertDoesNotExist()
        rule.onNodeWithText("アラームを停止").performClick()
        rule.mainClock.advanceTimeBy(3_000)
        rule.onNodeWithText("アラームを停止").assertDoesNotExist()
        assertEquals(listOf("stopAlarm"), calls)
    }

    @Test fun `120分でも桁がリングの内側に収まる`() {
        states.value = TimerState(remainingSeconds = 7200, totalSeconds = 7200)
        val bounds = rule.onNodeWithContentDescription("残り 120分 0秒").fetchSemanticsNode().boundsInRoot
        val inner = with(rule.density) { (RingDiameter - RingStroke).toPx() }
        assertTrue("${bounds.width} < $inner", bounds.width < inner)
    }
}
