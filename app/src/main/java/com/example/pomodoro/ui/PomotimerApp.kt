package com.example.pomodoro.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pomodoro.ui.navigation.AppNavDisplay
import com.example.pomodoro.ui.navigation.AppNavigationBar
import com.example.pomodoro.ui.navigation.TopLevelRoute
import com.example.pomodoro.ui.settings.SettingsScreen
import com.example.pomodoro.ui.theme.AppTheme
import com.example.pomodoro.ui.theme.PomotimerTheme
import com.example.pomodoro.ui.theme.ThemeReveal
import com.example.pomodoro.ui.timer.TimerScreen
import com.example.pomodoro.ui.worklog.WorkLogScreen

@Composable
fun PomotimerApp(vm: AppViewModel = viewModel(factory = AppViewModel.Factory)) {
    val theme by vm.theme.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()

    ThemeReveal(theme = theme ?: return, revealKey = theme?.name) { applied ->
        PomotimerTheme(
            theme        = AppTheme.fromName(applied.name),
            customBg     = applied.bg,
            customText   = applied.text,
            customAccent = applied.accent
        ) {
            SystemBarsFollowTheme()
            MainScaffold()
            update?.let { UpdateDialog(info = it, onDismiss = vm::dismissUpdate) }
        }
    }
}

@Composable
private fun MainScaffold() {
    // 番号で保存する。enum のまま保存すると、最適化後のクラス名が版ごとに変わり復元できないことがある
    var routeIndex by rememberSaveable { mutableIntStateOf(0) }
    val route = TopLevelRoute.entries[routeIndex]
    val open = { target: TopLevelRoute -> routeIndex = target.ordinal }
    Scaffold(
        bottomBar = { AppNavigationBar(current = route, onSelect = open) },
        // 上端の余白は各画面が自分で取る（ここでも取ると二重になる）
        contentWindowInsets = WindowInsets()
    ) { padding ->
        AppNavDisplay(
            current = route,
            onBack = { open(TopLevelRoute.TIMER) },
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {
            when (it) {
                TopLevelRoute.TIMER    -> TimerScreen(onOpenStats = { open(TopLevelRoute.WORK_LOG) })
                TopLevelRoute.WORK_LOG -> WorkLogScreen()
                TopLevelRoute.SETTINGS -> SettingsScreen()
            }
        }
    }
}

/** ステータスバーの文字色を、端末の設定ではなくアプリのテーマの明暗に合わせる。 */
@Composable
private fun SystemBarsFollowTheme() {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    LaunchedEffect(isLight) {
        val transparent = Color.Transparent.toArgb()
        val style = if (isLight) SystemBarStyle.light(transparent, transparent) else SystemBarStyle.dark(transparent)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}
