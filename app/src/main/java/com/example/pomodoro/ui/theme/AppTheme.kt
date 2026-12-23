package com.example.pomodoro.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

/** 名前（[name]）は設定に保存されるので変えない。 */
enum class AppTheme(val displayName: String) {
    LIGHT("ライト"),
    DARK("ダーク"),
    SOLARIZED_LIGHT("Solarized ライト"),
    SOLARIZED_DARK("Solarized ダーク"),
    MONOKAI("Monokai"),
    NORD("Nord"),
    DISCORD("Discord"),
    BTOP("btop"),
    CATPPUCCIN("Catppuccin"),
    CUSTOM("カスタム");

    /** 配色。引数はカスタムのときだけ使う。 */
    fun scheme(customBg: String, customText: String, customAccent: String): ColorScheme = when (this) {
        LIGHT           -> LightScheme
        DARK            -> DarkScheme
        SOLARIZED_LIGHT -> SolarizedLightScheme
        SOLARIZED_DARK  -> SolarizedDarkScheme
        MONOKAI         -> MonokaiScheme
        NORD            -> NordScheme
        DISCORD         -> DiscordScheme
        BTOP            -> BtopScheme
        CATPPUCCIN      -> CatppuccinScheme
        CUSTOM          -> buildCustomScheme(customBg, customText, customAccent)
    }

    /** 見本に並べる色。背景・文字・アクセントの順。 */
    fun samples(customBg: String, customText: String, customAccent: String): List<Color> =
        scheme(customBg, customText, customAccent).run { listOf(background, onBackground, primary) }

    companion object {
        /** 保存済みの名前から選ぶ。知らない名前ならライト。 */
        fun fromName(name: String): AppTheme = entries.find { it.name == name } ?: LIGHT
    }
}

/** M3 Expressive のバネ。画面側は motionScheme から取り、個別の秒数を書かない。 */
internal val AppMotionScheme: MotionScheme = MotionScheme.expressive()

@Composable
fun PomotimerTheme(
    theme: AppTheme = AppTheme.LIGHT,
    customBg: String     = "#FAFAFA",
    customText: String   = "#212121",
    customAccent: String = "#E53935",
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = remember(theme, customBg, customText, customAccent) {
            theme.scheme(customBg, customText, customAccent)
        },
        typography = AppTypography,
        motionScheme = AppMotionScheme,
        content = content
    )
}
