package com.heli.obd.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class LlmClientTest {

    private fun config(
        baseUrl: String = "https://integrate.api.nvidia.com/v1",
        apiKey: String = "nvapi-test",
        model: String = "nvidia/nemotron-3-ultra-550b-a55b",
    ) = LlmClient.Config(baseUrl, apiKey, model)

    // ===== validateConfig =====

    @Test
    fun `validateConfig 有效設定回傳 null`() {
        assertNull(LlmClient.validateConfig(config()))
        assertNull(LlmClient.validateConfig(config(baseUrl = "http://localhost:11434/v1")))
    }

    @Test
    fun `validateConfig 空白端點 金鑰 模型皆回傳錯誤`() {
        assertNotNull(LlmClient.validateConfig(config(baseUrl = "  ")))
        assertNotNull(LlmClient.validateConfig(config(apiKey = " ")))
        assertNotNull(LlmClient.validateConfig(config(model = "")))
    }

    @Test
    fun `validateConfig 端點缺少 http 或 https 回傳錯誤`() {
        assertNotNull(LlmClient.validateConfig(config(baseUrl = "integrate.api.nvidia.com/v1")))
        assertNotNull(LlmClient.validateConfig(config(baseUrl = "ftp://example.com/v1")))
    }

    // ===== parseAssistantText =====

    @Test
    fun `parseAssistantText 取出 content 並去除空白`() {
        val raw = """{"choices":[{"message":{"role":"assistant","content":"  檢查火星塞  "}}]}"""
        assertEquals("檢查火星塞", LlmClient.parseAssistantText(raw))
    }

    @Test
    fun `parseAssistantText content 為空時 fallback 到 reasoning_content`() {
        val raw = """{"choices":[{"message":{"content":"","reasoning_content":" 推理內容 "}}]}"""
        assertEquals("推理內容", LlmClient.parseAssistantText(raw))
    }

    @Test
    fun `parseAssistantText content 與 reasoning_content 皆空時 fallback 到 reasoning`() {
        val raw = """{"choices":[{"message":{"content":null,"reasoning_content":" ","reasoning":"備援內容"}}]}"""
        assertEquals("備援內容", LlmClient.parseAssistantText(raw))
    }

    @Test
    fun `parseAssistantText 內容全空時拋出 LlmException`() {
        val raw = """{"choices":[{"message":{"content":"","reasoning_content":"","reasoning":""}}]}"""
        val ex = assertThrows(LlmClient.LlmException::class.java) {
            LlmClient.parseAssistantText(raw)
        }
        assertEquals("Model returned an empty response", ex.message)
    }

    @Test
    fun `parseAssistantText 缺少 choices 或 choices 為空時拋出 LlmException`() {
        assertThrows(LlmClient.LlmException::class.java) {
            LlmClient.parseAssistantText("""{"id":"x"}""")
        }
        assertThrows(LlmClient.LlmException::class.java) {
            LlmClient.parseAssistantText("""{"choices":[]}""")
        }
    }

    @Test
    fun `parseAssistantText 缺少 message 時拋出 LlmException`() {
        assertThrows(LlmClient.LlmException::class.java) {
            LlmClient.parseAssistantText("""{"choices":[{}]}""")
        }
    }

    @Test
    fun `parseAssistantText 無效 JSON 時拋出 LlmException`() {
        val ex = assertThrows(LlmClient.LlmException::class.java) {
            LlmClient.parseAssistantText("<html>502 Bad Gateway</html>")
        }
        assertEquals(true, ex.message!!.startsWith("Response is not valid JSON"))
    }

    // ===== parseSseChunk（串流） =====

    @Test
    fun `parseSseChunk 取出 content delta`() {
        val line = """data: {"choices":[{"delta":{"content":"檢查火星塞"}}]}"""
        assertEquals("檢查火星塞", LlmClient.parseSseChunk(line))
    }

    @Test
    fun `parseSseChunk content 為空時取 reasoning_content`() {
        val line = """data: {"choices":[{"delta":{"content":"","reasoning_content":"推理"}}]}"""
        assertEquals("推理", LlmClient.parseSseChunk(line))
    }

    @Test
    fun `parseSseChunk 忽略 DONE 與非資料行`() {
        assertEquals(null, LlmClient.parseSseChunk("data: [DONE]"))
        assertEquals(null, LlmClient.parseSseChunk(""))
        assertEquals(null, LlmClient.parseSseChunk(": keep-alive"))
        assertEquals(null, LlmClient.parseSseChunk("event: message"))
        assertEquals(null, LlmClient.parseSseChunk("data: "))
    }

    @Test
    fun `parseSseChunk 無效 JSON 或缺少 delta 回傳 null`() {
        assertEquals(null, LlmClient.parseSseChunk("data: {not json"))
        assertEquals(null, LlmClient.parseSseChunk("""data: {"choices":[]}"""))
        assertEquals(null, LlmClient.parseSseChunk("""data: {"choices":[{}]}"""))
        assertEquals(null, LlmClient.parseSseChunk("""data: {"choices":[{"delta":{"content":""}}]}"""))
    }

    // ===== buildChatBody / chatWithHistory =====

    @Test
    fun `buildChatBody 產生角色與內容陣列與 stream 旗標`() {
        val body = LlmClient.buildChatBody(
            model = "m1",
            messages = listOf(
                LlmClient.Message("system", "sys"),
                LlmClient.Message("user", "q1"),
                LlmClient.Message("assistant", "a1"),
                LlmClient.Message("user", "q2"),
            ),
            stream = true,
        )
        assertEquals("m1", body.getString("model"))
        assertEquals(true, body.getBoolean("stream"))
        val messages = body.getJSONArray("messages")
        assertEquals(4, messages.length())
        assertEquals("system", messages.getJSONObject(0).getString("role"))
        assertEquals("sys", messages.getJSONObject(0).getString("content"))
        assertEquals("assistant", messages.getJSONObject(2).getString("role"))
        assertEquals("q2", messages.getJSONObject(3).getString("content"))
    }

    @Test
    fun `chatWithHistory 空歷史拋出 LlmException`() {
        val ex = assertThrows(LlmClient.LlmException::class.java) {
            LlmClient.chatWithHistory(config(), emptyList())
        }
        assertEquals("Conversation history cannot be empty", ex.message)
    }

    @Test
    fun `chatWithHistory 無效設定先拋出設定錯誤`() {
        val ex = assertThrows(LlmClient.LlmException::class.java) {
            LlmClient.chatWithHistory(config(apiKey = ""), emptyList())
        }
        assertEquals("API key cannot be empty", ex.message)
    }

    // ===== buildDiagnosisPrompt =====

    @Test
    fun `buildDiagnosisPrompt 組合故障碼 症狀與即時數據`() {
        val prompt = LlmClient.buildDiagnosisPrompt(
            dtcCodes = listOf("P0300", "P0171"),
            symptomNames = listOf("引擎抖動", "怠速不穩"),
            liveDataSummary = "RPM=800 車速=0 水溫=90 電壓=14.1",
        )
        assertEquals(
            "DTCs: P0300、P0171\n" +
                "Symptoms: 引擎抖動、怠速不穩\n" +
                "Live data: RPM=800 車速=0 水溫=90 電壓=14.1",
            prompt,
        )
    }

    @Test
    fun `buildDiagnosisPrompt 僅故障碼`() {
        assertEquals(
            "DTCs: P0300",
            LlmClient.buildDiagnosisPrompt(listOf("P0300"), emptyList(), null),
        )
    }

    @Test
    fun `buildDiagnosisPrompt 僅症狀`() {
        assertEquals(
            "Symptoms: 引擎抖動",
            LlmClient.buildDiagnosisPrompt(emptyList(), listOf("引擎抖動"), null),
        )
    }

    @Test
    fun `buildDiagnosisPrompt 全部為空回傳空字串`() {
        assertEquals("", LlmClient.buildDiagnosisPrompt(emptyList(), emptyList(), null))
    }
}
