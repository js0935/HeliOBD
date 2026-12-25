/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

import kotlin.math.abs

/**
 * 圖表縮放共用邏輯：依可見樣本自動計算 y 軸範圍，避免固定上限把低值訊號壓在底部。
 */
object ChartScale {

    /** 上下留白比例 */
    const val PADDING_RATIO = 0.15f

    /**
     * 依 [values] 計算顯示範圍 (lo, hi)。
     * - 空資料：回傳 0..fallbackMax
     * - 資料為常數：以 ±max(1, |v|*10%) 包圍，讓線條落在圖中央
     * - 一般情況：min/max 上下各加 15% 邊距
     */
    fun autoRange(values: List<Float>, fallbackMax: Float = 1f): Pair<Float, Float> {
        if (values.isEmpty()) return 0f to fallbackMax.coerceAtLeast(1f)
        var lo = values[0]
        var hi = values[0]
        for (v in values) {
            if (v < lo) lo = v
            if (v > hi) hi = v
        }
        val span = hi - lo
        val pad = if (span > 0f) span * PADDING_RATIO else maxOf(1f, abs(hi) * 0.1f)
        return (lo - pad) to (hi + pad)
    }

    /** 將數值映射為 0..1 的比例（超出範圍會被夾住） */
    fun ratio(value: Float, lo: Float, hi: Float): Float {
        val span = hi - lo
        if (span <= 0f) return 0.5f
        return ((value - lo) / span).coerceIn(0f, 1f)
    }
}
