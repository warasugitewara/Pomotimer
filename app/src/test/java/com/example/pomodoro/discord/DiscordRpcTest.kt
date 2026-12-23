package com.example.pomodoro.discord

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.pomodoro.data.SettingsKeys
import com.example.pomodoro.data.SettingsRepository
import com.example.pomodoro.model.TimerState
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList

/** 手元に立てた偽ブリッジへ実際に HTTP で送り、届いた内容と順番を確かめる。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class DiscordRpcTest {

    @get:Rule val folder = TemporaryFolder()

    private class Received(val path: String, val token: String?, val body: JSONObject)

    private val received = CopyOnWriteArrayList<Received>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var server: HttpServer
    private lateinit var settings: SettingsRepository
    @Volatile private var status = 200
    @Volatile private var now = 1_000_000L
    private lateinit var rpc: DiscordRpc

    private val running = TimerState(isRunning = true, remainingSeconds = 1500)

    @Before fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { ex ->
            val body = ex.requestBody.readBytes().decodeToString()
            received += Received(ex.requestURI.path, ex.requestHeaders.getFirst("Authorization"), JSONObject(body.ifEmpty { "{}" }))
            ex.sendResponseHeaders(status, -1)
            ex.close()
        }
        server.start()
        settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { folder.newFile("t.preferences_pb").also { it.delete() } })
        runBlocking {
            settings.set(SettingsKeys.DISCORD_RPC_ENABLED, true)
            settings.set(SettingsKeys.DISCORD_BRIDGE_HOST, "127.0.0.1")
            settings.set(SettingsKeys.DISCORD_BRIDGE_PORT, server.address.port.toString())
            settings.set(SettingsKeys.DISCORD_BRIDGE_TOKEN, " secret ")
        }
        rpc = DiscordRpc(settings, scope = scope, now = { now })
    }

    @After fun tearDown() { server.stop(0); scope.cancel() }

    private fun waitFor(count: Int) {
        val limit = System.currentTimeMillis() + 5_000
        while (received.size < count && System.currentTimeMillis() < limit) Thread.sleep(10)
        assertEquals(count, received.size)
    }

    private fun settle() = Thread.sleep(200)

    @Test fun runningSendsAnEndTimeInsteadOfText() {
        rpc.report(running.copy(currentTaskName = "数学"), force = true)
        waitFor(1)
        val r = received.single()
        assertEquals("/presence", r.path)
        assertEquals("Bearer secret", r.token)
        assertEquals("🍅 数学", r.body.getJSONObject("data").getString("details"))
        assertEquals(2_500_000L, r.body.getJSONObject("data").getLong("end_ms"))
        assertEquals(2_530_000L, r.body.getLong("expires_at_ms"))
    }

    @Test fun ticksDoNotResendUntilTheKeepaliveInterval() {
        rpc.report(running, force = true); waitFor(1)
        repeat(5) { i -> now += 1_000; rpc.report(running.copy(remainingSeconds = 1499L - i)); settle() }
        waitFor(1)
        now += 10_000
        rpc.report(running.copy(remainingSeconds = 1485)); waitFor(2)
    }

    @Test fun failedSendIsNotRetriedEveryTick() {
        status = 500
        rpc.report(running, force = true); waitFor(1)
        now += 1_000; rpc.report(running.copy(remainingSeconds = 1499)); settle()
        waitFor(1)
        assertEquals(RpcSendResult.UNREACHABLE, rpc.lastSendStatus.value?.result)
    }

    @Test fun clearComesLastAndNextStartIsSent() {
        rpc.report(running, force = true)
        rpc.report(running)
        rpc.clear()
        settle(); settle()
        assertEquals("/clear", received.last().path)
        val n = received.size
        rpc.report(running); waitFor(n + 1)
    }

    @Test fun disablingClearsEvenThoughTheSettingIsAlreadyOff() {
        rpc.report(running, force = true); waitFor(1)
        runBlocking { settings.set(SettingsKeys.DISCORD_RPC_ENABLED, false) }
        rpc.clear(onDisabled = true)
        rpc.report(running) // OFF 後の tick は送られず、clear も妨げない
        waitFor(2)
        assertEquals("/clear", received.last().path)
    }

    @Test fun pausedSuffixSurvivesALongTaskName() {
        val p = Presence.of(TimerState(remainingSeconds = 90, currentTaskName = "🍅".repeat(200)), 0, null)
        assertTrue(p.details.endsWith(" (Paused)"))
        assertTrue(p.details.length <= 128)
        assertFalse(p.details.removeSuffix(" (Paused)").last().isHighSurrogate())
        assertEquals("Remaining: 1m 30s · Cycle 0/4", p.state)
    }

    @Test fun healthDistinguishesAuthFromReachability() = runBlocking {
        val d = settings.current().discord
        assertEquals(ConnectionTestResult.SUCCESS, rpc.testConnection(d))
        status = 401
        assertEquals(ConnectionTestResult.AUTH_FAILED, rpc.testConnection(d))
        server.stop(0)
        assertEquals(ConnectionTestResult.UNREACHABLE, rpc.testConnection(d))
    }
}
