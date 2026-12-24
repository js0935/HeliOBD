/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.elm

/**
 * LOG 敏感資料遮罩（純 JVM，可單元測試）。
 *
 * 自動上傳到 GitHub Issues 前，遮罩下列可能出現在日誌中的敏感資訊：
 *  - VIN（17 位英數字）
 *  - GitHub token（ghp_ / gho_ / ghu_ / ghs_ / ghr_ / github_pat_）
 *  - NVIDIA API key（nvapi-）
 *  - Bearer token
 *  - 授權金鑰（OBD-...）
 *  - 座標（lat= / lng= / "lat": / "lng":）
 */
object LogRedactor {

    private const val MASK = "***"

    private val patterns: List<Pair<Regex, String>> = listOf(
        // GitHub tokens
        Regex("""\b(?:gh[pousr]_[A-Za-z0-9_]{20,}|github_pat_[A-Za-z0-9_]{20,})\b""") to MASK,
        // NVIDIA API keys
        Regex("""\bnvapi-[A-Za-z0-9_\-]{8,}\b""") to MASK,
        // Bearer tokens
        Regex("""(?i)\b(Bearer)\s+[A-Za-z0-9._\-]{8,}""") to "${'$'}1 $MASK",
        // License keys
        Regex("""\bOBD-[A-Za-z0-9+/=_\-]{10,}""") to MASK,
        // VIN：17 位大寫英數（排除 I/O/Q）
        Regex("""\b[A-HJ-NPR-Z0-9]{17}\b""") to "***VIN***",
        // 座標（key=value 或 JSON 形式，含引號 key）
        Regex("""(?i)("?)(lat|lng|latitude|longitude)\1\s*[=:]\s*-?\d+(?:\.\d+)?""") to
            "${'$'}1${'$'}2${'$'}1=$MASK",
    )

    /** 回傳遮罩後的文字；無敏感資料時原樣回傳 */
    fun redact(text: String): String {
        if (text.isEmpty()) return text
        var out = text
        for ((regex, replacement) in patterns) {
            out = regex.replace(out, replacement)
        }
        return out
    }

    /** 是否含有任何可遮罩的敏感資料（供測試 / 檢查） */
    fun containsSensitive(text: String): Boolean =
        patterns.any { (regex, _) -> regex.containsMatchIn(text) }
}
