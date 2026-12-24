package com.heli.obd.scoring

import org.junit.Assert.assertEquals
import org.junit.Test

class DrivingScoreEngineTest {

    private fun engineWithSpeeds(
        speeds: List<Int>,
        rpms: List<Int> = List(speeds.size) { 3000 },
        stepMs: Long = 1000L,
    ): DrivingScoreEngine {
        val e = DrivingScoreEngine()
        speeds.forEachIndexed { i, speed ->
            e.addSample(i * stepMs, rpms.getOrElse(i) { 3000 }, speed)
        }
        return e
    }

    @Test
    fun `樣本不足 6 筆時分數為 0`() {
        val e = DrivingScoreEngine()
        repeat(5) { i -> e.addSample(i * 1000L, 3000, 60) }
        assertEquals(5, e.sampleCount())
        assertEquals(0, e.score())
    }

    @Test
    fun `rpm 與 speed 皆為 null 的樣本被忽略`() {
        val e = DrivingScoreEngine()
        e.addSample(0L, null, null)
        e.addSample(1000L, null, null)
        assertEquals(0, e.sampleCount())
    }

    @Test
    fun `平穩行駛滿分 100`() {
        val e = engineWithSpeeds(List(8) { 60 })
        assertEquals(0, e.hardAccelCount())
        assertEquals(0, e.hardBrakeCount())
        assertEquals(0f, e.highRpmRatio(), 1e-6f)
        assertEquals(0f, e.overspeedRatio(), 1e-6f)
        assertEquals(0f, e.idleRatio(), 1e-6f)
        assertEquals(100, e.score())
        assertEquals(DrivingScoreEngine.Grade.EXCELLENT, e.grade(e.score()))
    }

    @Test
    fun `高轉速比例扣 20 分`() {
        val e = engineWithSpeeds(List(6) { 60 }, rpms = List(6) { 7000 })
        assertEquals(1f, e.highRpmRatio(), 1e-6f)
        assertEquals(80, e.score())
    }

    @Test
    fun `超速比例扣 20 分`() {
        val e = engineWithSpeeds(List(6) { 120 })
        assertEquals(1f, e.overspeedRatio(), 1e-6f)
        assertEquals(80, e.score())
    }

    @Test
    fun `怠速比例扣 10 分`() {
        val e = engineWithSpeeds(List(6) { 0 })
        assertEquals(1f, e.idleRatio(), 1e-6f)
        assertEquals(0f, e.overspeedRatio(), 1e-6f)
        assertEquals(90, e.score())
    }

    @Test
    fun `急加速樣本計數與扣分`() {
        val e = engineWithSpeeds(listOf(0, 30, 60, 60, 60, 60))
        assertEquals(2, e.hardAccelCount())
        // 100 - 3*2 - 10*(1/6) = 92.33 -> 92
        assertEquals(92, e.score())
    }

    @Test
    fun `急煞樣本計數與扣分`() {
        val e = engineWithSpeeds(listOf(60, 60, 30, 0, 0, 0))
        assertEquals(3, e.hardBrakeCount())
        // 100 - 3*3 - 10*(3/6) = 86
        assertEquals(86, e.score())
    }

    @Test
    fun `reset 清空樣本`() {
        val e = engineWithSpeeds(List(6) { 60 })
        e.reset()
        assertEquals(0, e.sampleCount())
        assertEquals(0, e.score())
    }

    @Test
    fun `grade 邊界值`() {
        val e = DrivingScoreEngine()
        assertEquals(DrivingScoreEngine.Grade.EXCELLENT, e.grade(100))
        assertEquals(DrivingScoreEngine.Grade.EXCELLENT, e.grade(85))
        assertEquals(DrivingScoreEngine.Grade.GOOD, e.grade(84))
        assertEquals(DrivingScoreEngine.Grade.GOOD, e.grade(70))
        assertEquals(DrivingScoreEngine.Grade.FAIR, e.grade(69))
        assertEquals(DrivingScoreEngine.Grade.FAIR, e.grade(55))
        assertEquals(DrivingScoreEngine.Grade.POOR, e.grade(54))
        assertEquals(DrivingScoreEngine.Grade.POOR, e.grade(0))
    }
}
