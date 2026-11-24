package com.example.lensinspect.content

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * 镜筒绘制变换的映射参数，坐标单位为屏幕像素，角度单位为度。
 *
 * 正向绘制由外到内是三层变换：
 * `scale(zoom, pivot = zoomPivot)` → `rotate(pitch, pivot = bodyCenter)` → `scale(sx, pivot = bodyCenter)`。
 * 点先经过最内层的 sx 压缩，再旋转，最后按 zoom 放大，因此反向还原必须严格倒序执行。
 *
 * [zoomPivot] 在锁定时必须传入分区中心，与绘制侧 `pivot` 保持一致；否则放大后续刮会偏移。
 */
internal data class ViewMapping(
    val scale: Float,
    val originX: Float,
    val originY: Float,
    val bodyCenter: Offset,
    val zoomPivot: Offset,
    val zoom: Float,
    val pitchDeg: Float,
    val yawDeg: Float,
) {
    /** 水平自转带来的横向压缩，绘制侧用 `abs(cos(yaw))`，下限 0.10 防止除零。 */
    val sx: Float
        get() = max(0.10f, abs(cos(Math.toRadians(yawDeg.toDouble())).toFloat()))

    /** 屏幕坐标 → 设计坐标。 */
    fun screenToDesign(value: Offset): Offset {
        val safeZoom = max(0.01f, zoom)

        // 1) 逆 zoom（绕 zoomPivot）
        val ux = (value.x - zoomPivot.x) / safeZoom + zoomPivot.x
        val uy = (value.y - zoomPivot.y) / safeZoom + zoomPivot.y

        // 2) 逆 pitch（绕 bodyCenter）
        val rad = Math.toRadians(-pitchDeg.toDouble())
        val c = cos(rad).toFloat()
        val sn = sin(rad).toFloat()
        val dx = ux - bodyCenter.x
        val dy = uy - bodyCenter.y
        val rx = dx * c - dy * sn
        val ry = dx * sn + dy * c

        // 3) 逆 sx（绕 bodyCenter），再退回设计坐标
        return Offset(
            (bodyCenter.x + rx / sx - originX) / scale,
            (bodyCenter.y + ry - originY) / scale,
        )
    }

    /** 设计坐标 → 屏幕坐标，与 [screenToDesign] 互为逆运算。 */
    fun designToScreen(value: Offset): Offset {
        val baseX = originX + value.x * scale
        val baseY = originY + value.y * scale

        val sxX = bodyCenter.x + (baseX - bodyCenter.x) * sx
        val sxY = baseY

        val rad = Math.toRadians(pitchDeg.toDouble())
        val c = cos(rad).toFloat()
        val sn = sin(rad).toFloat()
        val dx = sxX - bodyCenter.x
        val dy = sxY - bodyCenter.y
        val rotX = bodyCenter.x + dx * c - dy * sn
        val rotY = bodyCenter.y + dx * sn + dy * c

        val safeZoom = max(0.01f, zoom)
        return Offset(
            (rotX - zoomPivot.x) * safeZoom + zoomPivot.x,
            (rotY - zoomPivot.y) * safeZoom + zoomPivot.y,
        )
    }
}
