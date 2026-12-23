package com.example.pomodoro.ui.worklog

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import kotlin.math.sign

internal const val DAY_NAVIGATION_KEY = "dayNavigation"

/** [value] が直前の値より増えたら 1、減ったら -1、まだ変わっていなければ 0。 */
@Composable
internal fun <T : Comparable<T>> rememberTrend(value: T): Int {
    val last = remember { LastValue(value) }
    val trend = remember(value) { value.compareTo(last.value).sign }
    SideEffect { last.value = value }
    return trend
}

private class LastValue<T>(var value: T)

/** 日付が変わるたびに、進む向き（翌日なら +1、前日なら -1）から 0 へ戻る値。 */
@Composable
internal fun rememberDaySlide(date: String): () -> Float {
    val direction = rememberTrend(date)
    // 最初のフレームから端に居るよう、エフェクトではなくその場で開始位置に置く
    val slide = remember(date) { Animatable(direction.toFloat()) }
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(slide) { slide.animateTo(0f, spec) }
    return remember(slide) { { slide.value } }
}

/**
 * リスト末尾に空けておく高さ（px）。
 * 記録の少ない日へ移ったりログを消したりすると、全体が短くなってスクロール位置が押し戻され、
 * 連打中の「前の日」ボタンが指の下から逃げてしまう。その瞬間だけ場所を確保し、画面外に出た分から返していく。
 */
@Composable
internal fun rememberReservedHeight(list: LazyListState, date: String, logCount: Int): () -> Int {
    val height = remember(date, logCount) {
        mutableIntStateOf(Snapshot.withoutReadObservation { list.spaceBelow(DAY_NAVIGATION_KEY) })
    }
    LaunchedEffect(height) {
        // 新しい中身で測り直されるまでは、古い配置を見て返してしまわないよう待つ
        withFrameNanos {}
        snapshotFlow { list.spaceFrom("reserved") }.collect { visible ->
            if (visible < height.intValue) height.intValue = visible
        }
    }
    return remember(height) { { height.intValue } }
}

private fun LazyListState.spaceBelow(key: Any): Int = space(key) { it.offset + it.size }

private fun LazyListState.spaceFrom(key: Any): Int = space(key) { it.offset }

private inline fun LazyListState.space(
    key: Any,
    from: (LazyListItemInfo) -> Int
): Int {
    val info = layoutInfo
    val item = info.visibleItemsInfo.firstOrNull { it.key == key } ?: return 0
    return (info.viewportEndOffset - info.afterContentPadding - from(item)).coerceAtLeast(0)
}

internal fun Modifier.heightInPixels(height: () -> Int) = layout { measurable, constraints ->
    val px = height()
    val placeable = measurable.measure(constraints.copy(minHeight = px, maxHeight = px))
    layout(placeable.width, px) { placeable.place(0, 0) }
}
