package com.example.lensinspect.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerdictRulesTest {

    @Test
    fun `超阈值时给出超出点数与原因码`() {
        val basis = flagBasisOf(wear = 78, repaired = false)
        assertTrue(basis.thresholdHit)
        assertEquals(13, basis.overBy)
        assertEquals("WEAR_OVER_THRESHOLD", basis.code)
        assertTrue(basis.describe(78).contains("超 13 pt"))
    }

    @Test
    fun `恰好等于阈值算触发但超出为零`() {
        val basis = flagBasisOf(wear = FLAG_THRESHOLD, repaired = false)
        assertTrue(basis.triggered)
        assertEquals(0, basis.overBy)
        assertTrue(basis.describe(FLAG_THRESHOLD).contains("达到阈值"))
    }

    @Test
    fun `仅拆修史触发时原因码为 REPAIR_HISTORY`() {
        val basis = flagBasisOf(wear = 22, repaired = true)
        assertFalse(basis.thresholdHit)
        assertEquals("REPAIR_HISTORY", basis.code)
        assertTrue(basis.describe(22).contains("一票制"))
    }

    @Test
    fun `公差内不触发`() {
        val basis = flagBasisOf(wear = 34, repaired = false)
        assertFalse(basis.triggered)
        assertEquals("WITHIN_TOLERANCE", basis.code)
    }

    @Test
    fun `依据摘要统计超阈值与仅拆修的数量`() {
        val findings = listOf(
            RegionFinding("MOUNT", "卡口螺纹", 78, 0.03f, true, true, true, "", overBy = 13, repairHit = true),
            RegionFinding("GLASS", "镜片组", 70, 0.02f, false, true, true, "", overBy = 5),
            RegionFinding("APERTURE", "光圈叶片", 60, 0.05f, true, false, false, ""),
            RegionFinding("AF_MOTOR", "对焦马达", 22, 0.08f, false, true, false, ""),
            RegionFinding("OIS", "防抖组件", 20, 0.10f, false, false, false, ""),
        )
        val summary = basisSummaryOf(findings)
        assertEquals(2, summary.flaggedCount)
        assertEquals(2, summary.overThresholdCount)
        assertEquals(0, summary.repairOnlyCount)
        assertEquals(2, summary.unreadCount)
        assertEquals(13, summary.maxOverBy)
        assertTrue(summary.line.contains("最大超 13pt"))
    }

    @Test
    fun `同机型五分区依据与 flagged 判定一致`() {
        LensSpec.models.forEach { model ->
            model.regions.forEach { region ->
                assertEquals(region.basis.triggered, region.flagged)
                if (region.repaired && region.wear < FLAG_THRESHOLD) {
                    assertTrue(region.reasonText.contains("一票制"))
                }
            }
        }
    }

    @Test
    fun `无复查项时 winner 为空且不建议挑选`() {
        val same = compareLenses(LensSpec.models[1], LensSpec.models[1])
        assertNull(same.winner)
        assertTrue(same.headline.contains("接近"))
    }
}
