package com.example.pomodoro.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pomodoro.R
import com.example.pomodoro.data.AppSettings
import com.example.pomodoro.data.SettingsKeys
import com.example.pomodoro.ui.theme.AppTheme
import com.example.pomodoro.ui.theme.isHexColor
import com.example.pomodoro.ui.theme.parseHexColor

@Composable
internal fun ThemeSection(settings: AppSettings, actions: SettingsActions) {
    val current = AppTheme.fromName(settings.themeName)

    SectionHeader("ビジュアル")
    ListItem(
        leadingContent = { Icon(painterResource(R.drawable.ic_palette), null) },
        supportingContent = { Text(current.displayName) },
        shapes = ListItemDefaults.shapes(shape = RectangleShape)
    ) { Text("テーマ選択", fontWeight = FontWeight.Medium) }

    ThemeSwatches(
        current = current,
        samplesOf = { it.samples(settings.customBg, settings.customText, settings.customAccent) },
        onSelect = { actions.set(SettingsKeys.APP_THEME, it.name) }
    )

    ExpandableBlock(visible = current == AppTheme.CUSTOM) {
        Card(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ColorCodeInput("背景色", settings.customBg) { actions.set(SettingsKeys.CUSTOM_BG_COLOR, it) }
                ColorCodeInput("テキスト", settings.customText) { actions.set(SettingsKeys.CUSTOM_TEXT_COLOR, it) }
                ColorCodeInput("アクセント", settings.customAccent) { actions.set(SettingsKeys.CUSTOM_ACCENT_COLOR, it) }
            }
        }
    }
}

/** #RRGGBB として正しくなったときだけ [onApply] を呼ぶ。 */
@Composable
private fun ColorCodeInput(label: String, value: String, onApply: (String) -> Unit) {
    val draft = rememberDraft(value, accepts = ::isHexColor, save = onApply)
    val isValid = isHexColor(draft.text)

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ColorDot(if (isValid) parseHexColor(draft.text) else Color.Gray, size = 32.dp)
        OutlinedTextField(
            state = draft.state,
            label = { Text(label) },
            placeholder = { Text("#RRGGBB") },
            isError = draft.text.isNotEmpty() && !isValid,
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.weight(1f).draftFocus(draft),
            textStyle = MaterialTheme.typography.bodySmall
        )
    }
}
