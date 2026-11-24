package com.example.lensinspect.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LensSpecTest {

    private val standard = LensSpec.byKey("50mm")
    private val wide = LensSpec.byKey("24mm")

    @Test
    fun `五个分区连续覆盖可刮擦带`() {
        assertEquals(5, standard.regions.size)
        assertEquals(RegionId.entries, standard.regions.map { it.id })
        standard.regions.zipWithNext().forEach { (left, right) ->
            assertEquals(left.xEnd, right.xStart, 0.01f)
        }
        assertEquals(standard.skinLeft, standard.regions.first().xStart, 0.01f)
        assertEquals(standard.skinRight, standard.regions.last().xEnd, 0.01f)
    }

    @Test
    fun `分区命中在右边界外返回 null`() {
        assertEquals(RegionId.MOUNT, standard.regionAt(standard.skinLeft)?.id)
        assertEquals(RegionId.OIS, standard.regionAt(standard.skinRight - 0.5f)?.id)
        assertNull(standard.regionAt(standard.skinRight))
        assertNull(standard.regionAt(standard.skinLeft - 1f))
    }

    @Test
    fun `磨损与拆修共同决定复查标记`() {
        assertTrue(standard.byId(RegionId.MOUNT).flagged)   // 磨损 78 + 拆修
        assertFalse(standard.byId(RegionId.GLASS).flagged)  // 磨损 12
        assertTrue(wide.regions.none { it.flagged })        // 24mm 全项合格
    }

    @Test
    fun `拆修史插入跳拍节奏`() {
        assertEquals(3, standard.byId(RegionId.MOUNT).hapticPattern().skipEvery)
        assertEquals(0, standard.byId(RegionId.GLASS).hapticPattern().skipEvery)
    }

    @Test
    fun `触觉参数落在安全区间`() {
        LensSpec.models.flatMap { it.regions }.forEach { region ->
            val pattern = region.hapticPattern()
            assertTrue(pattern.level in 40..255)
            assertTrue(pattern.durationMs in 20..120)
            assertTrue(pattern.intervalMs >= 40L)
            assertEquals(region.hapticFreqHz, pattern.freqHz)
        }
    }

    @Test
    fun `镜片位置落在镜片组区间内`() {
        val glass = standard.byId(RegionId.GLASS)
        standard.elementXs.forEach { x ->
            assertTrue("$x 应落在 ${glass.xStart}..${glass.xEnd}", x > glass.xStart && x < glass.xEnd)
        }
        assertEquals(standard.elementCount, standard.elementXs.size)
    }

    @Test
    fun `未知机型回落到默认标准镜头`() {
        assertEquals("50mm", LensSpec.byKey("不存在").key)
    }
}
