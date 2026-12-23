package com.example.pomodoro.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.example.pomodoro.R
import com.example.pomodoro.ui.theme.AppTheme

/** 全テーマを色見本つきで横に並べる。1つだけ選べる。 */
@Composable
internal fun ThemeSwatches(
    current: AppTheme,
    samplesOf: (AppTheme) -> List<Color>,
    onSelect: (AppTheme) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = current.ordinal)
    LaunchedEffect(current) { listState.revealItem(current.ordinal) }

    LazyRow(
        state = listState,
        modifier = Modifier.selectableGroup(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(AppTheme.entries, key = { it.name }) { theme ->
            ThemeSwatch(
                name = theme.displayName,
                samples = samplesOf(theme),
                selected = theme == current,
                onClick = {
                    if (theme != current) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSelect(theme)
                }
            )
        }
    }
}

/** 端で切れている項目を選んだとき、全体が見えるところまで寄せる。 */
private suspend fun LazyListState.revealItem(index: Int) {
    val item = layoutInfo.visibleItemsInfo.find { it.index == index } ?: return
    val hiddenBefore = -item.offset
    val hiddenAfter = item.offset + item.size - (layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding)
    if (hiddenBefore > 0) animateScrollBy(-hiddenBefore.toFloat())
    else if (hiddenAfter > 0) animateScrollBy(hiddenAfter.toFloat())
}

/** 選ぶと角が丸くなり、枠がアクセント色になってチェックが付く。 */
@Composable
private fun ThemeSwatch(name: String, samples: List<Color>, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val selection = animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "swatch"
    )
    Column(
        Modifier
            .graphicsLayer {
                shape = RoundedCornerShape(swatchCorner(selection.value))
                clip = true
            }
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .drawBehind {
                val fraction = selection.value.coerceIn(0f, 1f)
                val border = lerp(1.dp, 2.dp, fraction).toPx()
                val corner = swatchCorner(selection.value).toPx() - border / 2
                drawRect(colors.surfaceVariant.copy(alpha = 0.3f))
                drawRoundRect(
                    color = lerp(colors.outline.copy(alpha = 0.2f), colors.primary, fraction),
                    topLeft = Offset(border / 2, border / 2),
                    size = Size(size.width - border, size.height - border),
                    cornerRadius = CornerRadius(corner),
                    style = Stroke(border)
                )
            }
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            samples.forEach { ColorDot(it, size = 24.dp) }
            Icon(
                painterResource(R.drawable.ic_check),
                contentDescription = null, // 選択中かどうかは selectable が読み上げる
                tint = colors.primary,
                modifier = Modifier.size(20.dp).graphicsLayer {
                    alpha = selection.value.coerceIn(0f, 1f)
                    scaleX = selection.value
                    scaleY = selection.value
                }
            )
        }
        Text(name, style = MaterialTheme.typography.labelMedium, color = colors.onBackground, maxLines = 1)
    }
}

private fun swatchCorner(selection: Float): Dp = lerp(12.dp, 24.dp, selection)

/** 色が変わるとなめらかに移る丸い見本。 */
@Composable
internal fun ColorDot(color: Color, size: Dp) {
    val fill = animateColorAsState(color, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "dot")
    val outline = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    Spacer(
        Modifier.size(size).drawBehind {
            drawCircle(fill.value)
            drawCircle(outline, radius = this.size.minDimension / 2 - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
        }
    )
}
