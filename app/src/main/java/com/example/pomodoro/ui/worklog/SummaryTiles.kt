package com.example.pomodoro.ui.worklog

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pomodoro.R
import com.example.pomodoro.domain.WorkLogStats
import com.example.pomodoro.ui.components.RollDirection
import com.example.pomodoro.ui.components.RollingText
import com.example.pomodoro.ui.theme.JetBrainsMono
import com.example.pomodoro.ui.theme.PomotimerTheme

/** 期間別の完了数と、連続日数・総作業・最長集中。 */
@Composable
internal fun SummaryTiles(summary: WorkLogSummary, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PeriodTile("今日", summary.periods.today, Modifier.weight(1f))
            PeriodTile("今週", summary.periods.week, Modifier.weight(1f))
            PeriodTile("今月", summary.periods.month, Modifier.weight(1f))
            PeriodTile("累計", summary.totalPomodoros, Modifier.weight(1f))
        }
        val colors = MaterialTheme.colorScheme
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(R.drawable.ic_fire, summary.streak.toLong(), "", "日連続", colors.primary, Modifier.weight(1f))
            StatTile(
                R.drawable.ic_schedule, summary.totalWorkSeconds / 3600, "h", "総作業", colors.tertiary, Modifier.weight(1f)
            )
            StatTile(
                R.drawable.ic_trophy, summary.longestFocusSeconds / 60, "min", "最長集中", colors.secondary,
                Modifier.weight(1f)
            )
        }
    }
}

/** 増えたときは上へ、減ったとき（ログの削除）は下へ転がる数字。 */
@Composable
internal fun RollingNumber(value: Long, fontSize: TextUnit, unit: String = "") {
    RollingText(
        text = "$value$unit",
        style = LocalTextStyle.current.copy(
            fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = fontSize
        ),
        direction = if (rememberTrend(value) < 0) RollDirection.Down else RollDirection.Up
    )
}

@Composable
private fun PeriodTile(label: String, pomodoros: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        RollingNumber(pomodoros.toLong(), fontSize = 18.sp)
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatTile(
    @DrawableRes icon: Int,
    value: Long,
    unit: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {},
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.08f))
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(painterResource(icon), null, tint = color, modifier = Modifier.size(22.dp))
            RollingNumber(value, fontSize = 20.sp, unit = unit)
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SummaryTilesPreview() = PomotimerTheme {
    SummaryTiles(
        WorkLogSummary(
            periods = WorkLogStats.PeriodTotals(3, 18, 64),
            totalPomodoros = 412, totalWorkSeconds = 620_000, longestFocusSeconds = 3_000, streak = 9
        )
    )
}
