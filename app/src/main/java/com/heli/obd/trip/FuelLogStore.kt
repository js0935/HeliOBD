/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.trip

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 加油紀錄與油耗趨勢（files/fuel_log.json）。
 *
 * 每次加油記錄里程表、油量、單價與是否加滿；
 * 以「滿油箱 → 滿油箱」區間計算實測油耗（L/100km），支援部分加油累計。
 * 計算邏輯為純函數（compute / averageL100），可單元測試。
 */
class FuelLogStore(private val context: Context) {

    data class FuelRecord(
        val id: Long,
        val timestampMs: Long,
        val odoKm: Int,
        val liters: Float,
        val pricePerL: Float,
        val isFullTank: Boolean,
        val note: String = "",
    )

    data class EconomyPoint(val timestampMs: Long, val l100: Double)

    data class EconomySummary(
        val series: List<EconomyPoint>,
        val totalLiters: Double,
        val totalKm: Double,
    ) {
        val averageL100: Double?
            get() = if (totalKm > 0.0) totalLiters / totalKm * 100.0 else null
    }

    fun load(): List<FuelRecord> {
        val file = logFile()
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { fromJson(it) } }
        }.getOrElse { emptyList() }
    }

    fun add(record: FuelRecord) {
        val list = load().toMutableList().apply { add(record) }
        write(list)
    }

    fun delete(id: Long) {
        write(load().filterNot { it.id == id })
    }

    fun latest(): FuelRecord? = load().maxByOrNull { it.timestampMs }

    private fun logFile(): File = File(context.filesDir, "fuel_log.json")

    private fun write(list: List<FuelRecord>) {
        logFile().writeText(JSONArray(list.map { toJson(it) }).toString())
    }

    private fun toJson(r: FuelRecord): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("ts", r.timestampMs)
        put("odo", r.odoKm)
        put("liters", r.liters.toDouble())
        put("price", r.pricePerL.toDouble())
        put("full", r.isFullTank)
        put("note", r.note)
    }

    private fun fromJson(j: JSONObject): FuelRecord =
        FuelRecord(
            id = j.getLong("id"),
            timestampMs = j.getLong("ts"),
            odoKm = j.getInt("odo"),
            liters = j.getDouble("liters").toFloat(),
            pricePerL = j.optDouble("price", 0.0).toFloat(),
            isFullTank = j.optBoolean("full", true),
            note = j.optString("note", ""),
        )

    companion object {
        /**
         * 純函數：依時間排序後，以「滿油箱 → 滿油箱」區間計算油耗序列與總計。
         * 部分加油（isFullTank=false）的油量會累計到下一個滿油箱區間。
         */
        fun compute(records: List<FuelRecord>): EconomySummary {
            val sorted = records.sortedWith(compareBy({ it.timestampMs }, { it.odoKm }))
            val series = mutableListOf<EconomyPoint>()
            var lastFullOdo: Int? = null
            var pendingLiters = 0.0
            var totalLiters = 0.0
            var totalKm = 0.0
            for (r in sorted) {
                if (r.liters <= 0f || r.odoKm <= 0) continue
                if (r.isFullTank) {
                    val base = lastFullOdo
                    if (base != null) {
                        pendingLiters += r.liters
                        val km = (r.odoKm - base).toDouble()
                        if (km > 0.0) {
                            series.add(EconomyPoint(r.timestampMs, pendingLiters / km * 100.0))
                            totalLiters += pendingLiters
                            totalKm += km
                        }
                        pendingLiters = 0.0
                    }
                    lastFullOdo = r.odoKm
                } else if (lastFullOdo != null) {
                    pendingLiters += r.liters
                }
            }
            return EconomySummary(series, totalLiters, totalKm)
        }

        /** 純函數：加權平均油耗（L/100km）；資料不足回傳 null */
        fun averageL100(records: List<FuelRecord>): Double? = compute(records).averageL100
    }
}
