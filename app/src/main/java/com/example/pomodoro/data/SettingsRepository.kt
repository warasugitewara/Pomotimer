package com.example.pomodoro.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    // ファイルが壊れていたら既定値からやり直す（起動のたびに落ち続けるのを防ぐ）
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

/**
 * DataStore の書き込みは必ずこれを通す。edit の中身は呼び出し元のスレッドで動くため、
 * メインスレッドから呼ぶと、停止処理の runBlocking と互いに待ち合って固まることがある。
 * 1本に絞って、呼んだ順に書かれることも保証する。
 */
private val writeDispatcher = Dispatchers.IO.limitedParallelism(1)

internal suspend fun DataStore<Preferences>.write(transform: (MutablePreferences) -> Unit) {
    withContext(writeDispatcher) { edit { transform(it) } }
}

/** タスク名リストの区切り文字（ユーザー入力に現れない制御文字）。 */
private const val TASK_NAME_SEPARATOR = "\u001F"

/** 保存済みの値を読むための名前なので、文字列は変えない。 */
object SettingsKeys {
    val NOTIFICATION_ENABLED = booleanPreferencesKey("notification_enabled")
    val SOUND_ENABLED        = booleanPreferencesKey("sound_enabled")
    val VIBRATION_ENABLED    = booleanPreferencesKey("vibration_enabled")
    val APP_THEME            = stringPreferencesKey("app_theme")
    val CUSTOM_BG_COLOR      = stringPreferencesKey("custom_bg_color")
    val CUSTOM_TEXT_COLOR    = stringPreferencesKey("custom_text_color")
    val CUSTOM_ACCENT_COLOR  = stringPreferencesKey("custom_accent_color")
    val DISCORD_RPC_ENABLED  = booleanPreferencesKey("discord_rpc_enabled")
    val DISCORD_BRIDGE_HOST  = stringPreferencesKey("discord_bridge_host")
    val DISCORD_BRIDGE_PORT  = stringPreferencesKey("discord_bridge_port")
    val DISCORD_BRIDGE_HTTPS = booleanPreferencesKey("discord_bridge_https")
    val DISCORD_BRIDGE_TOKEN = stringPreferencesKey("discord_bridge_token")
    val AUTO_START_BREAK     = booleanPreferencesKey("auto_start_break")
    val AUTO_START_WORK      = booleanPreferencesKey("auto_start_work")
    val TASK_NAMES           = stringPreferencesKey("task_names")
}

/** Waras-discordRPC ブリッジへの接続設定。 */
data class DiscordSettings(
    val enabled: Boolean = false,
    val host: String = "",
    val port: String = DEFAULT_PORT,
    val useHttps: Boolean = false,
    val token: String = ""
) {
    companion object {
        /** ブリッジの既定ポート。 */
        const val DEFAULT_PORT = "13520"
    }
}

/** 設定画面で変えられる値の全体。既定値は未保存時の値と同じ。 */
data class AppSettings(
    val notificationEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val autoStartBreak: Boolean = false,
    val autoStartWork: Boolean = false,
    val themeName: String = "LIGHT",
    val customBg: String = "#FAFAFA",
    val customText: String = "#212121",
    val customAccent: String = "#E53935",
    val discord: DiscordSettings = DiscordSettings(),
    val taskNames: List<String> = emptyList()
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.settingsDataStore)

    /** タイマーのスナップショットも同じファイルに書かれるため、設定が変わったときだけ流す。 */
    val settings: Flow<AppSettings> = dataStore.data.map(::toSettings).distinctUntilChanged()

    suspend fun current(): AppSettings = settings.first()

    /** [SettingsKeys] の値を1つ保存する。 */
    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        dataStore.write { it[key] = value }
    }

    suspend fun addTaskName(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        editTaskNames { if (trimmed in it) it else it + trimmed }
    }

    suspend fun removeTaskName(name: String) = editTaskNames { it - name }

    private suspend fun editTaskNames(transform: (List<String>) -> List<String>) {
        dataStore.write { prefs ->
            val next = transform(prefs.taskNames())
            if (next.isEmpty()) prefs.remove(SettingsKeys.TASK_NAMES)
            else prefs[SettingsKeys.TASK_NAMES] = next.joinToString(TASK_NAME_SEPARATOR)
        }
    }

    private fun toSettings(p: Preferences): AppSettings {
        val https = p[SettingsKeys.DISCORD_BRIDGE_HTTPS] ?: false
        val defaults = AppSettings()
        return AppSettings(
            notificationEnabled = p[SettingsKeys.NOTIFICATION_ENABLED] ?: defaults.notificationEnabled,
            soundEnabled        = p[SettingsKeys.SOUND_ENABLED] ?: defaults.soundEnabled,
            vibrationEnabled    = p[SettingsKeys.VIBRATION_ENABLED] ?: defaults.vibrationEnabled,
            autoStartBreak      = p[SettingsKeys.AUTO_START_BREAK] ?: defaults.autoStartBreak,
            autoStartWork       = p[SettingsKeys.AUTO_START_WORK] ?: defaults.autoStartWork,
            themeName           = p[SettingsKeys.APP_THEME] ?: defaults.themeName,
            customBg            = p[SettingsKeys.CUSTOM_BG_COLOR] ?: defaults.customBg,
            customText          = p[SettingsKeys.CUSTOM_TEXT_COLOR] ?: defaults.customText,
            customAccent        = p[SettingsKeys.CUSTOM_ACCENT_COLOR] ?: defaults.customAccent,
            discord = DiscordSettings(
                enabled  = p[SettingsKeys.DISCORD_RPC_ENABLED] ?: false,
                host     = p[SettingsKeys.DISCORD_BRIDGE_HOST] ?: "",
                // 未保存かつ HTTPS の場合はリバースプロキシ(443)想定の空ポートを維持する
                port     = p[SettingsKeys.DISCORD_BRIDGE_PORT] ?: if (https) "" else DiscordSettings.DEFAULT_PORT,
                useHttps = https,
                token    = p[SettingsKeys.DISCORD_BRIDGE_TOKEN] ?: ""
            ),
            taskNames = p.taskNames()
        )
    }

    private fun Preferences.taskNames(): List<String> =
        this[SettingsKeys.TASK_NAMES]?.split(TASK_NAME_SEPARATOR)?.filter { it.isNotBlank() }.orEmpty()
}
