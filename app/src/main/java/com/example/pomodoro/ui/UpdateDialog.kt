package com.example.pomodoro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.pomodoro.R
import com.example.pomodoro.update.ApkInstaller
import com.example.pomodoro.update.RELEASES_PAGE
import com.example.pomodoro.update.UpdateInfo
import kotlinx.coroutines.launch

private enum class UpdateStage { PROMPT, DOWNLOADING, ERROR }

@Composable
fun UpdateDialog(
    info: UpdateInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val openReleasePage = { uriHandler.openUri(RELEASES_PAGE); onDismiss() }
    val scope = rememberCoroutineScope()
    var stage by remember { mutableStateOf(UpdateStage.PROMPT) }
    var progress by remember { mutableFloatStateOf(0f) }

    AlertDialog(
        onDismissRequest = { if (stage != UpdateStage.DOWNLOADING) onDismiss() },
        icon = { Icon(painterResource(R.drawable.ic_system_update), null) },
        title = { Text("アップデートあり") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("新バージョン v${info.version} が公開されています。")
                when (stage) {
                    UpdateStage.DOWNLOADING -> {
                        if (progress >= 0f) {
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                            Text("ダウンロード中… ${(progress * 100).toInt()}%")
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text("ダウンロード中…")
                        }
                    }
                    UpdateStage.ERROR ->
                        Text("ダウンロードに失敗しました。リリースページから手動で更新してください。",
                            color = MaterialTheme.colorScheme.error)
                    else -> {}
                }
            }
        },
        confirmButton = {
            when (stage) {
                UpdateStage.DOWNLOADING -> {}
                UpdateStage.ERROR ->
                    Button(onClick = openReleasePage) { Text("リリースページ") }
                else -> {
                    if (info.apkUrl != null) {
                        Button(onClick = {
                            stage = UpdateStage.DOWNLOADING
                            scope.launch {
                                try {
                                    val apk = ApkInstaller.download(context, info.apkUrl) { progress = it }
                                    ApkInstaller.install(context, apk)
                                    onDismiss()
                                } catch (_: Exception) {
                                    stage = UpdateStage.ERROR
                                }
                            }
                        }) { Text("ダウンロードしてインストール") }
                    } else {
                        Button(onClick = openReleasePage) { Text("リリースページ") }
                    }
                }
            }
        },
        dismissButton = {
            if (stage != UpdateStage.DOWNLOADING) {
                TextButton(onClick = onDismiss) { Text("後で") }
            }
        }
    )
}
