package com.heli.obd.elm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdDecoderMode02Test {

    @Test
    fun `normalizeMode02Response 去除 Frame 位元組並改為 41 前綴`() {
        // 42 <PID=05> <Frame=00> <data=7B> -> 41 05 7B
        assertEquals("41 05 7B", ObdDecoder.normalizeMode02Response("42 05 00 7B"))
        // 多行
        assertEquals(
            "41 05 7B\n41 0C 1A F8",
            ObdDecoder.normalizeMode02Response("42 05 00 7B\r\n42 0C 00 1A F8"),
        )
    }

    @Test
    fun `normalizeMode02Response 保留 KWP 3-byte header`() {
        assertEquals("48 6B 10 41 05 7B", ObdDecoder.normalizeMode02Response("48 6B 10 42 05 00 7B"))
    }

    @Test
    fun `normalizeMode02Response 無 Frame 位元組的 3 byte 回應只改前綴`() {
        assertEquals("41 05 7B", ObdDecoder.normalizeMode02Response("42 05 7B"))
    }

    @Test
    fun `normalizeMode02Response 非 42 行原樣保留`() {
        val text = "41 0C 1A F8\n7F 22 31"
        assertEquals(text, ObdDecoder.normalizeMode02Response(text))
        assertEquals("", ObdDecoder.normalizeMode02Response(""))
    }

    @Test
    fun `normalizeMode02Response 結果可被既有解碼器解析`() {
        // 水溫：data 0x7B = 123 -> 123 - 40 = 83°C
        val coolantNorm = ObdDecoder.normalizeMode02Response("42 05 00 7B")
        assertEquals(83, ObdDecoder.coolantTemp(coolantNorm))

        // 轉速：data 0x1A 0xF8 = 6904 -> /4 = 1726 rpm
        val rpmNorm = ObdDecoder.normalizeMode02Response("42 0C 00 1A F8")
        assertEquals(1726, ObdDecoder.rpm(rpmNorm))

        // 車速：data 0x32 = 50 km/h
        val speedNorm = ObdDecoder.normalizeMode02Response("42 0D 00 32")
        assertEquals(50, ObdDecoder.speed(speedNorm))
    }

    @Test
    fun `normalizeMode02Response 觸發碼回應可被 freezeDtc 解析`() {
        // 42 02 00 03 00 -> 41 02 03 00 -> P0300
        val norm = ObdDecoder.normalizeMode02Response("42 02 00 03 00")
        assertTrue(norm.startsWith("41"))
        assertEquals("P0300", ObdDecoder.freezeDtc(norm))
    }
}
