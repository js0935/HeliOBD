/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.heli.obd.BaseActivity
import com.heli.obd.R
import com.heli.obd.trip.FuelLogStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 加油紀錄與油耗趨勢：記錄每次加油（里程表、油量、單價、是否加滿），
 * 以滿油箱區間計算實測 L/100km 並以長條圖顯示趨勢。
 */
class FuelLogActivity : BaseActivity() {

    private lateinit var store: FuelLogStore
    private lateinit var summaryText: TextView
    private lateinit var chart: BarChartView
    private lateinit var emptyText: TextView
    private lateinit var listContainer: LinearLayout
    private lateinit var odoField: EditText
    private lateinit var litersField: EditText
    private lateinit var priceField: EditText
    private lateinit var fullCheck: CheckBox

    private val dateFormat = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_fuel_log)

        store = FuelLogStore(this)
        summaryText = findViewById(R.id.fuel_log_summary)
        chart = findViewById(R.id.fuel_log_chart)
        emptyText = findViewById(R.id.fuel_log_empty)
        listContainer = findViewById(R.id.fuel_log_list)
        odoField = findViewById(R.id.fuel_log_odo)
        litersField = findViewById(R.id.fuel_log_liters)
        priceField = findViewById(R.id.fuel_log_price)
        fullCheck = findViewById(R.id.fuel_log_full)

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<Button>(R.id.btn_fuel_log_add).setOnClickListener { addRecord() }

        render()
    }

    private fun addRecord() {
        val odo = odoField.text.toString().trim().toIntOrNull()
        val liters = litersField.text.toString().trim().toFloatOrNull()
        val price = priceField.text.toString().trim().toFloatOrNull() ?: 0f
        if (odo == null || odo <= 0 || liters == null || liters <= 0f) {
            Toast.makeText(this, R.string.fuel_log_invalid, Toast.LENGTH_SHORT).show()
            return
        }
        val now = System.currentTimeMillis()
        store.add(
            FuelLogStore.FuelRecord(
                id = now,
                timestampMs = now,
                odoKm = odo,
                liters = liters,
                pricePerL = price,
                isFullTank = fullCheck.isChecked,
            )
        )
        odoField.text.clear()
        litersField.text.clear()
        priceField.text.clear()
        render()
    }

    private fun render() {
        val records = store.load()
        val summary = FuelLogStore.compute(records)
        val avg = summary.averageL100
        summaryText.text = if (avg == null) {
            getString(R.string.fuel_log_summary_none)
        } else {
            val totalLiters = records.sumOf { it.liters.toDouble() }
            resources.getQuantityString(
                R.plurals.fuel_log_summary,
                records.size,
                String.format(Locale.US, "%.1f", avg),
                records.size,
                String.format(Locale.US, "%.1f", totalLiters),
            )
        }

        val series = summary.series
        if (series.isEmpty()) {
            chart.setData(emptyList(), emptyList())
        } else {
            val labels = series.map { dateFormat.format(Date(it.timestampMs)) }
            val values = series.map { it.l100.toFloat() }
            chart.setData(labels, values, getString(R.string.fuel_log_chart_unit))
        }
        emptyText.visibility = if (records.isEmpty()) View.VISIBLE else View.GONE

        listContainer.removeAllViews()
        records.sortedByDescending { it.timestampMs }.take(20).forEach { r ->
            val row = TextView(this).apply {
                text = getString(
                    R.string.fuel_log_row,
                    dateFormat.format(Date(r.timestampMs)),
                    r.odoKm,
                    String.format(Locale.US, "%.1f", r.liters),
                    String.format(Locale.US, "%.1f", r.pricePerL),
                )
                textSize = 13f
                setTextColor(getColor(R.color.text_primary))
                setPadding(0, dp(6), 0, dp(6))
            }
            listContainer.addView(row)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
