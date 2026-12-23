package com.example.pomodoro.ui.timer

import com.example.pomodoro.model.TimerState
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * リングの長さを決める値だけを取り出したもの。実行中は [endAtMillis] から、
 * 停止中は [remainingMillis] から残り割合を求める。
 */
internal data class RingAnchor(
    val totalMillis: Long,
    val endAtMillis: Long?,
    val remainingMillis: Long
) {
    fun fractionAt(nowElapsed: Long): Float {
        val left = endAtMillis?.let { it - nowElapsed } ?: remainingMillis
        return (left.toFloat() / totalMillis.coerceAtLeast(1L)).coerceIn(0f, 1f)
    }
}

/** 実行中は毎秒変わる remainingSeconds を含めない。含めると tick のたびに別の値になる。 */
internal fun TimerState.ringAnchor() = RingAnchor(
    totalMillis = totalSeconds * 1000L,
    endAtMillis = endAtElapsedMillis,
    remainingMillis = if (endAtElapsedMillis == null) remainingSeconds * 1000L else 0L
)

private const val MIN_INTERVAL_MILLIS = 16L
private const val MAX_INTERVAL_MILLIS = 250L

/** [pxPerSecond] で動くものが [stepPx] だけ進むのにかかる時間。これより細かく描いても見た目は変わらない。 */
internal fun samplingIntervalMillis(pxPerSecond: Float, stepPx: Float): Long =
    if (pxPerSecond <= 0f) MAX_INTERVAL_MILLIS
    else (stepPx / pxPerSecond * 1000f).toLong().coerceIn(MIN_INTERVAL_MILLIS, MAX_INTERVAL_MILLIS)

/** リングの先端が動く速さ。 */
internal fun ringTipPxPerSecond(circumferencePx: Float, totalMillis: Long): Float =
    circumferencePx * 1000f / totalMillis.coerceAtLeast(1L)

/** 1周あたりの波の数。整数なので満タンのときも継ぎ目ができない。 */
internal const val WAVE_COUNT = 12

/** 波の両端をなだらかに平らへ戻す範囲（度）。 */
private const val WAVE_TAPER_DEGREES = 20f

/**
 * リング上の角度 [angle]（始点からの度）での半径のずれ（−1〜1）。
 * 両端では 0 になるので、先端の丸は揺れず、残りがわずかなときも満タンのときも形が崩れない。
 */
internal fun waveAt(angle: Float, sweep: Float, phase: Float): Float {
    val t = (min(angle, sweep - angle) / WAVE_TAPER_DEGREES).coerceIn(0f, 1f)
    val taper = t * t * (3f - 2f * t)
    return taper * sin(angle / 180f * PI.toFloat() * WAVE_COUNT - phase)
}
