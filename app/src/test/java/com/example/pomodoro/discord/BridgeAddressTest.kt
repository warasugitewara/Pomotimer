package com.example.pomodoro.discord

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BridgeAddressTest {
    @Test fun portDefaultsDependOnTheScheme() {
        assertEquals("http://192.168.1.10:13520", buildBridgeUrl("192.168.1.10", "", false))
        assertEquals("https://rpc.example.com", buildBridgeUrl("rpc.example.com", "", true))
        assertEquals("https://rpc.example.com:8443", buildBridgeUrl("rpc.example.com", "8443", true))
        assertNull(buildBridgeUrl("  ", "13520", false))
    }

    @Test fun hostInputIsCleaned() {
        assertEquals("192.168.1.20", sanitizeHost(" http://192.168.1.20:9000/path "))
        assertEquals("fe80::1", sanitizeHost("[fe80::1]:80"))
        assertEquals("fe80::1", sanitizeHost("fe80::1"))
    }
}
