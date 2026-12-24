package com.heli.obd.pid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PidTemplatesTest {

    @Test
    fun `範本清單非空且欄位完整`() {
        assertTrue(PidTemplates.templates.isNotEmpty())
        PidTemplates.templates.forEach { t ->
            assertTrue(t.name.isNotBlank())
            assertEquals("01", t.mode)
            assertTrue(t.pid.isNotBlank())
            assertTrue(t.equation.isNotBlank())
            assertTrue(t.unit.isNotBlank())
        }
    }

    @Test
    fun `範本名稱與 PID 組合不重複`() {
        val keys = PidTemplates.templates.map { "${it.name}|${it.mode}|${it.pid}" }
        assertEquals(keys.size, keys.distinct().size)
    }

    @Test
    fun `所有範本公式皆可解析且可求值`() {
        val raw = intArrayOf(0x12, 0x34, 0x00, 0x00)
        PidTemplates.templates.forEach { t ->
            val value = PidEvaluator.evaluate(t.equation, raw)
            assertNotNull("公式無法求值: ${t.name} (${t.equation})", value)
        }
    }

    @Test
    fun `範本可經 CspCodec 匯出再解析 round-trip`() {
        val text = CspCodec.export(PidTemplates.templates)
        val parsed = CspCodec.parse(text)
        assertEquals(PidTemplates.templates.size, parsed.size)
        assertEquals(PidTemplates.templates, parsed)
    }
}
