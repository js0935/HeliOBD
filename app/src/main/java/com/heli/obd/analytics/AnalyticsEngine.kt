/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.analytics

import com.heli.obd.trip.TripRecorder
import java.util.Locale

/**
 * 行程數據分析引擎（純 JVM 邏輯，無 Android 依賴，可單元測試）。
 *
 * 提供：時間範圍篩選、關鍵指標（KPI）彙總、每日趨勢分桶與時長格式化。
 * 供 AnalyticsDashboardActivity 顯示 KPI 卡與趨勢圖表。
 */
object AnalyticsEngine {

    const val DAY_MS = 86_400_000L

    /** 關鍵指標彙總 */
    data class Kpi(
        val tripCount: Int,
        val totalDistanceKm: Double,
        val totalDurationSec: Int,
        val totalFuelL: Double,
        val avgSpeedKmh: Double,
        val maxSpeed: Int,
        val avgFuelL100Km: Double,
        val idleTimeSec: Int,
        val idleRatio: Double,
    )

    /** 每日趨勢分桶 */
    data class DayBucket(
        val dayStartMs: Long,
        val distanceKm: Double,
        val fuelL: Double,
        val tripCount: Int,
    )

    /**
     * 依時間範圍、車輛與自訂起訖時間篩選行程。
     * rangeDays <= 0 表示不限；vehicleId == null 表示全部車輛；
     * fromMs / toMs 為自訂區間（含端點，null 表示不限）。
     */
    fun filter(
        trips: List<TripRecorder.TripSummary>,
        rangeDays: Int,
        nowMs: Long,
        vehicleId: Long? = null,
        fromMs: Long? = null,
        toMs: Long? = null,
    ): List<TripRecorder.TripSummary> {
        val rangeCutoff = if (rangeDays > 0) nowMs - rangeDays * DAY_MS else Long.MIN_VALUE
        val cutoff = maxOf(rangeCutoff, fromMs ?: Long.MIN_VALUE)
        val end = toMs ?: Long.MAX_VALUE
        return trips.filter { trip ->
            trip.startTime >= cutoff && trip.startTime <= end &&
                (vehicleId == null || trip.vehicleId == vehicleId)
        }
    }

    /** 單一行程的實測/估算油耗（L/100km）；里程為 0 回傳 0 */
    fun fuelPer100(trip: TripRecorder.TripSummary): Double =
        if (trip.distanceKm > 0.0) trip.totalFuelL / trip.distanceKm * 100.0 else 0.0

    /** 兩趟行程的指標比較（key 由 UI 對應字串資源） */
    data class MetricDiff(val key: String, val a: Double, val b: Double) {
        val diff: Double get() = b - a
    }

    /** 比較兩趟行程的主要指標（純函數） */
    fun compare(a: TripRecorder.TripSummary, b: TripRecorder.TripSummary): List<MetricDiff> = listOf(
        MetricDiff("distanceKm", a.distanceKm, b.distanceKm),
        MetricDiff("durationSec", a.durationSec.toDouble(), b.durationSec.toDouble()),
        MetricDiff("avgSpeedKmh", a.avgSpeedKmh, b.avgSpeedKmh),
        MetricDiff("maxSpeed", a.maxSpeed.toDouble(), b.maxSpeed.toDouble()),
        MetricDiff("avgRpm", a.avgRpm, b.avgRpm),
        MetricDiff("maxRpm", a.maxRpm.toDouble(), b.maxRpm.toDouble()),
        MetricDiff("avgCoolant", a.avgCoolant, b.avgCoolant),
        MetricDiff("fuelL", a.totalFuelL, b.totalFuelL),
        MetricDiff("fuelL100Km", fuelPer100(a), fuelPer100(b)),
        MetricDiff("idleTimeSec", a.idleTimeSec.toDouble(), b.idleTimeSec.toDouble()),
    )

    /** 將樣本車速序列降採樣並以自身最大值正規化為 0..1，供疊圖比較（純函數） */
    fun overlaySpeed(samples: List<TripRecorder.Sample>, points: Int = 60): List<Float> {
        if (samples.isEmpty() || points <= 0) return emptyList()
        val speeds = samples.map { it.speed.coerceAtLeast(0) }
        val max = (speeds.maxOrNull() ?: 0).coerceAtLeast(1)
        if (speeds.size <= points) return speeds.map { it.toFloat() / max }
        val lastIndex = speeds.lastIndex
        return (0 until points).map { i ->
            val idx = if (points == 1) 0 else i * lastIndex / (points - 1)
            speeds[idx].toFloat() / max
        }
    }

    /** 月度彙總（UTC 年-月） */
    data class MonthBucket(
        val yearMonth: String,
        val tripCount: Int,
        val distanceKm: Double,
        val fuelL: Double,
        val avgFuelL100Km: Double,
    )

