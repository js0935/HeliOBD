package com.heli.obd.analytics

import com.heli.obd.trip.TripRecorder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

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
        vehicleId: Long? = null,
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
        vehicleId = vehicleId,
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

    // ===== 車輛篩選 =====

    @Test
    fun `filter 依 vehicleId 篩選行程`() {
        val now = 100 * AnalyticsEngine.DAY_MS
        val v1 = trip(id = 1, start = now - AnalyticsEngine.DAY_MS, vehicleId = 11L)
        val v2 = trip(id = 2, start = now - AnalyticsEngine.DAY_MS, vehicleId = 22L)
        val noVehicle = trip(id = 3, start = now - AnalyticsEngine.DAY_MS, vehicleId = null)
        val all = listOf(v1, v2, noVehicle)
        assertEquals(listOf(v1), AnalyticsEngine.filter(all, 0, now, vehicleId = 11L))
        assertEquals(listOf(v2), AnalyticsEngine.filter(all, 0, now, vehicleId = 22L))
        assertEquals(all, AnalyticsEngine.filter(all, 0, now, vehicleId = null))
        assertEquals(emptyList<TripRecorder.TripSummary>(), AnalyticsEngine.filter(all, 0, now, vehicleId = 99L))
    }

    @Test
    fun `filter 同時套用時間範圍與車輛篩選`() {
        val now = 100 * AnalyticsEngine.DAY_MS
        val recentV1 = trip(id = 1, start = now - AnalyticsEngine.DAY_MS, vehicleId = 11L)
        val oldV1 = trip(id = 2, start = now - 30 * AnalyticsEngine.DAY_MS, vehicleId = 11L)
        val recentV2 = trip(id = 3, start = now - AnalyticsEngine.DAY_MS, vehicleId = 22L)
        val result = AnalyticsEngine.filter(listOf(recentV1, oldV1, recentV2), 7, now, vehicleId = 11L)
        assertEquals(listOf(recentV1), result)
    }

    // ===== 自訂日期區間 =====

    @Test
    fun `filter 套用自訂起訖時間（含端點）`() {
        val day = AnalyticsEngine.DAY_MS
        val t1 = trip(id = 1, start = 100 * day)
        val t2 = trip(id = 2, start = 101 * day)
        val t3 = trip(id = 3, start = 102 * day)
        val all = listOf(t1, t2, t3)
        val result = AnalyticsEngine.filter(
            all, rangeDays = 0, nowMs = 200 * day,
            fromMs = 101 * day, toMs = 101 * day + day - 1,
        )
        assertEquals(listOf(t2), result)
        assertEquals(listOf(t1, t2), AnalyticsEngine.filter(all, 0, 200 * day, fromMs = 100 * day, toMs = 101 * day + 5))
        assertEquals(all, AnalyticsEngine.filter(all, 0, 200 * day, fromMs = null, toMs = null))
    }

    @Test
    fun `filter 自訂區間與車輛篩選同時生效`() {
        val day = AnalyticsEngine.DAY_MS
        val t1 = trip(id = 1, start = 100 * day, vehicleId = 11L)
        val t2 = trip(id = 2, start = 101 * day, vehicleId = 11L)
        val t3 = trip(id = 3, start = 101 * day, vehicleId = 22L)
        val result = AnalyticsEngine.filter(
            listOf(t1, t2, t3), 0, 200 * day,
            vehicleId = 11L, fromMs = 101 * day, toMs = 102 * day,
        )
        assertEquals(listOf(t2), result)
    }

    // ===== 比較 / 疊圖 / 月度彙總 =====

    @Test
    fun `compare 回傳十項指標與 B 減 A 差值`() {
        val a = trip(id = 1, durationSec = 3600, distanceKm = 10.0, maxSpeed = 100,
            estFuelL = 1.0, idleTimeSec = 600)
        val b = trip(id = 2, durationSec = 1800, distanceKm = 20.0, maxSpeed = 120,
            estFuelL = 4.0, idleTimeSec = 300)
        val rows = AnalyticsEngine.compare(a, b)
        assertEquals(10, rows.size)
        val map = rows.associateBy { it.key }
        assertEquals(10.0, map["distanceKm"]!!.diff, 1e-9)
        assertEquals(-1800.0, map["durationSec"]!!.diff, 1e-9)
        assertEquals(20.0, map["maxSpeed"]!!.diff, 1e-9)
        // a: 1/10*100 = 10; b: 4/20*100 = 20
        assertEquals(10.0, map["fuelL100Km"]!!.a, 1e-9)
        assertEquals(20.0, map["fuelL100Km"]!!.b, 1e-9)
        assertEquals(-300.0, map["idleTimeSec"]!!.diff, 1e-9)
    }

    @Test
    fun `fuelPer100 里程為 0 回傳 0`() {
        assertEquals(0.0, AnalyticsEngine.fuelPer100(trip(distanceKm = 0.0, estFuelL = 1.0)), 1e-9)
        assertEquals(10.0, AnalyticsEngine.fuelPer100(trip(distanceKm = 10.0, estFuelL = 1.0)), 1e-9)
    }

    @Test
    fun `overlaySpeed 以自身最大值正規化`() {
        val samples = listOf(
            com.heli.obd.trip.TripRecorder.Sample(0, 0, 0, 80, 0.0, 0.0),
            com.heli.obd.trip.TripRecorder.Sample(1000, 0, 50, 80, 0.0, 0.0),
            com.heli.obd.trip.TripRecorder.Sample(2000, 0, 100, 80, 0.0, 0.0),
        )
        assertEquals(listOf(0f, 0.5f, 1f), AnalyticsEngine.overlaySpeed(samples, points = 3))
        assertEquals(listOf(0f, 1f), AnalyticsEngine.overlaySpeed(samples, points = 2))
        assertTrue(AnalyticsEngine.overlaySpeed(emptyList()).isEmpty())
    }

    @Test
    fun `overlaySpeed 空樣本或非正點數回傳空清單`() {
        assertTrue(AnalyticsEngine.overlaySpeed(emptyList(), 10).isEmpty())
        val samples = listOf(com.heli.obd.trip.TripRecorder.Sample(0, 0, 10, 80, 0.0, 0.0))
        assertTrue(AnalyticsEngine.overlaySpeed(samples, 0).isEmpty())
    }

    @Test
    fun `monthlyBuckets 依 UTC 年月分組彙總`() {
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        fun ts(s: String): Long = fmt.parse(s)!!.time
        val trips = listOf(
            trip(id = 1, start = ts("2026-01-15T10:00:00"), distanceKm = 10.0, estFuelL = 1.0),
            trip(id = 2, start = ts("2026-01-20T10:00:00"), distanceKm = 20.0, estFuelL = 2.0),
            trip(id = 3, start = ts("2026-02-03T10:00:00"), distanceKm = 5.0, estFuelL = 1.0),
        )
        val months = AnalyticsEngine.monthlyBuckets(trips)
        assertEquals(2, months.size)
        assertEquals("2026-01", months[0].yearMonth)
        assertEquals(2, months[0].tripCount)
        assertEquals(30.0, months[0].distanceKm, 1e-9)
        assertEquals(3.0, months[0].fuelL, 1e-9)
        assertEquals(10.0, months[0].avgFuelL100Km, 1e-9)
        assertEquals("2026-02", months[1].yearMonth)
        assertEquals(1, months[1].tripCount)
        assertEquals(20.0, months[1].avgFuelL100Km, 1e-9)
    }

    @Test
    fun `monthlyBuckets 空清單回傳空`() {
        assertTrue(AnalyticsEngine.monthlyBuckets(emptyList()).isEmpty())
    }

    // ===== CSV 匯出 =====

    @Test
    fun `exportCsv 輸出標頭與資料列`() {
        val t = trip(
            id = 5, start = 1000, durationSec = 60, distanceKm = 10.0,
            maxSpeed = 90, estFuelL = 1.0, idleTimeSec = 5, vehicleId = 7L,
        )
        val csv = AnalyticsEngine.exportCsv(listOf(t))
        val lines = csv.trim().split("\n")
        assertEquals(
            "id,startTime,durationSec,distanceKm,maxSpeed,avgSpeedKmh,maxRpm,avgRpm," +
                "avgCoolant,totalFuelL,avgFuelL100Km,idleTimeSec,vehicleId",
            lines[0],
        )
        assertEquals("5,1000,60,10.000,90,40.000,5000,2500.000,85.000,1.000,10.000,5,7", lines[1])
    }

    @Test
    fun `exportCsv 空清單僅輸出標頭且距離為 0 時油耗為 0`() {
        assertEquals(1, AnalyticsEngine.exportCsv(emptyList()).trim().split("\n").size)
        val t = trip(distanceKm = 0.0, estFuelL = 1.0, vehicleId = null)
        val row = AnalyticsEngine.exportCsv(listOf(t)).trim().split("\n")[1]
        assertTrue(row.endsWith(",0.000,0,"))
    }
}
