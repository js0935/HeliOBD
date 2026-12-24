/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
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
 * 多趟行程比較：選擇 A / B 兩趟行程，並列主要指標與差值，
 * 並以疊圖顯示正規化速度曲線。
 */
class TripCompareActivity : BaseActivity() {

    private val recorder by lazy {
        TripRecorder(this, MainActivity.ObdManagerHolder.obd(this))
    }

    private var trips: List<TripRecorder.TripSummary> = emptyList()
    private var indexA = 0
    private var indexB = 1

    private lateinit var btnA: Button
    private lateinit var btnB: Button
    private lateinit var chart: OverlayChartView
    private lateinit var table: LinearLayout
    private lateinit var emptyText: TextView

    private val labelFormat = SimpleDateFormat("MM/dd HH:mm", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_trip_compare)

        btnA = findViewById(R.id.btn_trip_a)
        btnB = findViewById(R.id.btn_trip_b)
        chart = findViewById(R.id.trip_compare_chart)
        table = findViewById(R.id.trip_compare_table)
        emptyText = findViewById(R.id.trip_compare_empty)

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }
        btnA.setOnClickListener { cycle(0) }
        btnB.setOnClickListener { cycle(1) }

        lifecycleScope.launch {
            trips = withContext(Dispatchers.IO) { recorder.loadTrips() }
            if (trips.size >= 2) {
                indexA = 0
                indexB = 1
            }
            render()
        }
    }

    private fun cycle(which: Int) {
        if (trips.size < 2) {
            Toast.makeText(this, R.string.trip_compare_need_two, Toast.LENGTH_SHORT).show()
            return
        }
        if (which == 0) {
            indexA = (indexA + 1) % trips.size
            if (indexA == indexB) indexA = (indexA + 1) % trips.size
        } else {
            indexB = (indexB + 1) % trips.size
            if (indexB == indexA) indexB = (indexB + 1) % trips.size
        }
        render()
    }

    private fun tripLabel(t: TripRecorder.TripSummary): String =
        "${labelFormat.format(Date(t.startTime))} · ${String.format(Locale.US, "%.1f", t.distanceKm)} km"

    private fun render() {
        table.removeAllViews()
        if (trips.size < 2) {
            emptyText.visibility = View.VISIBLE
            chart.visibility = View.GONE
            btnA.text = getString(R.string.trip_compare_a_short)
            btnB.text = getString(R.string.trip_compare_b_short)
            return
        }
        emptyText.visibility = View.GONE
        chart.visibility = View.VISIBLE

        val a = trips[indexA]
        val b = trips[indexB]
        btnA.text = getString(R.string.trip_compare_a, tripLabel(a))
        btnB.text = getString(R.string.trip_compare_b, tripLabel(b))

        addHeaderRow()
        AnalyticsEngine.compare(a, b).forEach { diff ->
            addMetricRow(
                label = getString(labelRes(diff.key)),
                aText = formatMetric(diff.key, diff.a),
                bText = formatMetric(diff.key, diff.b),
                diffText = formatDiff(diff.key, diff.diff),
            )
        }

        lifecycleScope.launch {
            val (sa, sb) = withContext(Dispatchers.IO) {
                recorder.loadSamples(a.id) to recorder.loadSamples(b.id)
            }
            chart.setSeries(
                AnalyticsEngine.overlaySpeed(sa),
                AnalyticsEngine.overlaySpeed(sb),
                "A",
                "B",
            )
        }
    }

    private fun addHeaderRow() {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(6), 0, dp(6))
        }
        row.addView(cell(getString(R.string.trip_compare_metric), 1f, R.color.text_secondary, true))
        row.addView(cell(getString(R.string.trip_compare_a_short), 1f, R.color.primary, true))
        row.addView(cell(getString(R.string.trip_compare_b_short), 1f, R.color.accent, true))
        row.addView(cell(getString(R.string.trip_compare_diff), 1f, R.color.text_secondary, true))
        table.addView(row)
    }

    private fun addMetricRow(label: String, aText: String, bText: String, diffText: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, dp(8))
        }
        row.addView(cell(label, 1f, R.color.text_primary, false))
        row.addView(cell(aText, 1f, R.color.text_primary, false))
        row.addView(cell(bText, 1f, R.color.text_primary, false))
        row.addView(cell(diffText, 1f, R.color.text_secondary, false))
        table.addView(row)
    }

    private fun cell(text: String, weight: Float, colorRes: Int, bold: Boolean): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 13f
            gravity = Gravity.END
            setTextColor(getColor(colorRes))
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight)
        }

    private fun labelRes(key: String): Int = when (key) {
        "distanceKm" -> R.string.trip_distance
        "durationSec" -> R.string.trip_duration
        "avgSpeedKmh" -> R.string.trip_avg_speed
        "maxSpeed" -> R.string.trip_max_speed
        "avgRpm" -> R.string.trip_avg_rpm
        "maxRpm" -> R.string.trip_max_rpm
        "avgCoolant" -> R.string.trip_avg_coolant
        "fuelL" -> R.string.trip_fuel_total
        "fuelL100Km" -> R.string.trip_fuel_per_100
        "idleTimeSec" -> R.string.trip_idle_time
        else -> R.string.common_dash
    }

    private fun formatMetric(key: String, value: Double): String = when (key) {
        "durationSec", "idleTimeSec" -> AnalyticsEngine.formatDuration(value.toInt())
        "distanceKm", "avgSpeedKmh" -> String.format(Locale.US, "%.1f", value)
        "maxSpeed", "avgRpm", "maxRpm", "avgCoolant" -> String.format(Locale.US, "%.0f", value)
        "fuelL", "fuelL100Km" -> String.format(Locale.US, "%.2f", value)
        else -> String.format(Locale.US, "%.1f", value)
    }

    private fun formatDiff(key: String, diff: Double): String {
        val sign = if (diff > 0) "+" else ""
        return if (key == "durationSec" || key == "idleTimeSec") {
            val absSec = kotlin.math.abs(diff).toInt()
            "$sign${AnalyticsEngine.formatDuration(absSec)}"
        } else {
            "$sign${formatMetric(key, diff)}"
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
