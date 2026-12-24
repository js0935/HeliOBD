package com.heli.obd.trip

import com.heli.obd.trip.FuelLogStore.FuelRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FuelLogStoreTest {

    private fun rec(
        id: Long,
        ts: Long,
        odo: Int,
        liters: Float,
        full: Boolean = true,
        price: Float = 30f,
    ) = FuelRecord(id = id, timestampMs = ts, odoKm = odo, liters = liters, pricePerL = price, isFullTank = full)

    @Test
    fun `compute 以兩個滿油箱區間計算油耗`() {
        val records = listOf(
            rec(1, 1000, 1000, 40f),
            rec(2, 2000, 1500, 20f), // 500 km 用 20 L -> 4 L/100km
        )
        val summary = FuelLogStore.compute(records)
        assertEquals(1, summary.series.size)
        assertEquals(4.0, summary.series[0].l100, 1e-6)
        assertEquals(2000L, summary.series[0].timestampMs)
        assertEquals(20.0, summary.totalLiters, 1e-6)
        assertEquals(500.0, summary.totalKm, 1e-6)
        assertEquals(4.0, summary.averageL100!!, 1e-6)
    }

    @Test
    fun `compute 部分加油累計至下一個滿油箱`() {
        val records = listOf(
            rec(1, 1000, 1000, 40f, full = true),
            rec(2, 2000, 1200, 8f, full = false),  // 部分加油 8 L
            rec(3, 3000, 1500, 12f, full = true),  // 再加 12 L；500 km 共 20 L -> 4 L/100km
        )
        val summary = FuelLogStore.compute(records)
        assertEquals(1, summary.series.size)
        assertEquals(4.0, summary.series[0].l100, 1e-6)
        assertEquals(20.0, summary.totalLiters, 1e-6)
        assertEquals(500.0, summary.totalKm, 1e-6)
    }

    @Test
    fun `compute 首筆非滿油箱不建立基準`() {
        val records = listOf(
            rec(1, 1000, 1000, 10f, full = false),
            rec(2, 2000, 1500, 20f, full = true),
        )
        val summary = FuelLogStore.compute(records)
        assertTrue(summary.series.isEmpty())
        assertNull(summary.averageL100)
    }

    @Test
    fun `compute 里程未增加不產生油耗點`() {
        val records = listOf(
            rec(1, 1000, 1000, 40f),
            rec(2, 2000, 1000, 20f),
        )
        val summary = FuelLogStore.compute(records)
        assertTrue(summary.series.isEmpty())
    }

    @Test
    fun `compute 忽略無效油量或里程`() {
        val records = listOf(
            rec(1, 1000, 1000, 0f),
            rec(2, 2000, 0, 20f),
            rec(3, 3000, 1000, 40f),
            rec(4, 4000, 1500, 20f),
        )
        val summary = FuelLogStore.compute(records)
        assertEquals(1, summary.series.size)
        assertEquals(4.0, summary.series[0].l100, 1e-6)
    }

    @Test
    fun `compute 多段區間加權平均`() {
        val records = listOf(
            rec(1, 1000, 1000, 40f),
            rec(2, 2000, 1500, 20f), // 500 km, 20 L -> 4.0
            rec(3, 3000, 2000, 25f), // 500 km, 25 L -> 5.0
        )
        val summary = FuelLogStore.compute(records)
        assertEquals(2, summary.series.size)
        assertEquals(4.0, summary.series[0].l100, 1e-6)
        assertEquals(5.0, summary.series[1].l100, 1e-6)
        // 總計 1000 km / 45 L -> 4.5 L/100km
        assertEquals(4.5, summary.averageL100!!, 1e-6)
    }

    @Test
    fun `averageL100 資料不足回傳 null`() {
        assertNull(FuelLogStore.averageL100(emptyList()))
        assertNull(FuelLogStore.averageL100(listOf(rec(1, 1000, 1000, 40f))))
    }
}
