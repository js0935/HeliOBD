/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

import android.os.Bundle
import android.view.View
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
 * 致動器測試：送出 OBD Mode 08（雙向控制）。
 *
 * 標準化的只有 EVAP 洩漏測試（TID 0x01 啟動、0x02 停止）；其他 TID 由車廠定義，
 * 因此提供自訂 TID／資料輸入，並在送出前二次確認（可能讓車輛執行實際動作）。
 * 模擬模式（Demo）會回傳模擬正向回應，可安全試用操作流程。
 */
class ActuatorTestActivity : BaseActivity() {

    private val obd get() = MainActivity.ObdManagerHolder.obd(this)

    private lateinit var tidInput: EditText
    private lateinit var dataInput: EditText
    private lateinit var output: TextView
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_actuator_test)

        tidInput = findViewById(R.id.act_tid_input)
        dataInput = findViewById(R.id.act_data_input)
        output = findViewById(R.id.act_output)

        findViewById<TextView>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<View>(R.id.btn_act_evap_start).setOnClickListener { sendTid(0x01) }
        findViewById<View>(R.id.btn_act_evap_stop).setOnClickListener { sendTid(0x02) }
        findViewById<View>(R.id.btn_act_run).setOnClickListener {
            val tid = try {
                ServiceCommandBuilder.parseHexInt(tidInput.text.toString())
            } catch (e: IllegalArgumentException) {
                toast(e.message)
                return@setOnClickListener
            }
            sendTid(tid)
        }
    }

    private fun sendTid(tid: Int) {
        if (busy) return
        val cmd = try {
            ServiceCommandBuilder.mode08(tid, dataInput.text.toString())
        } catch (e: IllegalArgumentException) {
            toast(e.message)
            return
        }
        AlertDialog.Builder(this, R.style.Theme_HeliOBD_Dialog)
            .setTitle(R.string.act_confirm_title)
            .setMessage(getString(R.string.act_confirm_msg, cmd))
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
