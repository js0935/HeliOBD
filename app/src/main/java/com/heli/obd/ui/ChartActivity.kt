/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatDialog
import androidx.appcompat.widget.AppCompatCheckBox
import com.heli.obd.BaseActivity
import com.heli.obd.MainActivity
import com.heli.obd.R
import com.heli.obd.pid.PidStore
import java.util.Locale
import kotlin.math.abs

/**
 * 歷史數據走勢圖：以 ObdManager 的歷史 ring buffer 繪製多 PID 折線（含自訂 PID），
 * 每系列各自自動縮放、依單位制換算，可勾選要繪製的訊號。
 */
class ChartActivity : BaseActivity() {

    private val obd get() = MainActivity.ObdManagerHolder.obd(this)

    private lateinit var chartView: DataChartView
    private val titleOf = mutableMapOf<String, String>()
    private val colorOf = mutableMapOf<String, Int>()
    private val unitOf = mutableMapOf<String, String>()
    private var selectedKeys = linkedSetOf<String>()

    private val handler = Handler(Looper.getMainLooper())
    private val refreshTick = object : Runnable {
        override fun run() {
            updateChart()
            handler.postDelayed(this, REFRESH_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chart)

        chartView = findViewById(R.id.chart_view)
        val unitSystem = UnitSystem.load(this)
        (MonitorTiles.builtin(this) + MonitorTiles.custom(PidStore(this).load())).forEach {
            titleOf[it.key] = it.title
            colorOf[it.key] = it.color
            unitOf[it.key] = it.unitOf(unitSystem)
        }
        selectedKeys = obd.historyKeys().take(MAX_SERIES).toCollection(linkedSetOf())

        findViewById<Button>(R.id.btn_chart_select).setOnClickListener { showSelectDialog() }
        handler.post(refreshTick)
    }

    override fun onDestroy() {
        handler.removeCallbacks(refreshTick)
        super.onDestroy()
    }

    private fun updateChart() {
        val unitSystem = UnitSystem.load(this)
        val available = obd.historyKeys()
        val series = selectedKeys.filter { it in available }.map { key ->
            DataChartView.Series(
                name = titleOf[key] ?: key,
                color = colorOf[key] ?: DataChartView.PALETTE[0],
                points = obd.historySeries(key).map { MonitorTiles.convert(key, unitSystem, it) },
            )
        }
        chartView.setSeries(series)
        chartView.contentDescription = if (series.isEmpty()) {
            getString(R.string.chart_content_desc_empty)
        } else {
            getString(R.string.chart_content_desc, series.joinToString("、") { it.name })
        }
    }

    /** 重新設計的訊號選擇對話框：圓角卡片、色點 + 名稱 + 目前數值 + 勾選框，日夜配色一致 */
    private fun showSelectDialog() {
        val available = obd.historyKeys().toList()
        if (available.isEmpty()) {
            Toast.makeText(this, R.string.chart_no_data, Toast.LENGTH_SHORT).show()
            return
        }
        val unitSystem = UnitSystem.load(this)
        val checked = BooleanArray(available.size) { available[it] in selectedKeys }

        val dialog = AppCompatDialog(this, R.style.Theme_HeliOBD_Dialog_Sheet)
        dialog.setContentView(R.layout.dialog_select_signals)
        val list = dialog.findViewById<LinearLayout>(R.id.signal_list)
        val hint = dialog.findViewById<TextView>(R.id.dialog_hint)
        val clearBtn = dialog.findViewById<Button>(R.id.btn_select_clear)
        val applyBtn = dialog.findViewById<Button>(R.id.btn_select_apply)

        fun refreshHint() {
            hint?.text = getString(R.string.chart_select_signals_hint, checked.count { it }, MAX_SERIES)
        }
        refreshHint()

        val boxes = mutableListOf<AppCompatCheckBox>()
        available.forEachIndexed { i, key ->
            val row = layoutInflater.inflate(R.layout.item_signal_option, list, false)
            val dot = row.findViewById<View>(R.id.signal_dot)
            val nameView = row.findViewById<TextView>(R.id.signal_name)
            val valueView = row.findViewById<TextView>(R.id.signal_value)
            val box = row.findViewById<AppCompatCheckBox>(R.id.signal_check)

            val color = colorOf[key] ?: DataChartView.PALETTE[i % DataChartView.PALETTE.size]
            dot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
            }
            nameView.text = titleOf[key] ?: key
            val latest = obd.historySeries(key).lastOrNull()
            valueView.text = if (latest != null) {
                getString(
                    R.string.chart_signal_current,
                    formatValue(MonitorTiles.convert(key, unitSystem, latest)),
                    unitOf[key].orEmpty(),
                )
            } else {
                getString(R.string.chart_signal_no_value)
            }
            box.isChecked = checked[i]
            boxes.add(box)
            row.setOnClickListener { box.toggle() }
            box.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked && checked.count { it } >= MAX_SERIES) {
                    box.isChecked = false
                    Toast.makeText(
                        this,
                        resources.getQuantityString(R.plurals.chart_select_limit, MAX_SERIES, MAX_SERIES),
                        Toast.LENGTH_SHORT,
                    ).show()
                    return@setOnCheckedChangeListener
                }
                checked[i] = isChecked
                refreshHint()
            }
            list?.addView(row)
        }

        clearBtn?.setOnClickListener {
            boxes.forEach { it.isChecked = false }
            checked.fill(false)
            refreshHint()
        }
        applyBtn?.setOnClickListener {
            selectedKeys = available.indices
                .filter { checked[it] }
                .map { available[it] }
                .take(MAX_SERIES)
                .toCollection(linkedSetOf())
            updateChart()
            dialog.dismiss()
        }

        dialog.show()

        // 清單過長時限制高度並可捲動，避免對話框超出螢幕
        list?.post {
            val scroll = dialog.findViewById<ScrollView>(R.id.signal_scroll) ?: return@post
            val maxH = (resources.displayMetrics.heightPixels * 0.52f).toInt()
            if (list.height > maxH) {
                scroll.layoutParams = scroll.layoutParams.apply { height = maxH }
                scroll.requestLayout()
            }
        }
    }

    private fun formatValue(v: Float): String =
        if (abs(v) >= 100f || v == v.toInt().toFloat()) {
            String.format(Locale.US, "%.0f", v)
        } else {
            String.format(Locale.US, "%.1f", v)
        }

    companion object {
        private const val REFRESH_MS = 1000L
        private const val MAX_SERIES = 6
    }
}
