package com.heli.obd.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LlmCacheTest {

    @Test
    fun `cacheKey 為 32 字元且可重現`() {
        val k1 = LlmCache.cacheKey(listOf("P0300"), listOf("引擎抖動"))
        val k2 = LlmCache.cacheKey(listOf("P0300"), listOf("引擎抖動"))
        assertEquals(32, k1.length)
        assertEquals(k1, k2)
    }

    @Test
    fun `cacheKey 對順序與大小寫不敏感`() {
        val a = LlmCache.cacheKey(listOf("p0300", "P0171"), listOf("抖動", "沒力"))
        val b = LlmCache.cacheKey(listOf("P0171", "P0300"), listOf("沒力", "抖動"))
        assertEquals(a, b)
    }

    @Test
    fun `cacheKey 不同輸入產生不同鍵`() {
        val a = LlmCache.cacheKey(listOf("P0300"), emptyList())
        val b = LlmCache.cacheKey(listOf("P0171"), emptyList())
        val c = LlmCache.cacheKey(emptyList(), listOf("引擎抖動"))
        assertNotEquals(a, b)
        assertNotEquals(a, c)
    }

    @Test
    fun `parse 對空或無效內容回傳空 map`() {
        assertTrue(LlmCache.parse(null).isEmpty())
        assertTrue(LlmCache.parse("").isEmpty())
        assertTrue(LlmCache.parse("not json").isEmpty())
        assertTrue(LlmCache.parse("{}").isEmpty())
    }

    @Test
    fun `serialize 與 parse round-trip`() {
        val entries = mapOf(
            "k1" to LlmCache.Entry("答案一", 1000L),
            "k2" to LlmCache.Entry("答案二", 2000L),
        )
        val parsed = LlmCache.parse(LlmCache.serialize(entries))
        assertEquals(2, parsed.size)
        assertEquals("答案一", parsed["k1"]!!.answer)
        assertEquals(1000L, parsed["k1"]!!.savedAt)
        assertEquals("答案二", parsed["k2"]!!.answer)
    }

    @Test
    fun `parse 略過缺少 key 或 answer 的項目`() {
        val json = """{"entries":[{"key":"k1","answer":"a","savedAt":1},{"key":"","answer":"b"},{"key":"k2","answer":""}]}"""
        val parsed = LlmCache.parse(json)
        assertEquals(1, parsed.size)
        assertTrue(parsed.containsKey("k1"))
    }

    @Test
    fun `putEntry 超過上限淘汰最舊項目`() {
        var map: Map<String, LlmCache.Entry> = emptyMap()
        map = LlmCache.putEntry(map, "a", LlmCache.Entry("A", 1L), maxEntries = 2)
        map = LlmCache.putEntry(map, "b", LlmCache.Entry("B", 2L), maxEntries = 2)
        map = LlmCache.putEntry(map, "c", LlmCache.Entry("C", 3L), maxEntries = 2)
        assertEquals(2, map.size)
        assertTrue(map.containsKey("b"))
        assertTrue(map.containsKey("c"))
    }

    @Test
    fun `putEntry 更新既有鍵不增加數量`() {
        var map: Map<String, LlmCache.Entry> = emptyMap()
        map = LlmCache.putEntry(map, "a", LlmCache.Entry("A", 1L), maxEntries = 2)
        map = LlmCache.putEntry(map, "a", LlmCache.Entry("A2", 5L), maxEntries = 2)
        assertEquals(1, map.size)
        assertEquals("A2", map["a"]!!.answer)
        assertEquals(5L, map["a"]!!.savedAt)
    }
}
