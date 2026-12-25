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
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.heli.obd.R
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 捲動多線曲線圖（自繪，無外部依賴）。
 *
 * 多訊號時每個訊號各佔一軌（分軌顯示）並依目前可見樣本自動縮放
 * （[ChartScale.autoRange]），因此 RPM、車速、AFR 等量級差很大的訊號各自撐滿自己那一軌，
 * 不會全部壓在底部或互相重疊擠成一團；單一訊號時則以單一繪圖區顯示並附統計列。
 * 支援縮放（[setWindowSize]）、觸控游標讀值（[onCursorMoved]）與直方圖模式（[histogramMode]）。
 */
class ChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    data class Series(val label: String, val unit: String, val maxValue: Float, val color: Int)

    private var windowSize = 60
    private val samples = ArrayDeque<Map<String, Float>>()

    /** 游標所在樣本索引（-1 表示無游標），由觸控更新 */
    var cursorIndex = -1
        private set

    /** 游標移動回呼：回傳該樣本的所有系列值，無游標時為 null */
    var onCursorMoved: ((Map<String, Float>?) -> Unit)? = null

    /** 直方圖模式：以最左側（最早）樣本為基準，顯示最近樣本的數值分布 */
    var histogramMode = false
        set(value) {
            field = value
            invalidate()
        }

    private var series: List<Series> = emptyList()
    private var seriesMap = emptyMap<String, Series>()

    private val density get() = resources.displayMetrics.density

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        alpha = 0x5A
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = 11f * resources.displayMetrics.density
    }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = 11f * resources.displayMetrics.density
    }
    private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.accent)
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
    }
    private val reusablePath = Path()

    fun setSeries(list: List<Series>) {
        series = list
        seriesMap = list.associateBy { it.label }
        invalidate()
    }

    /** 調整顯示視窗大小（縮放）：值越小圖形放大，顯示越少樣本 */
    fun setWindowSize(size: Int) {
        windowSize = size.coerceIn(10, 600)
        while (samples.size > windowSize) samples.removeFirst()
        invalidate()
    }

    fun getWindowSize(): Int = windowSize

    fun addSample(values: Map<String, Float>) {
        if (values.isEmpty()) return
        val prev = samples.lastOrNull()
        // 斷線補點（carry-forward）：低頻訊號缺值時沿用前一筆，曲線不中斷
        val merged = if (prev != null) {
            val result = LinkedHashMap<String, Float>()
            for (key in seriesMap.keys) {
                val v = values[key] ?: prev[key] ?: continue
                result[key] = v
            }
            result
        } else {
            values
        }
        if (merged.isEmpty()) return
        samples.addLast(merged)
        while (samples.size > windowSize) samples.removeFirst()
        invalidate()
    }

    fun hasData(): Boolean = samples.isNotEmpty()

    fun clear() {
        samples.clear()
        cursorIndex = -1
        invalidate()
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (samples.isEmpty()) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                updateCursor(event.x)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                performClick()
                cursorIndex = -1
                onCursorMoved?.invoke(null)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun updateCursor(touchX: Float) {
        val padLeft = dp(PAD_LEFT_DP)
        val plotW = width.toFloat() - padLeft - dp(PAD_RIGHT_DP)
        if (plotW <= 0f) return
        val n = samples.size
        if (n < 1) return
        val stepX = plotW / windowSize
        // 與 drawSeriesLines 相同的座標映射：x = padLeft + plotW - (n-1-i)*stepX
        val raw = (padLeft + plotW - touchX) / stepX
        val i = (n - 1 - raw).roundToInt().coerceIn(0, n - 1)
        cursorIndex = i
        onCursorMoved?.invoke(samples[i])
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val padLeft = dp(PAD_LEFT_DP)
        val padRight = dp(PAD_RIGHT_DP)
        val padTop = dp(8f)
        val rowH = dp(15f)
        val plotW = w - padLeft - padRight
        if (plotW <= 0f) return

        val multi = series.size > 1 && !histogramMode
        val footerRows = if (multi) emptyList() else wrapEntries(buildLegendEntries(), badgePaint, plotW)
        val footerH = if (multi) dp(2f) else footerRows.size * rowH + dp(4f)
        val plotH = h - padTop - footerH
        if (plotH <= 0f) return

        if (histogramMode) {
            drawGrid(canvas, padLeft, plotW, plotH, padTop)
            drawHistogram(canvas, padLeft, plotW, plotH, padTop)
        } else if (multi) {
            drawLanes(canvas, padLeft, plotW, plotH, padTop)
        } else {
            drawGrid(canvas, padLeft, plotW, plotH, padTop)
            drawSeriesLines(canvas, padLeft, plotW, plotH, padTop)
        }
        drawCursor(canvas, padLeft, plotW, plotH, padTop)

        var baseline = padTop + plotH + rowH - dp(4f)
        for (row in footerRows) {
            drawRow(canvas, row, padLeft, baseline)
            baseline += rowH
        }
    }

    private fun drawGrid(
        canvas: Canvas,
        padLeft: Float,
        plotW: Float,
        plotH: Float,
        padTop: Float,
    ) {
        val lines = 4
        for (i in 0..lines) {
            val y = padTop + plotH * i / lines
            canvas.drawLine(padLeft, y, padLeft + plotW, y, gridPaint)
        }
    }

    /** 多訊號：每個訊號一軌，各自自動縮放並在軌道左上標示名稱／目前值、右上標示範圍 */
    private fun drawLanes(
        canvas: Canvas,
        padLeft: Float,
        plotW: Float,
        plotH: Float,
        padTop: Float,
    ) {
        val n = series.size
        if (n == 0) return
        val gap = dp(4f)
        val laneH = ((plotH - gap * (n - 1)) / n).coerceAtLeast(1f)
        val count = samples.size
        val stepX = plotW / windowSize
        val textOffset = dp(12f)

        for ((idx, s) in series.withIndex()) {
            val top = padTop + idx * (laneH + gap)
            val bottom = top + laneH
            canvas.drawLine(padLeft, bottom, padLeft + plotW, bottom, gridPaint)

            val visible = samples.mapNotNull { it[s.label] }
            val latest = visible.lastOrNull()

            badgePaint.color = s.color
            val label = if (latest != null) {
                String.format(Locale.US, "%s %.1f%s", s.label, latest, s.unit)
            } else {
                "${s.label} —"
            }
            canvas.drawText(label, padLeft + dp(2f), top + textOffset, badgePaint)

            if (visible.size < 2) continue
            val (lo, hi) = ChartScale.autoRange(visible, s.maxValue)
            val rangeText = String.format(Locale.US, "%.1f~%.1f", lo, hi)
            val tw = badgePaint.measureText(rangeText)
            canvas.drawText(rangeText, padLeft + plotW - tw - dp(2f), top + textOffset, badgePaint)

            linePaint.color = s.color
            reusablePath.reset()
            var started = false
            val curveTop = top + dp(2f)
            val curveH = (bottom - curveTop).coerceAtLeast(1f)
            for (i in 0 until count) {
                val v = samples[i][s.label] ?: continue
                val x = padLeft + plotW - (count - 1 - i) * stepX
                val y = bottom - ChartScale.ratio(v, lo, hi) * curveH
                if (!started) {
                    reusablePath.moveTo(x, y)
                    started = true
                } else {
                    reusablePath.lineTo(x, y)
                }
            }
            canvas.drawPath(reusablePath, linePaint)
        }
    }

    private fun drawSeriesLines(
        canvas: Canvas,
        padLeft: Float,
        plotW: Float,
        plotH: Float,
        padTop: Float,
    ) {
        val n = samples.size
        if (n < 2) return
        val stepX = plotW / windowSize

        for (s in series) {
            val visible = samples.mapNotNull { it[s.label] }
            if (visible.size < 2) continue
            val (lo, hi) = ChartScale.autoRange(visible, s.maxValue)
            linePaint.color = s.color
            reusablePath.reset()
            var started = false
            for (i in 0 until n) {
                val v = samples[i][s.label] ?: continue
                val x = padLeft + plotW - (n - 1 - i) * stepX
                val ratio = ChartScale.ratio(v, lo, hi)
                val y = padTop + plotH * (1f - ratio)
                if (!started) {
                    reusablePath.moveTo(x, y)
                    started = true
                } else {
                    reusablePath.lineTo(x, y)
                }
            }
            canvas.drawPath(reusablePath, linePaint)
        }
    }

    /** 直方圖：將各系列數值分 bin 統計，繪製出現次數條狀圖 */
    private fun drawHistogram(
        canvas: Canvas,
        padLeft: Float,
        plotW: Float,
        plotH: Float,
        padTop: Float,
    ) {
        val n = samples.size
        if (n < 2) return
        val base = padTop + plotH
        val binCount = 10
        val barW = plotW / binCount
        for (s in series) {
            val pts = samples.mapNotNull { it[s.label] }
            if (pts.size < 2) continue
            val min = pts.min()
            val max = pts.max()
            val range = (max - min).coerceAtLeast(1e-6f)
            val bins = IntArray(binCount)
            for (v in pts) {
                val idx = (((v - min) / range) * binCount).toInt().coerceIn(0, binCount - 1)
                bins[idx]++
            }
            val maxCount = bins.max().coerceAtLeast(1)
            linePaint.color = s.color
            linePaint.strokeWidth = (barW * 0.7f).coerceAtLeast(1f)
            for (b in 0 until binCount) {
                val hh = plotH * (bins[b].toFloat() / maxCount)
                val cx = padLeft + barW * (b + 0.5f)
                canvas.drawLine(cx, base, cx, base - hh, linePaint)
            }
            linePaint.strokeWidth = 3f
        }
    }

    private fun drawCursor(
        canvas: Canvas,
        padLeft: Float,
        plotW: Float,
        plotH: Float,
        padTop: Float,
    ) {
        if (cursorIndex < 0 || cursorIndex >= samples.size) return
        val n = samples.size
        val stepX = plotW / windowSize
        val x = padLeft + plotW - (n - 1 - cursorIndex) * stepX
        canvas.drawLine(x, padTop, x, padTop + plotH, cursorPaint)
    }

    private data class Entry(val text: String, val color: Int)

    private fun buildLegendEntries(): List<Entry> {
        val latest = samples.lastOrNull() ?: return emptyList()
        return series.map { s ->
            val value = latest[s.label]
            val text = if (value != null) {
                String.format(Locale.US, "%s %.1f%s", s.label, value, s.unit)
            } else {
                "${s.label} —"
            }
            Entry(text, s.color)
        }
    }

    /** 依寬度自動換行的圖例排版：回傳每列（列內含各項目與其 x 偏移） */
    private fun wrapEntries(entries: List<Entry>, paint: Paint, maxWidth: Float): List<List<Pair<Entry, Float>>> {
        if (entries.isEmpty() || maxWidth <= 0f) return emptyList()
        val rows = mutableListOf<List<Pair<Entry, Float>>>()
        var current = mutableListOf<Pair<Entry, Float>>()
        var x = 0f
        val gap = dp(12f)
        for (e in entries) {
            val tw = paint.measureText(e.text)
            if (current.isNotEmpty() && x + tw > maxWidth) {
                rows.add(current)
                current = mutableListOf()
                x = 0f
            }
            current.add(e to x)
            x += tw + gap
        }
        if (current.isNotEmpty()) rows.add(current)
        return rows
    }

    private fun drawRow(canvas: Canvas, row: List<Pair<Entry, Float>>, startX: Float, baseline: Float) {
        for ((entry, offset) in row) {
            badgePaint.color = entry.color
            canvas.drawText(entry.text, startX + offset, baseline, badgePaint)
        }
    }

    private fun dp(value: Float): Float = value * density

    companion object {
        private const val PAD_LEFT_DP = 10f
        private const val PAD_RIGHT_DP = 10f
    }
}
