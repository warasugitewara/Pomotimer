package com.example.pomodoro.discord

import java.net.HttpURLConnection
import java.net.URL

private const val TIMEOUT_MILLIS = 8_000

/** 接続テストの結果。経路の問題(UNREACHABLE)とトークンの問題(AUTH_FAILED)を区別する。 */
enum class ConnectionTestResult { SUCCESS, AUTH_FAILED, UNREACHABLE }

/** 通常送信(/presence, /clear)の結果。 */
enum class RpcSendResult { SUCCESS, AUTH_FAILED, INVALID_CONTENT, UNREACHABLE }

/** Waras-discordRPC ブリッジ（docs/PROTOCOL.md）との HTTP 通信。呼び出しはブロッキング。 */
class BridgeClient {

    fun post(bridgeUrl: String, token: String, path: String, body: String): RpcSendResult =
        when (request(bridgeUrl, path, "POST", token, body)) {
            null          -> RpcSendResult.UNREACHABLE
            in 200..299   -> RpcSendResult.SUCCESS
            401, 403      -> RpcSendResult.AUTH_FAILED
            400, 413, 422 -> RpcSendResult.INVALID_CONTENT
            else          -> RpcSendResult.UNREACHABLE
        }

    fun health(bridgeUrl: String, token: String): ConnectionTestResult =
        when (request(bridgeUrl, "/health", "GET", token, body = null)) {
            null        -> ConnectionTestResult.UNREACHABLE
            in 200..299 -> ConnectionTestResult.SUCCESS
            401, 403    -> ConnectionTestResult.AUTH_FAILED // 経路は届いているがトークン不一致
            else        -> ConnectionTestResult.UNREACHABLE
        }

    /** HTTP ステータス。届かなければ null。 */
    private fun request(bridgeUrl: String, path: String, method: String, token: String, body: String?): Int? = try {
        val conn = URL(bridgeUrl.trimEnd('/') + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.connectTimeout = TIMEOUT_MILLIS
            conn.readTimeout = TIMEOUT_MILLIS
            if (body != null) {
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            conn.responseCode
        } finally {
            conn.disconnect()
        }
    } catch (_: Exception) {
        null
    }
}
