/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.heli.obd.BaseActivity
import com.heli.obd.MainActivity
import com.heli.obd.R
import com.heli.obd.elm.UdsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * UDS 自訂 DID 面板：Mode 22 讀取、Mode 2E 寫入（寫入前需二次確認）。
 * 指令組裝與回應解析由純函數 UdsHelper 負責。
 */
class UdsActivity : BaseActivity() {

    private val obd get() = MainActivity.ObdManagerHolder.obd(this)

    private lateinit var didInput: EditText
    private lateinit var dataInput: EditText
    private lateinit var resultText: TextView
    private lateinit var logContainer: LinearLayout

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_uds)

        didInput = findViewById(R.id.uds_did_input)
        dataInput = findViewById(R.id.uds_data_input)
        resultText = findViewById(R.id.uds_result)
        logContainer = findViewById(R.id.uds_log_container)

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }
        findViewById<Button>(R.id.btn_uds_read).setOnClickListener { readDid() }
        findViewById<Button>(R.id.btn_uds_write).setOnClickListener { confirmWrite() }
    }

    private fun ensureConnected(): Boolean {
        if (!obd.isConnected()) {
            Toast.makeText(this, R.string.obd_disconnected, Toast.LENGTH_SHORT).show()
            return false
        }
        return true
    }

    private fun readDid() {
        if (!ensureConnected()) return
        val did = UdsHelper.normalizeHex(didInput.text.toString())
        val cmd = UdsHelper.buildRead(did)
        if (cmd == null) {
            Toast.makeText(this, R.string.uds_invalid, Toast.LENGTH_SHORT).show()
            return
        }
        runCommand(cmd) { raw ->
            val result = UdsHelper.parseReadResponse(raw.orEmpty(), did)
            showResult(result)
            addLog("22 $did", raw.orEmpty(), result.text, result.ok)
        }
    }

    private fun confirmWrite() {
        if (!ensureConnected()) return
        val did = UdsHelper.normalizeHex(didInput.text.toString())
        val data = UdsHelper.normalizeHex(dataInput.text.toString())
        val cmd = UdsHelper.buildWrite(did, data)
        if (cmd == null) {
            Toast.makeText(this, R.string.uds_invalid, Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this, R.style.Theme_HeliOBD_Dialog)
            .setTitle(R.string.uds_write_confirm_title)
            .setMessage(getString(R.string.uds_write_confirm_msg, cmd))
            .setPositiveButton(R.string.common_ok) { _, _ ->
                runCommand(cmd) { raw ->
                    val result = UdsHelper.parseWriteResponse(raw.orEmpty(), did)
                    showResult(result)
                    addLog("2E $did $data", raw.orEmpty(), result.text, result.ok)
                }
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun runCommand(cmd: String, onDone: (String?) -> Unit) {
        lifecycleScope.launch {
            val raw = withContext(Dispatchers.IO) { obd.sendRawCommand(cmd) }
            onDone(raw)
        }
    }

    private fun showResult(result: UdsHelper.Result) {
        resultText.text = getString(
            if (result.ok) R.string.uds_result_ok else R.string.uds_result_fail,
            result.text,
        )
        resultText.setTextColor(getColor(if (result.ok) R.color.success else R.color.danger))
    }

    private fun addLog(cmd: String, raw: String, result: String, ok: Boolean) {
        val tv = TextView(this).apply {
            text = getString(
                R.string.uds_log_line,
                timeFormat.format(Date()),
                cmd,
                raw.trim().ifEmpty { "—" },
                result,
            )
            textSize = 12.5f
            setTextColor(getColor(if (ok) R.color.text_secondary else R.color.danger))
            setPadding(0, dp(5), 0, dp(5))
        }
        logContainer.addView(tv, 0)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
