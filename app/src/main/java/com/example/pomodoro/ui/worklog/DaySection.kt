package com.example.pomodoro.ui.worklog

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pomodoro.R
import com.example.pomodoro.data.WorkLog
import com.example.pomodoro.domain.WorkLogStats

@Composable
internal fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 1.sp,
        modifier = modifier
    )
}

/** 記録のある前後の日へ移るバー。 */
@Composable
internal fun DayNavigation(day: WorkLogDay, onSelectDate: (String) -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        ),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            DayButton(R.drawable.ic_chevron_left, "前の日", day.previousDate, onSelectDate)
            DateLabel(day.date, Modifier.weight(1f))
            DayButton(R.drawable.ic_chevron_right, "次の日", day.nextDate, onSelectDate)
        }
    }
}

@Composable
private fun DayButton(@DrawableRes icon: Int, label: String, date: String?, onSelectDate: (String) -> Unit) {
    val haptics = LocalHapticFeedback.current
    IconButton(
        onClick = {
            if (date != null) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onSelectDate(date)
            }
        },
        enabled = date != null
    ) { Icon(painterResource(icon), label) }
}

@Composable
private fun DateLabel(date: String, modifier: Modifier = Modifier) {
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    AnimatedContent(
        targetState = date,
        modifier = modifier,
        transitionSpec = {
            val sign = if (targetState > initialState) 1 else -1
            (slideInHorizontally(spatial) { sign * it / 3 } + fadeIn(effects)) togetherWith
                (slideOutHorizontally(spatial) { -sign * it / 3 } + fadeOut(effects)) using SizeTransform(clip = false)
        },
        contentAlignment = Alignment.Center,
        label = "date"
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                WorkLogStats.displayDate(it),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
internal fun EmptyDay(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            painterResource(R.drawable.ic_history), null,
            modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
        )
        Text("この日の記録はありません", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun DaySummaryCard(logs: List<WorkLog>, modifier: Modifier = Modifier) {
    val work = logs.filter { it.sessionType == "WORK" }
    val breaks = logs.filter { it.sessionType == "BREAK" || it.sessionType == "LONG_BREAK" }
    val colors = MaterialTheme.colorScheme

    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(20.dp), horizontalArrangement = Arrangement.SpaceAround) {
            SummaryItem(R.drawable.ic_timer, work.count { it.completed }.toLong(), "", "Pomos", colors.primary)
            SummaryItem(R.drawable.ic_work, work.sumOf { it.actualSeconds } / 60, "m", "Work", colors.secondary)
            SummaryItem(R.drawable.ic_coffee, breaks.sumOf { it.actualSeconds } / 60, "m", "Break", colors.tertiary)
        }
    }
}

@Composable
private fun SummaryItem(@DrawableRes icon: Int, value: Long, unit: String, label: String, color: Color) {
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(painterResource(icon), null, tint = color, modifier = Modifier.size(24.dp))
        RollingNumber(value, fontSize = 20.sp, unit = unit)
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
