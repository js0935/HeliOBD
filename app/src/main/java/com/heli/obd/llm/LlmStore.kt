/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.llm

import android.content.Context
import androidx.core.content.edit
import com.heli.obd.BuildConfig
import com.heli.obd.elm.ObdManager

/**
 * LLM API 設定（存於 obd_prefs SharedPreferences）。
 *
 * 預設 API 金鑰不再硬編碼於原始碼：由建置參數 `heliobd.llmApiKey`
 * （gradle -P 或 CI secret）注入 BuildConfig.LLM_API_KEY；
 * 使用者亦可於「設定 → AI 服務設定」自行填入並覆寫。
 */
object LlmStore {

    private const val KEY_BASE_URL = "llm_base_url"
    private const val KEY_API_KEY = "llm_api_key"
    private const val KEY_MODEL = "llm_model"

    const val DEFAULT_BASE_URL = "https://integrate.api.nvidia.com/v1"
    const val DEFAULT_MODEL = "z-ai/glm-5.3-flash"

    /** 模型服務預設範例（設定頁「快速填入」使用） */
    data class Preset(val label: String, val baseUrl: String, val model: String)

    val PRESETS = listOf(
        Preset("NVIDIA NIM · GLM-5.3-Flash", DEFAULT_BASE_URL, DEFAULT_MODEL),
        Preset("Ollama (LAN)", "http://192.168.1.100:11434/v1", "llama3.1"),
        Preset("LM Studio (LAN)", "http://192.168.1.100:1234/v1", "local-model"),
        Preset("Groq", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile"),
    )

    private fun prefs(context: Context): android.content.SharedPreferences =
        context.getSharedPreferences(ObdManager.PREFS, Context.MODE_PRIVATE)

    fun load(context: Context): LlmClient.Config = LlmClient.Config(
        baseUrl = prefs(context).getString(KEY_BASE_URL, DEFAULT_BASE_URL).orEmpty(),
        apiKey = prefs(context).getString(KEY_API_KEY, BuildConfig.LLM_API_KEY).orEmpty(),
        model = prefs(context).getString(KEY_MODEL, DEFAULT_MODEL).orEmpty(),
    )

    fun isConfigured(context: Context): Boolean = load(context).apiKey.isNotBlank()

    fun save(context: Context, config: LlmClient.Config) {
        prefs(context).edit {
            putString(KEY_BASE_URL, config.baseUrl.trim())
            putString(KEY_API_KEY, config.apiKey.trim())
            putString(KEY_MODEL, config.model.trim())
        }
    }
}
