/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

/**
 * 語音輸入解析（純 JVM，可單元測試）：
 * 從口語文字中比對症狀關鍵字與故障碼（P/C/B/U + 4 位數字）。
 */
object VoiceSymptomParser {

    data class Result(val symptomIds: Set<Int>, val dtcCodes: List<String>)

    /** 症狀 ID → 口語關鍵字（對應 DiagnosisEngine.SYMPTOMS 的 id） */
    private val KEYWORDS: Map<Int, List<String>> = mapOf(
        1 to listOf("起步", "沒力", "無力", "加速", "重拖"),
        2 to listOf("怠速", "抖", "不穩"),
        3 to listOf("沒力", "無力", "加速", "爬坡"),
        4 to listOf("耗油", "油耗", "吃油"),
        5 to listOf("排氣", "黑煙", "白煙", "冒煙"),
        6 to listOf("震動", "抖動", "共振"),
        7 to listOf("過熱", "水溫", "溫度", "高溫"),
        8 to listOf("異音", "雜音", "聲音", "怪聲"),
        9 to listOf("熄火", "發不動", "啟動"),
        10 to listOf("故障燈", "引擎燈", "亮燈", "check"),
    )

    private val DTC_REGEX = Regex("""\b[PCBU][0-9]{4}\b""", RegexOption.IGNORE_CASE)

    fun parse(spoken: String): Result {
        val text = spoken.trim()
        if (text.isEmpty()) return Result(emptySet(), emptyList())
        val ids = KEYWORDS
            .filterValues { keywords -> keywords.any { text.contains(it, ignoreCase = true) } }
            .keys
            .toSet()
        val codes = DTC_REGEX.findAll(text.uppercase()).map { it.value }.distinct().toList()
        return Result(ids, codes)
    }
}
