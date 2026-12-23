package com.example.pomodoro.ui.settings

import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.pomodoro.data.AppSettings
import com.example.pomodoro.data.DiscordSettings
import com.example.pomodoro.data.SettingsRepository
import com.example.pomodoro.discord.ConnectionTestResult
import com.example.pomodoro.discord.DiscordRpc
import com.example.pomodoro.discord.RpcSendStatus
import com.example.pomodoro.data.SettingsKeys
import com.example.pomodoro.ui.appViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 接続テストの進み具合。 */
sealed interface ConnectionTest {
    data object Idle : ConnectionTest
    data object Running : ConnectionTest
    data class Done(val result: ConnectionTestResult) : ConnectionTest
}

/** 設定画面からの操作。 */
interface SettingsActions {
    /** [SettingsKeys] の値を1つ保存する。 */
    fun <T> set(key: Preferences.Key<T>, value: T)
    fun setDiscordEnabled(enabled: Boolean)
    fun testConnection(discord: DiscordSettings)
}

class SettingsViewModel(
    private val settings: SettingsRepository,
    private val discordRpc: DiscordRpc
) : ViewModel(), SettingsActions {

    /** 最初の読み込みが終わるまで null。 */
    val state: StateFlow<AppSettings?> = settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val rpcSendStatus: StateFlow<RpcSendStatus?> = discordRpc.lastSendStatus

    private val _connectionTest = MutableStateFlow<ConnectionTest>(ConnectionTest.Idle)
    val connectionTest: StateFlow<ConnectionTest> = _connectionTest.asStateFlow()

    override fun <T> set(key: Preferences.Key<T>, value: T) {
        viewModelScope.launch { settings.set(key, value) }
    }

    override fun setDiscordEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val wasEnabled = settings.current().discord.enabled
            settings.set(SettingsKeys.DISCORD_RPC_ENABLED, enabled)
            // 実行中に OFF にすると PC 側の有効期限まで表示が残るため、ここで消す
            if (wasEnabled && !enabled) discordRpc.clear(onDisabled = true)
        }
    }

    override fun testConnection(discord: DiscordSettings) {
        viewModelScope.launch {
            _connectionTest.value = ConnectionTest.Running
            _connectionTest.value = ConnectionTest.Done(discordRpc.testConnection(discord))
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = appViewModelFactory {
            SettingsViewModel(it.container.settings, it.container.discordRpc)
        }
    }
}
