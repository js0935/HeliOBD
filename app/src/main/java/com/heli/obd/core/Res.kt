/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.core

import android.content.Context
import androidx.annotation.StringRes
import com.heli.obd.R

/**
 * 純 JVM 層（PidEvaluator / LlmClient / ReportEngine / WebDavClient）使用的字串解析器。
 *
 * App 啟動時由 [com.heli.obd.App] 以 application context 初始化，實際字串來自 `strings.xml`（跟隨語系）；
 * 單元測試沒有 Android Context，會退回英文預設字串（[FALLBACK]）。
 */
object Res {

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun str(@StringRes id: Int, vararg args: Any?): String {
        val ctx = appContext ?: return fallback(id, args)
        return ctx.getString(id, *args)
    }

    @Suppress("SpreadOperator") // 單元測試 fallback 用，args 最多 2 個，複製成本可忽略
    private fun fallback(id: Int, args: Array<out Any?>): String {
        val template = FALLBACK[id] ?: return ""
        return runCatching { String.format(template, *args) }.getOrDefault(template)
    }

    private val FALLBACK: Map<Int, String> = mapOf(
        R.string.pid_err_unexpected_symbol to "Unexpected symbol",
        R.string.pid_err_div_zero to "Division by zero",
        R.string.pid_err_missing_rparen to "Missing closing parenthesis",
        R.string.pid_err_missing_lparen to "Function %1\$s is missing an opening parenthesis",
        R.string.pid_err_incomplete_args to "Function %1\$s has incomplete arguments",
        R.string.pid_err_arg_separator to "Function %1\$s has a bad argument separator",
        R.string.pid_err_unknown_function to "Unsupported function: %1\$s",
        R.string.pid_err_arg_count to "Function %1\$s needs %2\$d arguments",
        R.string.pid_err_unknown_ident to "Unsupported identifier: %1\$s",
        R.string.pid_err_missing_byte to "Missing byte",
        R.string.pid_err_single_eq to "A single = is not a valid operator",
        R.string.pid_err_bad_char to "Unrecognized character: %1\$s",
        R.string.llm_err_network to "Network connection failed",
        R.string.llm_err_empty_response to "Model returned an empty response",
        R.string.llm_err_empty_history to "Conversation history cannot be empty",
        R.string.llm_err_base_empty to "API endpoint cannot be empty",
        R.string.llm_err_base_scheme to "API endpoint must start with http:// or https://",
        R.string.llm_err_key_empty to "API key cannot be empty",
        R.string.llm_err_model_empty to "Model name cannot be empty",
        R.string.llm_err_bad_json to "Response is not valid JSON: %1\$s",
        R.string.llm_err_no_choices to "Response is missing the choices field",
        R.string.llm_err_empty_choices to "Response choices are empty",
        R.string.llm_err_no_message to "Response is missing the message field",
        R.string.llm_prompt_dtc to "DTCs: ",
        R.string.llm_prompt_symptoms to "Symptoms: ",
        R.string.llm_prompt_live to "Live data: ",
        R.string.report_kpi_trips to "Trips",
        R.string.report_kpi_distance to "Total distance (km)",
        R.string.report_kpi_duration to "Total time",
        R.string.report_kpi_fuel_econ to "Avg economy (L/100km)",
        R.string.report_kpi_avg_speed to "Avg speed (km/h)",
        R.string.report_kpi_max_speed to "Max speed (km/h)",
        R.string.report_kpi_fuel_total to "Total fuel (L)",
        R.string.report_kpi_idle to "Idle time",
        R.string.report_h2_monthly to "Monthly summary",
        R.string.report_h2_trips to "Trip details",
        R.string.report_th_month to "Month",
        R.string.report_th_trips to "Trips",
        R.string.report_th_distance to "Distance (km)",
        R.string.report_th_fuel to "Fuel (L)",
        R.string.report_th_economy to "Economy (L/100km)",
        R.string.report_th_date to "Date",
        R.string.report_th_duration to "Duration",
        R.string.report_th_max_speed to "Max speed (km/h)",
        R.string.webdav_not_configured to "WebDAV is not configured",
        R.string.webdav_upload_failed to "Upload failed",
    )
}
