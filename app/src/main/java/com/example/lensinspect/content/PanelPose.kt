package com.example.lensinspect.content

import kotlin.math.cos
import kotlin.math.sin

/** 面板在世界空间中的位姿；拖拽与复位都只改这一份状态。 */
data class PanelPose(val x: Float, val y: Float, val z: Float, val yaw: Float)

/** 1 屏幕 px → 0.42mm；只影响拖拽手感，不参与几何定义。 */
const val PANEL_DRAG_SCALE = 0.00042f

val DefaultPanelPoses: Map<String, PanelPose> = mapOf(
    "model_library" to PanelPose(-0.68f, 1.35f, -1.30f, 25f),
    "inspection_bench" to PanelPose(0f, 1.35f, -1.18f, 0f),
    "inspection_report" to PanelPose(0.68f, 1.35f, -1.30f, -25f),
    // 规划值为 y=0.92 / z=-1.06；模拟器相机下会被画面底边裁掉，上抬到完整入画
    "stage_dock" to PanelPose(0f, 1.10f, -1.00f, 0f),
)

/**
 * 沿面板自身 right/up 平移：水平增量按 yaw 分解到世界 x/z，垂直增量直接改 y。
 * 结果钳制在 x∈[-1.05,1.05]、y∈[1.05,1.75]、z∈[-1.45,-0.95]，避免拖出视野。
 */
fun PanelPose.movedBy(dxPx: Float, dyPx: Float): PanelPose {
    val yawRad = Math.toRadians(yaw.toDouble())
    val rightX = cos(yawRad).toFloat()
    val rightZ = -sin(yawRad).toFloat()
    return copy(
        x = (x + rightX * dxPx * PANEL_DRAG_SCALE).coerceIn(-1.05f, 1.05f),
        y = (y - dyPx * PANEL_DRAG_SCALE).coerceIn(1.05f, 1.75f),
        z = (z + rightZ * dxPx * PANEL_DRAG_SCALE).coerceIn(-1.45f, -0.95f),
    )
}
