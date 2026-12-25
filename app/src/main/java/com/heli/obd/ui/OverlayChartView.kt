/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.heli.obd.R

/**
 * 雙序列疊圖（自繪，無外部依賴）：用於比較兩趟行程的正規化速度曲線（0..1）。
 */
class OverlayChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private var seriesA: List<Float> = emptyList()
    private var seriesB: List<Float> = emptyList()
    private var labelA: String = "A"
    private var labelB: String = "B"

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        alpha = 0x4A
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    private val paintA = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.primary)
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val paintB = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.accent)
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = 11f * resources.displayMetrics.density
    }
    private val path = Path()

    fun setSeries(a: List<Float>, b: List<Float>, labelA: String = "A", labelB: String = "B") {
        seriesA = a
        seriesB = b
        this.labelA = labelA
        this.labelB = labelB
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val padLeft = dp(10f)
        val padRight = dp(10f)
        val padTop = dp(10f)
        val padBottom = dp(30f)
        val plotW = w - padLeft - padRight
        val plotH = h - padTop - padBottom
        if (plotW <= 0f || plotH <= 0f) return

        for (i in 0..4) {
            val y = padTop + plotH * i / 4f
            canvas.drawLine(padLeft, y, padLeft + plotW, y, gridPaint)
        }

        if (seriesA.isEmpty() && seriesB.isEmpty()) {
            canvas.drawText("—", padLeft + plotW / 2f, padTop + plotH / 2f, labelPaint)
            return
        }

        drawSeries(canvas, seriesA, paintA, padLeft, padTop, plotW, plotH)
        drawSeries(canvas, seriesB, paintB, padLeft, padTop, plotW, plotH)

        // 圖例（依實際文字寬度排版，避免重疊）
        val baseY = h - dp(8f)
        val textA = "A · $labelA"
        val textB = "B · $labelB"
        val wA = labelPaint.measureText(textA)
        labelPaint.color = paintA.color
        canvas.drawText(textA, padLeft, baseY, labelPaint)
        val xB = padLeft + wA + dp(14f)
        if (xB + labelPaint.measureText(textB) <= w - padRight) {
            labelPaint.color = paintB.color
            canvas.drawText(textB, xB, baseY, labelPaint)
        }
    }

    private fun drawSeries(
        canvas: Canvas,
        series: List<Float>,
        paint: Paint,
        padLeft: Float,
        padTop: Float,
        plotW: Float,
        plotH: Float,
    ) {
        if (series.size < 2) return
        path.reset()
        val last = series.lastIndex
        for (i in series.indices) {
            val x = padLeft + plotW * i / last
            val v = series[i].coerceIn(0f, 1f)
            val y = padTop + plotH * (1f - v)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, paint)
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
}
