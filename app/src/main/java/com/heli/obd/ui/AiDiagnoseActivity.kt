/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.heli.obd.BaseActivity
import com.heli.obd.MainActivity
import com.heli.obd.R
import com.heli.obd.diag.DiagnosisEngine
import com.heli.obd.llm.LlmCache
import com.heli.obd.llm.LlmClient
import com.heli.obd.llm.LlmStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * AI 診斷：勾選症狀 + 故障碼，由離線規則引擎輸出診斷建議。
 */
class AiDiagnoseActivity : BaseActivity() {

    private val obd get() = MainActivity.ObdManagerHolder.obd(this)

    private lateinit var symptomGrid: GridLayout
    private lateinit var dtcInput: EditText
    private lateinit var dtcListText: TextView
    private lateinit var resultContainer: LinearLayout
    private lateinit var readDtcBtn: Button
    private lateinit var llmBtn: Button

    private val selectedSymptoms = mutableSetOf<Int>()
    private val dtcCodes = mutableListOf<String>()
    private val symptomChips = mutableMapOf<Int, TextView>()
    private val llmHistory = mutableListOf<LlmClient.Message>()
    private var followUpRow: LinearLayout? = null
    private var speechRecognizer: SpeechRecognizer? = null

    private val voicePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceInput()
        else Toast.makeText(this, R.string.ai_diag_voice_permission, Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ai_diagnose)

        symptomGrid = findViewById(R.id.symptom_grid)
        dtcInput = findViewById(R.id.dtc_input)
        dtcListText = findViewById(R.id.dtc_list)
        resultContainer = findViewById(R.id.result_container)

        findViewById<View>(R.id.btn_back).setOnClickListener { finish() }
        readDtcBtn = findViewById(R.id.btn_read_dtc)
        readDtcBtn.setOnClickListener { readDtcFromObd() }
        findViewById<Button>(R.id.btn_add_dtc).setOnClickListener { addManualDtc() }
        findViewById<Button>(R.id.btn_diagnose).setOnClickListener { runDiagnosis() }
        llmBtn = findViewById(R.id.btn_llm_diagnose)
        llmBtn.setOnClickListener { runLlmDiagnosis() }
        findViewById<Button>(R.id.btn_voice_input).setOnClickListener { onVoiceInputClick() }

