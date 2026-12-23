package com.example.pomodoro.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.toColorInt

// ── Standard Light ────────────────────────────────────
internal val LightScheme = lightColorScheme(
    primary            = Color(0xFFD32F2F),
    onPrimary          = Color.White,
    primaryContainer   = Color(0xFFFFCDD2),
    onPrimaryContainer = Color(0xFF7F0000),
    secondary          = Color(0xFF388E3C),
    onSecondary        = Color.White,
    background         = Color(0xFFFAFAFA),
    onBackground       = Color(0xFF212121),
    surface            = Color(0xFFFFFFFF),
    onSurface          = Color(0xFF212121),
    surfaceVariant     = Color(0xFFF5F5F5),
    onSurfaceVariant   = Color(0xFF757575),
    error              = Color(0xFFB71C1C),
)

// ── Standard Dark ─────────────────────────────────────
internal val DarkScheme = darkColorScheme(
    primary            = Color(0xFFEF9A9A),
    onPrimary          = Color(0xFF7F0000),
    primaryContainer   = Color(0xFF4E0000),
    onPrimaryContainer = Color(0xFFFFCDD2),
    secondary          = Color(0xFF81C784),
    onSecondary        = Color(0xFF1B5E20),
    background         = Color(0xFF121212),
    onBackground       = Color(0xFFEEEEEE),
    surface            = Color(0xFF1E1E1E),
    onSurface          = Color(0xFFEEEEEE),
    surfaceVariant     = Color(0xFF2C2C2C),
    onSurfaceVariant   = Color(0xFFBDBDBD),
    error              = Color(0xFFCF6679),
)

// ── Solarized Light ───────────────────────────────────
internal val SolarizedLightScheme = lightColorScheme(
    primary            = Color(0xFF268BD2),
    onPrimary          = Color.White,
    primaryContainer   = Color(0xFFD4E8F7),
    onPrimaryContainer = Color(0xFF003B6A),
    secondary          = Color(0xFF2AA198),
    onSecondary        = Color.White,
    tertiary           = Color(0xFFCB4B16),
    background         = Color(0xFFFDF6E3),
    onBackground       = Color(0xFF657B83),
    surface            = Color(0xFFEEE8D5),
    onSurface          = Color(0xFF586E75),
    surfaceVariant     = Color(0xFFEEE8D5),
    onSurfaceVariant   = Color(0xFF93A1A1),
    error              = Color(0xFFDC322F),
    outline            = Color(0xFF93A1A1),
)

// ── Solarized Dark ────────────────────────────────────
internal val SolarizedDarkScheme = darkColorScheme(
    primary            = Color(0xFF268BD2),
    onPrimary          = Color.White,
    primaryContainer   = Color(0xFF003B6A),
    onPrimaryContainer = Color(0xFFD4E8F7),
    secondary          = Color(0xFF2AA198),
    onSecondary        = Color.White,
    tertiary           = Color(0xFFCB4B16),
    background         = Color(0xFF002B36),
    onBackground       = Color(0xFF839496),
    surface            = Color(0xFF073642),
    onSurface          = Color(0xFF93A1A1),
    surfaceVariant     = Color(0xFF073642),
    onSurfaceVariant   = Color(0xFF657B83),
    error              = Color(0xFFDC322F),
    outline            = Color(0xFF586E75),
)

// ── Monokai ───────────────────────────────────────────
internal val MonokaiScheme = darkColorScheme(
    primary            = Color(0xFFA6E22E),
    onPrimary          = Color(0xFF272822),
    primaryContainer   = Color(0xFF3E3D32),
    onPrimaryContainer = Color(0xFFA6E22E),
    secondary          = Color(0xFFFD971F),
    onSecondary        = Color(0xFF272822),
    tertiary           = Color(0xFF66D9E8),
    background         = Color(0xFF272822),
    onBackground       = Color(0xFFF8F8F2),
    surface            = Color(0xFF3E3D32),
    onSurface          = Color(0xFFF8F8F2),
    surfaceVariant     = Color(0xFF49483E),
    onSurfaceVariant   = Color(0xFF75715E),
    error              = Color(0xFFF92672),
    outline            = Color(0xFF75715E),
)

// ── Nord ──────────────────────────────────────────────
internal val NordScheme = darkColorScheme(
    primary            = Color(0xFF88C0D0),
    onPrimary          = Color(0xFF2E3440),
    primaryContainer   = Color(0xFF4C566A),
    onPrimaryContainer = Color(0xFF88C0D0),
    secondary          = Color(0xFF81A1C1),
    onSecondary        = Color(0xFF2E3440),
    tertiary           = Color(0xFFBF616A),
    background         = Color(0xFF2E3440),
    onBackground       = Color(0xFFECEFF4),
    surface            = Color(0xFF3B4252),
    onSurface          = Color(0xFFE5E9F0),
    surfaceVariant     = Color(0xFF434C5E),
    onSurfaceVariant   = Color(0xFFD8DEE9),
    error              = Color(0xFFBF616A),
    outline            = Color(0xFF4C566A),
)

