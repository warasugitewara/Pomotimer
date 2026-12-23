package com.example.pomodoro.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset

/** 桁が変わるときに転がる向き。 */
enum class RollDirection { Up, Down }

/**
 * 変わった文字だけが縦に転がって入れ替わるテキスト。等幅フォントで使う前提。
 * 桁は右から数えて対応付けるので、"9" → "10" でも一の位は一の位のまま動く。
 */
@Composable
fun RollingText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    direction: RollDirection = RollDirection.Up,
    description: String = text
) {
    // 位置の動きだが spatial は使わない。毎秒弾むと、集中の道具として目障りになる
    val slide = MaterialTheme.motionScheme.defaultEffectsSpec<IntOffset>()
    val fade = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val sign = if (direction == RollDirection.Up) 1 else -1

    // 読み上げでは1文字ずつではなく全体を1つの値として扱う
    Row(modifier.clearAndSetSemantics { contentDescription = description }) {
        text.forEachIndexed { index, char ->
            key(text.length - index) {
                AnimatedContent(
                    targetState = char,
                    transitionSpec = {
                        ContentTransform(
                            targetContentEnter = slideInVertically(slide) { sign * it / 3 } + fadeIn(fade),
                            initialContentExit = slideOutVertically(slide) { -sign * it / 3 } + fadeOut(fade),
                            sizeTransform = SizeTransform(clip = false)
                        )
                    },
                    label = "digit"
                ) { Text(it.toString(), style = style, color = color, softWrap = false) }
            }
        }
    }
}
