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

    /** 依時間範圍篩選行程；rangeDays <= 0 表示全部 */
    fun filter(
        trips: List<TripRecorder.TripSummary>,
        rangeDays: Int,
        nowMs: Long,
    ): List<TripRecorder.TripSummary> {
        if (rangeDays <= 0) return trips
        val cutoff = nowMs - rangeDays * DAY_MS
        return trips.filter { it.startTime >= cutoff }
    }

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
