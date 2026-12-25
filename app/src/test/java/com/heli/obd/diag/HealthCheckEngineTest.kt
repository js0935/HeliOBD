package com.heli.obd.diag

import com.heli.obd.R
import com.heli.obd.elm.ObdManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthCheckEngineTest {

    private fun live(
        rpm: Int? = null,
        speed: Int? = null,
        coolant: Int? = null,
        voltage: Float? = null,
        load: Int? = null,
        maf: Float? = null,
        fuelTrim: Float? = null,
        afr: Float? = null,
    ) = ObdManager.LiveData(
        rpm = rpm,
        speed = speed,
        coolant = coolant,
        voltage = voltage,
        load = load,
        maf = maf,
        fuelTrim = fuelTrim,
        afr = afr,
    )

    @Test
    fun `無數據時所有子系統視為健康 100 分`() {
        val subs = HealthCheckEngine.scoreSubsystems(live())
        HealthCheckEngine.Subsystem.entries.forEach { sub ->
            assertEquals(100, subs[sub])
        }
    }

    @Test
    fun `水溫門檻分級`() {
        fun coolantScore(v: Int) = HealthCheckEngine.scoreSubsystems(live(coolant = v))[HealthCheckEngine.Subsystem.COOLING]
        assertEquals(100, coolantScore(70))
        assertEquals(100, coolantScore(100))
        assertEquals(85, coolantScore(101))
        assertEquals(85, coolantScore(104))
        assertEquals(50, coolantScore(105))
        assertEquals(50, coolantScore(110))
        assertEquals(20, coolantScore(111))
        assertEquals(20, coolantScore(69))
    }

    @Test
    fun `電壓門檻分級`() {
        fun vScore(v: Float) = HealthCheckEngine.scoreSubsystems(live(voltage = v))[HealthCheckEngine.Subsystem.ELECTRICAL]
        assertEquals(100, vScore(12.0f))
        assertEquals(100, vScore(15.0f))
        assertEquals(85, vScore(11.9f))
        assertEquals(85, vScore(15.1f))
        assertEquals(50, vScore(11.5f))
        assertEquals(50, vScore(15.5f))
        assertEquals(20, vScore(10.9f))
        assertEquals(20, vScore(16.1f))
    }

    @Test
    fun `24V 系統電壓門檻自動切換`() {
        assertFalse(HealthCheckEngine.is24vSystem(14.0f))
        assertTrue(HealthCheckEngine.is24vSystem(27.5f))
        // 12V 系統 13.8V 正常、24V 系統 27.5V 正常
        assertEquals(100, HealthCheckEngine.scoreSubsystems(live(voltage = 13.8f))[HealthCheckEngine.Subsystem.ELECTRICAL])
        assertEquals(100, HealthCheckEngine.scoreSubsystems(live(voltage = 27.5f))[HealthCheckEngine.Subsystem.ELECTRICAL])
        // 20V 對兩者都不正常（12V 過高、24V 過低）
        assertTrue(HealthCheckEngine.scoreSubsystems(live(voltage = 20.0f))[HealthCheckEngine.Subsystem.ELECTRICAL]!! < 100)
        assertEquals(25.0f, HealthCheckEngine.lowVoltageLimit(27.5f), 0.01f)
        assertEquals(13.0f, HealthCheckEngine.lowVoltageLimit(13.8f), 0.01f)
        assertEquals(29.0f, HealthCheckEngine.highVoltageLimit(27.5f), 0.01f)
        assertEquals(15.5f, HealthCheckEngine.highVoltageLimit(13.8f), 0.01f)
    }

    @Test
    fun `引擎負載與燃油修正與空燃比評分`() {
        val loadSub = HealthCheckEngine.scoreSubsystems(live(load = 80))[HealthCheckEngine.Subsystem.ENGINE]
        assertEquals(85, loadSub)
        assertEquals(50, HealthCheckEngine.scoreSubsystems(live(load = 90))[HealthCheckEngine.Subsystem.ENGINE])
        assertEquals(20, HealthCheckEngine.scoreSubsystems(live(load = 96))[HealthCheckEngine.Subsystem.ENGINE])

        assertEquals(100, HealthCheckEngine.scoreSubsystems(live(fuelTrim = -10f))[HealthCheckEngine.Subsystem.FUEL])
        assertEquals(85, HealthCheckEngine.scoreSubsystems(live(fuelTrim = 12f))[HealthCheckEngine.Subsystem.FUEL])
        assertEquals(50, HealthCheckEngine.scoreSubsystems(live(fuelTrim = -20f))[HealthCheckEngine.Subsystem.FUEL])
        assertEquals(20, HealthCheckEngine.scoreSubsystems(live(fuelTrim = 30f))[HealthCheckEngine.Subsystem.FUEL])

        assertEquals(100, HealthCheckEngine.scoreSubsystems(live(afr = 14.7f))[HealthCheckEngine.Subsystem.EMISSIONS])
        assertEquals(85, HealthCheckEngine.scoreSubsystems(live(afr = 16.0f))[HealthCheckEngine.Subsystem.EMISSIONS])
        assertEquals(50, HealthCheckEngine.scoreSubsystems(live(afr = 12.0f))[HealthCheckEngine.Subsystem.EMISSIONS])
        assertEquals(20, HealthCheckEngine.scoreSubsystems(live(afr = 11.0f))[HealthCheckEngine.Subsystem.EMISSIONS])
    }

    @Test
    fun `overallScore 加權滿分 100`() {
        val subs = HealthCheckEngine.Subsystem.entries.associateWith { 100 }
        assertEquals(100, HealthCheckEngine.overallScore(subs, emptyList()))
    }

    @Test
    fun `overallScore 全數 20 分且無 DTC 為 20`() {
        val subs = HealthCheckEngine.Subsystem.entries.associateWith { 20 }
        assertEquals(20, HealthCheckEngine.overallScore(subs, emptyList()))
    }

    @Test
    fun `overallScore 依故障碼嚴重度扣分且重複碼只扣一次`() {
        val subs = HealthCheckEngine.Subsystem.entries.associateWith { 100 }
        assertEquals(70, HealthCheckEngine.overallScore(subs, listOf("P0300")))
        assertEquals(70, HealthCheckEngine.overallScore(subs, listOf("P0300", "p0300")))
        assertEquals(70, HealthCheckEngine.overallScore(subs, listOf("U0100")))
        assertEquals(85, HealthCheckEngine.overallScore(subs, listOf("P0000")))
        assertEquals(95, HealthCheckEngine.overallScore(subs, listOf("B0000")))
        assertEquals(0, HealthCheckEngine.overallScore(subs, listOf("U0100", "U0101", "U0102", "U0103")))
    }

    @Test
    fun `level 邊界值`() {
        assertEquals(HealthCheckEngine.HealthLevel.GREEN, HealthCheckEngine.level(100))
        assertEquals(HealthCheckEngine.HealthLevel.GREEN, HealthCheckEngine.level(80))
        assertEquals(HealthCheckEngine.HealthLevel.YELLOW, HealthCheckEngine.level(79))
        assertEquals(HealthCheckEngine.HealthLevel.YELLOW, HealthCheckEngine.level(60))
        assertEquals(HealthCheckEngine.HealthLevel.RED, HealthCheckEngine.level(59))
        assertEquals(HealthCheckEngine.HealthLevel.RED, HealthCheckEngine.level(0))
    }

    private fun titles(data: ObdManager.LiveData): List<Int> =
        HealthCheckEngine.runLiveRules(data).map { it.titleRes }

    @Test
    fun `live rule 過熱與水溫偏高`() {
        val overheat = titles(live(coolant = 111))
        assertTrue(R.string.hc_rule_overheat in overheat)
        assertTrue(R.string.hc_rule_coolant_high in overheat)

        val high = titles(live(coolant = 101))
        assertFalse(R.string.hc_rule_overheat in high)
        assertTrue(R.string.hc_rule_coolant_high in high)
    }

    @Test
    fun `live rule 低溫高轉速與低電壓與電壓調整異常`() {
        assertTrue(R.string.hc_rule_cold_high_rpm in titles(live(rpm = 3500, coolant = 50)))
        assertTrue(R.string.hc_rule_low_voltage in titles(live(voltage = 12.5f, rpm = 800)))
        assertTrue(R.string.hc_rule_voltage_reg in titles(live(voltage = 16.0f)))
    }

    @Test
    fun `live rule 燃油修正與進氣量與怠速負載與空燃比與超高轉`() {
        assertTrue(R.string.hc_rule_fuel_trim in titles(live(fuelTrim = 16f)))
        assertTrue(R.string.hc_rule_maf_low in titles(live(load = 85, maf = 8f)))
        assertTrue(R.string.hc_rule_idle_high_load in titles(live(speed = 0, load = 60, rpm = 1000)))
        assertTrue(R.string.hc_rule_lean in titles(live(afr = 17f)))
        assertTrue(R.string.hc_rule_rich in titles(live(afr = 11f)))
        assertTrue(R.string.hc_rule_overrev in titles(live(rpm = 9500)))
    }

    @Test
    fun `live rule 正常數據不觸發任何規則`() {
        val data = live(rpm = 2500, speed = 60, coolant = 88, voltage = 13.8f,
            load = 40, maf = 15f, fuelTrim = 2f, afr = 14.7f)
        assertTrue(HealthCheckEngine.runLiveRules(data).isEmpty())
    }
}
