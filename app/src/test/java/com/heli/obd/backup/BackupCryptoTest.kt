package com.heli.obd.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {

    @Test
    fun `encrypt 與 decrypt round-trip`() {
        val plain = """{"version":2,"prefs":{"obd_prefs":{"k":"v"}},"files":{},"dirs":{}}"""
        val encrypted = BackupCrypto.encrypt(plain, "correct horse battery staple")
        assertTrue(BackupCrypto.isEncrypted(encrypted))
        assertFalse(encrypted.contains("obd_prefs"))
        assertEquals(plain, BackupCrypto.decrypt(encrypted, "correct horse battery staple"))
    }

    @Test
    fun `encrypt 每次產生不同 salt 與 iv`() {
        val a = BackupCrypto.encrypt("data", "pw")
        val b = BackupCrypto.encrypt("data", "pw")
        assertFalse(a == b)
        assertEquals("data", BackupCrypto.decrypt(a, "pw"))
        assertEquals("data", BackupCrypto.decrypt(b, "pw"))
    }

    @Test
    fun `decrypt 密碼錯誤回傳 null`() {
        val encrypted = BackupCrypto.encrypt("secret data", "right-password")
        assertNull(BackupCrypto.decrypt(encrypted, "wrong-password"))
    }

    @Test
    fun `decrypt 資料遭竄改回傳 null`() {
        val encrypted = BackupCrypto.encrypt("secret data", "pw")
        val tampered = encrypted.replace("\"data\":\"", "\"data\":\"AAAA")
        assertNull(BackupCrypto.decrypt(tampered, "pw"))
    }

    @Test
    fun `isEncrypted 對一般備份與無效內容回傳 false`() {
        assertFalse(BackupCrypto.isEncrypted("""{"version":2}"""))
        assertFalse(BackupCrypto.isEncrypted("not json"))
        assertFalse(BackupCrypto.isEncrypted(""))
    }

    @Test
    fun `decrypt 對非加密信封回傳 null`() {
        assertNull(BackupCrypto.decrypt("""{"version":2}""", "pw"))
    }
}
