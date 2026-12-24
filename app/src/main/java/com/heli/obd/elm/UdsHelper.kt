/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.elm

/**
 * UDS（ISO 14229）自訂 DID 讀寫輔助（純 JVM，可單元測試）。
 *
 *  - ReadDataByIdentifier（0x22）：`22 <DID>` → 正向 `62 <DID> <data...>`
 *  - WriteDataByIdentifier（0x2E）：`2E <DID> <data...>` → 正向 `6E <DID>`
 *  - 負向回應：`7F <service> <NRC>`
 */
object UdsHelper {

    data class Result(val ok: Boolean, val text: String, val rawHex: String = "")

    private val NRC_NAMES: Map<Int, String> = mapOf(
        0x11 to "服務不支援 (serviceNotSupported)",
        0x12 to "子功能不支援 (subFunctionNotSupported)",
        0x13 to "訊息長度不正確 (incorrectMessageLength)",
        0x22 to "條件不滿足 (conditionsNotCorrect)",
        0x31 to "請求超出範圍 (requestOutOfRange)",
        0x33 to "安全存取被拒 (securityAccessDenied)",
        0x35 to "金鑰無效 (invalidKey)",
        0x36 to "嘗試次數超過 (exceededNumberOfAttempts)",
        0x78 to "回應待處理 (responsePending)",
        0x7F to "服務不支援於此工作階段 (serviceNotSupportedInActiveSession)",
    )

    /** 正規化 hex：去除空白與非 hex 字元，轉大寫 */
    fun normalizeHex(input: String): String =
        input.filter { it.isDigit() || it.lowercaseChar() in 'a'..'f' }.uppercase()

    /** 建立 22 讀取指令；DID 必須為 4 位 hex */
    fun buildRead(didHex: String): String? {
        val did = normalizeHex(didHex)
        if (did.length != 4) return null
        return "22$did"
    }

    /** 建立 2E 寫入指令；DID 4 位 hex、資料為偶數長度 hex（至少 1 byte） */
    fun buildWrite(didHex: String, dataHex: String): String? {
        val did = normalizeHex(didHex)
        val data = normalizeHex(dataHex)
        if (did.length != 4) return null
        if (data.isEmpty() || data.length % 2 != 0) return null
        return "2E$did$data"
    }

    /** 解析 22 讀取回應 */
    fun parseReadResponse(response: String, didHex: String): Result {
        val did = normalizeHex(didHex)
        val tokens = tokens(response)
        if (tokens.isEmpty()) return Result(false, "無回應")
        val first = tokens[0]
        if (first == "7F") return negative(tokens)
        val hex = tokens.joinToString("")
        if (!hex.startsWith("62")) return Result(false, "非預期回應：$hex", hex)
        if (did.isNotEmpty() && hex.length >= 6 && hex.substring(2, 6) != did) {
            return Result(false, "DID 不符：回應 ${hex.substring(2, 6)}，請求 $did", hex)
        }
        val data = if (hex.length > 6) hex.substring(6) else ""
        return Result(true, if (data.isEmpty()) "(無資料)" else data, data)
    }

    /** 解析 2E 寫入回應 */
    fun parseWriteResponse(response: String, didHex: String): Result {
        val did = normalizeHex(didHex)
        val tokens = tokens(response)
        if (tokens.isEmpty()) return Result(false, "無回應")
        if (tokens[0] == "7F") return negative(tokens)
        val hex = tokens.joinToString("")
        if (!hex.startsWith("6E")) return Result(false, "非預期回應：$hex", hex)
        val echoed = if (hex.length >= 6) hex.substring(2, 6) else ""
        if (did.isNotEmpty() && echoed != did) {
            return Result(false, "DID 不符：回應 $echoed，請求 $did", hex)
        }
        return Result(true, "寫入成功", hex)
    }

    /** 依 NRC 代碼轉中文說明 */
    fun nrcDescription(nrcHex: String): String {
        val value = normalizeHex(nrcHex).takeLast(2).toIntOrNull(16) ?: return "未知 NRC ($nrcHex)"
        return NRC_NAMES[value] ?: "未知 NRC (0x${value.toString(16).uppercase().padStart(2, '0')})"
    }

    private fun negative(tokens: List<String>): Result {
        val service = tokens.getOrNull(1).orEmpty()
        val nrc = tokens.getOrNull(2).orEmpty()
        return Result(false, "負回應：服務 0x$service，${nrcDescription(nrc)}")
    }

    /** 取 hex token（支援空白／換行分隔，忽略非 hex token） */
    private fun tokens(response: String): List<String> =
        response.trim().split(Regex("\\s+"))
            .map { normalizeHex(it) }
            .filter { it.isNotEmpty() && it.length % 2 == 0 }
}
