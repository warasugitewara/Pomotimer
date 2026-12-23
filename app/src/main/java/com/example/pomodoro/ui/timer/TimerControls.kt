package com.example.pomodoro.ui.timer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import com.example.pomodoro.R
import com.example.pomodoro.model.SessionMode

@Composable
internal fun TimerControls(
    isRunning: Boolean,
    mode: SessionMode,
    actions: TimerActions,
    onOpenStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier, Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
        ResetButton(onClick = actions::reset)
        PlayPauseButton(isRunning, mode, onStart = actions::start, onPause = actions::pause)
        IconButton(onClick = onOpenStats, modifier = Modifier.size(48.dp)) {
            Icon(
                painterResource(R.drawable.ic_bar_chart),
                contentDescription = "統計を見る",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ResetButton(onClick: () -> Unit) {
    var spins by remember { mutableIntStateOf(0) }
    val rotation = animateFloatAsState(-360f * spins, MaterialTheme.motionScheme.slowSpatialSpec(), label = "resetSpin")
    IconButton(onClick = { spins++; onClick() }, modifier = Modifier.size(48.dp)) {
        Icon(
            painterResource(R.drawable.ic_reset),
            contentDescription = "リセット",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer { rotationZ = rotation.value }
        )
    }
}

/** 停止中は円、実行中は角丸の四角。押している間は角が立ち、わずかに縮む。 */
@Composable
private fun PlayPauseButton(isRunning: Boolean, mode: SessionMode, onStart: () -> Unit, onPause: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale = animateFloatAsState(
        if (pressed) 0.93f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "playSquish"
    )
    val container by animateColorAsState(mode.color, MaterialTheme.motionScheme.slowEffectsSpec(), label = "playColor")
    val toggle = {
        haptics.performHapticFeedback(if (isRunning) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
        if (isRunning) onPause() else onStart()
    }

    FilledIconToggleButton(
        checked = isRunning,
        onCheckedChange = { toggle() },
        shapes = IconButtonDefaults.toggleableShapes(
            shape = CircleShape,
            pressedShape = RoundedCornerShape(20.dp),
            checkedShape = RoundedCornerShape(30.dp)
        ),
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = container,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            checkedContainerColor = container,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary
        ),
        interactionSource = interactions,
        modifier = Modifier
            // 名前が「開始／一時停止」と変わるので、トグルの「オン／オフ」まで読むと意味が重なる
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = if (isRunning) "一時停止" else "開始"
                onClick { toggle(); true }
            }
            .size(96.dp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
    ) { PlayPauseIcon(isRunning) }
}

@Composable
private fun PlayPauseIcon(isRunning: Boolean) {
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    AnimatedContent(
        targetState = isRunning,
        transitionSpec = {
            (scaleIn(spatial, initialScale = 0.4f) + fadeIn(effects)) togetherWith
                (scaleOut(spatial, targetScale = 0.4f) + fadeOut(effects))
        },
        contentAlignment = Alignment.Center,
        label = "playPauseIcon"
    ) { running ->
        val rotation = transition.animateFloat({ spatial }, label = "iconRotation") {
            when (it) {
                EnterExitState.PreEnter -> -90f
                EnterExitState.Visible  -> 0f
                EnterExitState.PostExit -> 90f
            }
        }
        Icon(
            painterResource(if (running) R.drawable.ic_pause else R.drawable.ic_play),
            contentDescription = null,
            modifier = Modifier.size(36.dp).graphicsLayer { rotationZ = rotation.value }
        )
    }
}
