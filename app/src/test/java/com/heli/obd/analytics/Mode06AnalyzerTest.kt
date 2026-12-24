package com.heli.obd.analytics

import com.heli.obd.elm.MonitorTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Mode06AnalyzerTest {

    private fun test(
        tid: Int = 1,
        testId: Int = 0,
        scaled: Double? = null,
        min: Double? = null,
        max: Double? = null,
        passed: Boolean? = null,
    ) = MonitorTest(
        tid = tid,
        testId = testId,
        value = 0L,
        nameRes = null,
        scaledValue = scaled,
        unit = "",
        minValue = min,
        maxValue = max,
        passed = passed,
    )

    @Test
    fun `chartPoints 計算區間相對位置`() {
        val points = Mode06Analyzer.chartPoints(
            listOf(
                test(tid = 1, testId = 0, scaled = 50.0, min = 0.0, max = 100.0),
                test(tid = 1, testId = 1, scaled = 25.0, min = 0.0, max = 100.0),
            )
        )
        assertEquals(2, points.size)
        assertEquals(0.5f, points[0].ratio, 1e-5f)
        assertEquals(0.25f, points[1].ratio, 1e-5f)
    }

    @Test
    fun `chartPoints 超出範圍夾在 0 與 1`() {
        val points = Mode06Analyzer.chartPoints(
            listOf(
                test(scaled = 150.0, min = 0.0, max = 100.0),
                test(scaled = -20.0, min = 0.0, max = 100.0),
            )
        )
        assertEquals(1f, points[0].ratio, 1e-5f)
        assertEquals(0f, points[1].ratio, 1e-5f)
    }

    @Test
    fun `chartPoints 過濾缺少範圍或範圍無效的測試`() {
        val points = Mode06Analyzer.chartPoints(
            listOf(
                test(scaled = null, min = 0.0, max = 100.0),
                test(scaled = 10.0, min = null, max = 100.0),
                test(scaled = 10.0, min = 0.0, max = null),
                test(scaled = 10.0, min = 100.0, max = 100.0),
                test(scaled = 10.0, min = 100.0, max = 50.0),
                test(scaled = 10.0, min = 0.0, max = 20.0),
            )
        )
        assertEquals(1, points.size)
        assertEquals(0.5f, points[0].ratio, 1e-5f)
    }

    @Test
    fun `passCount 與 failCount 統計結果`() {
        val tests = listOf(
            test(passed = true),
            test(passed = true),
            test(passed = false),
            test(passed = null),
        )
        assertEquals(2, Mode06Analyzer.passCount(tests))
        assertEquals(1, Mode06Analyzer.failCount(tests))
    }

    @Test
    fun `空清單回傳空結果`() {
        assertTrue(Mode06Analyzer.chartPoints(emptyList()).isEmpty())
        assertEquals(0, Mode06Analyzer.passCount(emptyList()))
        assertEquals(0, Mode06Analyzer.failCount(emptyList()))
    }
}
