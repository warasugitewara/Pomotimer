package com.example.pomodoro.ui.timer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.example.pomodoro.domain.formatClock
import com.example.pomodoro.model.SessionMode
import com.example.pomodoro.ui.components.RollDirection
import com.example.pomodoro.ui.components.RollingText
import com.example.pomodoro.ui.theme.TimerDigitStyle

/** リングの内側の表示。残り秒数だけは値でなく関数で受け、tick での再コンポーズを桁に閉じ込める。 */
@Composable
internal fun TimerReadout(
    mode: SessionMode,
    remainingSeconds: () -> Long,
    currentLap: Int,
    completedLaps: Int
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        ModeLabel(mode)
        Spacer(Modifier.height(4.dp))
        TimerDigits(remainingSeconds)
        Spacer(Modifier.height(4.dp))
        Text(
            text = "LAP $currentLap  ·  $completedLaps done",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 1.sp
        )
    }
}

@Composable
private fun ModeLabel(mode: SessionMode) {
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    AnimatedContent(
        targetState = mode,
        transitionSpec = {
            (slideInVertically(spatial) { it } + fadeIn(effects)) togetherWith
                (slideOutVertically(spatial) { -it } + fadeOut(effects)) using SizeTransform(clip = false)
        },
        contentAlignment = Alignment.Center,
        label = "modeLabel"
    ) {
        Text(it.label, style = MaterialTheme.typography.labelLarge, color = it.color, letterSpacing = 3.sp)
    }
}

@Composable
private fun TimerDigits(remainingSeconds: () -> Long) {
    val seconds = remainingSeconds()
    val text = formatClock(seconds)
    val density = LocalDensity.current
    val style = remember(text.length, density) { density.digitStyleFor(text.length) }
    RollingText(
        text = text,
        style = style,
        color = MaterialTheme.colorScheme.onSurface,
        direction = RollDirection.Down,
        // 読み上げは触れたときだけ。毎秒読まれないよう liveRegion は付けない
        description = remainingDescription(seconds)
    )
}

internal fun remainingDescription(seconds: Long): String = "残り ${seconds / 60}分 ${seconds % 60}秒"

/** 数字の高さでのリング内側の幅（約265dp）に、少し余白を残した値。 */
private val MaxDigitsWidth = 250.dp

/** JetBrains Mono の1文字の幅は 0.6em。"120:00" や大きな文字設定でもリングに収める。 */
internal fun Density.digitStyleFor(length: Int): TextStyle {
    val fitted = min(TimerDigitStyle.fontSize.toDp(), MaxDigitsWidth / (length * 0.6f))
    return TimerDigitStyle.copy(fontSize = fitted.toSp())
}
