package com.heli.obd.elm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DtcUpdaterTest {

    @Test
    fun `parseLatestRelease 解析 assets 清單`() {
        val json = """
            {
              "tag_name": "v0.4.5",
              "assets": [
                {"name": "HeliOBD.apk", "browser_download_url": "https://example.com/app.apk", "size": 12345},
                {"name": "dtc_codes.db", "browser_download_url": "https://example.com/dtc_codes.db", "size": 999999}
              ]
            }
        """.trimIndent()
        val assets = DtcUpdater.parseLatestRelease(json)
        assertEquals(2, assets.size)
        assertEquals("HeliOBD.apk", assets[0].name)
        assertEquals("https://example.com/dtc_codes.db", assets[1].url)
        assertEquals(999999L, assets[1].size)
    }

    @Test
    fun `parseLatestRelease 無 assets 或無效 JSON 回傳空清單`() {
        assertTrue(DtcUpdater.parseLatestRelease("{}").isEmpty())
        assertTrue(DtcUpdater.parseLatestRelease("""{"assets":[]}""").isEmpty())
        assertTrue(DtcUpdater.parseLatestRelease("not json").isEmpty())
        assertTrue(DtcUpdater.parseLatestRelease("").isEmpty())
    }

    @Test
    fun `parseLatestRelease 略過缺少名稱或網址的資產`() {
        val json = """
            {"assets":[
              {"name":"", "browser_download_url":"https://x"},
              {"name":"a.db", "browser_download_url":""},
              {"name":"b.db", "browser_download_url":"https://y"}
            ]}
        """.trimIndent()
        val assets = DtcUpdater.parseLatestRelease(json)
        assertEquals(1, assets.size)
        assertEquals("b.db", assets[0].name)
    }

    @Test
    fun `isValidSqliteHeader 驗證 SQLite 檔頭`() {
        val header = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
        assertEquals(16, header.size)
        assertTrue(DtcUpdater.isValidSqliteHeader(header))
    }

    @Test
    fun `isValidSqliteHeader 拒絕非 SQLite 或過短內容`() {
        assertFalse(DtcUpdater.isValidSqliteHeader("SQLite format 3".toByteArray(Charsets.US_ASCII)))
        assertFalse(DtcUpdater.isValidSqliteHeader("not a database.....".toByteArray(Charsets.US_ASCII)))
        assertFalse(DtcUpdater.isValidSqliteHeader(ByteArray(0)))
        assertFalse(DtcUpdater.isValidSqliteHeader(ByteArray(10)))
    }
}
