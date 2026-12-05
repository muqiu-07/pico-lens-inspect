package com.example.lensinspect.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LensCompareTest {

    private fun model(key: String) = LensSpec.models.first { it.key == key }

    @Test
    fun `综合指数按权重加权并对拆修史罚分`() {
        // 24mm：[34,10,26,18,30]，无拆修 → 128.5 / 5.65 = 22.74
        assertEquals(22.74f, wearIndexOf(model("24mm")), 0.05f)
        // 50mm：232 / 5.65 + 12 = 53.06
        assertEquals(53.06f, wearIndexOf(model("50mm")), 0.05f)
    }

    @Test
    fun `磨损更低的一支获胜且差距可读`() {
        val result = compareLenses(model("24mm"), model("50mm"))
        assertEquals("24mm", result.winner?.key)
        assertTrue(result.headline.contains("24mm"))
        assertTrue(result.headline.contains("低 30"))
    }

    @Test
    fun `拆卸史会让低磨损的一支输掉`() {
        // 85mm 的 OIS 有拆修史，罚 12 分后反超 100mm
        val result = compareLenses(model("85mm"), model("100mm"))
        assertEquals("100mm", result.winner?.key)
        assertTrue(result.advice.contains("85mm 人像 有拆修史"))
    }

    @Test
    fun `差值方向以 B 减 A 表示`() {
        val result = compareLenses(model("24mm"), model("50mm"))
        val mount = result.rows.first { it.id == RegionId.MOUNT }
        assertEquals(78 - 34, mount.delta)
        assertTrue(mount.worse.contains("B 高"))
        val glass = result.rows.first { it.id == RegionId.GLASS }
        assertEquals(12 - 10, glass.delta)

        // 反过来比：A=100mm 光圈 70%，B=85mm 48% → 差值为负，读作 A 高
        val reversed = compareLenses(model("100mm"), model("85mm"))
        val aperture = reversed.rows.first { it.id == RegionId.APERTURE }
        assertEquals(48 - 70, aperture.delta)
        assertTrue(aperture.worse.contains("A 高"))
    }

    @Test
    fun `同一支镜头自比时无胜负`() {
        val result = compareLenses(model("50mm"), model("50mm"))
        assertEquals(null, result.winner)
        assertEquals(0f, result.gap, 0.001f)
        assertTrue(result.rows.all { it.delta == 0 })
        assertTrue(result.advice.contains("按焦段与预算"))
    }

    @Test
    fun `结论总是落到差异最大的分区上`() {
        val result = compareLenses(model("24mm"), model("50mm"))
        val widest = result.widest
        assertNotNull(widest)
        assertTrue(result.advice.contains(widest.id.displayName))
    }
}
