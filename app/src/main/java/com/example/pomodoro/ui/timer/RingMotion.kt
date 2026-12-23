package com.example.pomodoro.ui.timer

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlin.math.PI

/** 波の片側の高さと、波が円周上を流れる速さ（毎秒）。 */
internal val WaveAmplitude = 2.dp
private val WaveDrift = 6.dp

/** 先端は0.5px、波の縁は0.25pxごとに描き直す。波は面で動くので、粗いと段が見えやすい。 */
private const val TIP_STEP_PX = 0.5f
private const val WAVE_STEP_PX = 0.25f

/**
 * リングの動き。表示する角度は「時刻から決まる本来の角度 ＋ 0 に向かうずれ」。
 * 開始・停止・リセットなどで本来の角度が飛んでも、飛んだ分をずれとして引き継いで戻すので
 * 途切れず、その間も時間は正しく進む。値はすべて描画フェーズでだけ読む。
 */
@Stable
internal class RingMotion(initial: RingAnchor, nowElapsed: Long) {
    private var anchor by mutableStateOf(initial)
    private var now by mutableLongStateOf(nowElapsed)

    // 単位は度。motionScheme のバネは差が 0.01 で止まるため、割合のままだと最後に数十px飛ぶ
    private var offset by mutableStateOf(Animatable(0f))

    var wavePhase by mutableFloatStateOf(0f)
        private set

    val isSettling: Boolean get() = offset.isRunning

    fun sweepDegrees(): Float = (anchor.fractionAt(now) * 360f + offset.value).coerceIn(0f, 360f)

    fun sample(nowElapsed: Long, phaseStep: Float) {
        now = nowElapsed
        wavePhase = (wavePhase + phaseStep) % (2f * PI.toFloat())
    }

    suspend fun moveTo(next: RingAnchor, nowElapsed: Long, spec: AnimationSpec<Float>) {
        if (next == anchor) return
        val velocity = offset.velocity
        val shown = sweepDegrees()
        // snapTo は中断しうるので使わない。ここまでを一息に差し替え、途中の値を描かせない
        anchor = next
        now = nowElapsed
        val carried = Animatable(shown - next.fractionAt(nowElapsed) * 360f)
        offset = carried
        carried.animateTo(0f, spec, initialVelocity = velocity)
    }
}

@Composable
internal fun rememberRingMotion(anchor: RingAnchor, diameter: Dp): RingMotion {
    val motion = remember { RingMotion(anchor, SystemClock.elapsedRealtime()) }
    val density = LocalDensity.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val spec = MaterialTheme.motionScheme.slowSpatialSpec<Float>()

    LaunchedEffect(anchor) { motion.moveTo(anchor, SystemClock.elapsedRealtime(), spec) }

    LaunchedEffect(anchor, diameter, density, lifecycle) {
        val endAt = anchor.endAtMillis ?: return@LaunchedEffect
        val diameterPx = with(density) { diameter.toPx() }
        val tipInterval = samplingIntervalMillis(
            ringTipPxPerSecond(PI.toFloat() * diameterPx, anchor.totalMillis), TIP_STEP_PX
        )
        // 位相の速さ（rad/秒）。縁が半径方向に動く最大の速さは 振幅 × これ
        val phaseSpeed = with(density) { WaveDrift.toPx() } / (diameterPx / 2f) * WAVE_COUNT
        val waveInterval = samplingIntervalMillis(with(density) { WaveAmplitude.toPx() } * phaseSpeed, WAVE_STEP_PX)

        // delay はフレームクロックと違い、画面が隠れても止まらない
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var last = SystemClock.elapsedRealtime()
            while (true) {
                val now = SystemClock.elapsedRealtime()
                // 「アニメーションを削除」では波を流さない。設定は途中でも変わるので毎回見る
                val drifting = currentCoroutineContext()[MotionDurationScale]?.scaleFactor != 0f
                motion.sample(now, if (drifting) phaseSpeed * (now - last) / 1000f else 0f)
                last = now
                if (now >= endAt) break
                delay(if (drifting) minOf(tipInterval, waveInterval) else tipInterval)
            }
        }
    }
    return motion
}
