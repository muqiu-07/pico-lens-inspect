package com.example.lensinspect.content

import kotlin.math.cos
import kotlin.math.sin

/** 面板在世界空间中的位姿；拖拽与复位都只改这一份状态。 */
data class PanelPose(val x: Float, val y: Float, val z: Float, val yaw: Float)

/** 1 屏幕 px → 0.42mm；只影响拖拽手感，不参与几何定义。 */
const val PANEL_DRAG_SCALE = 0.00042f

/**
 * 默认位姿 = 「评委第一眼看到的构图」，四块必须同时完整入画。
 * 2026-12-05 复核：模拟器默认头姿下 x=±0.68 / z=-1.30 的左右栏外缘会贴到画面边缘，
 * dock 的 z=-1.00 会被底边裁掉。整体退深 0.12m 并上抬 0.03m 换来留边，
 * 代价是面板小约 8%，仍远大于可读阈值。
 */
val DefaultPanelPoses: Map<String, PanelPose> = mapOf(
    "model_library" to PanelPose(-0.62f, 1.38f, -1.42f, 24f),
    "inspection_bench" to PanelPose(0f, 1.38f, -1.30f, 0f),
    "inspection_report" to PanelPose(0.62f, 1.38f, -1.42f, -24f),
    // 规划值为 y=0.92 / z=-1.06；模拟器相机下会被画面底边裁掉，上抬并退深到完整入画
    "stage_dock" to PanelPose(0f, 1.14f, -1.16f, 0f),
)

/**
 * 沿面板自身 right/up 平移：水平增量按 yaw 分解到世界 x/z，垂直增量直接改 y。
 *
 * 钳制范围 x∈[-0.70,0.70]、y∈[1.08,1.72]、z∈[-1.52,-1.02]。
 * 横向上限是实测反推的，不是估的：默认右栏中心在画面上偏移 267/800 px，
 * 对应 atan(0.62/1.42)=23.6°，即 1°≈11.3px，画面半宽 400px ↔ 半视场 35.4°。
 * 右栏自身视角宽约 8.4°，所以中心角必须 ≤27° 才不贴边 → x ≤ 1.42·tan27° = 0.72。
 * 早期取 ±1.05 时近角压到 40° 以上，表现就是「拖到边界 = 拖出视野」，
 * 与「钳制避免拖出视野」的初衷相反。
 */
fun PanelPose.movedBy(dxPx: Float, dyPx: Float): PanelPose {
    val yawRad = Math.toRadians(yaw.toDouble())
    val rightX = cos(yawRad).toFloat()
    val rightZ = -sin(yawRad).toFloat()
    return copy(
        x = (x + rightX * dxPx * PANEL_DRAG_SCALE).coerceIn(-0.70f, 0.70f),
        y = (y - dyPx * PANEL_DRAG_SCALE).coerceIn(1.08f, 1.72f),
        z = (z + rightZ * dxPx * PANEL_DRAG_SCALE).coerceIn(-1.52f, -1.02f),
    )
}
