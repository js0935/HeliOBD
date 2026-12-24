package com.heli.obd.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LlmStoreTest {

    @Test
    fun `PRESETS 非空且欄位完整`() {
        assertTrue(LlmStore.PRESETS.isNotEmpty())
        LlmStore.PRESETS.forEach { preset ->
            assertTrue(preset.label.isNotBlank())
            assertTrue(preset.baseUrl.startsWith("http://") || preset.baseUrl.startsWith("https://"))
            assertTrue(preset.model.isNotBlank())
        }
    }

    @Test
    fun `第一個 PRESET 為預設 NVIDIA NIM`() {
        val first = LlmStore.PRESETS.first()
        assertEquals(LlmStore.DEFAULT_BASE_URL, first.baseUrl)
        assertEquals(LlmStore.DEFAULT_MODEL, first.model)
    }
}