    /** 依 UTC 年月分組，回傳依時間升冪的月度彙總（純函數） */
    fun monthlyBuckets(trips: List<TripRecorder.TripSummary>): List<MonthBucket> {
        if (trips.isEmpty()) return emptyList()
        val fmt = java.text.SimpleDateFormat("yyyy-MM", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        return trips.groupBy { fmt.format(java.util.Date(it.startTime)) }
            .toSortedMap()
            .map { (ym, list) ->
                val distance = list.sumOf { it.distanceKm }
                val fuel = list.sumOf { it.totalFuelL }
                MonthBucket(
                    yearMonth = ym,
                    tripCount = list.size,
                    distanceKm = distance,
                    fuelL = fuel,
                    avgFuelL100Km = if (distance > 0.0) fuel / distance * 100.0 else 0.0,
                )
            }
    }

    /** 匯出行程摘要為 CSV（純函數，供儀表板匯出與測試） */
    fun exportCsv(trips: List<TripRecorder.TripSummary>): String {
        val sb = StringBuilder()
        sb.append(
            "id,startTime,durationSec,distanceKm,maxSpeed,avgSpeedKmh,maxRpm,avgRpm," +
                "avgCoolant,totalFuelL,avgFuelL100Km,idleTimeSec,vehicleId\n"
        )
        trips.forEach { t ->
            val fuel100 = if (t.distanceKm > 0.0) t.totalFuelL / t.distanceKm * 100.0 else 0.0
            sb.append(t.id).append(',')
                .append(t.startTime).append(',')
                .append(t.durationSec).append(',')
                .append(fmt(t.distanceKm)).append(',')
                .append(t.maxSpeed).append(',')
                .append(fmt(t.avgSpeedKmh)).append(',')
                .append(t.maxRpm).append(',')
                .append(fmt(t.avgRpm)).append(',')
                .append(fmt(t.avgCoolant)).append(',')
                .append(fmt(t.totalFuelL)).append(',')
                .append(fmt(fuel100)).append(',')
                .append(t.idleTimeSec).append(',')
                .append(t.vehicleId?.toString().orEmpty())
                .append('\n')
        }
        return sb.toString()
    }

    private fun fmt(value: Double): String =
        String.format(Locale.US, "%.3f", value)

    /** 彙總關鍵指標；無行程時回傳全 0 的 KPI */
    fun kpi(trips: List<TripRecorder.TripSummary>): Kpi {
        if (trips.isEmpty()) return Kpi(0, 0.0, 0, 0.0, 0.0, 0, 0.0, 0, 0.0)
        val totalDistance = trips.sumOf { it.distanceKm }
        val totalDuration = trips.sumOf { it.durationSec }
        val totalFuel = trips.sumOf { it.totalFuelL }
        val totalIdle = trips.sumOf { it.idleTimeSec }
        val avgSpeed = if (totalDuration > 0) {
            totalDistance / (totalDuration / 3600.0)
        } else {
            0.0
        }
        val avgFuel = if (totalDistance > 0.0) totalFuel / totalDistance * 100.0 else 0.0
        val idleRatio = if (totalDuration > 0) totalIdle.toDouble() / totalDuration else 0.0
        return Kpi(
            tripCount = trips.size,
            totalDistanceKm = totalDistance,
            totalDurationSec = totalDuration,
            totalFuelL = totalFuel,
            avgSpeedKmh = avgSpeed,
            maxSpeed = trips.maxOf { it.maxSpeed },
            avgFuelL100Km = avgFuel,
            idleTimeSec = totalIdle,
            idleRatio = idleRatio.coerceIn(0.0, 1.0),
        )
    }

    /** 依日分組（以 startTime 的 UTC 日界近似），最多回傳最近 maxDays 天，依日期升冪 */
    fun dailyBuckets(
        trips: List<TripRecorder.TripSummary>,
        maxDays: Int = 14,
    ): List<DayBucket> {
        if (trips.isEmpty()) return emptyList()
        val grouped = trips.groupBy { it.startTime / DAY_MS }
        val sorted = grouped.entries.sortedBy { it.key }
        val limited = if (maxDays > 0 && sorted.size > maxDays) sorted.takeLast(maxDays) else sorted
        return limited.map { (day, list) ->
            DayBucket(
                dayStartMs = day * DAY_MS,
                distanceKm = list.sumOf { it.distanceKm },
                fuelL = list.sumOf { it.totalFuelL },
                tripCount = list.size,
            )
        }
    }

    /** 格式化時長：未滿一小時 m:ss，滿一小時 h:mm:ss */
    fun formatDuration(totalSec: Int): String {
        val s = totalSec.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) {
            String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
        } else {
            String.format(Locale.US, "%d:%02d", m, sec)
        }
    }
}
