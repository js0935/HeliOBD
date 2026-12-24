package com.heli.obd.backup

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupStoreCodecTest {

    @Test
    fun `encodeValue 與 decodeValue string round-trip`() {
        val encoded = BackupStore.encodeValue("hello")
        val decoded = BackupStore.decodeValue(encoded)
        assertEquals("string" to "hello", decoded)
    }

    @Test
    fun `encodeValue 與 decodeValue boolean round-trip`() {
        assertEquals("boolean" to true, BackupStore.decodeValue(BackupStore.encodeValue(true)))
        assertEquals("boolean" to false, BackupStore.decodeValue(BackupStore.encodeValue(false)))
    }

    @Test
    fun `encodeValue 與 decodeValue int long round-trip`() {
        assertEquals("int" to 42, BackupStore.decodeValue(BackupStore.encodeValue(42)))
        assertEquals("long" to 9_000_000_000L, BackupStore.decodeValue(BackupStore.encodeValue(9_000_000_000L)))
    }

    @Test
    fun `encodeValue 與 decodeValue float round-trip`() {
        assertEquals("float" to 1.5f, BackupStore.decodeValue(BackupStore.encodeValue(1.5f)))
    }

    @Test
    fun `encodeValue 與 decodeValue stringset round-trip`() {
        val encoded = BackupStore.encodeValue(setOf("a", "b"))
        assertEquals("stringset" to listOf("a", "b"), BackupStore.decodeValue(encoded))
    }

    @Test
    fun `encodeValue 未知型別退回字串`() {
        val encoded = BackupStore.encodeValue(3.14)
        assertEquals("string" to "3.14", BackupStore.decodeValue(encoded))
    }

    @Test
    fun `decodeValue 對 null 或未知型別回傳 null`() {
        assertNull(BackupStore.decodeValue(null))
        assertNull(BackupStore.decodeValue(JSONObject().put("t", "unknown").put("v", 1)))
    }

    @Test
    fun `decodeValue 缺少 v 欄位回傳 null`() {
        assertNull(BackupStore.decodeValue(JSONObject().put("t", "string")))
    }

    @Test
    fun `stringset 以 JSONArray 儲存`() {
        val encoded = BackupStore.encodeValue(setOf("x", "y"))
        val arr = encoded.get("v") as JSONArray
        assertEquals(2, arr.length())
    }
}
