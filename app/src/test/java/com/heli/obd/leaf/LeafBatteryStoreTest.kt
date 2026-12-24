package com.heli.obd.leaf

import com.heli.obd.leaf.LeafBatteryStore.LeafRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LeafBatteryStoreTest {

    private fun rec(id: Long, km: Int, soh: Float, ts: Long = id * 1000L) =
        LeafRecord(
            id = id,
            timestampMs = ts,
            mileageKm = km,
            soh = soh,
            ahr = 60f,
            hx = 50f,
            gids = 200,
            note = "",
        )

    @Test
    fun `decayPer10kKm 依首尾兩筆計算每萬公里衰退`() {
        // 10000km 90% -> 30000km 86%：衰退 4% / 20000km = 2% / 10000km
        val records = listOf(rec(1, 10000, 90f), rec(2, 30000, 86f))
        assertEquals(2.0f, LeafBatteryStore.decayPer10kKm(records)!!, 1e-5f)
    }

    @Test
    fun `decayPer10kKm 未排序輸入仍依里程排序`() {
        val records = listOf(rec(2, 30000, 86f), rec(1, 10000, 90f))
        assertEquals(2.0f, LeafBatteryStore.decayPer10kKm(records)!!, 1e-5f)
    }

    @Test
    fun `decayPer10kKm 少於兩筆或里程相同回傳 null`() {
        assertNull(LeafBatteryStore.decayPer10kKm(emptyList()))
        assertNull(LeafBatteryStore.decayPer10kKm(listOf(rec(1, 10000, 90f))))
        assertNull(LeafBatteryStore.decayPer10kKm(listOf(rec(1, 10000, 90f), rec(2, 10000, 88f))))
    }

    @Test
    fun `estimatedKmTo 依衰退率估算達到目標 SoH 的里程`() {
        val records = listOf(rec(1, 10000, 90f), rec(2, 30000, 86f))
        // 最新 30000km、86%；目標 80%：drop 6% / 2% per 10k = 30000km -> 60000km
        assertEquals(60000, LeafBatteryStore.estimatedKmTo(records, 80f))
    }

    @Test
    fun `estimatedKmTo 目標高於目前 SoH 回傳目前里程`() {
        val records = listOf(rec(1, 10000, 90f), rec(2, 30000, 86f))
        assertEquals(30000, LeafBatteryStore.estimatedKmTo(records, 90f))
    }

    @Test
    fun `estimatedKmTo 衰退率非正或資料不足回傳 null`() {
        val increasing = listOf(rec(1, 10000, 86f), rec(2, 30000, 90f))
        assertNull(LeafBatteryStore.estimatedKmTo(increasing, 80f))
        assertNull(LeafBatteryStore.estimatedKmTo(emptyList(), 80f))
        assertNull(LeafBatteryStore.estimatedKmTo(listOf(rec(1, 10000, 90f)), 80f))
    }
}
