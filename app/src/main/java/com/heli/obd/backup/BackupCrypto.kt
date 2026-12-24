/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.backup

import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 備份加密（純 JVM，可單元測試）。
 *
 * 使用 PBKDF2WithHmacSHA256 派生 256-bit 金鑰 + AES/GCM/NoPadding 加密，
 * 輸出為 JSON 信封：
 * ```
 * {"encrypted":true,"version":1,"iterations":100000,"salt":"...","iv":"...","data":"..."}
 * ```
 * 密碼錯誤或資料遭竄改時 GCM 驗證失敗，decrypt 回傳 null。
 */
object BackupCrypto {

    private const val ITERATIONS = 100_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val ENVELOPE_VERSION = 1

    /** 判斷內容是否為加密備份信封 */
    fun isEncrypted(json: String): Boolean =
        runCatching { JSONObject(json).optBoolean("encrypted", false) }.getOrDefault(false)

    /** 以密碼加密明文，回傳加密信封 JSON */
    fun encrypt(plainText: String, password: String): String {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val key = deriveKey(password, salt, ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val b64 = Base64.getEncoder()
        return JSONObject()
            .put("encrypted", true)
            .put("version", ENVELOPE_VERSION)
            .put("iterations", ITERATIONS)
            .put("salt", b64.encodeToString(salt))
            .put("iv", b64.encodeToString(iv))
            .put("data", b64.encodeToString(encrypted))
            .toString()
    }

    /** 以密碼解密信封；密碼錯誤、格式錯誤或資料遭竄改回傳 null */
    fun decrypt(envelopeJson: String, password: String): String? {
        return runCatching {
            val obj = JSONObject(envelopeJson)
            if (!obj.optBoolean("encrypted", false)) return null
            val b64 = Base64.getDecoder()
            val salt = b64.decode(obj.getString("salt"))
            val iv = b64.decode(obj.getString("iv"))
            val data = b64.decode(obj.getString("data"))
            val iterations = obj.optInt("iterations", ITERATIONS).coerceIn(1_000, 1_000_000)
            val key = deriveKey(password, salt, iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun deriveKey(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        val key = factory.generateSecret(spec).encoded
        return SecretKeySpec(key, "AES")
    }
}
