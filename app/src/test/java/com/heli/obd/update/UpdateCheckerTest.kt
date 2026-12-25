package com.heli.obd.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun versionParts_stripsPrefix() {
        assertEquals(listOf(0, 2, 0), UpdateChecker.versionParts("v0.2.0"))
    }

    @Test
    fun versionParts_plainNumber() {
        assertEquals(listOf(2), UpdateChecker.versionParts("2"))
    }

    @Test
    fun versionParts_suffixIgnored() {
        assertEquals(listOf(0, 2, 1), UpdateChecker.versionParts("0.2.1-rc1"))
    }

    @Test
    fun versionParts_threePartsOnly() {
        assertEquals(listOf(1, 2, 3), UpdateChecker.versionParts("1.2.3.4"))
    }

    @Test
    fun versionParts_empty() {
        assertEquals(emptyList<Int>(), UpdateChecker.versionParts(""))
    }

    @Test
    fun isNewer_minorBump() {
        assertTrue(UpdateChecker.isNewer("0.2.0", "0.2.1"))
    }

    @Test
    fun isNewer_patchBump() {
        assertTrue(UpdateChecker.isNewer("0.2.0", "0.3.0"))
    }

    @Test
    fun isNewer_majorBump() {
        assertTrue(UpdateChecker.isNewer("0.2.0", "1.0.0"))
    }

    @Test
    fun isNewer_sameVersion() {
        assertFalse(UpdateChecker.isNewer("0.2.0", "0.2.0"))
    }

    @Test
    fun isNewer_older() {
        assertFalse(UpdateChecker.isNewer("0.2.1", "0.2.0"))
    }

    @Test
    fun isNewer_shortListPadded() {
        assertTrue(UpdateChecker.isNewer("0.2", "0.2.1"))
        assertFalse(UpdateChecker.isNewer("0.2.1", "0.2"))
    }

    // ===== pickApkUrl（新舊版更新相容） =====

    private fun releaseJson(assets: String): org.json.JSONObject =
        org.json.JSONObject("""{"tag_name":"v0.5.4","assets":[$assets]}""")

    @Test
    fun pickApkUrl_prefersHelioObdApkAsset() {
        val json = releaseJson(
            """{"name":"other.apk","browser_download_url":"https://x/other.apk"},""" +
                """{"name":"HeliOBD.apk","browser_download_url":"https://x/HeliOBD.apk"}"""
        )
        assertEquals("https://x/HeliOBD.apk", UpdateChecker.pickApkUrl(json))
    }

    @Test
    fun pickApkUrl_fallsBackToAnyApkAsset() {
        val json = releaseJson(
            """{"name":"notes.txt","browser_download_url":"https://x/notes.txt"},""" +
                """{"name":"app-release.apk","browser_download_url":"https://x/app-release.apk"}"""
        )
        assertEquals("https://x/app-release.apk", UpdateChecker.pickApkUrl(json))
    }

    @Test
    fun pickApkUrl_returnsNullWhenNoApkAsset() {
        val json = releaseJson("""{"name":"notes.txt","browser_download_url":"https://x/notes.txt"}""")
        assertEquals(null, UpdateChecker.pickApkUrl(json))
        assertEquals(null, UpdateChecker.pickApkUrl(org.json.JSONObject("{}")))
    }

    @Test
    fun pickApkUrl_skipsAssetWithoutDownloadUrl() {
        val json = releaseJson(
            """{"name":"HeliOBD.apk","browser_download_url":""},""" +
                """{"name":"fallback.apk","browser_download_url":"https://x/fallback.apk"}"""
        )
        assertEquals("https://x/fallback.apk", UpdateChecker.pickApkUrl(json))
    }
}
