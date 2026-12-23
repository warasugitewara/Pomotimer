package com.example.pomodoro.ui.timer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.pomodoro.R

@Composable
internal fun QuickSettings(
    workMinutes: Int,
    breakMinutes: Int,
    longBreakMinutes: Int,
    longBreakInterval: Int,
    actions: TimerActions,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant.copy(alpha = 0.5f)),
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_tune), contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("クイック設定", style = MaterialTheme.typography.titleSmall)
            }
            ValueSlider("作業", workMinutes, 1..60, colors.primary, onCommit = actions::setWorkDuration)
            ValueSlider("休憩", breakMinutes, 1..60, colors.secondary, onCommit = actions::setBreakDuration)
            ValueSlider("長休憩", longBreakMinutes, 1..120, colors.tertiary, onCommit = actions::setLongBreakDuration)
            ValueSlider(
                "長休憩までの回数", longBreakInterval, 2..10, colors.tertiary,
                unit = "回", onCommit = actions::setLongBreakInterval
            )
        }
    }
}
