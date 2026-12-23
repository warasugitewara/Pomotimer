package com.example.pomodoro.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.hypot
import kotlin.math.max

/** 画面が隠れているなどで描画が来ないとき、あきらめて切り替えるまでの時間。 */
private const val CAPTURE_TIMEOUT_MILLIS = 300L

@Stable
internal class ThemeRevealState<T>(theme: T, key: Any?, private val graphicsContext: GraphicsContext) {

    /** [content][ThemeReveal] に渡しているテーマの名前。 */
    var appliedKey by mutableStateOf(key)
        private set

    var reveal by mutableStateOf<Reveal?>(null)
        private set

    private var capture by mutableStateOf<Capture?>(null)

    // 次に切り替わるときに読むだけなので、変わっても再コンポーズさせない
    var lastShown: T = theme
    var lastTouch: Offset = Offset.Unspecified

    /** 途中で取り消されると、次の呼び出しがその時点の見た目から続ける。 */
    suspend fun switchTo(key: Any?, animate: Boolean) {
        if (key != appliedKey) {
            // 広がっている途中なら、その途中の見た目ごと撮る
            val oldFrame = if (animate) captureFrame() else null
            reveal = oldFrame?.let { Reveal(it, lastTouch) }
            appliedKey = key
        }
        val current = reveal ?: return
        // 全体の色が変わる最初のフレームは重いので、終わってから動かし始める
        repeat(2) { withFrameNanos {} }
        current.expand()
        reveal = null // 画像を手放す
    }

    /** 次の描画を1回だけ記録して画像にする。普段は記録しないので、待機中の負担はない。 */
    private suspend fun captureFrame(): ImageBitmap? {
        val request = Capture(graphicsContext.createGraphicsLayer())
        try {
            capture = request
            withTimeoutOrNull(CAPTURE_TIMEOUT_MILLIS) { request.recorded.await() } ?: return null
            return request.layer.toImageBitmap()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null // 撮れない端末では動きを省いて切り替えるだけにする
        } finally {
            capture = null
            graphicsContext.releaseGraphicsLayer(request.layer)
        }
    }

    fun ContentDrawScope.drawAndCapture() {
        val request = capture ?: return drawContent()
        val scope = this
        request.layer.record { scope.drawContent() }
        drawLayer(request.layer)
        request.recorded.complete(Unit)
    }

    private class Capture(val layer: GraphicsLayer) {
        val recorded = CompletableDeferred<Unit>()
    }
}

/** [touch] から広がる円と、その外側に残る [oldFrame]。 */
@Stable
internal class Reveal(private val oldFrame: ImageBitmap, private val touch: Offset) {
    private val progress = Animatable(0f)
    private val circle = Path()

    suspend fun expand() {
        // 画面全体を覆ったら、バネが落ち着くのを待たずに終える
        progress.updateBounds(upperBound = 1f)
        progress.animateTo(1f, AppMotionScheme.slowSpatialSpec())
    }

    fun DrawScope.drawOutsideCircle() {
        val center = if (touch.isSpecified) touch else size.center
        circle.rewind()
        circle.addOval(Rect(center, radius = farthestCorner(center, size) * progress.value))
        clipPath(circle, ClipOp.Difference) { drawImage(oldFrame) }
    }
}

/** [center] から一番遠い角までの距離。 */
internal fun farthestCorner(center: Offset, size: Size): Float =
    hypot(max(center.x, size.width - center.x), max(center.y, size.height - center.y))
