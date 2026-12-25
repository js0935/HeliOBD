/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.elm

import android.content.Context
import com.heli.obd.R
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * DTC 資料庫線上更新：從 GitHub 最新 Release 尋找 `dtc_codes.db` 資產，
 * 下載並驗證 SQLite 檔頭後寫入 filesDir，下次 [DtcDatabase.ensureReady] 會優先採用。
 * JSON 解析與檔頭驗證為純函數，可單元測試。
 */
object DtcUpdater {

    private const val RELEASES_URL = "https://api.github.com/repos/js0935/HeliOBD/releases/latest"
    private const val ASSET_NAME = "dtc_codes.db"
    private const val TIMEOUT_MS = 15_000
    private const val SQLITE_HEADER = "SQLite format 3\u0000"
    const val TARGET_FILE = "dtc_codes.db"

    data class Asset(val name: String, val url: String, val size: Long)

    data class Result(val updated: Boolean, val message: String)

    /** 純函數：從 GitHub Release JSON 取出資產清單 */
    internal fun parseLatestRelease(json: String): List<Asset> {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        val assets = root.optJSONArray("assets") ?: return emptyList()
        val out = mutableListOf<Asset>()
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val name = a.optString("name")
            val url = a.optString("browser_download_url")
            if (name.isNotBlank() && url.isNotBlank()) {
                out.add(Asset(name, url, a.optLong("size", 0L)))
            }
        }
        return out
    }

    /** 純函數：檢查前 16 bytes 是否為 SQLite 檔頭 */
    internal fun isValidSqliteHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 16) return false
        return String(bytes, 0, 16, Charsets.US_ASCII) == SQLITE_HEADER
    }

    internal fun isValidSqliteFile(file: File): Boolean =
        file.isFile && file.length() >= 16 && runCatching {
            file.inputStream().use { input ->
                val buf = ByteArray(16)
                input.read(buf) == 16 && isValidSqliteHeader(buf)
            }
        }.getOrDefault(false)

    /** 檢查並下載最新 DTC 資料庫（需在背景執行緒呼叫） */
    fun checkAndUpdate(context: Context): Result {
        val assets = runCatching { fetchReleaseAssets() }.getOrNull()
            ?: return Result(false, context.getString(R.string.dtc_update_err_release))
        val asset = assets.firstOrNull { it.name == ASSET_NAME }
            ?: return Result(false, context.getString(R.string.dtc_update_err_asset))
        val bytes = runCatching { download(asset.url) }.getOrNull()
            ?: return Result(false, context.getString(R.string.dtc_update_err_download))
        if (!isValidSqliteHeader(bytes)) return Result(false, context.getString(R.string.dtc_update_err_format))
        val target = File(context.filesDir, TARGET_FILE)
        val ok = runCatching { target.writeBytes(bytes) }.isSuccess
        if (!ok) return Result(false, context.getString(R.string.dtc_update_err_write))
        DtcDatabase.reload(context)
        return Result(true, context.resources.getQuantityString(R.plurals.dtc_update_ok, bytes.size, bytes.size))
    }

    private fun fetchReleaseAssets(): List<Asset> {
        val conn = URL(RELEASES_URL).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "HeliOBD")
            val code = conn.responseCode
            if (code !in 200..299) return emptyList()
            val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            return parseLatestRelease(raw)
        } finally {
            conn.disconnect()
        }
    }

    private fun download(url: String): ByteArray {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.setRequestProperty("User-Agent", "HeliOBD")
            val code = conn.responseCode
            if (code !in 200..299) return ByteArray(0)
            return conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }
}
