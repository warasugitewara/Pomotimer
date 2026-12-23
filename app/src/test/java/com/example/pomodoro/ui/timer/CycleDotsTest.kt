package com.example.pomodoro.ui.timer

import com.example.pomodoro.model.SessionMode.BREAK
import com.example.pomodoro.model.SessionMode.LONG_BREAK
import com.example.pomodoro.model.SessionMode.WORK
import com.example.pomodoro.ui.timer.CycleDot.CURRENT
import com.example.pomodoro.ui.timer.CycleDot.DONE
import com.example.pomodoro.ui.timer.CycleDot.UPCOMING
import org.junit.Assert.assertEquals
import org.junit.Test

class CycleDotsTest {
    @Test fun `作業中は次に埋まるドットが現在になる`() =
        assertEquals(listOf(DONE, CURRENT, UPCOMING, UPCOMING), cycleDots(4, 1, WORK))

    @Test fun `休憩中は現在のドットがない`() =
        assertEquals(listOf(DONE, UPCOMING, UPCOMING), cycleDots(3, 1, BREAK))

    @Test fun `長休憩中は数え直した後でもすべて完了`() =
        assertEquals(List(4) { DONE }, cycleDots(4, 0, LONG_BREAK))

    @Test fun `間隔を完了数より小さくしても壊れない`() =
        assertEquals(List(2) { DONE }, cycleDots(2, 3, WORK))

    @Test fun `間隔が1以下なら出さない`() = assertEquals(emptyList<CycleDot>(), cycleDots(1, 0, WORK))
}
