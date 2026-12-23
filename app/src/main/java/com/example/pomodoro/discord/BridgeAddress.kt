package com.example.pomodoro.discord

import com.example.pomodoro.data.DiscordSettings

/**
 * 設定から "http(s)://host:port" を組み立てる。host 未設定は null。
 * port が空の場合、HTTP はブリッジ既定ポート、HTTPS はリバースプロキシ想定でポート省略(443)とする。
 */
fun buildBridgeUrl(host: String, port: String, useHttps: Boolean): String? {
    val cleanHost = sanitizeHost(host)
    if (cleanHost.isBlank()) return null
    val scheme = if (useHttps) "https" else "http"
    val portPart = when {
        port.isNotBlank() -> ":${port.trim()}"
        useHttps          -> ""
        else              -> ":${DiscordSettings.DEFAULT_PORT}"
    }
    return "$scheme://$cleanHost$portPart"
}

fun DiscordSettings.bridgeUrl(): String? = buildBridgeUrl(host, port, useHttps)

private val SchemePrefix = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://")

/**
 * ホスト入力の揺れを吸収する。"http://192.168.1.20/" のようにスキームや
 * パス・ポートが混入していると "http://http://..." になり必ず接続失敗するため、
 * ホスト名/IP だけを取り出す。
 */
fun sanitizeHost(raw: String): String {
    val h = raw.trim().replace(SchemePrefix, "").substringBefore('/')
    return when {
        h.startsWith("[")          -> h.substringBefore(']').removePrefix("[") // [IPv6]:port
        h.count { it == ':' } == 1 -> h.substringBefore(':')                   // host:port 形式のポート混入
        else                       -> h                                        // 生 IPv6 は温存
    }.trim()
}
