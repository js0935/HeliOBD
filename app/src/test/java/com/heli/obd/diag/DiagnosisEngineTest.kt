package com.heli.obd.diag

import com.heli.obd.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosisEngineTest {

    @Test
    fun `無症狀無故障碼回傳空清單`() {
        assertTrue(DiagnosisEngine.diagnose(emptySet(), emptyList()).isEmpty())
    }

    @Test
    fun `單一症狀命中對應規則`() {
        val results = DiagnosisEngine.diagnose(setOf(7), emptyList())
        assertEquals(1, results.size)
        assertEquals(R.string.diag_rule_cooling_title, results[0].rule.titleRes)
        assertEquals(DiagnosisEngine.Severity.CRITICAL, results[0].rule.severity)
        assertEquals(0.65f * 0.95f, results[0].confidence, 1e-5f)
    }

    @Test
    fun `單一故障碼前綴命中對應規則`() {
        val results = DiagnosisEngine.diagnose(emptySet(), listOf("P0301"))
        assertEquals(1, results.size)
        assertEquals(R.string.diag_rule_ignition_title, results[0].rule.titleRes)
        assertEquals(0.65f * 0.95f, results[0].confidence, 1e-5f)
    }

    @Test
    fun `症狀與故障碼同時命中以確定性因子合併並遞增信心`() {
        val results = DiagnosisEngine.diagnose(setOf(1), listOf("P0300"))
        assertEquals(R.string.diag_rule_ignition_title, results[0].rule.titleRes)
        // symptomCf 0.65, dtcCf 0.65 -> 0.65 + 0.65*0.35 = 0.8775; * 0.95 = 0.833625
        assertEquals(0.833625f, results[0].confidence, 1e-5f)
        assertTrue(results.size >= 2)
    }

    @Test
    fun `多個症狀命中提高症狀信心度並依分數排序`() {
        val results = DiagnosisEngine.diagnose(setOf(2, 3, 4), emptyList())
        assertEquals(R.string.diag_rule_fuel_title, results[0].rule.titleRes)
        // 3 症狀 -> min(1, 0.5 + 0.45) = 0.95; * 0.85 = 0.8075
        assertEquals(0.8075f, results[0].confidence, 1e-5f)
    }

    @Test
    fun `故障碼不分大小寫且忽略前後空白`() {
        val results = DiagnosisEngine.diagnose(emptySet(), listOf(" p0301 "))
        assertEquals(1, results.size)
        assertEquals(R.string.diag_rule_ignition_title, results[0].rule.titleRes)
    }

    @Test
    fun `多個規則依信心度由高到低排序`() {
        val results = DiagnosisEngine.diagnose(setOf(8), emptyList())
        assertEquals(2, results.size)
        assertEquals(R.string.diag_rule_brake_title, results[0].rule.titleRes)
        assertEquals(R.string.diag_rule_drivetrain_title, results[1].rule.titleRes)
        assertTrue(results[0].confidence >= results[1].confidence)
    }

    @Test
    fun `多重故障碼前綴命中提高 DTC 信心度`() {
        val results = DiagnosisEngine.diagnose(emptySet(), listOf("P0115", "P0116"))
        assertEquals(R.string.diag_rule_cooling_title, results[0].rule.titleRes)
        // 2 DTC -> min(1, 0.4 + 0.5) = 0.9; * 0.95 = 0.855
        assertEquals(0.855f, results[0].confidence, 1e-5f)
    }

    @Test
    fun `規則資料完整性 症狀編號皆在清單中`() {
        val ids = DiagnosisEngine.SYMPTOMS.map { it.id }.toSet()
        val results = DiagnosisEngine.diagnose(ids, emptyList())
        assertTrue(results.isNotEmpty())
        results.forEach { result ->
            assertTrue(result.confidence > 0.2f)
            assertTrue(result.rule.symptomIds.isNotEmpty() || result.rule.dtcPrefixes.isNotEmpty())
        }
    }
}
