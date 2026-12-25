/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.analytics

import com.heli.obd.R
import com.heli.obd.core.Res

import com.heli.obd.trip.TripRecorder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 行車報告產生器（純 JVM，可單元測試）。
 * 依行程資料產生自帶樣式的 HTML 報告：KPI 彙總、月度彙總表、行程明細表。
 */
object ReportEngine {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    fun buildHtml(
        trips: List<TripRecorder.TripSummary>,
        title: String,
        generatedAtMs: Long,
    ): String {
        val kpi = AnalyticsEngine.kpi(trips)
        val months = AnalyticsEngine.monthlyBuckets(trips)
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { timeZone = utc }
        val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utc }

        val sb = StringBuilder()
        sb.append("<!DOCTYPE html><html lang=\"zh-Hant\"><head><meta charset=\"utf-8\">")
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
        sb.append("<title>").append(escape(title)).append("</title>")
        sb.append("<style>")
        sb.append("body{font-family:sans-serif;background:#0f1419;color:#e8edf2;margin:0;padding:20px}")
        sb.append("h1{font-size:20px}h2{font-size:15px;color:#8a99a8;margin-top:24px}")
        sb.append(".kpi{display:flex;flex-wrap:wrap;gap:10px;margin-top:12px}")
        sb.append(".card{background:#1b2530;border:1px solid rgba(255,255,255,.1);border-radius:10px;padding:10px 14px;min-width:130px}")
        sb.append(".label{font-size:12px;color:#8a99a8}.value{font-size:20px;font-weight:700;color:#00b4d8;margin-top:4px}")
        sb.append("table{width:100%;border-collapse:collapse;margin-top:8px;font-size:13px}")
        sb.append("th,td{padding:6px 8px;border-bottom:1px solid rgba(255,255,255,.1);text-align:right}")
        sb.append("th:first-child,td:first-child{text-align:left}th{color:#8a99a8}")
        sb.append("</style></head><body>")

        sb.append("<h1>").append(escape(title)).append("</h1>")
        sb.append("<div style=\"font-size:12px;color:#8a99a8\">")
            .append(escape(dateFmt.format(Date(generatedAtMs)))).append(" UTC</div>")

        sb.append("<div class=\"kpi\">")
        kpiCard(sb, Res.str(R.string.report_kpi_trips), kpi.tripCount.toString())
        kpiCard(sb, Res.str(R.string.report_kpi_distance), fmt(kpi.totalDistanceKm, 1))
        kpiCard(sb, Res.str(R.string.report_kpi_duration), AnalyticsEngine.formatDuration(kpi.totalDurationSec))
        kpiCard(sb, Res.str(R.string.report_kpi_fuel_econ), fmt(kpi.avgFuelL100Km, 1))
        kpiCard(sb, Res.str(R.string.report_kpi_avg_speed), fmt(kpi.avgSpeedKmh, 1))
        kpiCard(sb, Res.str(R.string.report_kpi_max_speed), kpi.maxSpeed.toString())
        kpiCard(sb, Res.str(R.string.report_kpi_fuel_total), fmt(kpi.totalFuelL, 2))
        kpiCard(sb, Res.str(R.string.report_kpi_idle), AnalyticsEngine.formatDuration(kpi.idleTimeSec))
        sb.append("</div>")

        sb.append("<h2>").append(Res.str(R.string.report_h2_monthly)).append("</h2><table><tr><th>")
            .append(Res.str(R.string.report_th_month)).append("</th><th>")
            .append(Res.str(R.string.report_th_trips)).append("</th><th>")
            .append(Res.str(R.string.report_th_distance)).append("</th><th>")
            .append(Res.str(R.string.report_th_fuel)).append("</th><th>")
            .append(Res.str(R.string.report_th_economy)).append("</th></tr>")
        months.forEach { m ->
            sb.append("<tr><td>").append(escape(m.yearMonth)).append("</td>")
                .append("<td>").append(m.tripCount).append("</td>")
                .append("<td>").append(fmt(m.distanceKm, 1)).append("</td>")
                .append("<td>").append(fmt(m.fuelL, 2)).append("</td>")
                .append("<td>").append(fmt(m.avgFuelL100Km, 1)).append("</td></tr>")
        }
        sb.append("</table>")

        sb.append("<h2>").append(Res.str(R.string.report_h2_trips)).append("</h2><table><tr><th>")
            .append(Res.str(R.string.report_th_date)).append("</th><th>")
            .append(Res.str(R.string.report_th_distance)).append("</th><th>")
            .append(Res.str(R.string.report_th_duration)).append("</th><th>")
            .append(Res.str(R.string.report_th_max_speed)).append("</th><th>")
            .append(Res.str(R.string.report_th_economy)).append("</th><th>")
            .append(Res.str(R.string.report_th_fuel)).append("</th></tr>")
        trips.sortedByDescending { it.startTime }.forEach { t ->
            sb.append("<tr><td>").append(escape(dayFmt.format(Date(t.startTime)))).append("</td>")
                .append("<td>").append(fmt(t.distanceKm, 1)).append("</td>")
                .append("<td>").append(AnalyticsEngine.formatDuration(t.durationSec)).append("</td>")
                .append("<td>").append(t.maxSpeed).append("</td>")
                .append("<td>").append(fmt(AnalyticsEngine.fuelPer100(t), 1)).append("</td>")
                .append("<td>").append(fmt(t.totalFuelL, 2)).append("</td></tr>")
        }
        sb.append("</table></body></html>")
        return sb.toString()
    }

    private fun kpiCard(sb: StringBuilder, label: String, value: String) {
        sb.append("<div class=\"card\"><div class=\"label\">").append(escape(label))
            .append("</div><div class=\"value\">").append(escape(value)).append("</div></div>")
    }

    private fun fmt(value: Double, digits: Int): String =
        String.format(Locale.US, "%.${digits}f", value)

    fun escape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
