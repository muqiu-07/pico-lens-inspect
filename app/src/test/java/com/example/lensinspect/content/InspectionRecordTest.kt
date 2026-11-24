package com.example.lensinspect.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InspectionRecordTest {

    private fun finding(
        id: String = "MOUNT",
        name: String = "卡口螺纹",
        wear: Int = 78,
        read: Boolean = true,
        flagged: Boolean = true,
        note: String = "拆修痕迹明显，建议重点复查",
    ) = RegionFinding(
        id = id,
        name = name,
        wear = wear,
        toleranceMm = 0.03f,
        repaired = true,
        read = read,
        flagged = flagged,
        conclusion = note,
    )

    @Test
    fun `未读分区优先判定为未完成`() {
        assertEquals(Verdict.INCOMPLETE, verdictOf(totalRegions = 5, readCount = 4, flaggedCount = 0))
        assertEquals(Verdict.INCOMPLETE, verdictOf(totalRegions = 5, readCount = 4, flaggedCount = 2))
    }

    @Test
    fun `全读且有复查时建议复查`() {
        assertEquals(Verdict.REVIEW, verdictOf(totalRegions = 5, readCount = 5, flaggedCount = 1))
    }

    @Test
    fun `全读且无复查时通过`() {
        assertEquals(Verdict.PASS, verdictOf(totalRegions = 5, readCount = 5, flaggedCount = 0))
    }

    @Test
    fun `单点复查结论带上分区备注`() {
        val text = conclusionOf(Verdict.REVIEW, listOf(finding(name = "防抖组件")))
        assertEquals("建议复查 防抖组件：拆修痕迹明显，建议重点复查", text)
    }

    @Test
    fun `多点复查结论只列分区名`() {
        val text = conclusionOf(
            Verdict.REVIEW,
            listOf(finding(name = "卡口螺纹"), finding(id = "OIS", name = "防抖组件")),
        )
        assertEquals("建议复查 2 处：卡口螺纹、防抖组件", text)
    }

    @Test
    fun `通过结论为可交割文案`() {
        assertEquals("五项全合格，无复查项，可交割", conclusionOf(Verdict.PASS, emptyList()))
    }

    @Test
    fun `磨损外推单调递增且封顶 100`() {
        val current = 78
        val fiveK = projectWear(current, 5_000)
        val twentyK = projectWear(current, 20_000)
        assertTrue(fiveK > current)
        assertTrue(twentyK > fiveK)
        assertEquals(current, projectWear(current, 0))
        assertEquals(100, projectWear(100, 50_000))
        assertEquals(100, projectWear(99, 100_000))
    }

    @Test
    fun `明细行包含磨损与公差`() {
        val line = finding().summaryLine
        assertTrue(line.contains("卡口螺纹"))
        assertTrue(line.contains("78%"))
        assertTrue(line.contains("±0.03mm"))
    }
}
