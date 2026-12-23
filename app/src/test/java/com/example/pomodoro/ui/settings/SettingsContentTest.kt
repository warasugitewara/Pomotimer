package com.example.pomodoro.ui.settings

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.Preferences
import com.example.pomodoro.data.AppSettings
import com.example.pomodoro.data.DiscordSettings
import com.example.pomodoro.data.SettingsKeys
import com.example.pomodoro.discord.ConnectionTestResult
import com.example.pomodoro.ui.theme.PomotimerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsContentTest {

    @get:Rule
    val rule = createComposeRule()

    private var settings by mutableStateOf(AppSettings())
    private var test by mutableStateOf<ConnectionTest>(ConnectionTest.Idle)
    private val saved = mutableListOf<Pair<Preferences.Key<*>, Any?>>()
    private val tested = mutableListOf<DiscordSettings>()

    private val actions = object : SettingsActions {
        override fun <T> set(key: Preferences.Key<T>, value: T) { saved.add(Pair(key, value)) }
        override fun setDiscordEnabled(enabled: Boolean) {
            settings = settings.copy(discord = settings.discord.copy(enabled = enabled))
        }
        override fun testConnection(discord: DiscordSettings) { tested += discord }
    }

    private fun setContent() = rule.setContent {
        PomotimerTheme { SettingsContent(settings, test, rpcSendStatus = null, actions) }
    }

    /** 行全体が1つのスイッチになり、説明文も同じ要素で読み上げられる。 */
    @Test
    fun toggleRowIsOneSwitch() {
        setContent()
        rule.onNodeWithText("サウンド")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assertTextContains("アラーム音を有効化")
            .assertIsOn()
            .performClick()
        assertEquals(listOf(Pair(SettingsKeys.SOUND_ENABLED, false)), saved)
        rule.onNodeWithText("作業を自動開始").assertIsOff()
    }

    @Test
    fun swatchSelectsTheme() {
        settings = AppSettings(themeName = "NORD")
        setContent()
        val isSwatch = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        rule.onNode(hasText("Nord") and isSwatch).performScrollTo().assertIsSelected()
        rule.onNode(hasText("Discord") and isSwatch).performScrollTo().performClick()
        assertEquals(listOf(Pair(SettingsKeys.APP_THEME, "DISCORD")), saved)
    }

    /** ON で接続欄が開き、入力した内容のまま接続テストできる。 */
    @Test
    fun discordBlockOpensAndTestsWithTypedValues() {
        setContent()
        rule.onNodeWithText("接続テスト").assertDoesNotExist()
        rule.onNodeWithText("Waras-discordRPCと連携").performScrollTo().performClick()
        rule.onNodeWithText("接続テスト").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("接続先: IPアドレスを入力してください").assertExists()

        rule.onNodeWithText("IPアドレス / ホスト名").performTextInput("192.168.1.10")
        rule.onNodeWithText("Token").performTextInput("secret")
        rule.onNodeWithText("接続先: http://192.168.1.10:13520").assertExists()
        rule.onNodeWithText("Token").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        rule.onNodeWithText("接続テスト").performScrollTo().assertIsEnabled().performClick()
        assertEquals("192.168.1.10" to "secret", tested.single().let { it.host to it.token })

        rule.onNodeWithContentDescription("表示").performScrollTo().performClick()
        rule.onNodeWithContentDescription("非表示").assertExists()
    }

    @Test
    fun runningTestDisablesButtonThenShowsResult() {
        settings = AppSettings(discord = DiscordSettings(enabled = true, host = "h", token = "t"))
        setContent()
        rule.mainClock.autoAdvance = false // くるくる回る表示は止まらないので、待たずに進める
        rule.runOnIdle { test = ConnectionTest.Running }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("接続テスト").assertIsNotEnabled()
        rule.runOnIdle { test = ConnectionTest.Done(ConnectionTestResult.AUTH_FAILED) }
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(1_000)
        rule.onNodeWithText("接続テスト").assertIsEnabled()
        rule.onNodeWithText("❌ 認証失敗（Tokenを確認）").assertExists()
    }

    /** 遅れて届いた保存値は、入力中の文字列を上書きしない。 */
    @Test
    fun lateSavedValueKeepsTypedText() {
        settings = AppSettings(discord = DiscordSettings(enabled = true))
        setContent()
        val host = rule.onNodeWithText("IPアドレス / ホスト名")
        host.performTextInput("a")
        host.performTextInput("b")
        settings = settings.copy(discord = settings.discord.copy(host = "a"))
        rule.waitForIdle()
        host.assertTextContains("ab")
        assertEquals("ab", saved.last().second)
    }
}
