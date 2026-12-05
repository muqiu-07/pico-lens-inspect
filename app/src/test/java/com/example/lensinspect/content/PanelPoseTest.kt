package com.example.lensinspect.content

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelPoseTest {

    @Test
    fun `中间面板向右拖时只改世界 x`() {
        val pose = PanelPose(0f, 1.35f, -1.18f, 0f)
        val moved = pose.movedBy(100f, 0f)
        assertEquals(100f * PANEL_DRAG_SCALE, moved.x, 0.0001f)
        assertEquals(1.35f, moved.y, 0.0001f)
        assertEquals(-1.18f, moved.z, 0.0001f)
    }

    @Test
    fun `向下拖时世界 y 减小`() {
        val pose = PanelPose(0f, 1.35f, -1.18f, 0f)
        val moved = pose.movedBy(0f, 100f)
        assertTrue(moved.y < pose.y)
        assertEquals(1.35f - 100f * PANEL_DRAG_SCALE, moved.y, 0.0001f)
    }

    @Test
    fun `左面板沿自身 right 移动会同时改变 x 与 z`() {
        val pose = PanelPose(-0.68f, 1.35f, -1.30f, 25f)
        val moved = pose.movedBy(100f, 0f)
        assertTrue(moved.x > pose.x)
        assertTrue(moved.z < pose.z)
        assertEquals(25.0, Math.toDegrees(kotlin.math.atan2(-(moved.z - pose.z).toDouble(), (moved.x - pose.x).toDouble())), 0.01)
    }

    @Test
    fun `拖出边界会被钳制`() {
        val pose = PanelPose(0f, 1.35f, -1.18f, 0f)
        val moved = pose.movedBy(100_000f, 100_000f)
        assertEquals(0.70f, moved.x, 0.0001f)
        assertEquals(1.08f, moved.y, 0.0001f)
        // yaw=0 时水平拖动不改变深度
        assertEquals(-1.18f, moved.z, 0.0001f)
    }

    @Test
    fun `带 yaw 的面板拖到边界后深度也被钳制`() {
        // yaw=-24° 时向右拖，z 会往观察者方向增；必须被独立钳制，否则面板越拖越近
        val pose = DefaultPanelPoses.getValue("inspection_report")
        val moved = pose.movedBy(100_000f, 0f)
        assertEquals(0.70f, moved.x, 0.0001f)
        assertEquals(-1.02f, moved.z, 0.0001f)
    }

    @Test
    fun `四个默认位姿都在钳制范围内`() {
        DefaultPanelPoses.values.forEach { pose ->
            assertTrue(abs(pose.x) <= 0.70f)
            assertTrue(pose.y in 1.08f..1.72f)
            assertTrue(pose.z in -1.52f..-1.02f)
        }
        assertEquals(4, DefaultPanelPoses.size)
    }
}
