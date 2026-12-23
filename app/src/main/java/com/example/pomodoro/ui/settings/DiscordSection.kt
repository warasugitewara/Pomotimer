package com.example.pomodoro.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.pomodoro.R
import com.example.pomodoro.data.DiscordSettings
import com.example.pomodoro.data.SettingsKeys
import com.example.pomodoro.discord.RpcSendStatus
import com.example.pomodoro.discord.buildBridgeUrl

private const val MAX_PORT_LENGTH = 5

/** 数字以外や6桁以上になる入力は、その操作ごと取り消す。 */
internal val PortOnly = InputTransformation {
    if (length > MAX_PORT_LENGTH || !asCharSequence().all { it in '0'..'9' }) revertAllChanges()
}

@Composable
internal fun DiscordSection(
    discord: DiscordSettings,
    connectionTest: ConnectionTest,
    rpcSendStatus: RpcSendStatus?,
    actions: SettingsActions
) {
    SectionHeader("Discord RPC連携")
    ToggleRow(
        R.drawable.ic_smart_toy,
        "Waras-discordRPCと連携",
        "タイマー状態をDiscordのステータスに表示",
        discord.enabled,
        actions::setDiscordEnabled
    )
    ExpandableBlock(visible = discord.enabled) {
        BridgeConfig(discord, connectionTest, rpcSendStatus, actions)
    }
}

@Composable
private fun BridgeConfig(
    discord: DiscordSettings,
    connectionTest: ConnectionTest,
    rpcSendStatus: RpcSendStatus?,
    actions: SettingsActions
) {
    val host = rememberDraft(discord.host) { actions.set(SettingsKeys.DISCORD_BRIDGE_HOST, it) }
    val port = rememberDraft(discord.port) { actions.set(SettingsKeys.DISCORD_BRIDGE_PORT, it) }
    val token = rememberDraft(discord.token) { actions.set(SettingsKeys.DISCORD_BRIDGE_TOKEN, it) }

    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HostField(host, Modifier.weight(1.6f))
            PortField(port, discord.useHttps, Modifier.weight(1f))
        }
        HttpsRow(discord.useHttps) { actions.set(SettingsKeys.DISCORD_BRIDGE_HTTPS, it) }
        BridgeUrlPreview(host, port, discord.useHttps)
        TokenField(token)
        ConnectionTestRow(
            test = connectionTest,
            canTest = { host.text.isNotBlank() && token.text.isNotBlank() },
            onTest = {
                actions.testConnection(discord.copy(host = host.text, port = port.text, token = token.text))
            }
        )
        LastSendStatus(rpcSendStatus)
    }
}

@Composable
private fun HostField(draft: DraftField, modifier: Modifier = Modifier) {
    OutlinedTextField(
        state = draft.state,
        label = { Text("IPアドレス / ホスト名") },
        placeholder = { Text("例: 192.168.1.10") },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = modifier.draftFocus(draft),
        textStyle = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun PortField(draft: DraftField, useHttps: Boolean, modifier: Modifier = Modifier) {
    OutlinedTextField(
        state = draft.state,
        label = { Text("ポート") },
        placeholder = { Text(if (useHttps) "443" else DiscordSettings.DEFAULT_PORT) },
        inputTransformation = PortOnly,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.draftFocus(draft),
        textStyle = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun HttpsRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .switchRow(checked, onCheckedChange)
            .minimumInteractiveComponentSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("HTTPS", style = MaterialTheme.typography.bodySmall)
        Switch(checked = checked, onCheckedChange = null)
        Text(
            text = "自宅LAN / WireGuardのみで使うなら通常OFF",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BridgeUrlPreview(host: DraftField, port: DraftField, useHttps: Boolean) {
    val url = buildBridgeUrl(host.text, port.text, useHttps)
    Text(
        text = "接続先: ${url ?: "IPアドレスを入力してください"}",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun TokenField(draft: DraftField) {
    var visible by remember { mutableStateOf(false) }
    OutlinedSecureTextField(
        state = draft.state,
        label = { Text("Token") },
        textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    painterResource(if (visible) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                    contentDescription = if (visible) "非表示" else "表示"
                )
            }
        },
        modifier = Modifier.fillMaxWidth().draftFocus(draft),
        textStyle = MaterialTheme.typography.bodySmall
    )
}
