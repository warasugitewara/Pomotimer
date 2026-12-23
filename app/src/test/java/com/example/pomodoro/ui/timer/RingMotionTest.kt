package com.example.pomodoro.ui.timer

import android.app.Application
import android.os.SystemClock
import androidx.compose.animation.core.spring
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class RingMotionTest {
    private val scale = object : MotionDurationScale {
        override var scaleFactor = 1f
    }

    @get:Rule val rule = createComposeRule(ComposeUiTestConfig(effectContext = scale))

    private fun running(totalMillis: Long) =
        RingAnchor(totalMillis, SystemClock.elapsedRealtime() + totalMillis, remainingMillis = 0)

    private fun advance(millis: Long) = repeat((millis / 50).toInt()) {
        ShadowSystemClock.advanceBy(Duration.ofMillis(50))
        rule.mainClock.advanceTimeBy(50)
    }

    private fun show(anchor: RingAnchor): Pair<RingMotion, (RingAnchor) -> Unit> {
        val current = mutableStateOf(anchor)
        lateinit var motion: RingMotion
        rule.setContent { motion = rememberRingMotion(current.value, 288.dp) }
        rule.waitForIdle()
        return motion to { current.value = it }
    }

    @Test fun `切り替えた直後は直前の長さのままで そこから動き始める`() = checkContinuity()

    // suspend ラムダはクラスになり、関数名がファイル名に入る。日本語を扱えない環境でも通るよう分ける
    private fun checkContinuity() = runBlocking {
        val motion = RingMotion(RingAnchor(60_000, null, 15_000), nowElapsed = 0)
        val job = launch(BroadcastFrameClock(), start = CoroutineStart.UNDISPATCHED) {
            motion.moveTo(RingAnchor(300_000, null, 300_000), nowElapsed = 0, spec = spring())
        }
        assertEquals(90f, motion.sweepDegrees(), 1e-3f)
        assertTrue(motion.isSettling)
        job.cancel()
    }

    @Test fun `実行中は時刻に沿って減り 波が流れる`() {
        val (motion, _) = show(running(60_000))
        advance(6_000)
        assertEquals(324f, motion.sweepDegrees(), 1f)
        assertTrue(motion.wavePhase > 0f)
    }

    @Test fun `アニメーション無効では波を流さず 残りだけ減る`() {
        scale.scaleFactor = 0f
        val (motion, _) = show(running(60_000))
        advance(6_000)
        assertEquals(324f, motion.sweepDegrees(), 1f)
        assertEquals(0f, motion.wavePhase, 0f)
    }

    @Test fun `止めると更新も止まる`() {
        val (motion, setAnchor) = show(running(60_000))
        advance(1_000)
        setAnchor(RingAnchor(60_000, null, 59_000))
        rule.waitForIdle()
        advance(2_000)
        val phase = motion.wavePhase
        advance(2_000)
        assertEquals(phase, motion.wavePhase, 0f)
        assertEquals(354f, motion.sweepDegrees(), 1e-3f)
    }
}
