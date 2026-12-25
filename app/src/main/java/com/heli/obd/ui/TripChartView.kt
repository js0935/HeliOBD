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
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.heli.obd.R
import java.util.Locale

/**
 * 歷史行程多序列曲線圖：支援靜態顯示與動態回放。
 * 每序列依實際樣本自動縮放（[ChartScale.autoRange]），避免 RPM 等高上限訊號把其他曲線壓在底部；
 * 圖例自動換行，軸標示各序列的實際最大／最小值。
 */
class TripChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    data class Series(val label: String, val minValue: Float, val maxValue: Float, val color: Int)

    private var series: List<Series> = emptyList()
    private var samples: List<Map<String, Float>> = emptyList()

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
    private val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = 11f * resources.displayMetrics.density
    }
    private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.primary)
        style = Paint.Style.STROKE
        strokeWidth = 2f
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(6f, 4f), 0f)
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val reusablePath = Path()

    private var playbackIndex = -1
    private var isPlaying = false
    private var playbackSpeed = 1
    private val playbackHandler = Handler(Looper.getMainLooper())
    private val playbackRunnable = object : Runnable {
        override fun run() {
            if (!isPlaying) return
            playbackIndex += playbackSpeed
            if (playbackIndex >= samples.size) {
                playbackIndex = samples.size - 1
                isPlaying = false
                onPlaybackFinished?.invoke()
                invalidate()
                return
            }
            invalidate()
            playbackHandler.postDelayed(this, PLAYBACK_INTERVAL_MS)
        }
    }

    var onPlaybackFinished: (() -> Unit)? = null
    var onPlaybackProgress: ((index: Int, total: Int) -> Unit)? = null

    fun setSeries(list: List<Series>) {
        series = list
        invalidate()
    }

    fun setSamples(list: List<Map<String, Float>>) {
        stopPlayback()
        samples = list
        playbackIndex = -1
        invalidate()
    }

    fun startPlayback(speed: Int = 1) {
        if (samples.size < 2) return
        playbackSpeed = speed
        playbackIndex = 0
        isPlaying = true
        playbackHandler.removeCallbacks(playbackRunnable)
        playbackHandler.postDelayed(playbackRunnable, PLAYBACK_INTERVAL_MS)
        invalidate()
    }

    fun stopPlayback() {
        isPlaying = false
        playbackHandler.removeCallbacks(playbackRunnable)
    }

    fun pausePlayback() {
        isPlaying = false
        playbackHandler.removeCallbacks(playbackRunnable)
    }

    fun resumePlayback() {
        if (playbackIndex < 0 || playbackIndex >= samples.size - 1) return
        isPlaying = true
        playbackHandler.removeCallbacks(playbackRunnable)
        playbackHandler.postDelayed(playbackRunnable, PLAYBACK_INTERVAL_MS)
    }

    fun isPlaybackPlaying(): Boolean = isPlaying

    fun setPlaybackSpeed(speed: Int) {
        playbackSpeed = speed.coerceIn(1, 10)
    }

    fun seekPlayback(index: Int) {
        playbackIndex = index.coerceIn(0, samples.size - 1)
        invalidate()
    }

    override fun onDetachedFromWindow() {
        stopPlayback()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val padLeft = dp(10f)
        val padTop = dp(8f)
        val padRight = dp(10f)
        val plotW = width.toFloat() - padLeft - padRight
        if (plotW <= 0f) return
        val plotH = height.toFloat() - padTop - dp(2f)
        if (plotH <= 0f) return

        val multi = series.size > 1
        if (multi) {
            drawLanes(canvas, padLeft, padTop, plotW, plotH)
        } else {
            drawGrid(canvas, padLeft, padTop, plotW, plotH)
            drawSeriesLines(canvas, padLeft, padTop, plotW, plotH, padTop, plotH)
        }
        if (playbackIndex >= 0 && playbackIndex < samples.size) {
            drawPlaybackCursor(canvas, padLeft, padTop, plotW, plotH, multi)
        }
    }

    /** 多序列：每序列一軌，各自依樣本自動縮放，軌道左上顯示名稱／目前值，右上顯示範圍 */
    private fun drawLanes(canvas: Canvas, padLeft: Float, padTop: Float, plotW: Float, plotH: Float) {
        val n = series.size
        if (n == 0) return
        val gap = dp(4f)
        val laneH = ((plotH - gap * (n - 1)) / n).coerceAtLeast(1f)
        val textOffset = dp(12f)
        val idxSample = if (playbackIndex >= 0 && playbackIndex < samples.size) playbackIndex else samples.lastIndex

        series.forEachIndexed { idx, s ->
            val top = padTop + idx * (laneH + gap)
            val bottom = top + laneH
            canvas.drawLine(padLeft, bottom, padLeft + plotW, bottom, gridPaint)

            val vals = samples.mapNotNull { it[s.label] }
            val latest = if (idxSample >= 0) samples.getOrNull(idxSample)?.get(s.label) else null

            legendPaint.color = s.color
            val valueText = latest?.let { fmt(it) } ?: "—"
            val avgText = vals.takeIf { it.size >= 2 }?.let { " AVG ${fmt(it.average().toFloat())}" } ?: ""
            canvas.drawText("${s.label} $valueText$avgText", padLeft + dp(2f), top + textOffset, legendPaint)

            if (vals.size >= 2) {
                val rangeText = "${fmt(vals.max())}/${fmt(vals.min())}"
                val tw = legendPaint.measureText(rangeText)
                canvas.drawText(rangeText, padLeft + plotW - tw - dp(2f), top + textOffset, legendPaint)

                val drawUpTo = if (playbackIndex >= 0) (playbackIndex + 1).coerceAtMost(samples.size) else samples.size
                if (drawUpTo >= 2 && samples.size >= 2) {
                    val (lo, hi) = ChartScale.autoRange(vals, s.maxValue)
                    linePaint.color = s.color
                    reusablePath.reset()
                    var started = false
                    val curveTop = top + dp(2f)
                    val curveH = (bottom - curveTop).coerceAtLeast(1f)
                    for (i in 0 until drawUpTo) {
                        val v = samples[i][s.label] ?: continue
                        val x = padLeft + plotW * i / (samples.size - 1)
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
        }
    }

    private fun drawGrid(canvas: Canvas, padLeft: Float, padTop: Float, plotW: Float, plotH: Float) {
        val lines = 4
        for (i in 0..lines) {
            val y = padTop + plotH * i / lines
            canvas.drawLine(padLeft, y, padLeft + plotW, y, gridPaint)
        }
    }

    private fun drawSeriesLines(
        canvas: Canvas,
        padLeft: Float,
        padTop: Float,
        plotW: Float,
        plotH: Float,
        curveTop: Float,
        curveH: Float,
    ) {
        val n = samples.size
        if (n < 2) return
        val drawUpTo = if (playbackIndex >= 0) (playbackIndex + 1).coerceAtMost(n) else n
        if (drawUpTo < 2) return
        for (s in series) {
            val visible = samples.take(drawUpTo).mapNotNull { it[s.label] }
            if (visible.size < 2) continue
            val (lo, hi) = ChartScale.autoRange(visible, s.maxValue)
            linePaint.color = s.color
            reusablePath.reset()
            var started = false
            for (i in 0 until drawUpTo) {
                val v = samples[i][s.label] ?: continue
                val x = padLeft + plotW * i / (n - 1)
                val ratio = ChartScale.ratio(v, lo, hi)
                val y = curveTop + curveH * (1f - ratio)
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

    private fun drawPlaybackCursor(
        canvas: Canvas,
        padLeft: Float,
        padTop: Float,
        plotW: Float,
        plotH: Float,
        multi: Boolean,
    ) {
        val n = samples.size
        if (n < 2 || playbackIndex < 0 || playbackIndex >= n) return
        val x = padLeft + plotW * playbackIndex / (n - 1)
        canvas.drawLine(x, padTop, x, padTop + plotH, cursorPaint)
        if (!multi) {
            val visible = samples.take(playbackIndex + 1)
            for (s in series) {
                val v = samples[playbackIndex][s.label] ?: continue
                val pts = visible.mapNotNull { it[s.label] }
                if (pts.size < 2) continue
                val (lo, hi) = ChartScale.autoRange(pts, s.maxValue)
                val y = padTop + plotH * (1f - ChartScale.ratio(v, lo, hi))
                dotPaint.color = s.color
                canvas.drawCircle(x, y, dp(5f), dotPaint)
            }
        }
        onPlaybackProgress?.invoke(playbackIndex, n)
    }

    private fun fmt(value: Float): String =
        if (value == value.toInt().toFloat()) value.toInt().toString() else String.format(Locale.US, "%.1f", value)

    private fun dp(value: Float): Float = value * density

    companion object {
        private const val PLAYBACK_INTERVAL_MS = 100L
    }
}
