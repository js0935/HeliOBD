/*
 * 軟體屬名：禾秝軟體開發團隊
 * 代碼：洪俊士
 * 版本：1.0.0
 */
package com.heli.obd.llm

import com.heli.obd.R
import com.heli.obd.core.Res

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * OpenAI 相容 Chat Completions 客戶端。
 *
 * 預設使用 NVIDIA NIM 端點（integrate.api.nvidia.com/v1），支援 100+ 模型。
 * 相容任何 OpenAI 相容 API（官方、Azure、Groq、Ollama、自架 vLLM 等）。
 * 純 JVM 邏輯（無 Android 依賴），可在 JVM 上單元測試。
 */
object LlmClient {

    data class Config(
        val baseUrl: String,
        val apiKey: String,
        val model: String,
    )

    class LlmException(message: String) : Exception(message)

    /** 對話訊息（多輪追問用） */
    data class Message(val role: String, val content: String)

    /** 組裝 Chat Completions 請求 body（純函數，便於測試） */
    internal fun buildChatBody(
        model: String,
        messages: List<Message>,
        stream: Boolean,
    ): JSONObject {
        val arr = JSONArray()
        messages.forEach { m -> arr.put(JSONObject().put("role", m.role).put("content", m.content)) }
        return JSONObject()
            .put("model", model)
            .put("messages", arr)
            .put("temperature", 0.3)
            .put("stream", stream)
    }

