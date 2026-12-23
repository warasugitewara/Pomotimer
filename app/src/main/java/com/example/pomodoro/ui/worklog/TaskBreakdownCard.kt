package com.example.pomodoro.ui.worklog

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pomodoro.R
import com.example.pomodoro.data.TaskStat
import com.example.pomodoro.domain.WorkLogStats
import com.example.pomodoro.ui.theme.JetBrainsMono
import com.example.pomodoro.ui.theme.PomotimerTheme

private const val SHOWN_TASKS = 6

/**
 * タスクごとの累計を、最も多いタスクに対する割合の横棒で並べる。上位だけを出す。
 * [grown] は棒を伸ばし終えたかどうか。スクロールで戻るたびに伸び直さないよう呼び出し側で持つ。
 */
@Composable
internal fun TaskBreakdownCard(tasks: List<TaskStat>, grown: MutableState<Boolean>, modifier: Modifier = Modifier) {
    val top = tasks.take(SHOWN_TASKS)
    val max = top.maxOfOrNull { it.pomodoros }?.coerceAtLeast(1) ?: 1
    LaunchedEffect(grown) { grown.value = true }

    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(R.drawable.ic_work), null,
                    modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text("タスク別", style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(8.dp))
            top.forEachIndexed { rank, stat ->
                key(stat.taskName) {
                    TaskRow(stat, fraction = if (grown.value) stat.pomodoros.toFloat() / max else 0f, rank = rank)
                }
            }
        }
    }
}

@Composable
private fun TaskRow(stat: TaskStat, fraction: Float, rank: Int) {
    val motion = MaterialTheme.motionScheme
    val color = MaterialTheme.colorScheme.primary
    val barFraction = animateFloatAsState(fraction, motion.defaultSpatialSpec(), label = "taskBar")
    val shownRank = animateFloatAsState(rank.toFloat(), motion.defaultSpatialSpec(), label = "taskRank")

    Column(
        Modifier
            // 行の高さはどれも同じなので、配置は新しい順位へ即座に移し、見た目だけ元の順位から滑らせる
            .graphicsLayer { translationY = (shownRank.value - rank) * size.height }
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                stat.taskName,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(
                "${stat.pomodoros}🍅  ${WorkLogStats.duration(stat.workSeconds)}",
                fontFamily = JetBrainsMono,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(4.dp))
        Spacer(
            Modifier.fillMaxWidth().height(6.dp).drawBehind {
                val radius = CornerRadius(size.height / 2)
                drawRoundRect(color.copy(alpha = 0.12f), cornerRadius = radius)
                val width = size.width * barFraction.value.coerceIn(0f, 1f)
                drawRoundRect(color, size = Size(width, size.height), cornerRadius = radius)
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TaskBreakdownCardPreview() = PomotimerTheme {
    val tasks = listOf(TaskStat("数学", 12, 18_000), TaskStat("Pomotimer の改修", 7, 10_500), TaskStat("読書", 2, 3_000))
    TaskBreakdownCard(tasks, remember { mutableStateOf(true) })
}
