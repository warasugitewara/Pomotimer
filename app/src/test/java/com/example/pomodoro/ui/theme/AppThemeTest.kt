package com.example.pomodoro.ui.theme

import android.app.Application
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class AppThemeTest {

    /** 保存名から選び、知らない名前はライトにする。 */
    @Test
    fun fromNameFallsBackToLight() {
        AppTheme.entries.forEach { assertEquals(it, AppTheme.fromName(it.name)) }
        assertEquals(AppTheme.LIGHT, AppTheme.fromName("UNKNOWN"))
        assertEquals(AppTheme.LIGHT, AppTheme.fromName(""))
    }

    /** 16進の色は先頭の#と前後の空白を問わず読める。 */
    @Test
    fun parseHexColorIgnoresHashAndSpaces() {
        assertEquals(Color(0xFFE53935), parseHexColor("#E53935"))
        assertEquals(Color(0xFFE53935), parseHexColor(" e53935 "))
    }

    /** 読めない色は既定値にする。 */
    @Test
    fun parseHexColorUsesDefaultWhenUnreadable() {
        listOf("", "#", "#12", "#GGGGGG", "あ").forEach { assertEquals(Color.Red, parseHexColor(it, Color.Red)) }
    }

    /** 設定欄で受け付けるのは#RRGGBBだけ。 */
    @Test
    fun isHexColorAcceptsOnlyRrggbb() {
        assertTrue(isHexColor("#a1B2c3"))
        listOf("", "a1b2c3", "#a1b2c", "#a1b2c3d", "#FFa1b2c3").forEach { assertFalse(it, isHexColor(it)) }
    }

    /** 見本は背景・文字・アクセントの順。 */
    @Test
    fun samplesAreBackgroundTextAccent() {
        assertEquals(
            listOf(Color(0xFF2E3440), Color(0xFFECEFF4), Color(0xFF88C0D0)),
            AppTheme.NORD.samples("", "", "")
        )
        assertEquals(
            listOf(Color(0xFF010203), Color(0xFF040506), Color(0xFF070809)),
            AppTheme.CUSTOM.samples("#010203", "#040506", "#070809")
        )
        // 読めないときは白地に黒と赤
        assertEquals(listOf(Color.White, Color.Black, Color(0xFFD32F2F)), AppTheme.CUSTOM.samples("x", "x", "x"))
    }

    /** カスタムは背景の見た目の明るさで明暗を決める。onPrimary は明るい背景なら白、暗い背景なら背景色。 */
    @Test
    fun customSchemeFollowsPerceivedBrightness() {
        fun onPrimary(bg: String) = AppTheme.CUSTOM.scheme(bg, "#888888", "#E53935").onPrimary
        assertEquals(Color.White, onPrimary("#FAFAFA"))
        assertEquals(Color(0xFF121212), onPrimary("#121212"))
        assertEquals(Color.White, onPrimary("#808080"))
        assertEquals(Color(0xFF7F7F7F), onPrimary("#7F7F7F"))
        // 同じ最大値でも、緑は明るく青は暗く見える
        assertEquals(Color.White, onPrimary("#00FF00"))
        assertEquals(Color(0xFF0000FF), onPrimary("#0000FF"))
    }
}
