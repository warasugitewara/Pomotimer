package com.example.pomodoro

import android.app.Application
import android.content.Context
import com.example.pomodoro.data.AppDatabase
import com.example.pomodoro.data.SettingsRepository
import com.example.pomodoro.data.TimerSnapshotStore
import com.example.pomodoro.discord.DiscordRpc

/** アプリ全体で1つだけ持つもの。この規模では DI ライブラリより手書きの方が見通しがよい。 */
class AppContainer(context: Context) {
    val settings = SettingsRepository(context)
    val timerSnapshots = TimerSnapshotStore(context)
    val database by lazy { AppDatabase.create(context) }
    val discordRpc = DiscordRpc(settings)
}

class PomotimerApplication : Application() {
    val container by lazy { AppContainer(this) }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as PomotimerApplication).container
