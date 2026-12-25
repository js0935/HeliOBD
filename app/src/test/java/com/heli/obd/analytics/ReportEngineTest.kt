package com.heli.obd.analytics

import com.heli.obd.trip.TripRecorder
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class ReportEngineTest {

    private val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    private fun trip(
        id: Long,
        start: String,
        distanceKm: Double,
        durationSec: Int = 3600,
        maxSpeed: Int = 90,
        estFuelL: Double = 0.0,
    ) = TripRecorder.TripSummary(
        id = id,
        startTime = fmt.parse(start)!!.time,
        endTime = fmt.parse(start)!!.time + durationSec * 1000L,
        durationSec = durationSec,
        distanceKm = distanceKm,
        maxSpeed = maxSpeed,
        avgSpeedKmh = 40.0,
        maxRpm = 5000,
        avgRpm = 2500.0,
        avgCoolant = 85.0,
        samples = 100,
        estFuelL = estFuelL,
    )

    @Test
    fun `buildHtml 包含標題 KPI 月度彙總與行程明細`() {
        val trips = listOf(
            trip(1, "2026-01-15T10:00:00", distanceKm = 12.5, estFuelL = 1.25),
            trip(2, "2026-02-03T10:00:00", distanceKm = 20.0, estFuelL = 2.0),
        )
        val html = ReportEngine.buildHtml(trips, "My Trip Report", 1_700_000_000_000L)
        assertTrue(html.contains("<title>My Trip Report</title>"))
        assertTrue(html.contains("My Trip Report"))
        assertTrue(html.contains("Trips"))
        assertTrue(html.contains("2026-01"))
        assertTrue(html.contains("2026-02"))
        assertTrue(html.contains("12.5"))
        assertTrue(html.contains("20.0"))
        assertTrue(html.contains("10.0"))
        assertTrue(html.contains("2026-01-15"))
        assertTrue(html.contains("</html>"))
    }

    @Test
    fun `buildHtml 跳脫 HTML 特殊字元`() {
        val html = ReportEngine.buildHtml(emptyList(), "<script>alert(\"x\")</script>", 0L)
        assertFalse(html.contains("<script>"))
        assertTrue(html.contains("&lt;script&gt;"))
        assertTrue(html.contains("&quot;"))
    }

    @Test
    fun `buildHtml 空行程仍輸出表格與零值`() {
        val html = ReportEngine.buildHtml(emptyList(), "Empty", 0L)
        assertTrue(html.contains("Trips"))
        assertTrue(html.contains("Monthly summary"))
        assertTrue(html.contains("Trip details"))
        assertTrue(html.contains("<div class=\"value\">0</div>"))
    }

    @Test
    fun `escape 處理所有特殊字元`() {
        assertTrue(ReportEngine.escape("a&b<c>d\"e") == "a&amp;b&lt;c&gt;d&quot;e")
    }
}
