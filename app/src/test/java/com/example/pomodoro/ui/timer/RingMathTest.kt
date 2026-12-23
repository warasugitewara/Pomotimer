package com.example.pomodoro.ui.timer

import com.example.pomodoro.domain.TimerEngine
import com.example.pomodoro.model.TimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RingMathTest {
    /** Galaxy S26+（3.5px/dp）での円周。 */
    private val circumference = 288 * 3.5f * Math.PI.toFloat()

    @Test fun `実行中は満了時刻からミリ秒単位で割合を求める`() {
        val anchor = RingAnchor(totalMillis = 60_000, endAtMillis = 100_000, remainingMillis = 0)
        assertEquals(1f, anchor.fractionAt(40_000), 0f)
        assertEquals(0.5f, anchor.fractionAt(70_000), 1e-6f)
        assertEquals(0.495f, anchor.fractionAt(70_300), 1e-6f)
    }

    @Test fun `範囲外の時刻でも0から1に収まる`() {
        val anchor = RingAnchor(totalMillis = 60_000, endAtMillis = 100_000, remainingMillis = 0)
        assertEquals(0f, anchor.fractionAt(200_000), 0f)
        assertEquals(1f, anchor.fractionAt(0), 0f)
        assertEquals(0f, RingAnchor(0, null, 0).fractionAt(0), 0f)
    }

    @Test fun `停止中は時刻に関係なく残り秒数から求める`() {
        val anchor = TimerState(remainingSeconds = 300, totalSeconds = 1200).ringAnchor()
        assertEquals(0.25f, anchor.fractionAt(0), 0f)
        assertEquals(0.25f, anchor.fractionAt(999_999), 0f)
    }

    @Test fun `開始の瞬間に割合は飛ばない`() {
        val idle = TimerState(remainingSeconds = 700)
        val running = TimerEngine.start(idle, nowElapsed = 5_000)
        assertEquals(idle.ringAnchor().fractionAt(5_000), running.ringAnchor().fractionAt(5_000), 1e-6f)
    }

    @Test fun `tickではリングも桁以外の状態も変わらない`() {
        val a = TimerEngine.start(TimerState(), nowElapsed = 0)
        val b = TimerEngine.tick(a, nowElapsed = 5_000)
        assertTrue(a != b)
        assertEquals(a.ringAnchor(), b.ringAnchor())
        assertEquals(a.withoutTick(), b.withoutTick())
    }

    @Test fun `描き直す間隔は先端が半ピクセル進む時間になる`() {
        val interval = samplingIntervalMillis(ringTipPxPerSecond(circumference, 25 * 60_000L), stepPx = 0.5f)
        assertEquals(236.0, interval.toDouble(), 2.0)
    }

    @Test fun `間隔は16msから250msに収まる`() {
        assertEquals(16L, samplingIntervalMillis(ringTipPxPerSecond(circumference, 60_000L), 0.5f))
        assertEquals(250L, samplingIntervalMillis(ringTipPxPerSecond(circumference, 120 * 60_000L), 0.5f))
        assertEquals(250L, samplingIntervalMillis(0f, 0.5f))
    }

    @Test fun `波は両端で平らになり高さを超えない`() {
        for (sweep in listOf(1f, 15f, 180f, 360f)) {
            assertEquals(0f, waveAt(0f, sweep, 1f), 0f)
            assertEquals(0f, waveAt(sweep, sweep, 1f), 0f)
            for (a in 0..sweep.toInt()) assertTrue(kotlin.math.abs(waveAt(a.toFloat(), sweep, 1f)) <= 1f)
        }
    }

    @Test fun `読み上げは分と秒で伝える`() = assertEquals("残り 24分 59秒", remainingDescription(1499))
}
