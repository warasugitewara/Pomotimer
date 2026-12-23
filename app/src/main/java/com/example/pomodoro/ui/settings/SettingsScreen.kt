package com.example.pomodoro.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pomodoro.data.AppSettings
import com.example.pomodoro.data.DiscordSettings
import com.example.pomodoro.discord.RpcSendResult
import com.example.pomodoro.discord.RpcSendStatus
import com.example.pomodoro.ui.theme.PomotimerTheme

@Composable
fun SettingsScreen() {
    val vm = viewModel<SettingsViewModel>(factory = SettingsViewModel.Factory)
    val settings by vm.state.collectAsStateWithLifecycle()
    val connectionTest by vm.connectionTest.collectAsStateWithLifecycle()
    val rpcSendStatus by vm.rpcSendStatus.collectAsStateWithLifecycle()

    SettingsContent(settings, connectionTest, rpcSendStatus, vm)
}

/** [settings] が null の間（読み込み中）は見出しだけを出し、既定値が一瞬見えるのを防ぐ。 */
@Composable
internal fun SettingsContent(
    settings: AppSettings?,
    connectionTest: ConnectionTest,
    rpcSendStatus: RpcSendStatus?,
    actions: SettingsActions
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("設定", fontWeight = FontWeight.Bold) }) }
    ) { innerPadding ->
        if (settings == null) return@Scaffold
        Column(
            Modifier
                .padding(innerPadding)
                .imePadding()
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            NotificationSection(settings, actions)
            Spacer(Modifier.height(16.dp))
            CycleSection(settings, actions)
            Spacer(Modifier.height(16.dp))
            ThemeSection(settings, actions)
            Spacer(Modifier.height(24.dp))
            DiscordSection(settings.discord, connectionTest, rpcSendStatus, actions)
            Spacer(Modifier.height(24.dp))
            AboutSection()
        }
    }
}

@Preview(heightDp = 1800)
@Composable
private fun SettingsPreview() {
    val actions = object : SettingsActions {
        override fun <T> set(key: Preferences.Key<T>, value: T) = Unit
        override fun setDiscordEnabled(enabled: Boolean) = Unit
        override fun testConnection(discord: DiscordSettings) = Unit
    }
    PomotimerTheme {
        SettingsContent(
            settings = AppSettings(themeName = "CUSTOM", discord = DiscordSettings(enabled = true, host = "192.168.1.10")),
            connectionTest = ConnectionTest.Running,
            rpcSendStatus = RpcSendStatus(RpcSendResult.SUCCESS, atMillis = 0),
            actions = actions
        )
    }
}
