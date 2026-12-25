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
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.heli.obd.R
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 歷史數據多系列走勢圖：每個系列獨立一軌（分軌顯示）並各自自動縮放，
 * 因此多條曲線不會互相重疊擠成一團；頂部圖例顯示每系列目前值與範圍。
 */
class DataChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    data class Series(val name: String, val color: Int, val points: List<Float>)

    private val density get() = resources.displayMetrics.density

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        alpha = 0x33
        strokeWidth = 1f * resources.displayMetrics.density
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = 12f * resources.displayMetrics.density
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val crosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        alpha = 0x66
        strokeWidth = 1f * resources.displayMetrics.density
        style = Paint.Style.STROKE
    }

    private var seriesList: List<Series> = emptyList()
    private var selectedIndex = -1
    private val linePath = Path()

    private val gestureDetector by lazy {
        GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onLongPress(e: MotionEvent) {
                selectIndexAt(e.x)
            }
        })
    }

    fun setSeries(series: List<Series>) {
        seriesList = series
        invalidate()
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                performClick()
                if (selectedIndex >= 0) {
                    selectedIndex = -1
                    invalidate()
                }
            }
        }
        return true
    }

    private fun selectIndexAt(x: Float) {
        val chartLeft = (10f * density).toFloat()
        val chartRight = (width - 52f * density).toFloat()
        if (x < chartLeft || x > chartRight) return
        val maxSize = seriesList.maxOfOrNull { it.points.size } ?: 1
        if (maxSize < 2) return
        val ratio = ((x - chartLeft) / (chartRight - chartLeft)).coerceIn(0f, 1f)
        selectedIndex = (ratio * (maxSize - 1)).roundToInt()
        invalidate()
    }

    private data class Lane(val series: Series, val top: Float, val bottom: Float, val lo: Float, val hi: Float)

    private fun buildLanes(chartTop: Float, chartBottom: Float, chartLeft: Float, chartRight: Float): List<Lane> {
        val n = seriesList.size
        if (n == 0) return emptyList()
        val plotH = chartBottom - chartTop
        val gap = if (n > 1) 8f * density else 0f
        val laneH = ((plotH - gap * (n - 1)) / n).coerceAtLeast(1f)
        return seriesList.mapIndexed { i, s ->
            val top = chartTop + i * (laneH + gap)
            val (lo, hi) = if (s.points.size >= 2) {
                ChartScale.autoRange(s.points, 1f)
            } else {
                0f to 1f
            }
            Lane(s, top, top + laneH, lo, hi)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = (10f * density).toInt()
        val padRight = (52f * density).toInt()
        val legendHeight = seriesList.size * (18f * density).toInt()
        val chartTop = (pad + legendHeight).toFloat()
        val chartBottom = (height - pad).toFloat()
        val chartLeft = pad.toFloat()
        val chartRight = (width - padRight).toFloat()

        var ly = (14f * density).toFloat()
        for (s in seriesList) {
            dotPaint.color = s.color
            canvas.drawCircle(chartLeft + 6f * density, ly - 5f * density, 5f * density, dotPaint)
            val range = if (s.points.size > 1) {
                val min = s.points.minOrNull() ?: 0f
                val max = s.points.maxOrNull() ?: 0f
                if (min == max) String.format(Locale.US, "%.1f", min) else String.format(Locale.US, "%.1f~%.1f", min, max)
            } else {
                "—"
            }
            val current = s.points.lastOrNull()
            val label = if (current != null) {
                val avg = if (s.points.size > 1) s.points.average().toFloat() else current
                String.format(Locale.US, "%s %.1f  [%s]  AVG %.1f", s.name, current, range, avg)
            } else {
                s.name
            }
            canvas.drawText(label, chartLeft + 16f * density, ly, textPaint)
            ly += 18f * density
        }

        val plotH = chartBottom - chartTop
        if (plotH <= 0f) return

        val lanes = buildLanes(chartTop, chartBottom, chartLeft, chartRight)
        for (lane in lanes) {
            // 每軌上下界線
            canvas.drawLine(chartLeft, lane.top, chartRight, lane.top, gridPaint)
            canvas.drawLine(chartLeft, lane.bottom, chartRight, lane.bottom, gridPaint)
            if (lane.series.points.size < 2) continue
            val laneH = lane.bottom - lane.top
            linePath.reset()
            lane.series.points.forEachIndexed { i, v ->
                val x = chartLeft + (chartRight - chartLeft) * i / (lane.series.points.size - 1)
                val py = lane.bottom - ChartScale.ratio(v, lane.lo, lane.hi) * laneH
                if (i == 0) linePath.moveTo(x, py) else linePath.lineTo(x, py)
            }
            linePaint.color = lane.series.color
            canvas.drawPath(linePath, linePaint)
        }

        drawAxisLabels(canvas, chartRight)
        drawCrosshair(canvas, chartLeft, chartRight, lanes)
    }

    private fun drawAxisLabels(canvas: Canvas, chartRight: Float) {
        var ry = (14f * density).toFloat()
        for (s in seriesList) {
            if (s.points.size >= 2) {
                val min = s.points.minOrNull() ?: 0f
                val max = s.points.maxOrNull() ?: 0f
                textPaint.color = s.color
                canvas.drawText("${fmt(max)}/${fmt(min)}", chartRight + 6f * density, ry, textPaint)
            }
            ry += 18f * density
        }
    }

    private fun drawCrosshair(
        canvas: Canvas,
        chartLeft: Float,
        chartRight: Float,
        lanes: List<Lane>,
    ) {
        if (selectedIndex < 0 || lanes.isEmpty()) return
        val maxSize = seriesList.maxOfOrNull { it.points.size } ?: 0
        if (maxSize < 2) return
        val cx = chartLeft + (chartRight - chartLeft) * selectedIndex / (maxSize - 1)
        canvas.drawLine(cx, lanes.first().top, cx, lanes.last().bottom, crosshairPaint)
        for (lane in lanes) {
            val s = lane.series
            if (s.points.isEmpty()) continue
            val idx = (selectedIndex.toFloat() * (s.points.size - 1) / (maxSize - 1))
                .roundToInt().coerceIn(0, s.points.size - 1)
            val v = s.points[idx]
            val laneH = lane.bottom - lane.top
            val py = lane.bottom - ChartScale.ratio(v, lane.lo, lane.hi) * laneH
            dotPaint.color = s.color
            canvas.drawCircle(cx, py, 4f * density, dotPaint)
            textPaint.color = s.color
            val text = "${s.name} ${String.format(Locale.US, "%.1f", v)}"
            val textW = textPaint.measureText(text)
            val tx = if (cx + 8f * density + textW > width.toFloat()) {
                cx - 8f * density - textW
            } else {
                cx + 8f * density
            }
            canvas.drawText(text, tx, (py - 8f * density).coerceAtLeast(lane.top + 12f * density), textPaint)
        }
    }

    private fun fmt(value: Float): String = String.format(Locale.US, "%.0f", value)

    companion object {
        const val GRID_COUNT = 4
        val PALETTE = intArrayOf(
            0xFF2ECC71.toInt(),  // 綠
            0xFFF1C40F.toInt(),  // 黃
            0xFFE74C3C.toInt(),  // 紅
            0xFF3498DB.toInt(),  // 藍
            0xFF9B59B6.toInt(),  // 紫
            0xFF1ABC9C.toInt(),  // 青
            0xFFE67E22.toInt(),  // 橙
        )
    }
}
