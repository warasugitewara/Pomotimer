package com.example.pomodoro.ui.worklog

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import com.example.pomodoro.domain.WorkLogStats
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun rememberBarChartState(): BarChartState {
    val scope = rememberCoroutineScope()
    val motion = MaterialTheme.motionScheme
    return remember(scope, motion) { BarChartState(scope, motion.defaultSpatialSpec(), motion.defaultEffectsSpec()) }
}

/**
 * 棒グラフの「いま見えている形」。
 *
 * 新旧のデータ同士を補間すると、本数が違うときに対応が取れず落ちる（以前のグラフで実際に起きた）。
 * ここでは右端から番号を振った枠ごとに高さを持ち、データが変わったら各枠の行き先を変えるだけにする。
 * 本数の違いは枠1つの幅で表し、余った枠は左の外へ押し出されて見えなくなる。
 */
@Stable
internal class BarChartState(
    private val scope: CoroutineScope,
    private val spatial: FiniteAnimationSpec<Float>,
    private val effects: FiniteAnimationSpec<Float>
) {
    private val slots = mutableStateListOf<Animatable<Float, AnimationVector1D>>()
    private var slotFraction by mutableStateOf(Animatable(1f))
    private var scale by mutableStateOf(Animatable(1f))
    private var axisFade by mutableStateOf(Animatable(1f))
    private var target: List<WorkLogStats.Bar>? = null

    var axis by mutableStateOf(ChartAxis.Empty)
        private set
    var previousAxis by mutableStateOf<ChartAxis?>(null)
        private set

    /** 目盛りとラベルが [previousAxis] から [axis] へ入れ替わる進み具合。 */
    val axisProgress: Float get() = axisFade.value

    /** 縦軸の上端の値。 */
    val scaleMax: Float get() = scale.value.coerceAtLeast(1f)

    /** 枠1つの幅（描画領域に対する割合）。 */
    val slotWidth: Float get() = slotFraction.value

    val slotCount: Int get() = slots.size

    /** 右から [slot] 番目の棒の高さ（描画領域に対する割合）。バネの行き過ぎで 1 を少し超えうる。 */
    fun height(slot: Int): Float = slots.getOrNull(slot)?.value?.coerceAtLeast(0f) ?: 0f

    fun show(bars: List<WorkLogStats.Bar>) {
        if (bars.isEmpty() || bars == target) return
        target = bars
        val newAxis = ChartAxis.of(bars)
        val growing = (0 until axis.count).all { height(it) == 0f }

        if (growing) {
            // 何も見えていないので、枠と目盛りは最初から新しい位置に置き、棒だけを伸ばす
            slots.clear()
            slotFraction = Animatable(1f / newAxis.count)
            scale = Animatable(newAxis.max.toFloat())
            axisFade = Animatable(1f)
            previousAxis = null
            axis = newAxis
        } else if (newAxis != axis) {
            previousAxis = axis
            axis = newAxis
            // 1フレームだけ新しい目盛りが濃く出ないよう、作り直して 0 から始める
            axisFade = Animatable(0f).also { it.launchTo(1f, effects) }
            slotFraction.launchTo(1f / newAxis.count, effects)
            scale.launchTo(newAxis.max.toFloat(), effects)
        }

        while (slots.size < bars.size) slots += Animatable(0f)
        bars.asReversed().forEachIndexed { slot, bar ->
            val height = bar.pomodoros.toFloat() / newAxis.max
            if (growing) growLater(bars, slot, height) else slots[slot].launchTo(height, spatial)
        }
    }

    /** 左の棒から少しずつ遅らせて伸ばす。待つ間に別のデータへ切り替わったら譲る。 */
    private fun growLater(bars: List<WorkLogStats.Bar>, slot: Int, height: Float) {
        val animatable = slots[slot]
        scope.launch {
            val durationScale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
            val order = (bars.size - 1 - slot).toFloat() / bars.size
            delay((order * STAGGER_MILLIS * durationScale).toLong())
            if (target === bars) animatable.animateTo(height, spatial)
        }
    }

    // 呼び出し側のエフェクトではなく画面のスコープで動かす。途中で行き先が変わったとき、
    // 先に取り消されて速度が失われるのを避けるため
    private fun Animatable<Float, AnimationVector1D>.launchTo(value: Float, spec: FiniteAnimationSpec<Float>) {
        scope.launch { animateTo(value, spec) }
    }

    private companion object {
        const val STAGGER_MILLIS = 160
    }
}
