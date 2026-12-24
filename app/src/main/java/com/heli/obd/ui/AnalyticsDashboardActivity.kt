/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.heli.obd.BaseActivity
import com.heli.obd.MainActivity
import com.heli.obd.R
import com.heli.obd.analytics.AnalyticsEngine
import com.heli.obd.trip.TripRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 數據分析儀表板：彙總行程資料的關鍵指標（KPI），提供時間範圍與圖表指標切換，
 * 並以長條圖顯示每日趨勢。資料來源為 TripRecorder 儲存的行程摘要。
 */
class AnalyticsDashboardActivity : BaseActivity() {

    private enum class ChartMetric { DISTANCE, FUEL }

    private val recorder by lazy {
        TripRecorder(this, MainActivity.ObdManagerHolder.obd(this))
    }

    private var allTrips: List<TripRecorder.TripSummary> = emptyList()
    private var rangeDays: Int = 0
    private var metric: ChartMetric = ChartMetric.DISTANCE

    private lateinit var summaryText: TextView
    private lateinit var chart: BarChartView
    private lateinit var emptyText: TextView

    private lateinit var rangeButtons: Map<Int, Button>
    private lateinit var metricDistanceBtn: Button
    private lateinit var metricFuelBtn: Button

    private val dayFormat = SimpleDateFormat("M/d", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_analytics)

        summaryText = findViewById(R.id.analytics_summary)
        chart = findViewById(R.id.analytics_chart)
        emptyText = findViewById(R.id.analytics_empty)

        rangeButtons = mapOf(
            0 to findViewById(R.id.btn_range_all),
            7 to findViewById(R.id.btn_range_7),
            30 to findViewById(R.id.btn_range_30),
            90 to findViewById(R.id.btn_range_90),
        )
        metricDistanceBtn = findViewById(R.id.btn_metric_distance)
        metricFuelBtn = findViewById(R.id.btn_metric_fuel)

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }

        rangeButtons.forEach { (days, btn) ->
            btn.setOnClickListener {
                rangeDays = days
                render()
            }
        }
        metricDistanceBtn.setOnClickListener {
            metric = ChartMetric.DISTANCE
            render()
        }
        metricFuelBtn.setOnClickListener {
            metric = ChartMetric.FUEL
            render()
        }

        loadTrips()
    }

    private fun loadTrips() {
        lifecycleScope.launch {
            allTrips = withContext(Dispatchers.IO) { recorder.loadTrips() }
            render()
        }
    }

    private fun render() {
        val now = System.currentTimeMillis()
        val filtered = AnalyticsEngine.filter(allTrips, rangeDays, now)
        val kpi = AnalyticsEngine.kpi(filtered)

        summaryText.text = resources.getQuantityString(
            R.plurals.analytics_summary, filtered.size, filtered.size
        )

        findViewById<TextView>(R.id.kpi_trips_value).text =
            String.format(Locale.US, "%d", kpi.tripCount)
        findViewById<TextView>(R.id.kpi_distance_value).text =
            String.format(Locale.US, "%.1f", kpi.totalDistanceKm)
        findViewById<TextView>(R.id.kpi_duration_value).text =
            AnalyticsEngine.formatDuration(kpi.totalDurationSec)
        findViewById<TextView>(R.id.kpi_fuel_value).text =
            String.format(Locale.US, "%.1f", kpi.avgFuelL100Km)
        findViewById<TextView>(R.id.kpi_speed_value).text =
            String.format(Locale.US, "%.1f", kpi.avgSpeedKmh)
        findViewById<TextView>(R.id.kpi_maxspeed_value).text =
            String.format(Locale.US, "%d", kpi.maxSpeed)
        findViewById<TextView>(R.id.kpi_idle_value).text =
            String.format(Locale.US, "%.0f%% · %s", kpi.idleRatio * 100.0,
                AnalyticsEngine.formatDuration(kpi.idleTimeSec))

        val buckets = AnalyticsEngine.dailyBuckets(filtered)
        if (buckets.isEmpty()) {
            chart.setData(emptyList(), emptyList())
            chart.visibility = View.GONE
            emptyText.visibility = View.VISIBLE
        } else {
            chart.visibility = View.VISIBLE
            emptyText.visibility = View.GONE
            val labels = buckets.map { dayFormat.format(Date(it.dayStartMs)) }
            val values = when (metric) {
                ChartMetric.DISTANCE -> buckets.map { it.distanceKm.toFloat() }
                ChartMetric.FUEL -> buckets.map { it.fuelL.toFloat() }
            }
            val unit = getString(
                if (metric == ChartMetric.DISTANCE) R.string.analytics_chart_unit_distance
                else R.string.analytics_chart_unit_fuel
            )
            chart.setData(labels, values, unit)
        }

        highlight(rangeButtons, rangeDays)
        highlightMetric()
    }

    private fun highlight(buttons: Map<Int, Button>, selected: Int) {
        buttons.forEach { (days, btn) ->
            val active = days == selected
            btn.background = ContextCompat.getDrawable(
                this,
                if (active) R.drawable.bg_button else R.drawable.bg_card
            )
            btn.setTextColor(
                ContextCompat.getColor(this, if (active) R.color.primary else R.color.text_primary)
            )
        }
    }

    private fun highlightMetric() {
        val distanceActive = metric == ChartMetric.DISTANCE
        metricDistanceBtn.background = ContextCompat.getDrawable(
            this, if (distanceActive) R.drawable.bg_button else R.drawable.bg_card
        )
        metricDistanceBtn.setTextColor(
            ContextCompat.getColor(this, if (distanceActive) R.color.primary else R.color.text_primary)
        )
        metricFuelBtn.background = ContextCompat.getDrawable(
            this, if (!distanceActive) R.drawable.bg_button else R.drawable.bg_card
        )
        metricFuelBtn.setTextColor(
            ContextCompat.getColor(this, if (!distanceActive) R.color.primary else R.color.text_primary)
        )
    }
}
