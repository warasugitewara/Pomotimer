package com.example.pomodoro.ui.worklog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import com.example.pomodoro.data.DailyStat
import com.example.pomodoro.data.TaskStat
import com.example.pomodoro.data.WorkLog
import com.example.pomodoro.domain.WorkLogStats
import com.example.pomodoro.ui.theme.PomotimerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkLogScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val today = LocalDate.of(2026, 12, 24)
    private val stats = (0L until 30).map { DailyStat(today.minusDays(it).toString(), ((it * 7 + 3) % 9).toInt(), 0) }
    private var state by mutableStateOf<WorkLogUiState?>(null)
    private val calls = mutableListOf<String>()

    private val actions = object : WorkLogActions {
        override fun selectDate(date: String) { calls += "select $date" }
        override fun setRange(days: Int) { showChart(days, state!!.chart.groupByWeekday) }
        override fun setGroupByWeekday(enabled: Boolean) { showChart(state!!.chart.rangeDays, enabled) }
        override fun deleteLog(id: Long) { calls += "log $id" }
        override fun deleteDay(date: String) { calls += "day $date" }
        override fun deleteAll() { calls += "all" }
    }

    private fun showChart(days: Int, weekday: Boolean, data: List<DailyStat> = stats) {
        val bars = if (weekday) WorkLogStats.weekdayBars(data, days, today) else WorkLogStats.dailyBars(data, days, today)
        state = state!!.copy(chart = WorkLogChart(days, weekday, bars))
    }

    private fun day(date: LocalDate, logs: Int, firstId: Long = 1) = WorkLogDay(
        date = date.toString(),
        logs = List(logs) {
            WorkLog(firstId + it, 0, "WORK", 1500, 1500, completed = it != 1, lapNumber = 1, taskName = "作業${firstId + it}")
        },
        previousDate = date.minusDays(1).toString(),
        nextDate = date.plusDays(1).toString(),
        hasAnyLogs = true
    )

    private fun start(
        day: WorkLogDay = day(today, 3),
        setContent: (@Composable () -> Unit) -> Unit = compose::setContent
    ) {
        state = WorkLogUiState(
            summary = WorkLogSummary(
                periods = WorkLogStats.PeriodTotals(3, 21, 99), totalPomodoros = 412, streak = 9,
                tasks = listOf(TaskStat("数学", 9, 13_500), TaskStat("読書", 4, 6_000))
            ),
            day = day
        )
        showChart(7, weekday = false)
        setContent { PomotimerTheme { WorkLogScreen(state, actions) } }
    }

    private fun scrollTo(key: Any) = compose.onNode(hasScrollToNodeAction()).performScrollToKey(key)

    @Test
    fun `表示範囲と集計単位を動いている途中で何度切り替えても落ちない`() {
        start()
        compose.mainClock.autoAdvance = false
        repeat(3) {
            listOf("30日", "曜日別", "7日", "日別", "30日", "7日").forEachIndexed { index, label ->
                compose.onNodeWithText(label).performClick()
                compose.mainClock.advanceTimeBy(16L * (index + 1) * (it + 1))
                compose.onNodeWithText("ポモドーロ推移").assertIsDisplayed()
            }
        }

        // 動いている最中に全件削除し、消えきる前に戻す
        compose.onNodeWithText("30日").performClick()
        compose.mainClock.advanceTimeBy(48)
        compose.runOnUiThread { showChart(30, weekday = false, data = emptyList()) }
        compose.mainClock.advanceTimeBy(64)
        compose.runOnUiThread { showChart(7, weekday = true) }
        compose.mainClock.advanceTimeBy(48)
        compose.runOnUiThread { showChart(7, weekday = false, data = emptyList()) }

        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithText("まだデータがありません").assertIsDisplayed()

        compose.runOnUiThread { showChart(30, weekday = false) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription(chartDescription(state!!.chart.bars)).assertIsDisplayed()
            .performTouchInput { click() }
        compose.waitForIdle()
    }

    @Test
    fun `動いている途中で画面が作り直されても表示できる`() {
        val restoration = StateRestorationTester(compose)
        start { restoration.setContent(it) }
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("30日").performClick()
        compose.mainClock.advanceTimeBy(64)
        compose.mainClock.autoAdvance = true
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithContentDescription(chartDescription(state!!.chart.bars)).assertIsDisplayed()
    }

    @Test
    fun `ログの削除は確認してから行う`() {
        start(day(today, 1, firstId = 42))
        scrollTo(42L)
        compose.onNodeWithContentDescription("削除").performClick()
        compose.onNodeWithText("このログエントリを削除しますか？").assertIsDisplayed()
        compose.onNodeWithText("キャンセル").performClick()
        assertEquals(emptyList<String>(), calls)

        compose.onNodeWithContentDescription("削除").performClick()
        compose.onNodeWithText("削除").performClick()
        assertEquals(listOf("log 42"), calls)
        compose.onNodeWithText("このログエントリを削除しますか？").assertDoesNotExist()
    }

    @Test
    fun `メニューからその日と全部を削除できる`() {
        start()
        compose.onNodeWithContentDescription("メニュー").performClick()
        compose.onNodeWithText("この日のログを削除").performClick()
        compose.onNodeWithText("2026年12月24日(木) のログをすべて削除しますか？\nこの操作は取り消せません。").assertIsDisplayed()
        compose.onNodeWithText("削除").performClick()

        compose.onNodeWithContentDescription("メニュー").performClick()
        compose.onNodeWithText("全ログを削除").performClick()
        compose.onNodeWithText("削除").performClick()
        assertEquals(listOf("day 2026-12-24", "all"), calls)
    }

    @Test
    fun `その日の記録が無ければその日の削除だけ選べない`() {
        start(day(today, 0))
        compose.onNodeWithContentDescription("メニュー").performClick()
        compose.onNodeWithText("この日のログを削除").assertIsNotEnabled()
        compose.onNodeWithText("全ログを削除").assertIsEnabled()
    }

    @Test
    fun `読み込み中はアプリバーだけを出す`() {
        compose.setContent { PomotimerTheme { WorkLogScreen(null, actions) } }
        compose.onNodeWithText("作業ログ").assertIsDisplayed()
        compose.onNodeWithText("ポモドーロ推移").assertDoesNotExist()
    }

    @Test
    fun `記録の少ない日へ移っても日付バーは動かない`() {
        start(day(today, 12))
        scrollTo(8L)
        compose.waitForIdle()
        val button = compose.onNodeWithContentDescription("前の日")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("日別の記録"))
        compose.waitForIdle()
        scrollTo(DAY_NAVIGATION_KEY)
        compose.waitForIdle()
        val before = button.getUnclippedBoundsInRoot().top

        button.performClick()
        assertEquals(listOf("select 2026-12-23"), calls)
        compose.runOnUiThread { state = state!!.copy(day = day(today.minusDays(1), 1, firstId = 100)) }
        compose.waitForIdle()
        compose.onNodeWithText("作業100").assertIsDisplayed()
        assertEquals(before.value, button.getUnclippedBoundsInRoot().top.value, 0.5f)

        // 最後の1件を消して空になっても同じ
        compose.runOnUiThread { state = state!!.copy(day = day(today.minusDays(1), 0)) }
        compose.waitForIdle()
        compose.onNodeWithText("この日の記録はありません").assertIsDisplayed()
        assertEquals(before.value, button.getUnclippedBoundsInRoot().top.value, 0.5f)

        // 上へ戻ると余分な高さは消え、末尾まで送っても元の位置には戻らない
        scrollTo("numbers")
        compose.waitForIdle()
        scrollTo(DAY_NAVIGATION_KEY)
        compose.waitForIdle()
        assertTrue(button.getUnclippedBoundsInRoot().top > before)
    }

    @Test
    fun `前の日と次の日を連打しても最後の日の記録だけが残る`() {
        start(day(today, 4))
        scrollTo(DAY_NAVIGATION_KEY)
        compose.mainClock.autoAdvance = false
        for (back in listOf(1L, 2, 3, 2, 1, 0, 1)) {
            compose.runOnUiThread { state = state!!.copy(day = day(today.minusDays(back), (back % 3).toInt(), 10 * back + 1)) }
            compose.mainClock.advanceTimeBy(40)
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithText("作業11").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("削除").assertCountEquals(1)
    }
}