// ── Discord ───────────────────────────────────────────
// Discord Dark Mode: Blurple (#5865F2) on dark charcoal
internal val DiscordScheme = darkColorScheme(
    primary            = Color(0xFF5865F2),
    onPrimary          = Color(0xFFFFFFFF),
    primaryContainer   = Color(0xFF4752C4),
    onPrimaryContainer = Color(0xFFDBDEE1),
    secondary          = Color(0xFF57F287),
    onSecondary        = Color(0xFF23272A),
    tertiary           = Color(0xFFFEE75C),
    background         = Color(0xFF313338),
    onBackground       = Color(0xFFDBDEE1),
    surface            = Color(0xFF2B2D31),
    onSurface          = Color(0xFFDBDEE1),
    surfaceVariant     = Color(0xFF1E1F22),
    onSurfaceVariant   = Color(0xFF949BA4),
    error              = Color(0xFFED4245),
    outline            = Color(0xFF4E5058),
)

// ── btop ──────────────────────────────────────────────
// btop terminal monitor vibe: near-black with neon green / red accents
internal val BtopScheme = darkColorScheme(
    primary            = Color(0xFF00FF41),
    onPrimary          = Color(0xFF0D0D0D),
    primaryContainer   = Color(0xFF003B0D),
    onPrimaryContainer = Color(0xFF00FF41),
    secondary          = Color(0xFF39C5CF),
    onSecondary        = Color(0xFF0D0D0D),
    tertiary           = Color(0xFFFF6E27),
    background         = Color(0xFF0D0D0D),
    onBackground       = Color(0xFFCCCCCC),
    surface            = Color(0xFF1A1A1A),
    onSurface          = Color(0xFFCCCCCC),
    surfaceVariant     = Color(0xFF262626),
    onSurfaceVariant   = Color(0xFF888888),
    error              = Color(0xFFFF3333),
    outline            = Color(0xFF00FF41),
)

// ── Catppuccin Mocha ──────────────────────────────────
// Catppuccin Mocha: pastel tones on deep purple-dark background
internal val CatppuccinScheme = darkColorScheme(
    primary            = Color(0xFFCBA6F7),
    onPrimary          = Color(0xFF1E1E2E),
    primaryContainer   = Color(0xFF45475A),
    onPrimaryContainer = Color(0xFFCBA6F7),
    secondary          = Color(0xFF74C7EC),
    onSecondary        = Color(0xFF1E1E2E),
    tertiary           = Color(0xFFA6E3A1),
    background         = Color(0xFF1E1E2E),
    onBackground       = Color(0xFFCDD6F4),
    surface            = Color(0xFF313244),
    onSurface          = Color(0xFFCDD6F4),
    surfaceVariant     = Color(0xFF45475A),
    onSurfaceVariant   = Color(0xFFBAC2DE),
    error              = Color(0xFFF38BA8),
    outline            = Color(0xFF585B70),
)

// ── Custom ────────────────────────────────────────────
private val HexColor = Regex("#[0-9A-Fa-f]{6}")

/** 設定画面で受け付ける書き方（#RRGGBB）か。 */
fun isHexColor(text: String): Boolean = text.matches(HexColor)

fun parseHexColor(hex: String, default: Color = Color.Gray): Color = try {
    val clean = hex.trim().let { if (it.startsWith("#")) it else "#$it" }
    Color(clean.toColorInt())
} catch (_: IllegalArgumentException) { default }

internal fun buildCustomScheme(bg: String, text: String, accent: String): ColorScheme {
    val bgColor     = parseHexColor(bg,     Color.White)
    val textColor   = parseHexColor(text,   Color.Black)
    val accentColor = parseHexColor(accent, Color(0xFFD32F2F))

    // 文字やスイッチなど指定のない役割の色を、背景の明るさに合う側から補う
    return if (perceivedBrightness(bgColor) > 0.5) lightColorScheme(
        primary          = accentColor, onPrimary    = Color.White,
        secondary        = accentColor, onSecondary  = Color.White,
        background       = bgColor,     onBackground = textColor,
        surface          = bgColor,     onSurface    = textColor,
        surfaceVariant   = bgColor,     onSurfaceVariant = textColor.copy(alpha = 0.6f),
    ) else darkColorScheme(
        primary          = accentColor, onPrimary    = bgColor,
        secondary        = accentColor, onSecondary  = bgColor,
        background       = bgColor,     onBackground = textColor,
        surface          = bgColor,     onSurface    = textColor,
        surfaceVariant   = bgColor,     onSurfaceVariant = textColor.copy(alpha = 0.6f),
    )
}

/** 0（黒）〜1（白）の見た目の明るさ。 */
private fun perceivedBrightness(color: Color): Double {
    val argb = color.toArgb()
    val red = argb shr 16 and 0xFF
    val green = argb shr 8 and 0xFF
    val blue = argb and 0xFF
    return (0.299 * red + 0.587 * green + 0.114 * blue) / 255.0
}
