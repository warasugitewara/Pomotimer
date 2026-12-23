package com.example.pomodoro.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SectionHeader(title: String) {
    Text(
        title,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 8.dp),
        letterSpacing = 1.sp
    )
}

@Composable
internal fun ToggleRow(
    @DrawableRes icon: Int,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    SettingsRow(
        icon = icon,
        title = title,
        supporting = description,
        modifier = Modifier.switchRow(checked, onCheckedChange),
        // 押せるのは行全体の1か所だけにする
        trailing = { Switch(checked = checked, onCheckedChange = null) }
    )
}

@Composable
internal fun InfoRow(@DrawableRes icon: Int, title: String, value: String) = SettingsRow(icon, title, value)

@Composable
internal fun LinkRow(@DrawableRes icon: Int, title: String, label: String, url: String) {
    val uriHandler = LocalUriHandler.current
    SettingsRow(
        icon = icon,
        title = title,
        supporting = label,
        modifier = Modifier.clickable { uriHandler.openUri(url) },
        supportingColor = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SettingsRow(
    @DrawableRes icon: Int,
    title: String,
    supporting: String,
    modifier: Modifier = Modifier,
    supportingColor: Color = Color.Unspecified,
    trailing: @Composable (() -> Unit)? = null
) {
    ListItem(
        modifier = modifier,
        leadingContent = { Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailingContent = trailing,
        supportingContent = { Text(supporting, fontSize = 12.sp, color = supportingColor) },
        // 行どうしを隙間なくつなげるため、既定の角丸は使わない
        shapes = ListItemDefaults.shapes(shape = RectangleShape)
    ) { Text(title, fontWeight = FontWeight.Medium) }
}

/** 行全体を1つのスイッチとして扱う。 */
@Composable
internal fun Modifier.switchRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit): Modifier {
    val haptics = LocalHapticFeedback.current
    return toggleable(value = checked, role = Role.Switch) {
        haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
        onCheckedChange(it)
    }
}

/** スイッチや選択に応じて縦に開閉するまとまり。 */
@Composable
internal fun ExpandableBlock(visible: Boolean, content: @Composable () -> Unit) {
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
        exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.defaultEffectsSpec())
    ) { content() }
}
