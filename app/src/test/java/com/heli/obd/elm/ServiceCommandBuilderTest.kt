package com.heli.obd.elm

import org.junit.Assert.assertEquals
import org.junit.Test

class ServiceCommandBuilderTest {

    @Test
    fun `routineControl start builds 31 01 id`() {
        assertEquals("3101FF00", ServiceCommandBuilder.routineControl(1, 0xFF00))
    }

    @Test
    fun `routineControl stop with option data`() {
        assertEquals("3102FF000001", ServiceCommandBuilder.routineControl(2, 0xFF00, "00 01"))
    }

    @Test
    fun `routineControl request results`() {
        assertEquals("31030123", ServiceCommandBuilder.routineControl(3, 0x0123))
    }

    @Test
    fun `mode08 builds 08 tid with optional data`() {
        assertEquals("0801", ServiceCommandBuilder.mode08(1))
        assertEquals("0802AABB", ServiceCommandBuilder.mode08(2, "AA BB"))
    }

    @Test
    fun `parseHex accepts 0x prefix and separators`() {
        assertEquals(listOf(0xFF, 0x00), ServiceCommandBuilder.parseHex("0xFF, 00"))
        assertEquals(listOf(0x0A, 0x0B), ServiceCommandBuilder.parseHex("0a-0b"))
        assertEquals(emptyList<Int>(), ServiceCommandBuilder.parseHex("   "))
    }

    @Test
    fun `parseHexInt parses multi-byte value`() {
        assertEquals(0xFF00, ServiceCommandBuilder.parseHexInt("FF00"))
        assertEquals(0x01, ServiceCommandBuilder.parseHexInt("01"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `odd length hex throws`() {
        ServiceCommandBuilder.parseHex("F")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `non hex characters throw`() {
        ServiceCommandBuilder.parseHex("ZZ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `routine id out of range throws`() {
        ServiceCommandBuilder.routineControl(1, 0x10000)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `routine type out of range throws`() {
        ServiceCommandBuilder.routineControl(4, 0x0001)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `tid out of range throws`() {
        ServiceCommandBuilder.mode08(0x100)
    }
}
