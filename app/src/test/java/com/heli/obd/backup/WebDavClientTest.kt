package com.heli.obd.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavClientTest {

    @Test
    fun `buildRemoteUrl 正確處理結尾斜線`() {
        assertEquals(
            "https://dav.example.com/backup/heliobd_backup.json",
            WebDavClient.buildRemoteUrl("https://dav.example.com/backup/"),
        )
        assertEquals(
            "https://dav.example.com/backup/heliobd_backup.json",
            WebDavClient.buildRemoteUrl("https://dav.example.com/backup"),
        )
        assertEquals(
            "https://dav.example.com/backup/custom.json",
            WebDavClient.buildRemoteUrl("https://dav.example.com/backup/", "/custom.json"),
        )
    }

    @Test
    fun `basicAuthHeader 產生正確 Base64`() {
        // base64("user:pass") = dXNlcjpwYXNz
        assertEquals("Basic dXNlcjpwYXNz", WebDavClient.basicAuthHeader("user", "pass"))
        assertEquals("Basic Og==", WebDavClient.basicAuthHeader("", ""))
    }

    @Test
    fun `isConfigured 只接受 http 或 https URL`() {
        assertTrue(WebDavClient.isConfigured(WebDavClient.Config("https://dav.example.com/x", "", "", false)))
        assertTrue(WebDavClient.isConfigured(WebDavClient.Config("http://192.168.1.10/dav", "", "", false)))
        assertFalse(WebDavClient.isConfigured(WebDavClient.Config("", "", "", false)))
        assertFalse(WebDavClient.isConfigured(WebDavClient.Config("ftp://example.com", "", "", false)))
        assertFalse(WebDavClient.isConfigured(WebDavClient.Config("dav.example.com", "", "", false)))
    }

    @Test
    fun `upload 未設定時回傳錯誤訊息`() {
        val err = WebDavClient.upload(WebDavClient.Config("", "", "", false), "{}")
        assertEquals("WebDAV is not configured", err)
    }
}
