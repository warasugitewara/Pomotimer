package com.example.pomodoro.domain

import com.example.pomodoro.data.TimerSnapshot
import com.example.pomodoro.domain.TimerEngine.Restored
import com.example.pomodoro.model.SessionMode
import com.example.pomodoro.model.TimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerEngineTest {

    private val idle = TimerState(remainingSeconds = 60, totalSeconds = 60, preferredWorkDurationMinutes = 1)

    // ── 計測 ──

    @Test fun tick_countsDownFromTheEndTime() {
        val s = TimerEngine.start(idle, nowElapsed = 1_000)
        assertEquals(60, TimerEngine.tick(s, 1_000).remainingSeconds)
        assertEquals(60, TimerEngine.tick(s, 1_999).remainingSeconds)
        assertEquals(59, TimerEngine.tick(s, 2_000).remainingSeconds)
        assertEquals(0, TimerEngine.tick(s, 61_000).remainingSeconds)
    }

    @Test fun tick_afterALongGapIsStillExact() {
        val s = TimerEngine.start(idle, 0)
        assertEquals(17, TimerEngine.tick(s, 43_000).remainingSeconds)
        assertEquals(0, TimerEngine.tick(s, 10_000_000).remainingSeconds)
    }

    @Test fun followingNextTickNeverSkipsOrRepeatsASecond() {
        var s = TimerEngine.start(idle, 123)
        var now = 123L
        val seen = mutableListOf(s.remainingSeconds)
        while (s.remainingSeconds > 0) {
            now += TimerEngine.millisToNextTick(s, now)
            s = TimerEngine.tick(s, now)
            seen += s.remainingSeconds
        }
        assertEquals((60L downTo 0L).toList(), seen)
    }

    @Test fun startWhileRunningChangesNothing() {
        val s = TimerEngine.start(idle, 0)
        assertEquals(s, TimerEngine.start(s, 5_000))
    }

    // ── 実績時間（v1.7.0 で直した「一時停止を挟むと減る」の再発防止） ──

    @Test fun pauseAndResumeKeepTheWholeWorkedTime() {
        var s = TimerEngine.start(idle, 0)
        s = TimerEngine.pause(s, 20_000)
        assertEquals(40, s.remainingSeconds)
        s = TimerEngine.start(s, 500_000)
        s = TimerEngine.tick(s, 540_000)
        assertEquals(0, s.remainingSeconds)
        assertEquals(60, TimerEngine.completedLog(s, 0).actualSeconds)
    }

    @Test fun interruptedLogCountsOnlyWhatWasDone() {
        val s = TimerEngine.pause(TimerEngine.start(idle.copy(currentTaskName = "数学"), 0), 25_000)
        val log = TimerEngine.interruptedLog(s, atMillis = 9)!!
        assertEquals(25, log.actualSeconds)
        assertFalse(log.completed)
        assertEquals("WORK", log.sessionType)
        assertEquals("数学", log.taskName)
        assertNull(TimerEngine.interruptedLog(idle, 0))
    }

    @Test fun breaksAreLoggedWithoutATaskName() {
        val s = idle.copy(isWorkMode = false, isLongBreak = true, currentTaskName = "数学")
        val log = TimerEngine.completedLog(s, 0)
        assertEquals("LONG_BREAK", log.sessionType)
        assertNull(log.taskName)
    }

    // ── 次のセッション ──

    @Test fun fullCycleGoesToALongBreakAndStartsOver() {
        var s = TimerState(longBreakInterval = 2)
        val modes = List(5) { s = TimerEngine.next(s); s.mode }
        assertEquals(
            listOf(SessionMode.BREAK, SessionMode.WORK, SessionMode.LONG_BREAK, SessionMode.WORK, SessionMode.BREAK),
            modes
        )
        assertEquals(3, s.completedLaps)
        assertEquals(3, s.currentLap)
        assertEquals(1, s.pomodorosInCycle)
    }

    @Test fun nextUsesThePreferredDurations() {
        val s = TimerState(preferredBreakDurationMinutes = 7, preferredLongBreakDurationMinutes = 30, longBreakInterval = 4)
        assertEquals(7 * 60L, TimerEngine.next(s).totalSeconds)
        assertEquals(30 * 60L, TimerEngine.next(s.copy(pomodorosInCycle = 3)).totalSeconds)
    }

    // ── 作業時間の変更（v1.6.4 で直した「進行中のタイマーが消える」の再発防止） ──

    @Test fun workDurationAppliesOnlyBeforeTheSessionStarts() {
        assertEquals(50 * 60L, TimerEngine.withWorkDuration(TimerState(), 50).remainingSeconds)

        val paused = TimerEngine.pause(TimerEngine.start(TimerState(), 0), 60_000)
        val running = TimerEngine.start(TimerState(), 0)
        val onBreak = TimerEngine.next(TimerState())
        for (s in listOf(paused, running, onBreak)) {
            assertEquals(s.copy(preferredWorkDurationMinutes = 50), TimerEngine.withWorkDuration(s, 50))
        }
    }

    // ── 復元 ──

    private fun snapshot(state: TimerState, endAt: Long) = TimerSnapshot(state, endAt)
    private val running = idle.copy(isRunning = true)

    @Test fun restore_runningSessionContinuesFromTheEndTime() {
        val r = TimerEngine.restore(snapshot(running, endAt = 100_000), nowMillis = 69_500) as Restored.Resume
        assertEquals(31, r.state.remainingSeconds)
        assertFalse(r.state.isRunning)
    }

    @Test fun restore_justExpiredCountsAsOnTime() {
        val r = TimerEngine.restore(snapshot(running, 100_000), 100_300) as Restored.Expired
        assertTrue(r.onTime)
        assertEquals(0, r.state.remainingSeconds)
    }

    @Test fun restore_longExpiredKeepsItsRealEndTime() {
        val r = TimerEngine.restore(snapshot(running, 100_000), 100_000 + 8 * 3_600_000L) as Restored.Expired
        assertFalse(r.onTime)
        assertEquals(100_000, r.endedAtMillis)
    }

    @Test fun restore_pausedStaysPaused() {
        val paused = idle.copy(remainingSeconds = 12)
        assertEquals(Restored.Idle(paused), TimerEngine.restore(snapshot(paused, 0), 5))
    }
}
