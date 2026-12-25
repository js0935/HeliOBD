/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.elm

import com.heli.obd.R
import com.heli.obd.core.Res
import java.util.Locale

/**
 * 進階服務指令組裝（純 JVM，可單元測試）：
 * - UDS RoutineControl（服務 0x31）：Start 0x01 / Stop 0x02 / RequestResults 0x03
 * - OBD Mode 08 雙向控制（致動器測試）
 */
object ServiceCommandBuilder {

    const val ROUTINE_START = 1
    const val ROUTINE_STOP = 2
    const val ROUTINE_RESULTS = 3

    /** 組 UDS RoutineControl 指令：31 <type> <routineId 2 bytes> [optionRecord...] */
    fun routineControl(type: Int, routineId: Int, optionHex: String = ""): String {
        require(type in ROUTINE_START..ROUTINE_RESULTS) { Res.str(R.string.svc_err_type) }
        require(routineId in 0..0xFFFF) { Res.str(R.string.svc_err_routine) }
        val option = parseHex(optionHex)
        val sb = StringBuilder("31").append(String.format(Locale.US, "%02X", type))
            .append(String.format(Locale.US, "%04X", routineId))
        option.forEach { sb.append(String.format(Locale.US, "%02X", it)) }
        return sb.toString()
    }

    /** 組 OBD Mode 08 指令：08 <TID> [data...] */
    fun mode08(tid: Int, dataHex: String = ""): String {
        require(tid in 0..0xFF) { Res.str(R.string.svc_err_tid) }
        val data = parseHex(dataHex)
        val sb = StringBuilder("08").append(String.format(Locale.US, "%02X", tid))
        data.forEach { sb.append(String.format(Locale.US, "%02X", it)) }
        return sb.toString()
    }

    /** 解析十六進位位元組字串：允許空白、逗號、'-'、'0x' 前綴；空字串回傳空清單 */
    fun parseHex(text: String): List<Int> {
        val cleaned = text.replace("0x", "", ignoreCase = true)
            .replace(" ", "").replace(",", "").replace("-", "").trim()
        if (cleaned.isEmpty()) return emptyList()
        if (cleaned.length % 2 != 0) throw IllegalArgumentException(Res.str(R.string.svc_err_hex))
        return cleaned.chunked(2).map {
            it.toIntOrNull(16) ?: throw IllegalArgumentException(Res.str(R.string.svc_err_hex))
        }
    }

    /** 解析單一十六進位數值（常式 ID / TID） */
    fun parseHexInt(text: String): Int {
        val bytes = parseHex(text)
        require(bytes.isNotEmpty()) { Res.str(R.string.svc_err_hex) }
        var v = 0
        for (b in bytes) v = (v shl 8) or b
        return v
    }
}
