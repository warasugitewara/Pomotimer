package com.example.pomodoro.ui.worklog

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun WorkLogScreen() {
    val vm: WorkLogViewModel = viewModel(factory = WorkLogViewModel.Factory)
    val state by vm.state.collectAsStateWithLifecycle()
    WorkLogScreen(state = state, actions = vm)
}

@Composable
internal fun WorkLogScreen(state: WorkLogUiState?, actions: WorkLogActions) {
    var deleting by remember { mutableStateOf<DeleteTarget?>(null) }
    deleting?.let { target ->
        ConfirmDeleteDialog(target, onConfirm = { target.delete(actions) }, onDismiss = { deleting = null })
    }

    Scaffold(
        topBar = { WorkLogTopBar(day = state?.day, onDelete = { deleting = it }) }
    ) { padding ->
        // 読み込みが済むまで描かない。0 から実際の数字へ転がって見えるのを防ぐ
        if (state != null) {
            WorkLogList(state, actions, onDelete = { deleting = it }, modifier = Modifier.padding(padding))
        }
    }
}

@Composable
private fun WorkLogList(
    state: WorkLogUiState,
    actions: WorkLogActions,
    onDelete: (DeleteTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val day = state.day
    val listState = rememberLazyListState()
    val slide = rememberDaySlide(day.date)
    val reservedHeight = rememberReservedHeight(listState, day.date, day.logs.size)
    // 画面外へスクロールした項目は破棄されるので、出現アニメーションの状態はリストの外で持つ
    val chartState = rememberBarChartState()
    val taskBarsGrown = remember { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
    ) {
        item(key = "numbers") {
            SummaryTiles(state.summary, glide().padding(horizontal = 16.dp))
        }
        item(key = "chart") {
            ChartCard(state.chart, chartState, actions, glide().padding(horizontal = 16.dp).padding(top = 16.dp))
        }
        if (state.summary.tasks.isNotEmpty()) {
            item(key = "tasks") {
                TaskBreakdownCard(
                    state.summary.tasks, taskBarsGrown, glide().padding(horizontal = 16.dp).padding(top = 16.dp)
                )
            }
        }
        item(key = "dayHeader") {
            SectionHeader("日別の記録", glide().padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
        }
        item(key = DAY_NAVIGATION_KEY) {
            DayNavigation(day, actions::selectDate, glide().padding(horizontal = 16.dp, vertical = 8.dp))
        }

        // 1日分を AnimatedContent で包むと全件が一度に組み立てられるため、項目ごとに同じ量だけ滑らせる
        if (day.logs.isEmpty()) {
            item(key = "empty-${day.date}") { EmptyDay(glide().slideWithDay(slide)) }
        } else {
            item(key = "summary-${day.date}") {
                DaySummaryCard(
                    day.logs,
                    glide().slideWithDay(slide).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 16.dp)
                )
            }
            items(day.logs, key = { it.id }) { log ->
                LogItem(log, onDelete = { onDelete(DeleteTarget.Log(log.id)) }, glide().slideWithDay(slide))
            }
        }
        item(key = "reserved") { Spacer(Modifier.fillMaxWidth().heightInPixels(reservedHeight)) }
    }
}

/** 出入りはフェード、並びの変化は滑らせる。 */
@Composable
private fun LazyItemScope.glide(): Modifier = with(MaterialTheme.motionScheme) {
    Modifier.animateItem(
        fadeInSpec = defaultEffectsSpec(),
        placementSpec = defaultSpatialSpec(),
        fadeOutSpec = fastEffectsSpec()
    )
}

private fun Modifier.slideWithDay(slide: () -> Float) =
    graphicsLayer { translationX = slide() * size.width / 3 }
