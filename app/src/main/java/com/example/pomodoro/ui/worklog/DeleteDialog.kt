package com.example.pomodoro.ui.worklog

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.pomodoro.domain.WorkLogStats

/** 確認を待っている削除。 */
internal sealed interface DeleteTarget {
    val title: String
    val message: String
    fun delete(actions: WorkLogActions)

    data class Log(val id: Long) : DeleteTarget {
        override val title = "ログを削除"
        override val message = "このログエントリを削除しますか？"
        override fun delete(actions: WorkLogActions) = actions.deleteLog(id)
    }

    data class Day(val date: String) : DeleteTarget {
        override val title = "この日のログを削除"
        override val message =
            "${WorkLogStats.displayDate(date)} のログをすべて削除しますか？\nこの操作は取り消せません。"
        override fun delete(actions: WorkLogActions) = actions.deleteDay(date)
    }

    data object All : DeleteTarget {
        override val title = "全ログを削除"
        override val message = "すべての作業ログを削除しますか？\nこの操作は取り消せません。"
        override fun delete(actions: WorkLogActions) = actions.deleteAll()
    }
}

@Composable
internal fun ConfirmDeleteDialog(target: DeleteTarget, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(target.title) },
        text = { Text(target.message) },
        confirmButton = {
            TextButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onConfirm()
                    onDismiss()
                }
            ) { Text("削除", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } }
    )
}
