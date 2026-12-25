package com.heli.obd.elm

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UdsHelperTest {

    private lateinit var originalLocale: Locale

    @Before
    fun pinChineseLocale() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.TRADITIONAL_CHINESE)
    }

    @After
    fun restoreLocale() {
        Locale.setDefault(originalLocale)
    }

    @Test
    fun `英文語系 NRC 與訊息改英文`() {
        Locale.setDefault(Locale.ENGLISH)
        assertTrue(UdsHelper.nrcDescription("11").startsWith("Service not supported"))
        assertTrue(UdsHelper.parseReadResponse("", "F190").text == "No response")
        assertTrue(UdsHelper.parseWriteResponse("6EF190", "F190").text == "Write OK")
    }

    @Test
    fun `normalizeHex 去除空白與非 hex 並轉大寫`() {
        assertEquals("F190", UdsHelper.normalizeHex("f1 90"))
        assertEquals("0102", UdsHelper.normalizeHex("01, 02"))
        assertEquals("", UdsHelper.normalizeHex("ZZ"))
    }

    @Test
    fun `buildRead 建立 22 指令並驗證 DID 長度`() {
        assertEquals("22F190", UdsHelper.buildRead("F190"))
        assertEquals("22F190", UdsHelper.buildRead("f1 90"))
        assertNull(UdsHelper.buildRead("F19"))
        assertNull(UdsHelper.buildRead("F1900"))
        assertNull(UdsHelper.buildRead(""))
    }

    @Test
    fun `buildWrite 建立 2E 指令並驗證資料長度`() {
        assertEquals("2EF1900102", UdsHelper.buildWrite("F190", "0102"))
        assertEquals("2EF190AA", UdsHelper.buildWrite("f190", "aa"))
        assertNull(UdsHelper.buildWrite("F190", ""))
        assertNull(UdsHelper.buildWrite("F190", "012"))
        assertNull(UdsHelper.buildWrite("F19", "01"))
    }

    @Test
    fun `parseReadResponse 解析正向回應與資料`() {
        val r = UdsHelper.parseReadResponse("62 F1 90 41 42 43", "F190")
        assertTrue(r.ok)
        assertEquals("414243", r.text)
        assertEquals("414243", r.rawHex)
    }

    @Test
    fun `parseReadResponse 正向但無資料`() {
        val r = UdsHelper.parseReadResponse("62F190", "F190")
        assertTrue(r.ok)
        assertEquals("(無資料)", r.text)
    }

    @Test
    fun `parseReadResponse DID 不符視為失敗`() {
        val r = UdsHelper.parseReadResponse("62 F1 8A 41", "F190")
        assertFalse(r.ok)
        assertTrue(r.text.contains("DID 不符"))
    }

    @Test
    fun `parseReadResponse 負回應轉 NRC 說明`() {
        val r = UdsHelper.parseReadResponse("7F 22 31", "F190")
        assertFalse(r.ok)
        assertTrue(r.text.contains("負回應"))
        assertTrue(r.text.contains("請求超出範圍"))
    }

    @Test
    fun `parseReadResponse 空回應與非預期回應`() {
        assertFalse(UdsHelper.parseReadResponse("", "F190").ok)
        assertTrue(UdsHelper.parseReadResponse("", "F190").text == "無回應")
        val bad = UdsHelper.parseReadResponse("41 0C 1A F8", "F190")
        assertFalse(bad.ok)
        assertTrue(bad.text.contains("非預期回應"))
    }

    @Test
    fun `parseWriteResponse 正向回應`() {
        val r = UdsHelper.parseWriteResponse("6E F1 90", "F190")
        assertTrue(r.ok)
        assertEquals("寫入成功", r.text)
        assertEquals("6EF190", r.rawHex)
    }

    @Test
    fun `parseWriteResponse 負回應與 DID 不符`() {
        val neg = UdsHelper.parseWriteResponse("7F 2E 22", "F190")
        assertFalse(neg.ok)
        assertTrue(neg.text.contains("條件不滿足"))
        val mismatch = UdsHelper.parseWriteResponse("6E F1 8A", "F190")
        assertFalse(mismatch.ok)
        assertTrue(mismatch.text.contains("DID 不符"))
        assertFalse(UdsHelper.parseWriteResponse("", "F190").ok)
    }

    @Test
    fun `nrcDescription 常見 NRC 與未知值`() {
        assertTrue(UdsHelper.nrcDescription("31").contains("請求超出範圍"))
        assertTrue(UdsHelper.nrcDescription("78").contains("responsePending"))
        assertTrue(UdsHelper.nrcDescription("FF").contains("未知 NRC"))
        assertTrue(UdsHelper.nrcDescription("zz").contains("未知 NRC"))
    }
}
