/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

import android.os.Bundle
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.heli.obd.BaseActivity
import com.heli.obd.MainActivity
import com.heli.obd.R
import com.heli.obd.elm.ServiceCommandBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 服務重置：送出 UDS RoutineControl（服務 0x31）Start / Stop / RequestResults。
 *
 * 常式 ID 依車廠與車型而異（例如部分車廠用於機油壽命歸零、DPF 再生、節氣門學習），
 * 因此不內建任何未經驗證的常式，一律由使用者輸入並在送出前二次確認。
 * 模擬模式（Demo）會回傳模擬正向回應，可安全試用操作流程。
 */
class ServiceResetActivity : BaseActivity() {

    private val obd get() = MainActivity.ObdManagerHolder.obd(this)

    private lateinit var routineInput: EditText
    private lateinit var optionInput: EditText
    private lateinit var output: TextView
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_service_reset)

        routineInput = findViewById(R.id.svc_routine_input)
        optionInput = findViewById(R.id.svc_option_input)
        output = findViewById(R.id.svc_output)

        findViewById<TextView>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<android.view.View>(R.id.btn_svc_start).setOnClickListener {
            runRoutine(ServiceCommandBuilder.ROUTINE_START, R.string.svc_start)
        }
        findViewById<android.view.View>(R.id.btn_svc_stop).setOnClickListener {
            runRoutine(ServiceCommandBuilder.ROUTINE_STOP, R.string.svc_stop)
        }
        findViewById<android.view.View>(R.id.btn_svc_results).setOnClickListener {
            runRoutine(ServiceCommandBuilder.ROUTINE_RESULTS, R.string.svc_results)
        }
    }

    private fun runRoutine(type: Int, labelRes: Int) {
        if (busy) return
        val cmd = try {
            ServiceCommandBuilder.routineControl(
                type,
                ServiceCommandBuilder.parseHexInt(routineInput.text.toString()),
                optionInput.text.toString(),
            )
        } catch (e: IllegalArgumentException) {
            toast(e.message)
            return
        }
        AlertDialog.Builder(this, R.style.Theme_HeliOBD_Dialog)
            .setTitle(R.string.svc_confirm_title)
            .setMessage(getString(R.string.svc_confirm_msg, getString(labelRes), cmd))
            .setPositiveButton(R.string.common_ok) { _, _ -> send(cmd) }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun send(cmd: String) {
        if (!obd.isConnected() && !obd.isDemoMode()) {
            toast(getString(R.string.svc_not_connected))
            return
        }
        busy = true
        appendLine(getString(R.string.svc_sent, cmd))
        lifecycleScope.launch {
            val resp = withContext(Dispatchers.IO) { obd.sendRawCommand(cmd) }
            busy = false
            appendLine(
                if (resp.isNullOrBlank()) getString(R.string.svc_no_response)
                else getString(R.string.svc_response, resp.replace('\n', '|')),
            )
        }
    }

    private fun appendLine(text: String) {
        output.append(if (output.text.isNullOrEmpty()) text else "\n$text")
    }

    private fun toast(msg: String?) {
        if (!msg.isNullOrBlank()) Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
