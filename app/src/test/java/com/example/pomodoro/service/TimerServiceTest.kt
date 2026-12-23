package com.example.pomodoro.service

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.os.Looper
import com.example.pomodoro.PomotimerApplication
import com.example.pomodoro.appContainer
import com.example.pomodoro.data.SettingsKeys
import com.example.pomodoro.data.TimerSnapshot
import com.example.pomodoro.data.WorkLog
import com.example.pomodoro.model.SessionMode
import com.example.pomodoro.model.TimerState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import java.time.LocalDate

/** 実際の DataStore と Room を使い、操作の順序と後始末を通しで確かめる。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = PomotimerApplication::class)
class TimerServiceTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val container get() = context.appContainer
    private var controller: ServiceController<TimerService>? = null
    private val state get() = TimerService.uiState.value

    @Before fun quiet() = runBlocking {
        container.settings.set(SettingsKeys.SOUND_ENABLED, false)
        container.settings.set(SettingsKeys.VIBRATION_ENABLED, false)
        // DataStore はテスト間で使い回されるため、毎回戻す
        container.settings.set(SettingsKeys.AUTO_START_BREAK, false)
        container.timerSnapshots.clear()
    }

    @After fun tearDown() {
        send(TimerService.ACTION_STOP)
        controller?.destroy()
    }

    private fun launchService() {
        controller = Robolectric.buildService(TimerService::class.java).create()
        settle()
    }

    private fun send(action: String) {
        val c = controller ?: return
        c.get().onStartCommand(TimerService.intent(context, action), 0, 1)
        settle()
    }

    /** 別スレッドの保存や書き込みと、メインスレッドの続きを両方進める。 */
    private fun settle() = repeat(15) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10) }

    private fun pass(seconds: Long) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds)); settle() }

    /** Doze のように、時刻だけ進んで tick は止まっている状態を作る。 */
    private fun doze(seconds: Long) = ShadowSystemClock.advanceBy(Duration.ofSeconds(seconds))

    private fun alarmFires() {
        controller!!.get().onStartCommand(TimerService.intent(context, TimerService.ACTION_ALARM_FIRED), 0, 1)
        settle()
    }

    private fun logs(): List<WorkLog> = runBlocking {
        container.database.workLogDao().getLogsForDate(LocalDate.now().toString()).first()
    }

    private val scheduledAlarm get() = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.firstOrNull()
    private val notifications get() = shadowOf(context.getSystemService(NotificationManager::class.java))

    @Test fun runsPausesAndFinishesWithTheFullTimeLogged() {
        launchService()
        send(TimerService.ACTION_START)
        assertTrue(state.isRunning)
        assertNotNull(scheduledAlarm)

        pass(600)
        assertEquals(900, state.remainingSeconds)
        send(TimerService.ACTION_PAUSE)
        assertNull(scheduledAlarm)
        pass(3600)
        assertEquals(900, state.remainingSeconds)

        send(TimerService.ACTION_START)
        pass(900)
        assertEquals(SessionMode.BREAK, state.mode)
        assertFalse(state.isRunning)
        val log = logs().single()
        assertEquals(1500, log.actualSeconds)
        assertTrue(log.completed)
        assertNotNull(notifications.getNotification(TimerNotifications.ID_ALERT))
    }

    @Test fun alarmFinishesOnceEvenIfItArrivesTwice() {
        launchService()
        send(TimerService.ACTION_START)
        doze(1500)
        alarmFires()
        alarmFires()
        assertEquals(1, logs().size)
        assertEquals(1, state.completedLaps)
    }

    @Test fun autoStartContinuesIntoTheBreak() {
        runBlocking { container.settings.set(SettingsKeys.AUTO_START_BREAK, true) }
        launchService()
        send(TimerService.ACTION_START)
        doze(1500)
        alarmFires()
        assertEquals(SessionMode.BREAK, state.mode)
        assertTrue(state.isRunning)
        pass(10)
        assertEquals(290, state.remainingSeconds)
        assertNull(notifications.getNotification(TimerNotifications.ID_ALERT))
    }

    @Test fun resetLogsTheInterruptedPart() {
        launchService()
        send(TimerService.ACTION_START)
        pass(100)
        send(TimerService.ACTION_RESET)
        assertEquals(1500, state.remainingSeconds)
        assertFalse(state.isRunning)
        assertEquals(listOf(100L to false), logs().map { it.actualSeconds to it.completed })
    }

    @Test fun stopClearsEverything() {
        launchService()
        send(TimerService.ACTION_START)
        pass(5)
        send(TimerService.ACTION_STOP)
        assertEquals(TimerState(), state)
        assertNull(scheduledAlarm)
        assertNull(runBlocking { container.timerSnapshots.read() })
        assertEquals(1, logs().size)
    }

    @Test fun processDeathResumesTheRunningTimer() {
        val saved = TimerState(isRunning = true, remainingSeconds = 1000, pomodorosInCycle = 2)
        runBlocking { container.timerSnapshots.save(TimerSnapshot(saved, System.currentTimeMillis() + 300_000)) }
        launchService()
        assertTrue(state.isRunning)
        assertEquals(2, state.pomodorosInCycle)
        assertTrue("残り ${state.remainingSeconds}", state.remainingSeconds in 298..300)
        pass(20)
        assertTrue(state.remainingSeconds in 278..280)
    }

    @Test fun longExpiredSessionIsLoggedAtItsRealTimeAndDoesNotAutoStart() {
        runBlocking {
            container.settings.set(SettingsKeys.AUTO_START_BREAK, true)
            container.timerSnapshots.save(
                TimerSnapshot(TimerState(isRunning = true), System.currentTimeMillis() - 2 * 60_000)
            )
        }
        launchService()
        assertEquals(SessionMode.BREAK, state.mode)
        assertFalse(state.isRunning)
        val age = System.currentTimeMillis() - logs().single().timestamp
        assertTrue(age in 119_000..130_000)
    }

    @Test fun alarmThatWakesADeadProcessBehavesLikeANormalFinish() {
        runBlocking {
            container.settings.set(SettingsKeys.AUTO_START_BREAK, true)
            container.timerSnapshots.save(
                TimerSnapshot(TimerState(isRunning = true), System.currentTimeMillis() - 300)
            )
        }
        launchService()
        alarmFires()
        assertEquals(SessionMode.BREAK, state.mode)
        assertTrue(state.isRunning)
        assertEquals(1, logs().size)
    }

    @Test fun recreatedServiceKeepsCounting() {
        launchService()
        send(TimerService.ACTION_START)
        pass(10)
        controller!!.destroy()
        launchService()
        pass(10)
        assertEquals(1480, state.remainingSeconds)
    }

    @Test fun changingADurationWhileIdlePostsNoNotification() {
        launchService()
        val c = controller!!
        c.get().onStartCommand(TimerService.intent(context, "com.example.pomodoro.SET_WORK").putExtra("minutes", 50), 0, 1)
        settle()
        assertEquals(3000, state.totalSeconds)
        assertNull(notifications.getNotification(TimerNotifications.ID_TIMER))
    }
}