        buildSymptomChips()
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        super.onDestroy()
    }

    private fun buildSymptomChips() {
        DiagnosisEngine.SYMPTOMS.forEach { symptom ->
            val chip = TextView(this)
            chip.text = getString(symptom.labelRes)
            chip.textSize = 14f
            chip.gravity = Gravity.CENTER
            chip.setPadding(dp(8), dp(10), dp(8), dp(10))
            chip.isClickable = true
            chip.isFocusable = true
            chip.setBackgroundResource(R.drawable.bg_card)
            chip.setTextColor(getColor(R.color.text_primary))

            val lp = GridLayout.LayoutParams()
            lp.width = 0
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            lp.rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            lp.setMargins(dp(3), dp(3), dp(3), dp(3))
            chip.layoutParams = lp

            chip.setOnClickListener {
                if (selectedSymptoms.contains(symptom.id)) {
                    selectedSymptoms.remove(symptom.id)
                } else {
                    selectedSymptoms.add(symptom.id)
                }
                renderSymptomChips()
            }
            symptomChips[symptom.id] = chip
            symptomGrid.addView(chip)
        }
    }

    /** 依 selectedSymptoms 重繪症狀 chip 選取狀態 */
    private fun renderSymptomChips() {
        symptomChips.forEach { (id, chip) ->
            val selected = id in selectedSymptoms
            chip.setBackgroundResource(if (selected) R.drawable.bg_button_accent else R.drawable.bg_card)
            chip.setTextColor(if (selected) Color.WHITE else getColor(R.color.text_primary))
        }
    }

    // ===== 語音輸入 =====

    private fun onVoiceInputClick() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            voicePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            startVoiceInput()
        }
    }

    private fun startVoiceInput() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, R.string.ai_diag_voice_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        speechRecognizer?.destroy()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onError(error: Int) {
                Toast.makeText(this@AiDiagnoseActivity, R.string.ai_diag_voice_no_match, Toast.LENGTH_SHORT).show()
            }

            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                applyVoiceText(text)
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.ai_diag_voice_prompt))
        }
        recognizer.startListening(intent)
    }

    private fun applyVoiceText(text: String) {
        val parsed = VoiceSymptomParser.parse(text)
        if (parsed.symptomIds.isEmpty() && parsed.dtcCodes.isEmpty()) {
            Toast.makeText(this, R.string.ai_diag_voice_no_match, Toast.LENGTH_SHORT).show()
            return
        }
        selectedSymptoms.addAll(parsed.symptomIds)
        parsed.dtcCodes.forEach { if (it !in dtcCodes) dtcCodes.add(it) }
        renderSymptomChips()
        renderDtcList()
        Toast.makeText(
            this,
            getString(R.string.ai_diag_voice_applied, parsed.symptomIds.size, parsed.dtcCodes.size),
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun readDtcFromObd() {
        if (!obd.isConnected()) {
            Toast.makeText(this, R.string.obd_disconnected, Toast.LENGTH_LONG).show()
            return
        }
        val busy = BusyUi.mark(readDtcBtn, getString(R.string.busy_reading))
        lifecycleScope.launch {
            try {
                val codes = withContext(Dispatchers.IO) { obd.readDtc() }
                if (codes.isEmpty()) {
                    Toast.makeText(this@AiDiagnoseActivity, R.string.ai_diag_no_dtc, Toast.LENGTH_LONG).show()
                    return@launch
                }
                codes.forEach {
                    if (it !in dtcCodes) dtcCodes.add(it)
                }
                renderDtcList()
            } finally {
                busy.done()
            }
        }
    }

    private fun addManualDtc() {
        val text = dtcInput.text.toString().trim().uppercase()
        if (text.isEmpty()) return
        // 接受單個或多個以逗號/空白分隔的 DTC
        text.split(Regex("[,\\s]+")).filter { it.isNotBlank() }.forEach {
            if (it !in dtcCodes) dtcCodes.add(it)
        }
        dtcInput.text.clear()
        renderDtcList()
    }

    private fun renderDtcList() {
        dtcListText.text = if (dtcCodes.isEmpty()) {
            getString(R.string.ai_diag_dtc_hint)
        } else {
            getString(R.string.ai_diag_selected_dtc) + "：" + dtcCodes.joinToString("、")
        }
    }

    private fun runDiagnosis() {
        if (selectedSymptoms.isEmpty() && dtcCodes.isEmpty()) {
            Toast.makeText(this, R.string.ai_diag_empty, Toast.LENGTH_LONG).show()
            return
        }
        resultContainer.removeAllViews()
        val results = DiagnosisEngine.diagnose(selectedSymptoms, dtcCodes)
        if (results.isEmpty()) {
            val empty = TextView(this)
            empty.text = getString(R.string.ai_diag_no_result)
            empty.textSize = 15f
            empty.setTextColor(getColor(R.color.success))
            empty.setPadding(0, dp(10), 0, 0)
            resultContainer.addView(empty)
            return
        }
        results.forEach { addResultCard(it.rule, it.rule.severity, it.confidence) }
    }

    private fun runLlmDiagnosis() {
        if (selectedSymptoms.isEmpty() && dtcCodes.isEmpty()) {
            Toast.makeText(this, R.string.ai_diag_empty, Toast.LENGTH_LONG).show()
            return
        }
        if (!LlmStore.isConfigured(this)) {
            showApiKeyDialog()
            return
        }
        val config = LlmStore.load(this)
        val symptomNames = DiagnosisEngine.SYMPTOMS
            .filter { it.id in selectedSymptoms }
            .map { getString(it.labelRes) }
        val codes = dtcCodes.toList()

        resultContainer.removeAllViews()
        val loading = TextView(this)
        loading.text = getString(R.string.llm_analyzing)
        loading.textSize = 15f
        loading.setTextColor(getColor(R.color.text_secondary))
        loading.setPadding(0, dp(10), 0, 0)
        resultContainer.addView(loading)

        val busy = BusyUi.mark(llmBtn, getString(R.string.busy_analyzing))
        lifecycleScope.launch {
            try {
                val (answer, fromCache, prompt) = withContext(Dispatchers.IO) {
                    val key = LlmCache.cacheKey(codes, symptomNames)
                    val cached = LlmCache.get(this@AiDiagnoseActivity, key)
                    if (cached != null) {
                        Triple(cached, true, LlmClient.buildDiagnosisPrompt(codes, symptomNames, null))
                    } else {
                        val liveSummary = if (obd.isConnected()) {
                            obd.requestLiveData()?.let { data ->
                                "RPM=${data.rpm} 車速=${data.speed} 水溫=${data.coolant} 電壓=${data.voltage}"
                            }
                        } else null
                        val userPrompt = LlmClient.buildDiagnosisPrompt(codes, symptomNames, liveSummary)
                        val reply = LlmClient.chatStream(
                            config = config,
                            systemPrompt = LLM_SYSTEM_PROMPT,
                            userPrompt = userPrompt,
                            onDelta = { delta ->
                                runOnUiThread { loading.append(delta) }
                            },
                        )
                        LlmCache.put(this@AiDiagnoseActivity, key, reply)
                        Triple(reply, false, userPrompt)
                    }
                }
                llmHistory.clear()
                llmHistory.add(LlmClient.Message("system", LLM_SYSTEM_PROMPT))
                llmHistory.add(LlmClient.Message("user", prompt))
                llmHistory.add(LlmClient.Message("assistant", answer))
                resultContainer.removeAllViews()
                renderMergedResults(answer, fromCache)
            } catch (e: Exception) {
                resultContainer.removeAllViews()
                renderOfflineResults()
                showLlmError(e.message ?: "unknown")
            } finally {
                busy.done()
            }
        }
    }

    /** 離線規則引擎結果（與 LLM 結果合併顯示） */
    private fun renderOfflineResults() {
        val results = DiagnosisEngine.diagnose(selectedSymptoms, dtcCodes)
        results.forEach { addResultCard(it.rule, it.rule.severity, it.confidence) }
    }

    /** 合併顯示：離線規則卡片 + LLM 解讀卡片 + 追問列 */
    private fun renderMergedResults(answer: String, fromCache: Boolean) {
        renderOfflineResults()
        addLlmResultCard(answer, fromCache)
        addFollowUpRow()
    }

    /** 追問輸入列（僅保留一個，固定在結果區最下方） */
    private fun addFollowUpRow() {
        followUpRow?.let { old ->
            (old.parent as? ViewGroup)?.removeView(old)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        val input = EditText(this).apply {
            hint = getString(R.string.llm_followup_hint)
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            setBackgroundResource(R.drawable.bg_input)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setTextColor(getColor(R.color.text_primary))
            setHintTextColor(getColor(R.color.text_secondary))
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val send = Button(this).apply {
            text = getString(R.string.llm_followup_send)
            textSize = 13f
            setTextColor(getColor(R.color.primary))
            setBackgroundResource(R.drawable.bg_button)
            minWidth = 0
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { marginStart = dp(8) }
        }
        send.setOnClickListener {
            val q = input.text.toString().trim()
            if (q.isEmpty()) return@setOnClickListener
            input.text.clear()
            sendFollowUp(q)
        }
        row.addView(input)
        row.addView(send)
        followUpRow = row
        resultContainer.addView(row)
    }

    private fun sendFollowUp(question: String) {
        if (llmHistory.isEmpty()) return
        if (!LlmStore.isConfigured(this)) {
            showApiKeyDialog()
            return
        }
        val config = LlmStore.load(this)
        llmHistory.add(LlmClient.Message("user", question))
        val loading = TextView(this).apply {
            text = getString(R.string.llm_analyzing)
            textSize = 15f
            setTextColor(getColor(R.color.text_secondary))
            setPadding(0, dp(10), 0, 0)
        }
        resultContainer.addView(loading)
        lifecycleScope.launch {
            try {
                val reply = withContext(Dispatchers.IO) {
                    LlmClient.chatWithHistory(config, llmHistory.toList())
                }
                llmHistory.add(LlmClient.Message("assistant", reply))
                resultContainer.removeView(loading)
                addLlmResultCard(reply, false)
                addFollowUpRow()
            } catch (e: Exception) {
                resultContainer.removeView(loading)
                showLlmError(e.message ?: "unknown")
            }
        }
    }

    private fun showLlmError(message: String) {
        val err = TextView(this)
        val authFailed = message.contains("HTTP 401") || message.contains("HTTP 403")
        err.text = if (authFailed) {
            getString(
                R.string.llm_analyze_failed_auth,
                message,
                getString(R.string.llm_auth_failed_hint),
            )
        } else {
            getString(R.string.llm_analyze_failed, message)
        }
        err.textSize = 14f
        err.setTextColor(getColor(R.color.danger))
        err.setPadding(0, dp(10), 0, 0)
        resultContainer.addView(err)
    }

    private fun showApiKeyDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), dp(8))
        }
        val keyInput = EditText(this).apply {
            hint = getString(R.string.llm_api_key_hint)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            transformationMethod =
                android.text.method.PasswordTransformationMethod.getInstance()
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundResource(R.drawable.bg_input)
            setText(LlmStore.load(this@AiDiagnoseActivity).apiKey)
        }
        val hint = TextView(this).apply {
            text = getString(R.string.llm_not_configured)
            textSize = 13f
            setTextColor(getColor(R.color.text_secondary))
            setPadding(0, dp(4), 0, dp(8))
        }
        layout.addView(hint)
        layout.addView(keyInput)

        AlertDialog.Builder(this)
            .setTitle(R.string.llm_api_key_label)
            .setView(layout)
            .setPositiveButton(R.string.common_ok) { _, _ ->
                val key = keyInput.text.toString().trim()
                if (key.isNotBlank()) {
                    val current = LlmStore.load(this)
                    LlmStore.save(this, current.copy(apiKey = key))
                    runLlmDiagnosis()
                } else {
                    Toast.makeText(this, R.string.llm_not_configured, Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun addLlmResultCard(answer: String, fromCache: Boolean = false) {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(14), dp(12), dp(14), dp(12))
        card.setBackgroundResource(R.drawable.bg_card)

        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        lp.topMargin = dp(8)
        card.layoutParams = lp

        val title = TextView(this)
        title.text = getString(
            if (fromCache) R.string.llm_analyze_btn_cached else R.string.llm_analyze_btn
        )
        title.textSize = 15f
        title.setTypeface(title.typeface, Typeface.BOLD)
        title.setTextColor(getColor(R.color.primary))
        card.addView(title)

        val body = TextView(this)
        body.text = answer
        body.textSize = 14f
        body.setTextColor(getColor(R.color.text_primary))
        body.setPadding(0, dp(8), 0, 0)
        card.addView(body)

        val btnRow = LinearLayout(this)
        btnRow.orientation = LinearLayout.HORIZONTAL
        btnRow.setPadding(0, dp(8), 0, 0)

        val shareBtn = TextView(this)
        shareBtn.text = getString(R.string.llm_share)
        shareBtn.textSize = 13f
        shareBtn.setTextColor(getColor(R.color.primary))
        shareBtn.setPadding(dp(12), dp(6), dp(12), dp(6))
        shareBtn.setBackgroundResource(R.drawable.bg_button)
        shareBtn.setOnClickListener {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(
                    Intent.EXTRA_TEXT,
                    getString(R.string.llm_share_header) + "\n\n" + answer,
                )
            }
            startActivity(Intent.createChooser(intent, getString(R.string.llm_share_title)))
        }
        btnRow.addView(shareBtn)

        val copyBtn = TextView(this)
        copyBtn.text = getString(R.string.llm_copy)
        copyBtn.textSize = 13f
        copyBtn.setTextColor(getColor(R.color.primary))
        copyBtn.setPadding(dp(12), dp(6), dp(12), dp(6))
        copyBtn.setBackgroundResource(R.drawable.bg_button)
        val copyLp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        copyLp.marginStart = dp(8)
        copyBtn.layoutParams = copyLp
        copyBtn.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("ai_diagnosis", answer))
            Toast.makeText(this, R.string.llm_copied, Toast.LENGTH_SHORT).show()
        }
        btnRow.addView(copyBtn)

        card.addView(btnRow)
        resultContainer.addView(card)
    }

    private fun addResultCard(
        rule: DiagnosisEngine.Rule,
        severity: DiagnosisEngine.Severity,
        confidence: Float,
    ) {
        val card = LinearLayout(this)
        card.orientation = LinearLayout.VERTICAL
        card.setPadding(dp(14), dp(12), dp(14), dp(12))
        card.setBackgroundResource(R.drawable.bg_card)

        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        lp.topMargin = dp(8)
        card.layoutParams = lp

        val titleRow = LinearLayout(this)
        titleRow.orientation = LinearLayout.HORIZONTAL
        titleRow.gravity = Gravity.CENTER_VERTICAL

        val title = TextView(this)
        title.text = getString(rule.titleRes)
        title.textSize = 16f
        title.setTypeface(title.typeface, Typeface.BOLD)
        title.setTextColor(
            when (severity) {
                DiagnosisEngine.Severity.CRITICAL -> getColor(R.color.danger)
                DiagnosisEngine.Severity.WARNING -> getColor(R.color.lock)
                DiagnosisEngine.Severity.NORMAL -> getColor(R.color.success)
            }
        )
        titleRow.addView(
            title,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )

        val confidenceText = TextView(this)
        confidenceText.text = getString(R.string.ai_diag_confidence, (confidence * 100).toInt())
        confidenceText.textSize = 13f
        confidenceText.setTextColor(getColor(R.color.text_secondary))
        titleRow.addView(confidenceText)

        card.addView(titleRow)

        val advice = TextView(this)
        advice.text = getString(rule.adviceRes)
        advice.textSize = 14f
        advice.setTextColor(getColor(R.color.text_secondary))
        advice.setPadding(0, dp(6), 0, 0)
        card.addView(advice)

        resultContainer.addView(card)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val LLM_SYSTEM_PROMPT =
            "你是專業汽車維修技師。請用繁體中文、以車主能理解的白話解釋以下故障碼與症狀：" +
            "每個故障碼說明 1) 它的含義 2) 可能原因 3) 建議檢查與維修方向 4) 緊急程度。請條列式輸出，不要使用 Markdown 表格。"
    }
}
