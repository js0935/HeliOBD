package com.heli.obd.backup

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupStoreRoundTripTest {

    @Test
    fun `buildBackupJson 與 parseBackup round-trip 保留所有型別與目錄`() {
        val prefs = mapOf(
            "obd_prefs" to mapOf<String, Any?>(
                "k_str" to "v",
                "k_bool" to true,
                "k_int" to 7,
                "k_long" to 9_000_000_000L,
                "k_float" to 1.5f,
                "k_set" to setOf("a", "b"),
            ),
            "empty_prefs" to emptyMap(),
        )
        val files = mapOf("vehicles.json" to "[]")
        val dirs = mapOf(
            "trips" to mapOf("trip_1.json" to "{}"),
            "empty_dir" to emptyMap(),
        )

        val json = BackupStore.buildBackupJson(prefs, files, dirs, exportedAt = 123L)
        assertEquals(2, JSONObject(json).getInt("version"))
        assertEquals(123L, JSONObject(json).getLong("exportedAt"))

        val parsed = BackupStore.parseBackup(json)!!
        val p = parsed.prefs["obd_prefs"]!!
        assertEquals("v", p["k_str"])
        assertEquals(true, p["k_bool"])
        assertEquals(7, p["k_int"])
        assertEquals(9_000_000_000L, p["k_long"])
        assertEquals(1.5f, p["k_float"])
        assertEquals(listOf("a", "b"), p["k_set"])
        assertTrue(!parsed.prefs.containsKey("empty_prefs"))

        assertEquals("[]", parsed.files["vehicles.json"])
        assertEquals("{}", parsed.dirs["trips"]!!["trip_1.json"])
        assertTrue(!parsed.dirs.containsKey("empty_dir"))
    }

    @Test
    fun `parseBackup 版本高於支援版本回傳 null`() {
        val json = JSONObject().put("version", BackupStore.VERSION + 1).toString()
        assertNull(BackupStore.parseBackup(json))
    }

    @Test
    fun `parseBackup 無版本欄位視為 v1 可解析`() {
        val json = JSONObject()
            .put("prefs", JSONObject().put("obd_prefs", JSONObject()))
            .toString()
        assertEquals(true, BackupStore.parseBackup(json) != null)
    }

    @Test
    fun `parseBackup 無效 JSON 回傳 null`() {
        assertNull(BackupStore.parseBackup("not json"))
        assertNull(BackupStore.parseBackup(""))
    }
}
