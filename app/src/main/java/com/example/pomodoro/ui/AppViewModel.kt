package com.example.pomodoro.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.pomodoro.BuildConfig
import com.example.pomodoro.data.AppSettings
import com.example.pomodoro.data.SettingsRepository
import com.example.pomodoro.update.UpdateInfo
import com.example.pomodoro.update.fetchLatestRelease
import com.example.pomodoro.update.isNewerVersion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 画面をまたいで使うテーマと、起動時の更新確認。 */
class AppViewModel(settings: SettingsRepository, checkForUpdate: Boolean) : ViewModel() {

    data class ThemeSettings(val name: String, val bg: String, val text: String, val accent: String)

    /** 読み込みが終わるまで null。既定のライトテーマが一瞬見えるのを防ぐため、null の間は描画しない。 */
    val theme: StateFlow<ThemeSettings?> = settings.settings
        .map { it.toTheme() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _update = MutableStateFlow<UpdateInfo?>(null)
    /** 新しいリリースがあり、まだ「後で」を選んでいなければその情報。 */
    val update: StateFlow<UpdateInfo?> = _update.asStateFlow()

    init {
        if (checkForUpdate) viewModelScope.launch {
            _update.value = fetchLatestRelease()?.takeIf { isNewerVersion(it.version, BuildConfig.VERSION_NAME) }
        }
    }

    fun dismissUpdate() { _update.value = null }

    private fun AppSettings.toTheme() = ThemeSettings(themeName, customBg, customText, customAccent)

    companion object {
        // 更新で入るのはリリース版なので、別アプリとして入る dev / preview では確認しない
        val Factory: ViewModelProvider.Factory = appViewModelFactory {
            AppViewModel(it.container.settings, checkForUpdate = BuildConfig.BUILD_TYPE == "release")
        }
    }
}
