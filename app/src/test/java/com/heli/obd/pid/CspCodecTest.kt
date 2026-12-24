package com.heli.obd.pid

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CspCodecTest {

    @Test
    fun `export 與 parse round-trip 保留所有欄位`() {
        val pids = listOf(
            CspCodec.CspPid("Boost", "01", "0B", "A*2", 0.0, 300.0, "kPa"),
            CspCodec.CspPid("Custom,Name", "22", "F190", "A*10+B", null, null, "unit"),
        )
        val text = CspCodec.export(pids)
        assertTrue(text.startsWith(CspCodec.HEADER))
        val parsed = CspCodec.parse(text)
        assertEquals(pids, parsed)
    }

    @Test
    fun `parse 略過註解與空白行`() {
        val text = """
            # HeliOBD Custom Sensor Profile (.csp)
            # name,mode,pid,equation,min,max,unit

            Boost,01,0B,A*2,0,300,kPa
            # 這行是註解
        """.trimIndent()
        val parsed = CspCodec.parse(text)
        assertEquals(1, parsed.size)
        assertEquals("Boost", parsed[0].name)
    }

    @Test
    fun `parse 略過欄位不足或必填欄位為空的列`() {
        val text = listOf(
            "TooFew,01,0B",
            ",01,0B,A*2,0,100,kPa",
            "Name,,0B,A*2,0,100,kPa",
            "Name,01,,A*2,0,100,kPa",
            "Name,01,0B,,0,100,kPa",
            "Valid,01,0B,A*2,0,100,kPa",
        ).joinToString("\n")
        val parsed = CspCodec.parse(text)
        assertEquals(1, parsed.size)
        assertEquals("Valid", parsed[0].name)
    }

    @Test
    fun `parse min 與 max 可為空`() {
        val parsed = CspCodec.parse("X,01,0B,A*2,,,kPa")
        assertEquals(1, parsed.size)
        assertEquals(null, parsed[0].min)
        assertEquals(null, parsed[0].max)
    }

    @Test
    fun `parse 支援引號包裹含逗號的欄位`() {
        val parsed = CspCodec.parse("\"A, B\",01,0B,\"A*2,5\",0,10,kPa")
        assertEquals(1, parsed.size)
        assertEquals("A, B", parsed[0].name)
        assertEquals("A*2,5", parsed[0].equation)
    }

    @Test
    fun `parse 支援雙引號跳脫`() {
        val parsed = CspCodec.parse("\"say \"\"hi\"\"\",01,0B,A*2,0,10,kPa")
        assertEquals(1, parsed.size)
        assertEquals("say \"hi\"", parsed[0].name)
    }

    @Test
    fun `export 整數 min max 不帶小數點`() {
        val text = CspCodec.export(listOf(CspCodec.CspPid("X", "01", "0B", "A", 0.0, 300.0, "kPa")))
        assertTrue(text.contains("X,01,0B,A,0,300,kPa"))
    }

    @Test
    fun `parse 空字串回傳空清單`() {
        assertTrue(CspCodec.parse("").isEmpty())
    }
}