    /**
     * 送出 chat completion 請求並回傳 assistant 回覆文字。
     * 若模型回傳 `reasoning_content` 而 `content` 為空，自動 fallback。
     * @throws LlmException 網路失敗或 API 回傳錯誤
     */
    fun chat(
        config: Config,
        systemPrompt: String,
        userPrompt: String,
        timeoutMs: Int = 120_000,
    ): String {
        validateConfig(config)?.let { throw LlmException(it) }
        val url = URL(config.baseUrl.trimEnd('/') + "/chat/completions")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Authorization", "Bearer ${config.apiKey}")

            val body = buildChatBody(
                model = config.model,
                messages = listOf(
                    Message("system", systemPrompt),
                    Message("user", userPrompt),
                ),
                stream = false,
            )
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                .orEmpty()
            if (code !in 200..299) {
                throw LlmException("HTTP $code: ${raw.take(300)}")
            }
            return parseAssistantText(raw)
        } catch (e: LlmException) {
            throw e
        } catch (e: Exception) {
            throw LlmException(e.message ?: Res.str(R.string.llm_err_network))
        } finally {
            conn.disconnect()
        }
    }

    /**
     * 串流版 chat completion：逐段回呼 onDelta，最後回傳完整回覆。
     * 使用 OpenAI 相容 SSE（`data: {...}` 行，`[DONE]` 結束）。
     */
    fun chatStream(
        config: Config,
        systemPrompt: String,
        userPrompt: String,
        onDelta: (String) -> Unit,
        timeoutMs: Int = 120_000,
    ): String {
        validateConfig(config)?.let { throw LlmException(it) }
        val url = URL(config.baseUrl.trimEnd('/') + "/chat/completions")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "text/event-stream")
            conn.setRequestProperty("Authorization", "Bearer ${config.apiKey}")

            val body = JSONObject()
                .put("model", config.model)
                .put(
                    "messages", JSONArray()
                        .put(JSONObject().put("role", "system").put("content", systemPrompt))
                        .put(JSONObject().put("role", "user").put("content", userPrompt)),
                )
                .put("temperature", 0.3)
                .put("stream", true)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            if (code !in 200..299) {
                val raw = conn.errorStream?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }.orEmpty()
                throw LlmException("HTTP $code: ${raw.take(300)}")
            }
            val sb = StringBuilder()
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    val delta = parseSseChunk(line) ?: continue
                    sb.append(delta)
                    onDelta(delta)
                }
            }
            if (sb.isEmpty()) throw LlmException(Res.str(R.string.llm_err_empty_response))
            return sb.toString()
        } catch (e: LlmException) {
            throw e
        } catch (e: Exception) {
            throw LlmException(e.message ?: Res.str(R.string.llm_err_network))
        } finally {
            conn.disconnect()
        }
    }

    /**
     * 多輪對話：送出完整訊息歷史（system / user / assistant 交替），回傳 assistant 回覆。
     */
    fun chatWithHistory(
        config: Config,
        history: List<Message>,
        timeoutMs: Int = 120_000,
    ): String {
        validateConfig(config)?.let { throw LlmException(it) }
        if (history.isEmpty()) throw LlmException(Res.str(R.string.llm_err_empty_history))
        val url = URL(config.baseUrl.trimEnd('/') + "/chat/completions")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Authorization", "Bearer ${config.apiKey}")

            val body = buildChatBody(config.model, history, stream = false)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                .orEmpty()
            if (code !in 200..299) {
                throw LlmException("HTTP $code: ${raw.take(300)}")
            }
            return parseAssistantText(raw)
        } catch (e: LlmException) {
            throw e
        } catch (e: Exception) {
            throw LlmException(e.message ?: Res.str(R.string.llm_err_network))
        } finally {
            conn.disconnect()
        }
    }

    /**
     * 解析單行 SSE 資料並取出 delta 文字（純函數，便於測試）。
     * 非 `data:` 行、`[DONE]`、空內容或無法解析時回傳 null。
     */
    fun parseSseChunk(line: String): String? {
        val trimmed = line.trim()
        if (!trimmed.startsWith("data:")) return null
        val payload = trimmed.removePrefix("data:").trim()
        if (payload.isEmpty() || payload == "[DONE]") return null
        return runCatching {
            val json = JSONObject(payload)
            val choices = json.optJSONArray("choices") ?: return null
            if (choices.length() == 0) return null
            val delta = choices.optJSONObject(0)?.optJSONObject("delta") ?: return null
            val content = delta.optString("content", "")
            if (content.isNotEmpty()) return content
            val reasoning = delta.optString("reasoning_content", "")
                .ifBlank { delta.optString("reasoning", "") }
            reasoning.ifEmpty { null }
        }.getOrNull()
    }

    /** 驗證 API 設定；回傳錯誤訊息，設定有效時回傳 null（純函數，便於測試）。 */
    fun validateConfig(config: Config): String? {
        val base = config.baseUrl.trim()
        if (base.isEmpty()) return Res.str(R.string.llm_err_base_empty)
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            return Res.str(R.string.llm_err_base_scheme)
        }
        if (config.apiKey.isBlank()) return Res.str(R.string.llm_err_key_empty)
        if (config.model.isBlank()) return Res.str(R.string.llm_err_model_empty)
        return null
    }

    /**
     * 解析 Chat Completions 回應並取出 assistant 文字（純函數，便於測試）。
     * 若模型回傳 `reasoning_content` / `reasoning` 而 `content` 為空，自動 fallback。
     * @throws LlmException 回應格式錯誤或內容為空
     */
    fun parseAssistantText(raw: String): String {
        val json = try {
            JSONObject(raw)
        } catch (_: Exception) {
            throw LlmException(Res.str(R.string.llm_err_bad_json, raw.take(200)))
        }
        val choices = json.optJSONArray("choices")
            ?: throw LlmException(Res.str(R.string.llm_err_no_choices))
        if (choices.length() == 0) throw LlmException(Res.str(R.string.llm_err_empty_choices))
        val message = choices.optJSONObject(0)?.optJSONObject("message")
            ?: throw LlmException(Res.str(R.string.llm_err_no_message))
        // content 為空時嘗試 reasoning_content（NVIDIA NIM 推理模型）
        val content = message.optString("content", "").trim()
        if (content.isNotBlank()) return content
        val reasoning = message.optString("reasoning_content", "").trim()
            .ifBlank { message.optString("reasoning", "").trim() }
        if (reasoning.isNotBlank()) return reasoning
        throw LlmException(Res.str(R.string.llm_err_empty_response))
    }

    /**
     * 建構診斷提示詞（純函數，便於測試）：
     * 以繁體中文說明 DTC 的白話意義、可能原因與建議維修方向。
     */
    fun buildDiagnosisPrompt(
        dtcCodes: List<String>,
        symptomNames: List<String>,
        liveDataSummary: String?,
    ): String {
        val sb = StringBuilder()
        if (dtcCodes.isNotEmpty()) {
            sb.append(Res.str(R.string.llm_prompt_dtc)).append(dtcCodes.joinToString("、")).append('\n')
        }
        if (symptomNames.isNotEmpty()) {
            sb.append(Res.str(R.string.llm_prompt_symptoms)).append(symptomNames.joinToString("、")).append('\n')
        }
        liveDataSummary?.let { sb.append(Res.str(R.string.llm_prompt_live)).append(it).append('\n') }
        return sb.toString().trim()
    }
}
