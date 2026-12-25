package com.heli.obd.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartScaleTest {

    @Test
    fun autoRange_empty_returnsFallback() {
        val (lo, hi) = ChartScale.autoRange(emptyList(), 12000f)
        assertEquals(0f, lo, 0.001f)
        assertEquals(12000f, hi, 0.001f)
    }

    @Test
    fun autoRange_idleRpmFillsPlotInsteadOfSquashingAtBottom() {
        // 怠速 700~900 RPM，若用固定上限 12000 會壓在底部 6%，自動縮放後應撐滿
        val (lo, hi) = ChartScale.autoRange(listOf(700f, 800f, 900f), 12000f)
        assertTrue("lo < 700", lo < 700f)
        assertTrue("hi > 900", hi > 900f)
        val mid = ChartScale.ratio(800f, lo, hi)
        assertTrue("mid should be near center, was $mid", mid in 0.4f..0.6f)
        assertTrue("top should be near top", ChartScale.ratio(900f, lo, hi) > 0.85f)
        assertTrue("bottom should be near bottom", ChartScale.ratio(700f, lo, hi) < 0.15f)
    }

    @Test
    fun autoRange_constantValue_centersLine() {
        val (lo, hi) = ChartScale.autoRange(listOf(14.7f, 14.7f, 14.7f), 20f)
        val r = ChartScale.ratio(14.7f, lo, hi)
        assertEquals(0.5f, r, 0.001f)
    }

    @Test
    fun autoRange_zeroConstant_doesNotDivideByZero() {
        val (lo, hi) = ChartScale.autoRange(listOf(0f, 0f), 25f)
        assertTrue(lo < hi)
        assertEquals(0.5f, ChartScale.ratio(0f, lo, hi), 0.001f)
    }

    @Test
    fun ratio_clampsOutOfRange() {
        assertEquals(0f, ChartScale.ratio(-100f, 0f, 10f), 0.001f)
        assertEquals(1f, ChartScale.ratio(100f, 0f, 10f), 0.001f)
        assertEquals(0.5f, ChartScale.ratio(5f, 0f, 10f), 0.001f)
    }

    @Test
    fun ratio_zeroSpan_returnsCenter() {
        assertEquals(0.5f, ChartScale.ratio(3f, 3f, 3f), 0.001f)
    }
}
