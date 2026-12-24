package com.heli.obd.maintenance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MaintenanceStoreTest {

    private val dayMs = 86_400_000L

    @Test
    fun `remainingKm 未設定保養里程回傳 null`() {
        assertNull(MaintenanceStore.remainingKm(lastServiceKm = 0, currentKm = 1000, intervalKm = 3000))
        assertNull(MaintenanceStore.remainingKm(lastServiceKm = -5, currentKm = 1000, intervalKm = 3000))
    }

    @Test
    fun `remainingKm 計算剩餘里程`() {
        assertEquals(2000, MaintenanceStore.remainingKm(1000, 2000, 3000))
        assertEquals(3000, MaintenanceStore.remainingKm(1000, 1000, 3000))
    }

    @Test
    fun `remainingKm 超過間隔時夾在 0`() {
        assertEquals(0, MaintenanceStore.remainingKm(1000, 5000, 3000))
    }

    @Test
    fun `daysSinceService 計算天數並忽略不足一天`() {
        val now = 100 * dayMs
        assertEquals(10L, MaintenanceStore.daysSinceService(now - 10 * dayMs, now))
        assertEquals(10L, MaintenanceStore.daysSinceService(now - 10 * dayMs - 23 * 3600_000L, now))
    }

    @Test
    fun `daysSinceService 未來時間回傳 0`() {
        val now = 100 * dayMs
        assertEquals(0L, MaintenanceStore.daysSinceService(now + 5 * dayMs, now))
        assertEquals(0L, MaintenanceStore.daysSinceService(now, now))
    }
}
