package com.example.pomodoro.ui.timer

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.pomodoro.model.SessionMode

internal enum class CycleDot { DONE, CURRENT, UPCOMING }

/**
 * サイクル内の各ポモドーロの状態。1回で長休憩になる設定では並べる意味がないので空。
 * 長休憩に入った時点で [done] は 0 に戻っているが、サイクルを終えた休憩なのですべて完了とする。
 */
internal fun cycleDots(interval: Int, done: Int, mode: SessionMode): List<CycleDot> {
    if (interval <= 1) return emptyList()
    return List(interval.coerceAtMost(12)) { i ->
        when {
            mode == SessionMode.LONG_BREAK || i < done -> CycleDot.DONE
            mode == SessionMode.WORK && i == done      -> CycleDot.CURRENT
            else                                       -> CycleDot.UPCOMING
        }
    }
}

/** 長休憩までの進み具合。塗り＝完了、横長＝いま取り組んでいるポモドーロ。 */
@Composable
internal fun CycleIndicator(interval: Int, done: Int, mode: SessionMode, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Row(modifier, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        cycleDots(interval, done, mode).forEachIndexed { i, dot -> key(i) { Dot(dot, color) } }
    }
}

private val DotSize = 9.dp
private val PillWidth = 22.dp

@Composable
private fun Dot(dot: CycleDot, color: Color) {
    val motion = MaterialTheme.motionScheme
    val width = animateDpAsState(
        if (dot == CycleDot.CURRENT) PillWidth else DotSize, motion.fastSpatialSpec(), label = "dotWidth"
    )
    val baseAlpha = animateFloatAsState(
        if (dot == CycleDot.CURRENT) 0.55f else 0.18f, motion.defaultEffectsSpec(), label = "dotAlpha"
    )
    val fill = animateFloatAsState(
        if (dot == CycleDot.DONE) 1f else 0f, motion.fastSpatialSpec(), label = "dotFill"
    )
    Spacer(
        Modifier
            .layout { measurable, _ ->
                val w = width.value.roundToPx().coerceAtLeast(0)
                val h = DotSize.roundToPx()
                val placeable = measurable.measure(Constraints.fixed(w, h))
                layout(w, h) { placeable.place(0, 0) }
            }
            .drawBehind {
                val corner = CornerRadius(size.height / 2f)
                drawRoundRect(color, cornerRadius = corner, alpha = baseAlpha.value)
                val filled = fill.value
                if (filled > 0f) scale(filled) { drawRoundRect(color, cornerRadius = corner) }
            }
    )
}
