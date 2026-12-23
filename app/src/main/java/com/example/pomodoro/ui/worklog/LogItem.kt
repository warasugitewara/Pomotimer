package com.example.pomodoro.ui.worklog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pomodoro.R
import com.example.pomodoro.data.WorkLog
import com.example.pomodoro.ui.theme.PomotimerTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun LogItem(log: WorkLog, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val isWork = log.sessionType == "WORK"
    val time = timeFormat.format(Instant.ofEpochMilli(log.timestamp).atZone(ZoneId.systemDefault()))

    ListItem(
        modifier = modifier,
        leadingContent = { SessionIcon(isWork) },
        supportingContent = {
            Text("$time  •  ${log.actualSeconds / 60}m ${log.actualSeconds % 60}s  •  Lap ${log.lapNumber}")
        },
        trailingContent = {
            IconButton(onClick = onDelete) {
                Icon(
                    painterResource(R.drawable.ic_delete), "削除",
                    modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                )
            }
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                log.taskName?.takeIf { it.isNotBlank() } ?: if (isWork) "Work Session" else "Break Session",
                fontWeight = FontWeight.SemiBold,
                // 長いタスク名に「中断」が押し出されないようにする
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!log.completed) {
                Spacer(Modifier.width(8.dp))
                InterruptedBadge()
            }
        }
    }
}

@Composable
private fun SessionIcon(isWork: Boolean) {
    val color = if (isWork) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    Surface(color = color.copy(alpha = 0.1f), shape = CircleShape, modifier = Modifier.size(40.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painterResource(if (isWork) R.drawable.ic_timer else R.drawable.ic_coffee), null,
                tint = color, modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun InterruptedBadge() {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = CircleShape) {
        Text(
            "中断",
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Preview
@Composable
private fun LogItemPreview() = PomotimerTheme {
    LogItem(
        WorkLog(
            id = 1, timestamp = 0, sessionType = "WORK", plannedSeconds = 1500, actualSeconds = 754,
            completed = false, lapNumber = 2, taskName = "数学"
        ),
        onDelete = {}
    )
}
