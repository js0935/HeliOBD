/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.heli.obd.BaseActivity
import com.heli.obd.MainActivity
import com.heli.obd.R
import com.heli.obd.analytics.AnalyticsEngine
import com.heli.obd.analytics.ReportEngine
import com.heli.obd.trip.TripRecorder
import com.heli.obd.vehicles.VehicleStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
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
    private var vehicles: List<VehicleStore.Vehicle> = emptyList()
    private var vehicleIndex: Int = 0 // 0 = 全部車輛
    private var lastFiltered: List<TripRecorder.TripSummary> = emptyList()
    private var rangeDays: Int = 0
    private var customRange: Boolean = false
    private var customFromMs: Long? = null
    private var customToMs: Long? = null
    private var metric: ChartMetric = ChartMetric.DISTANCE

    private lateinit var summaryText: TextView
    private lateinit var chart: BarChartView
    private lateinit var emptyText: TextView

    private lateinit var rangeButtons: Map<Int, Button>
    private lateinit var customRangeBtn: Button
    private lateinit var metricDistanceBtn: Button
    private lateinit var metricFuelBtn: Button
    private lateinit var vehicleBtn: Button
    private lateinit var exportBtn: Button
    private lateinit var reportBtn: Button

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
        customRangeBtn = findViewById(R.id.btn_range_custom)
        vehicleBtn = findViewById(R.id.btn_vehicle_filter)
        exportBtn = findViewById(R.id.btn_export)
        reportBtn = findViewById(R.id.btn_export_report)

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }

        rangeButtons.forEach { (days, btn) ->
            btn.setOnClickListener {
                customRange = false
                rangeDays = days
                render()
            }
        }
        customRangeBtn.setOnClickListener { pickCustomRange() }
        metricDistanceBtn.setOnClickListener {
            metric = ChartMetric.DISTANCE
            render()
        }
        metricFuelBtn.setOnClickListener {
            metric = ChartMetric.FUEL
            render()
        }
        vehicleBtn.setOnClickListener { cycleVehicle() }
        exportBtn.setOnClickListener { exportCsv() }
        reportBtn.setOnClickListener { exportReport() }

        loadTrips()
    }

    private fun loadTrips() {
        lifecycleScope.launch {
            val (trips, vehicleList) = withContext(Dispatchers.IO) {
                recorder.loadTrips() to VehicleStore(this@AnalyticsDashboardActivity).load()
            }
            allTrips = trips
            vehicles = vehicleList
            if (vehicleIndex > vehicles.size) vehicleIndex = 0
            render()
        }
    }

    private fun pickCustomRange() {
        val now = Calendar.getInstance()
        DatePickerDialog(
            this,
            { _, y1, m1, d1 ->
                val start = Calendar.getInstance().apply {
                    set(y1, m1, d1, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                DatePickerDialog(
                    this,
                    { _, y2, m2, d2 ->
                        val end = Calendar.getInstance().apply {
                            set(y2, m2, d2, 23, 59, 59)
                            set(Calendar.MILLISECOND, 999)
                        }.timeInMillis
                        customFromMs = minOf(start, end)
                        customToMs = maxOf(start, end)
                        customRange = true
                        render()
                    },
                    y1, m1, d1,
                ).show()
            },
            now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH),
        ).show()
    }

    private fun cycleVehicle() {
        if (vehicles.isEmpty()) {
            Toast.makeText(this, R.string.analytics_vehicle_none, Toast.LENGTH_SHORT).show()
            return
        }
        vehicleIndex = (vehicleIndex + 1) % (vehicles.size + 1)
        render()
    }

    private fun exportCsv() {
        val csv = AnalyticsEngine.exportCsv(lastFiltered)
        lifecycleScope.launch {
            val file = withContext(Dispatchers.IO) {
                val dir = File(filesDir, "export").apply { mkdirs() }
                File(dir, "analytics_${System.currentTimeMillis()}.csv").apply { writeText(csv) }
            }
            val uri = FileProvider.getUriForFile(
                this@AnalyticsDashboardActivity,
                "${packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, getString(R.string.analytics_export_chooser)))
        }
    }

    private fun exportReport() {
        val html = ReportEngine.buildHtml(
            trips = lastFiltered,
            title = getString(R.string.analytics_report_title),
            generatedAtMs = System.currentTimeMillis(),
        )
        lifecycleScope.launch {
            val file = withContext(Dispatchers.IO) {
                val dir = File(filesDir, "export").apply { mkdirs() }
                File(dir, "report_${System.currentTimeMillis()}.html").apply { writeText(html) }
            }
            val uri = FileProvider.getUriForFile(
                this@AnalyticsDashboardActivity,
                "${packageName}.fileprovider",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/html"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, getString(R.string.analytics_report_chooser)))
        }
    }

    private fun render() {
        val now = System.currentTimeMillis()
        val selectedVehicle = vehicles.getOrNull(vehicleIndex - 1)
        val filtered = AnalyticsEngine.filter(
            trips = allTrips,
            rangeDays = if (customRange) 0 else rangeDays,
            nowMs = now,
            vehicleId = selectedVehicle?.id,
            fromMs = if (customRange) customFromMs else null,
            toMs = if (customRange) customToMs else null,
        )
        lastFiltered = filtered
        val kpi = AnalyticsEngine.kpi(filtered)

        vehicleBtn.text = if (selectedVehicle == null) {
            getString(R.string.analytics_vehicle_all)
        } else {
            getString(R.string.analytics_vehicle_item, selectedVehicle.name)
        }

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

        highlight(rangeButtons, if (customRange) -1 else rangeDays)
        highlightCustom()
        highlightMetric()
    }

    private fun highlightCustom() {
        customRangeBtn.background = ContextCompat.getDrawable(
            this, if (customRange) R.drawable.bg_button else R.drawable.bg_card
        )
        customRangeBtn.setTextColor(
            ContextCompat.getColor(this, if (customRange) R.color.primary else R.color.text_primary)
        )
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
