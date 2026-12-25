/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.backup

import com.heli.obd.R
import com.heli.obd.core.Res

import android.content.Context
import androidx.core.content.edit
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/**
 * WebDAV 雲端備份：以 HTTP PUT 上傳備份 JSON（如 Nextcloud / OwnCloud / 自架 WebDAV）。
 * 設定存於 webdav_prefs；上傳為阻塞呼叫，需在背景執行緒執行。
 * URL 組合與 Basic 認證為純函數，可單元測試。
 */
object WebDavClient {

    private const val PREFS = "webdav_prefs"
    private const val KEY_URL = "url"
    private const val KEY_USER = "user"
    private const val KEY_PASS = "pass"
    private const val KEY_AUTO = "auto_backup"
    private const val TIMEOUT_MS = 20_000
    const val REMOTE_FILE = "heliobd_backup.json"

    data class Config(
        val baseUrl: String,
        val user: String,
        val pass: String,
        val autoBackup: Boolean,
    )

    fun load(context: Context): Config {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Config(
            baseUrl = p.getString(KEY_URL, "").orEmpty(),
            user = p.getString(KEY_USER, "").orEmpty(),
            pass = p.getString(KEY_PASS, "").orEmpty(),
            autoBackup = p.getBoolean(KEY_AUTO, false),
        )
    }

    fun save(context: Context, config: Config) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putString(KEY_URL, config.baseUrl.trim())
            putString(KEY_USER, config.user.trim())
            putString(KEY_PASS, config.pass)
            putBoolean(KEY_AUTO, config.autoBackup)
        }
    }

    /** 純函數：是否已設定可用的 WebDAV 端點 */
    fun isConfigured(config: Config): Boolean {
        val url = config.baseUrl.trim()
        return url.startsWith("http://") || url.startsWith("https://")
    }

    /** 純函數：組合遠端檔案 URL（自動處理斜線） */
    fun buildRemoteUrl(baseUrl: String, fileName: String = REMOTE_FILE): String =
        baseUrl.trim().trimEnd('/') + "/" + fileName.trimStart('/')

    /** 純函數：Basic 認證標頭值 */
    fun basicAuthHeader(user: String, pass: String): String {
        val token = Base64.getEncoder().encodeToString("$user:$pass".toByteArray(Charsets.UTF_8))
        return "Basic $token"
    }

    /** 上傳內容（阻塞呼叫）；成功回傳 null，失敗回傳錯誤訊息 */
    fun upload(config: Config, content: String, fileName: String = REMOTE_FILE): String? {
        if (!isConfigured(config)) return Res.str(R.string.webdav_not_configured)
        val conn = URL(buildRemoteUrl(config.baseUrl, fileName)).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "PUT"
            conn.connectTimeout = TIMEOUT_MS
            conn.readTimeout = TIMEOUT_MS
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            if (config.user.isNotEmpty() || config.pass.isNotEmpty()) {
                conn.setRequestProperty("Authorization", basicAuthHeader(config.user, config.pass))
            }
            conn.outputStream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            return if (code in 200..299) null else "HTTP $code"
        } catch (e: Exception) {
            return e.message ?: Res.str(R.string.webdav_upload_failed)
        } finally {
            conn.disconnect()
        }
    }
}
