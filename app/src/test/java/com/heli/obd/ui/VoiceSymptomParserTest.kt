package com.heli.obd.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceSymptomParserTest {

    @Test
    fun `空字串回傳空結果`() {
        val r = VoiceSymptomParser.parse("")
        assertTrue(r.symptomIds.isEmpty())
        assertTrue(r.dtcCodes.isEmpty())
    }

    @Test
    fun `辨識中文症狀關鍵字`() {
        val r = VoiceSymptomParser.parse("車子怠速會抖動而且水溫很高")
        assertTrue(2 in r.symptomIds)
        assertTrue(6 in r.symptomIds)
        assertTrue(7 in r.symptomIds)
        assertTrue(r.dtcCodes.isEmpty())
    }

    @Test
    fun `辨識故障碼並轉大寫`() {
        val r = VoiceSymptomParser.parse("故障燈亮了 p0300 跟 P0171")
        assertTrue(10 in r.symptomIds)
        assertEquals(listOf("P0300", "P0171"), r.dtcCodes)
    }

    @Test
    fun `同時辨識症狀與故障碼`() {
        val r = VoiceSymptomParser.parse("起步沒力 P0113")
        assertTrue(1 in r.symptomIds)
        assertTrue(3 in r.symptomIds)
        assertEquals(listOf("P0113"), r.dtcCodes)
    }

    @Test
    fun `重複故障碼只保留一次`() {
        val r = VoiceSymptomParser.parse("P0300 P0300 p0300")
        assertEquals(listOf("P0300"), r.dtcCodes)
    }

    @Test
    fun `英文關鍵字不分大小寫`() {
        val r = VoiceSymptomParser.parse("CHECK engine light")
        assertTrue(10 in r.symptomIds)
    }

    @Test
    fun `無關文字不產生結果`() {
        val r = VoiceSymptomParser.parse("今天天氣很好")
        assertTrue(r.symptomIds.isEmpty())
        assertTrue(r.dtcCodes.isEmpty())
    }
}
