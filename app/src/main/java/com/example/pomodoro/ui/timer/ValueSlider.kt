package com.example.pomodoro.ui.timer

import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.pomodoro.ui.components.RollDirection
import com.example.pomodoro.ui.components.RollingText
import com.example.pomodoro.ui.theme.JetBrainsMono
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 整数を選ぶスライダー。操作中のつまみは指に付いて動き、[onCommit] は指を離したときに
 * 一度だけ、値が変わった場合に呼ぶ（呼ぶたびに保存と通知の更新が走るため）。
 */
@Composable
internal fun ValueSlider(
    label: String,
    value: Int,
    range: IntRange,
    color: Color,
    onCommit: (Int) -> Unit,
    modifier: Modifier = Modifier,
    unit: String = "min"
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    // 位置の動きだが弾ませない。行き過ぎると、表示中の値まで一瞬その先の数字になる
    val snapSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val slider = remember(range) {
        SliderState(value.toFloat(), trackRange = range.first.toFloat()..range.last.toFloat())
    }
    var editing by remember { mutableStateOf(false) }
    var settling by remember { mutableStateOf<Job?>(null) }

    fun settleAt(target: Int) {
        settling?.cancel()
        settling = scope.launch {
            animate(slider.value, target.toFloat(), animationSpec = snapSpec) { v, _ -> slider.value = v }
        }
    }

    // 外から変わったときだけ追従する。確定した値が state に届くまでの間も、つまみは戻らない
    LaunchedEffect(value) { if (!editing && slider.value.roundToInt() != value) settleAt(value) }

    // 指を置いたまま画面が切り替わると「離した」通知が来ない。選んだ値を捨てずに確定する
    val commitPending by rememberUpdatedState {
        val chosen = slider.value.roundToInt()
        if (editing && chosen != value) onCommit(chosen)
    }
    DisposableEffect(Unit) { onDispose { commitPending() } }

    Column(modifier) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            SliderValue({ slider.value.roundToInt() }, unit, color)
        }
        Slider(
            state = slider,
            onValueChange = { next ->
                settling?.cancel()
                editing = true
                if (next.roundToInt() != slider.value.roundToInt()) {
                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                }
                slider.value = next
            },
            onValueChangeFinished = {
                editing = false
                val chosen = slider.value.roundToInt()
                settleAt(chosen)
                if (chosen != value) onCommit(chosen)
            },
            colors = SliderDefaults.colors(
                thumbColor = color,
                activeTrackColor = color,
                inactiveTrackColor = color.copy(alpha = 0.2f)
            ),
            modifier = Modifier.semantics { contentDescription = label }
        )
    }
}

/** 整数が変わったときだけ再コンポーズされる値の表示。増えると上へ、減ると下へ転がる。 */
@Composable
private fun SliderValue(value: () -> Int, unit: String, color: Color) {
    val shown by remember { derivedStateOf(value) }
    val previous = remember { intArrayOf(shown) }
    val direction = if (shown >= previous[0]) RollDirection.Up else RollDirection.Down
    LaunchedEffect(shown) { previous[0] = shown }
    RollingText(
        text = "$shown$unit",
        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
        color = color,
        direction = direction
    )
}
