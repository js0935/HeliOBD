/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.backup

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 設定備份 / 還原：將所有 SharedPreferences 與 files 目錄下的使用者資料
 * 打包為單一 JSON 字串，可匯出至雲端（Google Drive 等）或本地儲存。
 *
 * v2 起納入目錄型資料（trips / datalog / charts），避免還原後行程與錄製資料遺失。
 * JSON 組裝與解析抽為純函數（buildBackupJson / parseBackup），可單元測試。
 */
object BackupStore {

    const val VERSION = 2
    const val IMPORT_ERR_INVALID = -1
    const val IMPORT_ERR_PASSWORD = -2

    /** 排除敏感資料時略過的 SharedPreferences 名稱 */
    private const val LICENSE_PREFS = "obd_license_store"
    /** 排除敏感資料時自 obd_prefs 移除的金鑰 */
    private val SENSITIVE_KEYS = setOf("llm_api_key", "github_token")

    private val PREFS_NAMES = listOf(
        "obd_prefs",
        "maintenance_prefs",
        "vehicle_prefs",
        "alert_prefs",
        "fuel_prefs",
        "trip_prefs",
        "obd_license_store",
        "heliobd_fuel_cal",
        "monitor_tiles",
        "heliobd_demo",
        "unit_system",
    )

    private val FILE_NAMES = listOf(
        "custom_pids.json",
        "vehicles.json",
        "leaf_battery.json",
        "accel_scores.json",
    )

    private val DIR_NAMES = listOf(
        "trips",
        "datalog",
        "charts",
    )

    /** 解析後的備份內容（純資料） */
    data class ParsedBackup(
        val prefs: Map<String, Map<String, Any>>,
        val files: Map<String, String>,
        val dirs: Map<String, Map<String, String>>,
    )

    /** 產生備份 JSON 字串；excludeSecrets = true 時排除授權金鑰與 API Key */
    fun export(context: Context, excludeSecrets: Boolean = false): String {
        val prefs = mutableMapOf<String, Map<String, Any?>>()
        PREFS_NAMES.forEach { name ->
            if (excludeSecrets && name == LICENSE_PREFS) return@forEach
            val all = context.getSharedPreferences(name, Context.MODE_PRIVATE).all
            if (all.isNotEmpty()) {
                prefs[name] = if (excludeSecrets) {
                    all.filterKeys { it !in SENSITIVE_KEYS }
                } else {
                    all
                }
            }
        }

        val files = mutableMapOf<String, String>()
        FILE_NAMES.forEach { name ->
            val f = File(context.filesDir, name)
            if (f.exists()) {
                files[name] = runCatching { f.readText() }.getOrNull().orEmpty()
            }
        }

        val dirs = mutableMapOf<String, Map<String, String>>()
        DIR_NAMES.forEach { dirName ->
            val dir = File(context.filesDir, dirName)
            if (dir.isDirectory) {
                val entries = mutableMapOf<String, String>()
                dir.listFiles()?.filter { it.isFile }?.forEach { f ->
                    runCatching { entries[f.name] = f.readText() }
                }
                if (entries.isNotEmpty()) dirs[dirName] = entries
            }
        }
        return buildBackupJson(prefs, files, dirs, System.currentTimeMillis())
    }

    /**
     * 從備份 JSON 還原。回傳成功還原的項目數；
     * 加密備份需提供正確密碼，否則回傳 [IMPORT_ERR_PASSWORD]；
     * JSON 格式錯誤或備份版本高於目前支援版本時回傳 [IMPORT_ERR_INVALID]。
     */
    fun import(context: Context, json: String, password: String? = null): Int {
        val plain = if (BackupCrypto.isEncrypted(json)) {
            if (password.isNullOrEmpty()) return IMPORT_ERR_PASSWORD
            BackupCrypto.decrypt(json, password) ?: return IMPORT_ERR_PASSWORD
        } else {
            json
        }
        val parsed = parseBackup(plain) ?: return IMPORT_ERR_INVALID
        var restored = 0

        parsed.prefs.forEach { (name, entries) ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit {
                entries.forEach { (key, value) ->
                    when (value) {
                        is String -> putString(key, value)
                        is Boolean -> putBoolean(key, value)
                        is Int -> putInt(key, value)
                        is Long -> putLong(key, value)
                        is Float -> putFloat(key, value)
                        is List<*> -> putStringSet(key, value.map { it.toString() }.toSet())
                        else -> return@forEach
                    }
                    restored++
                }
            }
        }

        parsed.files.forEach { (name, content) ->
            if (name in FILE_NAMES) {
                runCatching { File(context.filesDir, name).writeText(content) }.onSuccess {
                    restored++
                }
            }
        }

        parsed.dirs.forEach { (dirName, entries) ->
            if (dirName !in DIR_NAMES) return@forEach
            val dir = File(context.filesDir, dirName).apply { mkdirs() }
            entries.forEach { (fileName, content) ->
                if (fileName.contains('/') || fileName.contains('\\') || fileName.contains("..")) {
                    return@forEach
                }
                runCatching { File(dir, fileName).writeText(content) }.onSuccess {
                    restored++
                }
            }
        }
        return restored
    }

