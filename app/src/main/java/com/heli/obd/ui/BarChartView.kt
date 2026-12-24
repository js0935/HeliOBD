/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.heli.obd.R
import java.util.Locale

/**
 * 長條圖（自繪，無外部依賴），用於分析儀表板的每日趨勢。
 * 每根長條對應一個標籤；數值依最大值正規化，上方顯示數值、下方顯示標籤。
 */
class BarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private var labels: List<String> = emptyList()
    private var values: List<Float> = emptyList()
    private var unit: String = ""

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.primary)
        style = Paint.Style.FILL
    }
    private val barBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.stroke)
        style = Paint.Style.FILL
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = 22f
        textAlign = Paint.Align.CENTER
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_primary)
        textSize = 20f
        textAlign = Paint.Align.CENTER
    }
    private val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = 26f
        textAlign = Paint.Align.CENTER
    }
    private val barRect = RectF()

    fun setData(labels: List<String>, values: List<Float>, unit: String = "") {
        this.labels = labels
        this.values = values
        this.unit = unit
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val padLeft = dp(8f)
        val padRight = dp(8f)
        val padTop = dp(22f)
        val padBottom = dp(28f)
        val plotW = w - padLeft - padRight
        val plotH = h - padTop - padBottom
        if (plotW <= 0f || plotH <= 0f) return

        if (values.isEmpty() || values.all { it <= 0f }) {
            canvas.drawText("—", w / 2f, h / 2f, emptyPaint)
            return
        }

        val n = values.size
        val slot = plotW / n
        val barW = (slot * 0.6f).coerceAtLeast(1f)
        val max = values.max().coerceAtLeast(1e-6f)
        val baseline = padTop + plotH

        for (i in 0 until n) {
            val cx = padLeft + slot * (i + 0.5f)
            // 背景軌道
            barRect.set(cx - barW / 2f, padTop, cx + barW / 2f, baseline)
            canvas.drawRoundRect(barRect, dp(3f), dp(3f), barBgPaint)
            // 數值長條
            val bh = plotH * (values[i] / max).coerceIn(0f, 1f)
            barRect.set(cx - barW / 2f, baseline - bh, cx + barW / 2f, baseline)
            canvas.drawRoundRect(barRect, dp(3f), dp(3f), barPaint)
            // 數值
            val text = String.format(Locale.US, if (values[i] >= 100f) "%.0f" else "%.1f", values[i])
            canvas.drawText(text, cx, baseline - bh - dp(4f), valuePaint)
            // 標籤（過多時跳過部分標籤避免重疊）
            val labelStep = if (n > 8) 2 else 1
            if (i % labelStep == 0 || i == n - 1) {
                canvas.drawText(labels.getOrElse(i) { "" }, cx, h - dp(6f), labelPaint)
            }
        }
        if (unit.isNotBlank()) {
            canvas.drawText(unit, padLeft + dp(2f), dp(16f), valuePaint.apply {
                textAlign = Paint.Align.LEFT
            })
            valuePaint.textAlign = Paint.Align.CENTER
        }
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
}
