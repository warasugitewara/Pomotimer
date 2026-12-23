package com.example.pomodoro.data

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.pomodoro.model.TimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** 前の版が残した記録と設定が、更新後もそのまま読めること。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class ExistingInstallTest {

    @get:Rule val folder = TemporaryFolder()
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val store = PreferenceDataStoreFactory.create(scope = scope) { java.io.File(folder.root, "s.preferences_pb") }

    @After fun tearDown() = scope.cancel()

    /** Room が作った表と同じ CREATE 文と identity_hash を、書き出し済みスキーマから取る。 */
    private fun createOldDatabase(version: Int, withTaskName: Boolean) {
        val file = context.getDatabasePath(AppDatabase.FILE_NAME).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val taskColumn = if (withTaskName) ", `taskName` TEXT" else ""
            db.execSQL(
                "CREATE TABLE `work_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `timestamp` INTEGER NOT NULL, " +
                    "`sessionType` TEXT NOT NULL, `plannedSeconds` INTEGER NOT NULL, `actualSeconds` INTEGER NOT NULL, " +
                    "`completed` INTEGER NOT NULL, `lapNumber` INTEGER NOT NULL$taskColumn)"
            )
            db.execSQL("INSERT INTO work_logs (timestamp, sessionType, plannedSeconds, actualSeconds, completed, lapNumber) VALUES (1000, 'WORK', 1500, 1500, 1, 3)")
            db.version = version
        }
    }

    private fun readLogs(): Pair<Int, Long> = runBlocking {
        val db = AppDatabase.create(context)
        try {
            db.workLogDao().getTotalPomodoros().first() to db.workLogDao().getTotalWorkSeconds().first()
        } finally { db.close() }
    }

    @Test fun version2DatabaseOpensWithItsLogs() {
        createOldDatabase(version = 2, withTaskName = true)
        assertEquals(1 to 1500L, readLogs())
    }

    @Test fun version1DatabaseIsMigrated() {
        createOldDatabase(version = 1, withTaskName = false)
        assertEquals(1 to 1500L, readLogs())
    }

    @Test fun settingsSavedBy182AreRead() = runBlocking {
        store.edit {
            it[stringPreferencesKey("app_theme")] = "CATPPUCCIN"
            it[booleanPreferencesKey("sound_enabled")] = false
            it[booleanPreferencesKey("discord_rpc_enabled")] = true
            it[stringPreferencesKey("discord_bridge_host")] = "10.0.0.5"
            it[stringPreferencesKey("task_names")] = "数学\u001F英語"
        }
        val s = SettingsRepository(store).current()
        assertEquals("CATPPUCCIN", s.themeName)
        assertEquals(false, s.soundEnabled)
        assertEquals(DiscordSettings(enabled = true, host = "10.0.0.5"), s.discord)
        assertEquals(listOf("数学", "英語"), s.taskNames)
    }

    @Test fun httpsWithoutASavedPortStaysEmpty() = runBlocking {
        store.edit { it[booleanPreferencesKey("discord_bridge_https")] = true }
        assertEquals("", SettingsRepository(store).current().discord.port)
    }

    @Test fun timerSnapshotSavedBy182IsRead() = runBlocking {
        val snapshots = TimerSnapshotStore(store)
        assertNull(snapshots.read())
        store.edit {
            it[longPreferencesKey("timer_total_seconds")] = 3000
            it[longPreferencesKey("timer_remaining_seconds")] = 1200
            it[booleanPreferencesKey("timer_is_running")] = true
            it[intPreferencesKey("timer_pomos_in_cycle")] = 2
            it[intPreferencesKey("timer_pref_work_minutes")] = 50
            it[longPreferencesKey("timer_end_at_millis")] = 777
            it[stringPreferencesKey("timer_task_name")] = "数学"
        }
        val expected = TimerState(
            remainingSeconds = 1200, totalSeconds = 3000, isRunning = true, pomodorosInCycle = 2,
            preferredWorkDurationMinutes = 50, currentTaskName = "数学"
        )
        assertEquals(TimerSnapshot(expected, 777), snapshots.read())
        snapshots.save(TimerSnapshot(expected, 888))
        assertEquals(TimerSnapshot(expected, 888), snapshots.read())
        snapshots.clear()
        assertNull(snapshots.read())
    }

    @Test fun taskNamesAreAddedOnceAndRemoved() = runBlocking {
        val repo = SettingsRepository(store)
        repo.addTaskName(" 数学 "); repo.addTaskName("数学"); repo.addTaskName(" "); repo.addTaskName("英語")
        assertEquals(listOf("数学", "英語"), repo.current().taskNames)
        repo.removeTaskName("数学")
        assertEquals(listOf("英語"), repo.current().taskNames)
    }
}
