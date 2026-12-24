/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.analytics

import com.heli.obd.elm.MonitorTest

/**
 * Mode 06 車載監控測試分析（純 JVM，可單元測試）。
 * 將各測試值換算為在 [minValue, maxValue] 區間中的相對位置（0..1），供圖表顯示。
 */
object Mode06Analyzer {

    data class Point(val test: MonitorTest, val ratio: Float)

    /** 只保留有 scaledValue、minValue、maxValue 且 max > min 的測試，ratio 夾在 0..1 */
    fun chartPoints(tests: List<MonitorTest>): List<Point> =
        tests.mapNotNull { t ->
            val v = t.scaledValue ?: return@mapNotNull null
            val min = t.minValue ?: return@mapNotNull null
            val max = t.maxValue ?: return@mapNotNull null
            if (max <= min) return@mapNotNull null
            val ratio = ((v - min) / (max - min)).toFloat().coerceIn(0f, 1f)
            Point(t, ratio)
        }

    fun passCount(tests: List<MonitorTest>): Int = tests.count { it.passed == true }

    fun failCount(tests: List<MonitorTest>): Int = tests.count { it.passed == false }
}
