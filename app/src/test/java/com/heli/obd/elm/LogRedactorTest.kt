package com.heli.obd.elm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogRedactorTest {

    @Test
    fun `遮罩 VIN`() {
        val text = "VIN: 1HGCM82633A004352 ok"
        assertEquals("VIN: ***VIN*** ok", LogRedactor.redact(text))
    }

    @Test
    fun `遮罩 GitHub token`() {
        val ghp = "ghp_" + "a".repeat(36)
        val pat = "github_pat_" + "b".repeat(30)
        val text = "Authorization: Bearer $ghp and $pat"
        val out = LogRedactor.redact(text)
        assertFalse(out.contains(ghp))
        assertFalse(out.contains(pat))
        assertTrue(out.contains("***"))
    }

    @Test
    fun `遮罩 NVIDIA API key`() {
        val key = "nvapi-" + "x".repeat(20)
        val out = LogRedactor.redact("key=$key")
        assertFalse(out.contains(key))
        assertTrue(out.contains("***"))
    }

    @Test
    fun `遮罩 Bearer token`() {
        assertEquals("Authorization: Bearer ***", LogRedactor.redact("Authorization: Bearer abc12345xyz"))
    }

    @Test
    fun `遮罩授權金鑰`() {
        val key = "OBD-ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        val out = LogRedactor.redact("license=$key")
        assertFalse(out.contains(key))
        assertTrue(out.contains("***"))
    }

    @Test
    fun `遮罩座標 key equals value 與 JSON 形式`() {
        assertEquals("lat=*** lng=***", LogRedactor.redact("lat=25.0330 lng=121.5654"))
        val json = """{"lat": 25.033, "lng": 121.565}"""
        val out = LogRedactor.redact(json)
        assertFalse(out.contains("25.033"))
        assertFalse(out.contains("121.565"))
        assertTrue(out.contains("lat"))
        assertTrue(out.contains("lng"))
    }

    @Test
    fun `一般 LOG 內容不變`() {
        val text = "ATZ\r\nELM327 v1.5\r\n41 0C 1A F8\r\nSEARCHING...\r\n"
        assertEquals(text, LogRedactor.redact(text))
        assertFalse(LogRedactor.containsSensitive(text))
    }

    @Test
    fun `containsSensitive 偵測敏感資料`() {
        assertTrue(LogRedactor.containsSensitive("token=ghp_${"a".repeat(36)}"))
        assertTrue(LogRedactor.containsSensitive("lat=25.0"))
        assertFalse(LogRedactor.containsSensitive("just a normal log line"))
    }

    @Test
    fun `空字串原樣回傳`() {
        assertEquals("", LogRedactor.redact(""))
    }
}
