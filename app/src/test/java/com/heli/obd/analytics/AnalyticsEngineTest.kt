package com.heli.obd.analytics

import com.heli.obd.trip.TripRecorder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsEngineTest {

    private fun trip(
        id: Long = 1,
        start: Long = 1_700_000_000_000L,
        durationSec: Int = 3600,
        distanceKm: Double = 10.0,
        maxSpeed: Int = 100,
        estFuelL: Double = 0.0,
        litersDynamic: Double = 0.0,
        litersStatic: Double = 0.0,
        idleTimeSec: Int = 0,
    ) = TripRecorder.TripSummary(
        id = id,
        startTime = start,
        endTime = start + durationSec * 1000L,
        durationSec = durationSec,
        distanceKm = distanceKm,
        maxSpeed = maxSpeed,
        avgSpeedKmh = 40.0,
        maxRpm = 5000,
        avgRpm = 2500.0,
        avgCoolant = 85.0,
        samples = 100,
        estFuelL = estFuelL,
        hasTrack = false,
        litersDynamic = litersDynamic,
        litersStatic = litersStatic,
        avgFuelRateLh = 0.0,
        idleTimeSec = idleTimeSec,
    )

    // ===== 篩選 =====

    @Test
    fun `filter rangeDays 小於等於 0 回傳全部`() {
        val trips = listOf(trip(id = 1), trip(id = 2))
        assertEquals(trips, AnalyticsEngine.filter(trips, 0, nowMs = 2_000_000_000_000L))
        assertEquals(trips, AnalyticsEngine.filter(trips, -5, nowMs = 2_000_000_000_000L))
    }

    @Test
    fun `filter 只保留範圍內的行程`() {
        val now = 100 * AnalyticsEngine.DAY_MS
        val recent = trip(id = 1, start = now - 2 * AnalyticsEngine.DAY_MS)
        val old = trip(id = 2, start = now - 10 * AnalyticsEngine.DAY_MS)
        val result = AnalyticsEngine.filter(listOf(recent, old), 7, now)
        assertEquals(listOf(recent), result)
    }

    @Test
    fun `filter 邊界值保留恰好等於截止時間的行程`() {
        val now = 100 * AnalyticsEngine.DAY_MS
        val edge = trip(id = 1, start = now - 7 * AnalyticsEngine.DAY_MS)
        val result = AnalyticsEngine.filter(listOf(edge), 7, now)
        assertEquals(1, result.size)
    }

    // ===== KPI =====

    @Test
    fun `kpi 無行程回傳全 0`() {
        val kpi = AnalyticsEngine.kpi(emptyList())
        assertEquals(0, kpi.tripCount)
        assertEquals(0.0, kpi.totalDistanceKm, 1e-9)
        assertEquals(0, kpi.totalDurationSec)
        assertEquals(0.0, kpi.totalFuelL, 1e-9)
        assertEquals(0.0, kpi.avgSpeedKmh, 1e-9)
        assertEquals(0, kpi.maxSpeed)
        assertEquals(0.0, kpi.avgFuelL100Km, 1e-9)
        assertEquals(0, kpi.idleTimeSec)
        assertEquals(0.0, kpi.idleRatio, 1e-9)
    }

    @Test
    fun `kpi 彙總多筆行程的距離 時長 油耗與速度`() {
        val trips = listOf(
            trip(id = 1, durationSec = 3600, distanceKm = 10.0, maxSpeed = 100,
                estFuelL = 1.0, idleTimeSec = 600),
            trip(id = 2, durationSec = 1800, distanceKm = 20.0, maxSpeed = 120,
                estFuelL = 2.0, idleTimeSec = 300),
        )
        val kpi = AnalyticsEngine.kpi(trips)
        assertEquals(2, kpi.tripCount)
        assertEquals(30.0, kpi.totalDistanceKm, 1e-9)
        assertEquals(5400, kpi.totalDurationSec)
        assertEquals(3.0, kpi.totalFuelL, 1e-9)
        // 30 km / 1.5 h = 20 km/h
        assertEquals(20.0, kpi.avgSpeedKmh, 1e-9)
        assertEquals(120, kpi.maxSpeed)
        // 3 L / 30 km * 100 = 10 L/100km
        assertEquals(10.0, kpi.avgFuelL100Km, 1e-9)
        assertEquals(900, kpi.idleTimeSec)
        assertEquals(900.0 / 5400.0, kpi.idleRatio, 1e-9)
    }

    @Test
    fun `kpi 油耗優先使用 litersDynamic 與 litersStatic`() {
        val t = trip(estFuelL = 5.0, litersDynamic = 1.0, litersStatic = 1.0, distanceKm = 10.0)
        val kpi = AnalyticsEngine.kpi(listOf(t))
        assertEquals(2.0, kpi.totalFuelL, 1e-9)
        assertEquals(20.0, kpi.avgFuelL100Km, 1e-9)
    }

    @Test
    fun `kpi 距離為 0 時平均油耗為 0`() {
        val kpi = AnalyticsEngine.kpi(listOf(trip(distanceKm = 0.0, estFuelL = 1.0)))
        assertEquals(0.0, kpi.avgFuelL100Km, 1e-9)
    }

    // ===== 每日趨勢 =====

    @Test
    fun `dailyBuckets 無行程回傳空清單`() {
        assertTrue(AnalyticsEngine.dailyBuckets(emptyList()).isEmpty())
    }

    @Test
    fun `dailyBuckets 依日分組並升冪排序`() {
        val day = AnalyticsEngine.DAY_MS
        val trips = listOf(
            trip(id = 1, start = 101 * day, distanceKm = 5.0, estFuelL = 0.5),
            trip(id = 2, start = 100 * day, distanceKm = 3.0, estFuelL = 0.3),
            trip(id = 3, start = 101 * day + 3600_000, distanceKm = 7.0, estFuelL = 0.7),
        )
        val buckets = AnalyticsEngine.dailyBuckets(trips)
        assertEquals(2, buckets.size)
        assertEquals(100 * day, buckets[0].dayStartMs)
        assertEquals(3.0, buckets[0].distanceKm, 1e-9)
        assertEquals(1, buckets[0].tripCount)
        assertEquals(101 * day, buckets[1].dayStartMs)
        assertEquals(12.0, buckets[1].distanceKm, 1e-9)
        assertEquals(1.2, buckets[1].fuelL, 1e-9)
        assertEquals(2, buckets[1].tripCount)
    }

    @Test
    fun `dailyBuckets 超過 maxDays 只保留最近幾天`() {
        val day = AnalyticsEngine.DAY_MS
        val trips = (0 until 5).map { i ->
            trip(id = i.toLong(), start = (100 + i) * day, distanceKm = 1.0 + i)
        }
        val buckets = AnalyticsEngine.dailyBuckets(trips, maxDays = 2)
        assertEquals(2, buckets.size)
        assertEquals(103 * day, buckets[0].dayStartMs)
        assertEquals(104 * day, buckets[1].dayStartMs)
    }

    // ===== 時長格式化 =====

    @Test
    fun `formatDuration 格式化分秒與時分秒`() {
        assertEquals("0:00", AnalyticsEngine.formatDuration(0))
        assertEquals("0:59", AnalyticsEngine.formatDuration(59))
        assertEquals("1:00", AnalyticsEngine.formatDuration(60))
        assertEquals("59:59", AnalyticsEngine.formatDuration(3599))
        assertEquals("1:00:00", AnalyticsEngine.formatDuration(3600))
        assertEquals("1:01:01", AnalyticsEngine.formatDuration(3661))
        assertEquals("0:00", AnalyticsEngine.formatDuration(-10))
    }
}
