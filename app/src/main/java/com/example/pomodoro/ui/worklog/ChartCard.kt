package com.example.pomodoro.ui.worklog

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ChartCard(
    chart: WorkLogChart,
    chartState: BarChartState,
    actions: WorkLogActions,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("ポモドーロ推移", style = MaterialTheme.typography.titleSmall)
                SegmentedChoice(listOf("7日" to 7, "30日" to 30), chart.rangeDays, actions::setRange)
            }
            Spacer(Modifier.height(8.dp))
            SegmentedChoice(
                options = listOf("日別" to false, "曜日別" to true),
                selected = chart.groupByWeekday,
                onSelect = actions::setGroupByWeekday,
                modifier = Modifier.align(Alignment.End),
                labelSize = 12.sp
            )
            Spacer(Modifier.height(4.dp))
            Crossfade(
                targetState = chart.bars.all { it.pomodoros == 0 },
                modifier = Modifier.fillMaxWidth().height(200.dp),
                animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                label = "chart"
            ) { empty ->
                if (empty) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("まだデータがありません", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    PomodoroBarChart(chart.bars, chartState, Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun <T> SegmentedChoice(
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    labelSize: TextUnit = TextUnit.Unspecified
) {
    val haptics = LocalHapticFeedback.current
    SingleChoiceSegmentedButtonRow(modifier) {
        options.forEachIndexed { index, (label, value) ->
            SegmentedButton(
                selected = value == selected,
                onClick = {
                    if (value != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelect(value)
                },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size)
            ) { Text(label, fontSize = labelSize) }
        }
    }
}
