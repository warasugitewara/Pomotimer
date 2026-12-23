package com.example.pomodoro.ui.timer

import com.example.pomodoro.domain.TimerEngine
import com.example.pomodoro.model.SessionMode
import com.example.pomodoro.model.TimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FinishDetectorTest {
    private val running = TimerEngine.start(TimerState(), nowElapsed = 0)

    @Test fun `終了とアラーム開始が続いても一度だけ返す`() {
        val detector = FinishDetector(running)
        val next = TimerEngine.next(running)
        assertEquals(SessionMode.WORK, detector.finishedMode(next))
        assertNull(detector.finishedMode(next.copy(isAlarmPlaying = true)))
        assertNull(detector.finishedMode(next))
    }

    @Test fun `休憩の終わりは休憩として返す`() {
        val onBreak = TimerEngine.start(TimerEngine.next(running), nowElapsed = 0)
        assertEquals(SessionMode.BREAK, FinishDetector(onBreak).finishedMode(TimerEngine.next(onBreak)))
    }

    @Test fun `開始や一時停止やリセットでは返さない`() {
        val detector = FinishDetector(TimerState())
        assertNull(detector.finishedMode(running))
        assertNull(detector.finishedMode(TimerEngine.pause(running, 1_000)))
        assertNull(detector.finishedMode(TimerEngine.reset(running)))
    }

    @Test fun `保存済みの状態への復元では返さない`() =
        assertNull(FinishDetector(TimerState()).finishedMode(TimerState(completedLaps = 1)))

    @Test fun `停止して最初からやり直した終了も返す`() {
        val detector = FinishDetector(running)
        val next = TimerEngine.next(running)
        detector.finishedMode(next)
        assertNull(detector.finishedMode(TimerState()))
        assertNull(detector.finishedMode(running))
        assertEquals(SessionMode.WORK, detector.finishedMode(next))
    }
}
