/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.llm

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * AI 診斷結果快取（files/llm_cache.json）。
 *
 * 同一組故障碼 + 症狀不重複呼叫 API；最多保留 50 筆，超過時淘汰最舊項目。
 * key 計算與序列化/淘汰邏輯為純函數，可單元測試。
 */
object LlmCache {

    private const val FILE_NAME = "llm_cache.json"
    private const val MAX_ENTRIES = 50

    data class Entry(val answer: String, val savedAt: Long)

    /** 快取鍵：故障碼（排序去重）+ 症狀（排序），與即時數據無關 */
    fun cacheKey(dtcCodes: List<String>, symptomNames: List<String>): String {
        val normalized = buildString {
            append(dtcCodes.map { it.trim().uppercase() }.filter { it.isNotEmpty() }.distinct().sorted().joinToString(","))
            append('|')
            append(symptomNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().joinToString(","))
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }.take(32)
    }

    internal fun parse(json: String?): MutableMap<String, Entry> {
        if (json.isNullOrBlank()) return mutableMapOf()
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return mutableMapOf()
        val arr = root.optJSONArray("entries") ?: return mutableMapOf()
        val map = mutableMapOf<String, Entry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val key = o.optString("key")
            val answer = o.optString("answer")
            if (key.isBlank() || answer.isBlank()) continue
            map[key] = Entry(answer, o.optLong("savedAt", 0L))
        }
        return map
    }

    internal fun serialize(entries: Map<String, Entry>): String {
        val arr = JSONArray()
        entries.forEach { (key, e) ->
            arr.put(
                JSONObject()
                    .put("key", key)
                    .put("answer", e.answer)
                    .put("savedAt", e.savedAt)
            )
        }
        return JSONObject().put("entries", arr).toString()
    }

    /** 寫入一筆並在超過上限時淘汰最舊項目（純函數，回傳新 map） */
    internal fun putEntry(
        map: Map<String, Entry>,
        key: String,
        entry: Entry,
        maxEntries: Int = MAX_ENTRIES,
    ): Map<String, Entry> {
        val result = LinkedHashMap(map)
        result.remove(key)
        result[key] = entry
        while (result.size > maxEntries) {
            val oldest = result.entries.minByOrNull { it.value.savedAt }?.key ?: break
            result.remove(oldest)
        }
        return result
    }

    fun get(context: Context, key: String): String? {
        val f = File(context.filesDir, FILE_NAME)
        if (!f.exists()) return null
        return parse(runCatching { f.readText() }.getOrNull())[key]?.answer
    }

    fun put(context: Context, key: String, answer: String, nowMs: Long = System.currentTimeMillis()) {
        val f = File(context.filesDir, FILE_NAME)
        val map = parse(runCatching { f.readText() }.getOrNull())
        val updated = putEntry(map, key, Entry(answer, nowMs))
        runCatching { f.writeText(serialize(updated)) }
    }

    fun clear(context: Context) {
        runCatching { File(context.filesDir, FILE_NAME).delete() }
    }
}
