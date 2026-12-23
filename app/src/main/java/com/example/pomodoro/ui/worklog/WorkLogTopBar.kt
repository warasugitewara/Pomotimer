package com.example.pomodoro.ui.worklog

import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.example.pomodoro.R

/** [day] が null の間（読み込み中）は、削除する対象が無いものとして扱う。 */
@Composable
internal fun WorkLogTopBar(day: WorkLogDay?, onDelete: (DeleteTarget) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val error = MaterialTheme.colorScheme.error

    TopAppBar(
        title = { Text("作業ログ", fontWeight = FontWeight.Bold) },
        actions = {
            IconButton(onClick = { expanded = true }) {
                Icon(painterResource(R.drawable.ic_more_vert), contentDescription = "メニュー")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(
                    text = { Text("この日のログを削除") },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_delete_sweep), null) },
                    onClick = {
                        expanded = false
                        day?.let { onDelete(DeleteTarget.Day(it.date)) }
                    },
                    enabled = day != null && day.logs.isNotEmpty()
                )
                DropdownMenuItem(
                    text = { Text("全ログを削除", color = error) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_delete_forever), null, tint = error) },
                    onClick = {
                        expanded = false
                        onDelete(DeleteTarget.All)
                    },
                    enabled = day != null && day.hasAnyLogs
                )
            }
        }
    )
}
