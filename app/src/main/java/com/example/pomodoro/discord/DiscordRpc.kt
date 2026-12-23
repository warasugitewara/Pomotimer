package com.example.pomodoro.discord

import com.example.pomodoro.data.DiscordSettings
import com.example.pomodoro.data.SettingsRepository
import com.example.pomodoro.model.TimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

private const val MIN_INTERVAL_MILLIS = 15_000L
/** clear が届かないと expires_at_ms まで表示が残るため、到達不能時は数回だけ再試行する。 */
private const val CLEAR_MAX_ATTEMPTS = 3
private const val CLEAR_RETRY_DELAY_MILLIS = 3_000L

/** 通常送信の最後の結果と、その時刻(epoch ミリ秒)。 */
data class RpcSendStatus(val result: RpcSendResult, val atMillis: Long)

/**
 * タイマー状態を Discord のステータスへ反映する。
 * ベストエフォート：失敗は無視し、タイマー動作に影響を与えない。
 * サービスのライフサイクルに依存しないよう、専用スコープで送る。
 *
 * - 送信は [lock] で直列化し、古い要求は新しい要求に追い越されたら捨てる（世代番号）。
 *   並行 POST だと clear と presence の到着順が入れ替わり、停止後に表示が残ることがある。
 * - 同一内容は最短 15 秒間隔でのみ再送する（ブリッジ側 TTL 維持のためのキープアライブ）。
 *   失敗時も同じ間隔でしか再試行しないので、到達不能時に接続試行が積み上がらない。
 */
class DiscordRpc(
    private val settings: SettingsRepository,
    private val client: BridgeClient = BridgeClient(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val now: () -> Long = System::currentTimeMillis
) {
    private class Attempt(val body: String, val atMillis: Long)

    private val lock = Mutex()
    private val generation = AtomicLong(0)

    private val _lastSendStatus = MutableStateFlow<RpcSendStatus?>(null)
    /** 通常送信の最後の結果。null=プロセス起動後まだ送信していない。 */
    val lastSendStatus: StateFlow<RpcSendStatus?> = _lastSendStatus.asStateFlow()

    // 以下は lock 内でのみ読み書きする。
    private var lastSent: Attempt? = null
    private var lastAttempt: Attempt? = null
    private var lastEndMillis: Long? = null

    /** 状態の節目では [force] = true で、内容が同じでも即時送信する。 */
    fun report(state: TimerState, force: Boolean = false) {
        val gen = generation.incrementAndGet()
        val requestedAt = now()
        scope.launch {
            lock.withLock {
                if (gen != generation.get()) return@withLock // より新しい要求が控えている
                val target = target(settings.current().discord.takeIf { it.enabled }) ?: return@withLock

                val presence = Presence.of(state, requestedAt, lastEndMillis)
                lastEndMillis = presence.endMillis
                val attempt = Attempt(presence.toJson(), now())
                // 送信済みの内容も、失敗したばかりの内容も、間隔を空けてから送り直す
                if (!force && (attempt.repeats(lastSent) || attempt.repeats(lastAttempt))) return@withLock

                lastAttempt = attempt
                if (send(target, "/presence", attempt.body) == RpcSendResult.SUCCESS) lastSent = attempt
            }
        }
    }

    /**
     * Discord の表示を消す。
     * 連携を OFF にした直後は [onDisabled] = true で呼ぶ（OFF の保存後に呼ぶこと）。
     */
    fun clear(onDisabled: Boolean = false) {
        val gen = generation.incrementAndGet()
        scope.launch {
            repeat(CLEAR_MAX_ATTEMPTS) { attempt ->
                if (attempt > 0) delay(CLEAR_RETRY_DELAY_MILLIS)
                if (sendClear(gen, onDisabled) != RpcSendResult.UNREACHABLE) return@launch
            }
        }
    }

    /** /clear を1回送る。新しい要求に追い越された場合や無効・未設定時は送らず null を返す。 */
    private suspend fun sendClear(gen: Long, onDisabled: Boolean): RpcSendResult? = lock.withLock {
        val discord = settings.current().discord
        if (onDisabled) {
            // OFF 後も tick が世代番号を進める(送信はしない)ため世代では判定せず、再び ON にされたときだけやめる
            if (discord.enabled) return@withLock null
        } else if (gen != generation.get() || !discord.enabled) {
            return@withLock null
        }
        val target = target(discord) ?: return@withLock null
        val result = send(target, "/clear", Presence.clearJson())
        // 成否に関わらずリセットする(次の開始時は必ず送信させる)
        lastSent = null
        lastAttempt = null
        lastEndMillis = null
        result
    }

    /** 設定画面の「接続テスト」用。経路と認証を切り分けた結果を返す。 */
    suspend fun testConnection(discord: DiscordSettings): ConnectionTestResult {
        val url = discord.bridgeUrl() ?: return ConnectionTestResult.UNREACHABLE
        return withContext(Dispatchers.IO) { client.health(url, discord.token.trim()) }
    }

    private class Target(val url: String, val token: String)

    private fun target(discord: DiscordSettings?): Target? {
        val url = discord?.bridgeUrl() ?: return null
        val token = discord.token.trim().ifEmpty { return null }
        return Target(url, token)
    }

    private fun send(target: Target, path: String, body: String): RpcSendResult =
        client.post(target.url, target.token, path, body)
            .also { _lastSendStatus.value = RpcSendStatus(it, now()) }

    private fun Attempt.repeats(previous: Attempt?): Boolean =
        previous != null && body == previous.body && atMillis - previous.atMillis < MIN_INTERVAL_MILLIS
}
