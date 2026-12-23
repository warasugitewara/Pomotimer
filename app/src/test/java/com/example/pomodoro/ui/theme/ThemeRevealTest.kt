package com.example.pomodoro.ui.theme

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ThemeRevealTest {

    @get:Rule
    val rule = createComposeRule()

    private data class Theme(val name: String, val color: Color)

    private val red = Theme("red", Color.Red)
    private val green = Theme("green", Color.Green)
    private val blue = Theme("blue", Color.Blue)

    private var theme by mutableStateOf(red)
    /** content に渡された順。 */
    private val shown = mutableListOf<Theme>()
    /** content の中で remember が作り直された回数。 */
    private var created = 0
    private var clicks = 0

    private fun setContent() {
        rule.setContent {
            ThemeReveal(theme, revealKey = theme.name) { applied ->
                remember { created++ }
                SideEffect { if (shown.lastOrNull() != applied) shown += applied }
                Box(Modifier.size(100.dp).testTag("content").background(applied.color).clickable { clicks++ })
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun switchTo(next: Theme) {
        rule.runOnIdle { theme = next }
        rule.waitForIdle()
    }

    /** 1フレーム進めて描き、左上・中央の色を返す。画像に描き出すことで、古い画面の撮影も実際に動く。 */
    private fun nextFrame(): Pair<Color, Color> {
        rule.mainClock.advanceTimeByFrame()
        val pixels = rule.onRoot().captureToImage().toPixelMap()
        return pixels[0, 0] to pixels[pixels.width / 2, pixels.height / 2]
    }

    private fun advanceUntil(pixels: Pair<Color, Color>) {
        repeat(60) { if (nextFrame() == pixels) return }
        fail("$pixels にならない")
    }

    private fun framesUntilSettled(): List<Pair<Color, Color>> = List(60) { nextFrame() }

    /** 中央から新しい色が広がり、角は後から変わる。中身の状態は作り直されない。 */
    @Test
    fun newThemeGrowsFromCenter() {
        setContent()
        switchTo(green)
        val frames = framesUntilSettled()

        assertEquals(red.color to red.color, frames.first())
        assertTrue(red.color to green.color in frames)
        assertFalse(green.color to red.color in frames)
        assertEquals(green.color to green.color, frames.last())
        assertEquals(listOf(red, green), shown)
        assertEquals(1, created)
    }

    /** 触れた場所があれば、そこから広がる。 */
    @Test
    fun newThemeGrowsFromLastTouch() {
        setContent()
        rule.onNodeWithTag("content").performTouchInput { click(Offset(1f, 1f)) }
        switchTo(green)
        val frames = framesUntilSettled()

        assertTrue(green.color to red.color in frames)
        assertEquals(green.color to green.color, frames.last())
    }

    /** 広がっている途中で別のテーマにしても、残っていた古い画面は急に消えない。 */
    @Test
    fun interruptedRevealContinuesFromWhatIsVisible() {
        setContent()
        switchTo(green)
        advanceUntil(red.color to green.color)
        switchTo(blue)
        val frames = framesUntilSettled()

        assertEquals(red.color to green.color, frames.first())
        assertTrue(red.color to blue.color in frames)
        assertFalse(green.color to green.color in frames)
        assertEquals(blue.color to blue.color, frames.last())
    }

    /** 撮影の途中・広がり始め・広がっている途中と、割り込む場面をずらしても最後のテーマで終わる。 */
    @Test
    fun rapidSwitchesEndOnLastTheme() {
        setContent()
        listOf(green, blue, red, blue, green, blue, green).forEachIndexed { i, next ->
            switchTo(next)
            repeat(1 + i * 2) { nextFrame() }
        }
        assertEquals(green.color to green.color, framesUntilSettled().last())
        assertEquals(green, shown.last())
        assertEquals(1, created)
    }

    /** 次のテーマを撮っている間に元へ戻しても、途中の円は最後まで広がる。 */
    @Test
    fun returningDuringCaptureFinishesTheReveal() {
        setContent()
        switchTo(green)
        advanceUntil(red.color to green.color)
        switchTo(blue)
        nextFrame()
        switchTo(green)
        assertEquals(green.color to green.color, framesUntilSettled().last())
    }

    /** 描画されず撮影できないときも、あきらめて切り替わる。 */
    @Test
    fun switchesWithoutCaptureWhenNothingIsDrawn() {
        setContent()
        switchTo(green)
        rule.mainClock.advanceTimeBy(1_000)
        assertEquals(green, shown.last())
    }

    /** 名前が同じなら、撮影せずに色だけすぐ変わる。 */
    @Test
    fun sameKeyUpdatesImmediately() {
        setContent()
        val edited = red.copy(color = Color.Magenta)
        switchTo(edited)
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(listOf(red, edited), shown)
    }

    /** 触れた位置を調べても中身のタップは届く。 */
    @Test
    fun touchesStillReachContent() {
        setContent()
        rule.onNodeWithTag("content").performTouchInput { click() }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle { assertEquals(1, clicks) }
    }

    /** 円は一番遠い角まで届く。 */
    @Test
    fun circleReachesFarthestCorner() {
        assertEquals(50f, farthestCorner(Offset(0f, 0f), Size(30f, 40f)))
        assertEquals(25f, farthestCorner(Offset(15f, 20f), Size(30f, 40f)))
        assertEquals(50f, farthestCorner(Offset(30f, 40f), Size(30f, 40f)))
    }
}
