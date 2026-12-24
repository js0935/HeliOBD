package com.heli.obd.analytics

import com.heli.obd.trip.TripRecorder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripAnalyzerTest {

    private fun s(timeMs: Long, speed: Int, lat: Double = 25.0, lng: Double = 121.5) =
        TripRecorder.Sample(time = timeMs, rpm = 0, speed = speed, coolant = 80, lat = lat, lng = lng)

    @Test
    fun `無樣本回傳空清單`() {
        assertTrue(TripAnalyzer.detectStops(emptyList()).isEmpty())
    }

    @Test
    fun `全程行駛無停留`() {
        val samples = (0 until 10).map { s(it * 1000L, 50) }
        assertTrue(TripAnalyzer.detectStops(samples).isEmpty())
    }

    @Test
    fun `偵測中途停留並回傳起訖時間與座標`() {
        val samples = listOf(
            s(0, 40),
            s(1000, 0, 25.1, 121.1),
            s(31000, 0, 25.1, 121.1),
            s(61000, 0, 25.1, 121.1),
            s(62000, 40),
        )
        val stops = TripAnalyzer.detectStops(samples, minDurationSec = 30)
        assertEquals(1, stops.size)
        assertEquals(1000L, stops[0].startMs)
        assertEquals(61000L, stops[0].endMs)
        assertEquals(60, stops[0].durationSec)
        assertEquals(25.1, stops[0].lat, 1e-9)
        assertEquals(121.1, stops[0].lng, 1e-9)
    }

    @Test
    fun `停留短於門檻不計入`() {
        val samples = listOf(
            s(0, 40),
            s(1000, 0),
            s(11000, 0), // 10 秒
            s(12000, 40),
        )
        assertTrue(TripAnalyzer.detectStops(samples, minDurationSec = 30).isEmpty())
        assertEquals(1, TripAnalyzer.detectStops(samples, minDurationSec = 10).size)
    }

    @Test
    fun `行程開頭與結尾的停留都能偵測`() {
        val samples = listOf(
            s(0, 0),
            s(30000, 0),
            s(31000, 30),
            s(32000, 0),
            s(62000, 0),
        )
        val stops = TripAnalyzer.detectStops(samples, minDurationSec = 30)
        assertEquals(2, stops.size)
        assertEquals(0L, stops[0].startMs)
        assertEquals(30, stops[0].durationSec)
        assertEquals(32000L, stops[1].startMs)
        assertEquals(62000L, stops[1].endMs)
    }

    @Test
    fun `多個停留依時間排序且支援未排序輸入`() {
        val samples = listOf(
            s(100000, 0),
            s(0, 40),
            s(1000, 0),
            s(61000, 0),
            s(62000, 40),
            s(130000, 0),
        )
        val stops = TripAnalyzer.detectStops(samples, minDurationSec = 30)
        assertEquals(2, stops.size)
        assertEquals(1000L, stops[0].startMs)
        assertEquals(100000L, stops[1].startMs)
        assertEquals(130000L, stops[1].endMs)
    }
}
