package com.example.pomodoro.ui.theme

import android.animation.ValueAnimator
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalGraphicsContext

/**
 * [revealKey] が変わったとき、最後に触れた場所から円が広がるようにして新しい画面を見せる。
 *
 * 古い画面は切り替える直前に1枚だけ画像にして上に重ね、下の [content] は1つのまま色だけ差し替える。
 * 2つ並べて切り替えないので、スクロール位置などの状態は保たれる。
 * [revealKey] が同じまま [theme] だけ変わったとき（カスタム色の編集中など）はすぐ反映する。
 */
@Composable
fun <T> ThemeReveal(theme: T, revealKey: Any?, content: @Composable (T) -> Unit) {
    val graphicsContext = LocalGraphicsContext.current
    val state = remember(graphicsContext) { ThemeRevealState(theme, revealKey, graphicsContext) }

    // 画像を撮り終えるまでは、前の名前で最後に見せていたテーマのままにする
    val current = revealKey == state.appliedKey
    val shown = if (current) theme else state.lastShown
    SideEffect { if (current) state.lastShown = theme }

    LaunchedEffect(state, revealKey) {
        state.switchTo(revealKey, animate = ValueAnimator.areAnimatorsEnabled())
    }

    Box(
        Modifier
            .pointerInput(state) {
                awaitPointerEventScope {
                    while (true) {
                        // 子より先に見るだけで、消費はしない
                        val down = awaitPointerEvent(PointerEventPass.Initial).changes
                            .firstOrNull { it.changedToDownIgnoreConsumed() }
                        if (down != null) state.lastTouch = down.position
                    }
                }
            }
            .drawWithContent { with(state) { drawAndCapture() } },
        propagateMinConstraints = true
    ) {
        content(shown)
        RevealOverlay(state)
    }
}

/** 円の外側に残る古い画面。自分のレイヤーを持たせ、広がる間も下の画面を描き直させない。 */
@Composable
private fun BoxScope.RevealOverlay(state: ThemeRevealState<*>) {
    val reveal = state.reveal ?: return
    Spacer(
        Modifier
            .matchParentSize()
            .graphicsLayer()
            .drawBehind { with(reveal) { drawOutsideCircle() } }
    )
}
