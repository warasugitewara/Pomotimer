package com.example.pomodoro.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.pomodoro.discord.ConnectionTestResult
import com.example.pomodoro.discord.RpcSendResult
import com.example.pomodoro.discord.RpcSendStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 「接続テスト」ボタンと、その右に出る結果。[canTest] は入力のたびに変わるので、ここだけで読む。 */
@Composable
internal fun ConnectionTestRow(test: ConnectionTest, canTest: () -> Boolean, onTest: () -> Unit) {
    val running = test == ConnectionTest.Running
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onTest, enabled = canTest() && !running) {
            val motion = MaterialTheme.motionScheme
            AnimatedVisibility(
                visible = running,
                enter = expandHorizontally(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                exit = shrinkHorizontally(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec())
            ) {
                CircularProgressIndicator(Modifier.padding(end = 8.dp).size(16.dp), strokeWidth = 2.dp)
            }
            Text("接続テスト")
        }
        TestResult((test as? ConnectionTest.Done)?.result)
    }
}

@Composable
private fun TestResult(result: ConnectionTestResult?) {
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    AnimatedContent(
        targetState = result,
        transitionSpec = {
            ContentTransform(
                targetContentEnter = slideInVertically(spatial) { it / 2 } + fadeIn(effects),
                initialContentExit = fadeOut(effects),
                sizeTransform = SizeTransform(clip = false)
            )
        },
        contentAlignment = Alignment.CenterStart,
        // ボタンから離れた場所に出るので、読み上げでも結果を知らせる
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        label = "testResult"
    ) { shown ->
        if (shown != null) StatusText(shown.message, isError = shown != ConnectionTestResult.SUCCESS)
    }
}

/** 最後に Discord へ送った結果。同じ結果が続く間は時刻だけを書き換える。 */
@Composable
internal fun LastSendStatus(status: RpcSendStatus?) {
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    AnimatedContent(
        targetState = status,
        contentKey = { it?.result },
        transitionSpec = { ContentTransform(fadeIn(effects), fadeOut(effects)) },
        label = "lastSend"
    ) { shown ->
        if (shown != null) {
            StatusText(
                "最終送信: ${shown.result.message}（${formatTime(shown.atMillis)}）",
                isError = shown.result != RpcSendResult.SUCCESS
            )
        }
    }
}

@Composable
private fun StatusText(text: String, isError: Boolean) {
    Text(
        text,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.labelMedium
    )
}

private val ConnectionTestResult.message: String
    get() = when (this) {
        ConnectionTestResult.SUCCESS     -> "✅ 接続成功"
        ConnectionTestResult.AUTH_FAILED -> "❌ 認証失敗（Tokenを確認）"
        ConnectionTestResult.UNREACHABLE -> "❌ 到達できません（VPN/IP/ポート/PC側ファイアウォールを確認）"
    }

private val RpcSendResult.message: String
    get() = when (this) {
        RpcSendResult.SUCCESS         -> "✅ 成功"
        RpcSendResult.AUTH_FAILED     -> "❌ 認証失敗"
        RpcSendResult.INVALID_CONTENT -> "❌ 内容エラー"
        RpcSendResult.UNREACHABLE     -> "❌ 到達できません"
    }

private val TimeFormat = DateTimeFormatter.ofPattern("HH:mm:ss")

private fun formatTime(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).format(TimeFormat)
