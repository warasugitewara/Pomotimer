package com.example.pomodoro.ui.timer

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.example.pomodoro.R

/**
 * 登録済みタスクからの選択式ドロップダウン。「タスクなし」も選択でき、
 * メニュー内からプリセットの追加・削除ができる。作業実行中は変更不可。
 */
@Composable
internal fun TaskSelector(
    selected: String?,
    options: List<String>,
    enabled: Boolean,
    actions: TimerActions,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    val expanded = menuOpen && enabled

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) menuOpen = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selected ?: "タスクなし",
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text("タスク（任意）") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled)
                .fillMaxWidth(0.85f)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("タスクなし") },
                leadingIcon = { SelectedMark(selected == null) },
                onClick = { actions.selectTask(null); menuOpen = false }
            )
            options.forEach { name ->
                key(name) {
                    DropdownMenuItem(
                        text = { Text(name) },
                        leadingIcon = { SelectedMark(selected == name) },
                        trailingIcon = {
                            RemoveButton(name) {
                                actions.removeTask(name)
                                if (selected == name) actions.selectTask(null)
                            }
                        },
                        onClick = { actions.selectTask(name); menuOpen = false }
                    )
                }
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("新しいタスクを追加…") },
                leadingIcon = { Icon(painterResource(R.drawable.ic_add), contentDescription = null) },
                onClick = { menuOpen = false; showAddDialog = true }
            )
        }
    }

    if (showAddDialog) {
        AddTaskDialog(
            onConfirm = { name ->
                actions.addTask(name)
                actions.selectTask(name)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
private fun SelectedMark(isSelected: Boolean) {
    Icon(
        painterResource(R.drawable.ic_check),
        contentDescription = null,
        tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
    )
}

@Composable
private fun RemoveButton(name: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            painterResource(R.drawable.ic_close),
            contentDescription = "$name を削除",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
