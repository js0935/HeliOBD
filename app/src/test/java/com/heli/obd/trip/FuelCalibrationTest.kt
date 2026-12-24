package com.heli.obd.trip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FuelCalibrationTest {

    @Test
    fun `compute 有估算油量時計算校正係數`() {
        // 100 km，實際 6 L -> 6 L/100km；估算 5 L -> 5 L/100km；係數 6/5 = 1.2
        val r = FuelCalibration.compute(
            startOdoKm = 1000f,
            endOdoKm = 1100f,
            fuelL = 6f,
            estFuelL = 5.0,
            currentFactor = 1.0f,
        )!!
        assertEquals(100.0, r.distanceKm, 1e-9)
        assertEquals(6.0, r.fuelL, 1e-9)
        assertEquals(6.0, r.actualL100, 1e-9)
        assertEquals(5.0, r.estL100, 1e-9)
        assertEquals(1.2f, r.factor, 1e-5f)
    }

    @Test
    fun `compute 無估算油量時維持原係數`() {
        val r = FuelCalibration.compute(1000f, 1100f, 6f, 0.0, 1.5f)!!
        assertEquals(0.0, r.estL100, 1e-9)
        assertEquals(1.5f, r.factor, 1e-5f)
    }

    @Test
    fun `compute 負的估算油量視為無估算`() {
        val r = FuelCalibration.compute(1000f, 1100f, 6f, -1.0, 1.3f)!!
        assertEquals(0.0, r.estL100, 1e-9)
        assertEquals(1.3f, r.factor, 1e-5f)
    }

    @Test
    fun `compute 校正係數限制在 0點2 到 5 之間`() {
        // 實際 20 L/100km，估算 1 L/100km -> 係數 20 -> 夾在 5
        val high = FuelCalibration.compute(0f, 100f, 20f, 1.0, 1f)!!
        assertEquals(5.0f, high.factor, 1e-5f)
        // 實際 0.1 L/100km，估算 10 L/100km -> 係數 0.01 -> 夾在 0.2
        val low = FuelCalibration.compute(0f, 100f, 0.1f, 10.0, 1f)!!
        assertEquals(0.2f, low.factor, 1e-5f)
    }

    @Test
    fun `compute 無效輸入回傳 null`() {
        assertNull(FuelCalibration.compute(1000f, 1000f, 6f, 5.0, 1f)) // 里程未增加
        assertNull(FuelCalibration.compute(1000f, 900f, 6f, 5.0, 1f)) // 里程倒退
        assertNull(FuelCalibration.compute(1000f, 1100f, 0f, 5.0, 1f)) // 油量為 0
        assertNull(FuelCalibration.compute(1000f, 1100f, -1f, 5.0, 1f)) // 油量為負
    }
}
