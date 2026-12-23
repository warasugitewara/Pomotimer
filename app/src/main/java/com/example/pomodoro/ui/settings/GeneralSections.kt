package com.example.pomodoro.ui.settings

import androidx.compose.runtime.Composable
import com.example.pomodoro.R
import com.example.pomodoro.data.AppSettings
import com.example.pomodoro.data.SettingsKeys

@Composable
internal fun NotificationSection(settings: AppSettings, actions: SettingsActions) {
    SectionHeader("通知・アラート")
    ToggleRow(R.drawable.ic_notifications, "プッシュ通知", "セッション終了を通知", settings.notificationEnabled) {
        actions.set(SettingsKeys.NOTIFICATION_ENABLED, it)
    }
    ToggleRow(R.drawable.ic_volume_up, "サウンド", "アラーム音を有効化", settings.soundEnabled) {
        actions.set(SettingsKeys.SOUND_ENABLED, it)
    }
    ToggleRow(R.drawable.ic_vibration, "バイブレーション", "終了時に振動", settings.vibrationEnabled) {
        actions.set(SettingsKeys.VIBRATION_ENABLED, it)
    }
}

@Composable
internal fun CycleSection(settings: AppSettings, actions: SettingsActions) {
    SectionHeader("サイクル")
    ToggleRow(R.drawable.ic_play_circle, "休憩を自動開始", "作業終了後、操作なしで休憩を開始", settings.autoStartBreak) {
        actions.set(SettingsKeys.AUTO_START_BREAK, it)
    }
    ToggleRow(R.drawable.ic_play_circle, "作業を自動開始", "休憩終了後、操作なしで作業を開始", settings.autoStartWork) {
        actions.set(SettingsKeys.AUTO_START_WORK, it)
    }
}
