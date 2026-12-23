package com.example.pomodoro.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import com.example.pomodoro.R

/** 下部バーの3画面。並び順が画面遷移の向きを決める。 */
enum class TopLevelRoute(val label: String, @DrawableRes val icon: Int, @DrawableRes val selectedIcon: Int) {
    TIMER("Timer", R.drawable.ic_timer, R.drawable.ic_timer_fill),
    WORK_LOG("Log", R.drawable.ic_history, R.drawable.ic_history),
    SETTINGS("Settings", R.drawable.ic_settings, R.drawable.ic_settings_fill)
}

private object RouteKey : NavMetadataKey<TopLevelRoute>

@Composable
fun AppNavigationBar(current: TopLevelRoute, onSelect: (TopLevelRoute) -> Unit) {
    ShortNavigationBar {
        TopLevelRoute.entries.forEach { route ->
            val selected = route == current
            ShortNavigationBarItem(
                selected = selected,
                onClick = { onSelect(route) },
                icon = {
                    Crossfade(selected, animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(), label = "navIcon") {
                        Icon(painterResource(if (it) route.selectedIcon else route.icon), contentDescription = null)
                    }
                },
                label = { Text(route.label) }
            )
        }
    }
}

/**
 * [current] の画面を表示する。戻る操作はタイマー画面へ戻り、タイマー画面ではアプリを閉じる。
 * 3画面の状態（スクロール位置など）は切り替えても保つ。
 */
@Composable
fun AppNavDisplay(
    current: TopLevelRoute,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (TopLevelRoute) -> Unit
) {
    val entries = TopLevelRoute.entries.associateWith { route ->
        rememberDecoratedNavEntries(
            backStack = listOf(route),
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
            entryProvider = { key -> NavEntry(key, metadata = metadata { put(RouteKey, key) }) { content(it) } }
        )
    }
    val stack = entries.getValue(TopLevelRoute.TIMER) +
        if (current == TopLevelRoute.TIMER) emptyList() else entries.getValue(current)

    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    NavDisplay(
        entries = stack,
        modifier = modifier,
        transitionSpec = { sharedAxis(spatial, effects) },
        popTransitionSpec = { sharedAxis(spatial, effects) },
        predictivePopTransitionSpec = { sharedAxis(spatial, effects) },
        onBack = onBack
    )
}

/** 隣の画面へ少しだけ横に滑りながら入れ替わる。全幅は動かさず、酔いにくく速く感じる量にする。 */
private fun AnimatedContentTransitionScope<Scene<TopLevelRoute>>.sharedAxis(
    spatial: FiniteAnimationSpec<IntOffset>,
    effects: FiniteAnimationSpec<Float>
): ContentTransform {
    val sign = if (targetState.position() >= initialState.position()) 1 else -1
    return (slideInHorizontally(spatial) { sign * it / 8 } + fadeIn(effects)) togetherWith
        (slideOutHorizontally(spatial) { -sign * it / 8 } + fadeOut(effects))
}

private fun Scene<TopLevelRoute>.position(): Int =
    entries.lastOrNull()?.metadata?.let { it[RouteKey] }?.ordinal ?: 0
