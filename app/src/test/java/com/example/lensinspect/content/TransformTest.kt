package com.example.lensinspect.content

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Test

class TransformTest {

    private val origin = Offset(120f, 80f)
    private val bodyCenter = Offset(500f, 400f)

    private fun mapping(
        zoom: Float = 1f,
        pitchDeg: Float = 0f,
        yawDeg: Float = 0f,
        zoomPivot: Offset = bodyCenter,
        scale: Float = 1.2f,
    ) = ViewMapping(
        scale = scale,
        originX = origin.x,
        originY = origin.y,
        bodyCenter = bodyCenter,
        zoomPivot = zoomPivot,
        zoom = zoom,
        pitchDeg = pitchDeg,
        yawDeg = yawDeg,
    )

    private fun assertRoundTrip(m: ViewMapping, design: Offset) {
        val screen = m.designToScreen(design)
        val back = m.screenToDesign(screen)
        assertEquals(design.x, back.x, 0.01f)
        assertEquals(design.y, back.y, 0.01f)
    }

    @Test
    fun `无变换时屏幕坐标等于设计坐标`() {
        val m = mapping(scale = 1f, zoomPivot = Offset.Zero).copy(originX = 0f, originY = 0f, bodyCenter = Offset.Zero)
        assertEquals(Offset(100f, 50f), m.screenToDesign(Offset(100f, 50f)))
    }

    @Test
    fun `水平自转按 cos 压缩横向坐标`() {
        val m = mapping(yawDeg = 60f, zoomPivot = Offset.Zero)
            .copy(originX = 0f, originY = 0f, bodyCenter = Offset.Zero, scale = 1f)
        // sx = cos(60°) = 0.5，屏幕上 100px 对应设计 200px
        val design = m.screenToDesign(Offset(100f, 40f))
        assertEquals(200f, design.x, 0.01f)
        assertEquals(40f, design.y, 0.01f)
    }

    @Test
    fun `俯仰 90 度时逆变换等于反向旋转`() {
        val m = mapping(pitchDeg = 90f, zoomPivot = Offset.Zero)
            .copy(originX = 0f, originY = 0f, bodyCenter = Offset.Zero, scale = 1f)
        val design = m.screenToDesign(Offset(100f, 50f))
        assertEquals(50f, design.x, 0.01f)
        assertEquals(-100f, design.y, 0.01f)
    }

    @Test
    fun `俯仰与自转组合可往返`() {
        val m = mapping(pitchDeg = 12f, yawDeg = 30f)
        listOf(
            Offset(320f, 360f),
            Offset(430f, 470f),
            Offset(150f, 330f),
            Offset(680f, 410f),
        ).forEach { assertRoundTrip(m, it) }
    }

    @Test
    fun `锁定放大且 pivot 为分区中心时可往返`() {
        // 分区中心与镜筒中心不同，回归旧实现漏除 zoom 的偏移
        val regionPivot = Offset(320f, 400f)
        val m = mapping(zoom = 1.35f, pitchDeg = 8f, yawDeg = 20f, zoomPivot = regionPivot)
        listOf(
            Offset(300f, 370f),
            Offset(340f, 420f),
            Offset(260f, 380f),
        ).forEach { assertRoundTrip(m, it) }
    }

    @Test
    fun `zoom 为一时 pivot 不影响结果`() {
        val a = mapping(zoom = 1f, zoomPivot = bodyCenter)
        val b = mapping(zoom = 1f, zoomPivot = Offset(300f, 420f))
        val p = Offset(410f, 380f)
        assertEquals(a.screenToDesign(p), b.screenToDesign(p))
    }
}
