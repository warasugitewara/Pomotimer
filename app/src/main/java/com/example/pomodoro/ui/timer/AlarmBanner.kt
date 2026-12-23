package com.example.pomodoro.ui.timer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.pomodoro.R

@Composable
internal fun AlarmBanner(isPlaying: Boolean, onStop: () -> Unit, modifier: Modifier = Modifier) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = isPlaying,
        modifier = modifier,
        enter = fadeIn(motion.defaultEffectsSpec()) + expandVertically(motion.defaultSpatialSpec()),
        exit = fadeOut(motion.defaultEffectsSpec()) + shrinkVertically(motion.defaultSpatialSpec())
    ) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = CircleShape,
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Bell(isSwinging = isPlaying)
                Text("タイマー終了", style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = onStop) {
                    Text("アラームを停止", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun Bell(isSwinging: Boolean) {
    val angle = if (isSwinging) bellSwing() else null
    Icon(
        painterResource(R.drawable.ic_notifications_active),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier
            .preferredFrameRate(if (isSwinging) 60f else 0f)
            .graphicsLayer {
                // 吊り下げた鈴のように上端を軸に振る
                transformOrigin = TransformOrigin(0.5f, 0.1f)
                rotationZ = angle?.value ?: 0f
            }
    )
}

/** 「チリン、チリン、間」の1周期。0 で始まり 0 で終わるので、アニメーション無効時はまっすぐ止まる。 */
@Composable
private fun bellSwing(): State<Float> = rememberInfiniteTransition(label = "bell").animateFloat(
    initialValue = 0f,
    targetValue = 0f,
    animationSpec = infiniteRepeatable(
        animation = keyframes {
            durationMillis = 1200
            16f at 100
            -14f at 250
            11f at 400
            -8f at 550
            4f at 700
            0f at 850
        },
        repeatMode = RepeatMode.Restart
    ),
    label = "bellAngle"
)