    /** 純函數：組裝備份 JSON（供匯出與單元測試使用） */
    internal fun buildBackupJson(
        prefs: Map<String, Map<String, Any?>>,
        files: Map<String, String>,
        dirs: Map<String, Map<String, String>>,
        exportedAt: Long,
    ): String {
        val root = JSONObject()
        root.put("version", VERSION)
        root.put("exportedAt", exportedAt)

        val prefsJson = JSONObject()
        prefs.forEach { (name, entries) ->
            if (entries.isNotEmpty()) {
                val e = JSONObject()
                entries.forEach { (k, v) -> e.put(k, encodeValue(v)) }
                prefsJson.put(name, e)
            }
        }
        root.put("prefs", prefsJson)

        val filesJson = JSONObject()
        files.forEach { (name, content) -> filesJson.put(name, content) }
        root.put("files", filesJson)

        val dirsJson = JSONObject()
        dirs.forEach { (dirName, entries) ->
            if (entries.isNotEmpty()) {
                val e = JSONObject()
                entries.forEach { (fileName, content) -> e.put(fileName, content) }
                dirsJson.put(dirName, e)
            }
        }
        root.put("dirs", dirsJson)
        return root.toString()
    }

    /** 純函數：解析備份 JSON；格式錯誤或版本過新回傳 null */
    internal fun parseBackup(json: String): ParsedBackup? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        if (root.optInt("version", 1) > VERSION) return null

        val prefs = mutableMapOf<String, Map<String, Any>>()
        root.optJSONObject("prefs")?.let { p ->
            p.keys().forEach { name ->
                val entries = p.optJSONObject(name) ?: return@forEach
                val map = mutableMapOf<String, Any>()
                entries.keys().forEach { key ->
                    decodeValue(entries.optJSONObject(key))?.let { (_, value) ->
                        map[key] = value
                    }
                }
                prefs[name] = map
            }
        }

        val files = mutableMapOf<String, String>()
        root.optJSONObject("files")?.let { f ->
            f.keys().forEach { name -> files[name] = f.optString(name) }
        }

        val dirs = mutableMapOf<String, Map<String, String>>()
        root.optJSONObject("dirs")?.let { d ->
            d.keys().forEach { dirName ->
                val entries = d.optJSONObject(dirName) ?: return@forEach
                val map = mutableMapOf<String, String>()
                entries.keys().forEach { fileName ->
                    map[fileName] = entries.optString(fileName)
                }
                dirs[dirName] = map
            }
        }
        return ParsedBackup(prefs, files, dirs)
    }

    internal fun encodeValue(v: Any?): JSONObject = JSONObject().apply {
        when (v) {
            is String -> { put("t", "string"); put("v", v) }
            is Boolean -> { put("t", "boolean"); put("v", v) }
            is Int -> { put("t", "int"); put("v", v) }
            is Long -> { put("t", "long"); put("v", v) }
            is Float -> { put("t", "float"); put("v", v.toDouble()) }
            is Set<*> -> {
                put("t", "stringset")
                put("v", JSONArray(v.map { it.toString() }))
            }
            else -> {
                put("t", "string")
                put("v", v?.toString().orEmpty())
            }
        }
    }

    internal fun decodeValue(obj: JSONObject?): Pair<String, Any>? {
        if (obj == null) return null
        val t = obj.optString("t")
        val v = obj.opt("v") ?: return null
        return when (t) {
            "string" -> t to v.toString()
            "boolean" -> t to v as Boolean
            "int" -> t to (v as Number).toInt()
            "long" -> t to (v as Number).toLong()
            "float" -> t to (v as Number).toFloat()
            "stringset" -> t to (v as JSONArray).let { arr ->
                (0 until arr.length()).map { arr.getString(it) }
            }
            else -> null
        }
    }
}
