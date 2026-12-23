package com.example.pomodoro.ui.timer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.unit.dp
import com.example.pomodoro.model.SessionMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal val RingDiameter = 288.dp
internal val RingStroke = 14.dp

/**
 * 残り時間のリング。止まっている間は平らな円、動いている間だけゆるく波打つ。
 *
 * material3 の CircularWavyProgressIndicator は使わない。波の移動が毎フレーム更新で回数を
 * 抑えられず、波の高さが変わる途中で止めると次の描画まで目標が切り替わらないため、
 * 一時停止しても波が残ることがある。
 */
@Composable
internal fun TimerRing(
    anchor: RingAnchor,
    mode: SessionMode,
    isRunning: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val motion = rememberRingMotion(anchor, RingDiameter)
    val color = animateColorAsState(mode.color, MaterialTheme.motionScheme.slowEffectsSpec(), label = "ringColor")
    val amplitude = animateFloatAsState(
        targetValue = if (isRunning) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "waveAmplitude"
    )
    // 節目のバネだけ端末の最高レートで動かし、落ち着いたら低いレートでよいと伝える
    val steady by remember(isRunning) {
        derivedStateOf { isRunning && !motion.isSettling && amplitude.value == 1f }
    }

    Box(contentAlignment = Alignment.Center, modifier = modifier.size(RingDiameter)) {
        Spacer(
            Modifier
                .fillMaxSize()
                .preferredFrameRate(if (steady) 30f else 0f)
                .drawWithCache { ring(motion, { color.value }, { amplitude.value }) }
        )
        content()
    }
}

private fun CacheDrawScope.ring(motion: RingMotion, color: () -> Color, amplitude: () -> Float): DrawResult {
    val stroke = Stroke(width = RingStroke.toPx(), cap = StrokeCap.Round)
    val radius = size.minDimension / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val maxAmplitude = WaveAmplitude.toPx()
    val path = Path()
    return onDrawBehind {
        drawCircle(color = color(), radius = radius, alpha = 0.10f, style = stroke)
        val sweep = motion.sweepDegrees()
        if (sweep <= 0f) return@onDrawBehind
        // バネは 0 を行き過ぎるので、波が逆向きに立たないよう下は切る
        val height = amplitude().coerceAtLeast(0f) * maxAmplitude
        if (height < 0.1f) {
            drawArc(color(), startAngle = -90f, sweepAngle = sweep, useCenter = false, style = stroke)
        } else {
            path.setWavyArc(center, radius, sweep, height, motion.wavePhase)
            drawPath(path, color(), style = stroke)
        }
    }
}

/** 12時から時計回りに [sweep] 度の波線。1度刻みの折れ線でも円弧との差は 0.02px 程度で見えない。 */
private fun Path.setWavyArc(center: Offset, radius: Float, sweep: Float, height: Float, phase: Float) {
    rewind()
    var angle = 0f
    while (true) {
        val r = radius + height * waveAt(angle, sweep, phase)
        val rad = (angle - 90f) / 180f * PI.toFloat()
        val x = center.x + r * cos(rad)
        val y = center.y + r * sin(rad)
        if (angle == 0f) moveTo(x, y) else lineTo(x, y)
        if (angle >= sweep) break
        angle = (angle + 1f).coerceAtMost(sweep)
    }
}
