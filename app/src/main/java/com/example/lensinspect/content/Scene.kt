package com.example.lensinspect.content

import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.audio.AmbisonicsType
import com.pico.spatial.core.ecs.audio.AudioChannelLayout
import com.pico.spatial.core.ecs.audio.AudioChannelLayoutType
import com.pico.spatial.core.ecs.audio.AudioFormat
import com.pico.spatial.core.ecs.audio.AudioStreamBufferData
import com.pico.spatial.core.ecs.audio.AudioStreamConfig
import com.pico.spatial.core.ecs.audio.AudioStreamDataCallback
import com.pico.spatial.core.ecs.audio.AudioStreamPlayerController
import com.pico.spatial.core.ecs.audio.DistanceAttenuationMode
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.platform.HandController
import com.pico.spatial.ui.platform.HandControllerHapticType
import com.pico.spatial.ui.platform.LocalHandControllerHaptic
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun DrawScope.drawScene(
    model: LensModel,
    yaw: Float,
    pitch: Float,
    strokes: List<Offset>,
    traces: List<Offset>,
    coverage: Map<RegionId, Float>,
    lockedId: RegionId?,
    zoom: Float,
    heal: Float,
    pulseLevel: Float,
    beatFraction: Float,
    scraping: Boolean,
) {
    val s = min(size.width / LensSpec.DESIGN_W, size.height / LensSpec.DESIGN_H)
    val ox = (size.width - LensSpec.DESIGN_W * s) / 2f
    val oy = (size.height - LensSpec.DESIGN_H * s) / 2f
    fun X(value: Float) = ox + value * s
    fun Y(value: Float) = oy + value * s
    fun L(value: Float) = value * s

    drawHoloWorkshop(pulseLevel)

    // 多层投影：宽柔光 + 中景 + 贴地暗核，制造悬浮体积
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x24000000), Color(0x1C000000), Color.Transparent),
            center = Offset(X((model.left + model.right) / 2f), Y(model.bottom + 26f)),
            radius = L(model.right - model.left) * 0.60f,
        ),
        topLeft = Offset(X(model.left - 130f), Y(model.bottom - 6f)),
        size = Size(L(model.right - model.left + 260f), L(104f)),
    )
    drawOval(
        color = Color(0x1C000000),
        topLeft = Offset(X(model.left - 60f), Y(model.bottom - 8f)),
        size = Size(L(model.right - model.left + 120f), L(52f)),
    )
    drawOval(
        color = Color(0x30000000),
        topLeft = Offset(X(model.left - 10f), Y(model.bottom - 4f)),
        size = Size(L(model.right - model.left + 20f), L(26f)),
    )
    // 环境光晕：让镜身浮在工坊光场里
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Accent.copy(alpha = 0.11f), Color.Transparent, Accent.copy(alpha = 0.07f)),
        ),
        topLeft = Offset(X(model.left - 30f), Y(model.top - 24f)),
        size = Size(L(model.right - model.left + 60f), L(model.bottom - model.top + 48f)),
        cornerRadius = CornerRadius(L(36f)),
    )

    val bodyRect = Rect(X(model.left), Y(model.top), X(model.right), Y(model.bottom))
    val bodyPath = Path().apply { addRoundRect(RoundRect(bodyRect, CornerRadius(L(26f)))) }
    val skinRect = Rect(X(model.skinLeft), Y(model.top), X(model.skinRight), Y(model.bottom))
    val skinPath = Path().apply { addRoundRect(RoundRect(skinRect, CornerRadius(L(24f)))) }
    val midY = (model.top + model.bottom) / 2f

    val pivot = lockedId?.let {
        val region = model.byId(it)
        Offset(X((region.xStart + region.xEnd) / 2f), Y(midY))
    } ?: Offset(X((model.left + model.right) / 2f), Y(midY))

    // 3D 参数：水平自转 -> 横向压缩；朝向观察者的一端投出圆形截面
    val yawRad = Math.toRadians(yaw.toDouble())
    val sxBody = max(0.10f, abs(cos(yawRad)).toFloat())
    val facingFront = cos(yawRad) >= 0.0
    val bodyCenterPx = Offset(X((model.left + model.right) / 2f), Y(midY))

    withTransform({ scale(zoom, zoom, pivot = pivot) }) {
        withTransform({ rotate(pitch, pivot = bodyCenterPx) }) {
            withTransform({ scale(sxBody, 1f, pivot = bodyCenterPx) }) {
        // 卡口端盖
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFF20262E), Color(0xFF717B87), Color(0xFF2C333C))),
            topLeft = Offset(X(model.left - 44f), Y(model.top + 18f)),
            size = Size(L(84f), L(model.bottom - model.top - 32f)),
            cornerRadius = CornerRadius(L(14f)),
        )
        clipPath(
            Path().apply {
                addRoundRect(
                    RoundRect(
                        Rect(X(model.left - 40f), Y(model.top + 22f), X(model.left + 34f), Y(model.bottom - 18f)),
                        CornerRadius(L(12f)),
                    )
                )
            }
        ) {
            for (k in 0..9) {
                drawLine(
                    Color(0x99000000),
                    Offset(X(model.left - 40f), Y(model.top + 28f + k * 14f)),
                    Offset(X(model.left + 30f), Y(model.top + 28f + k * 14f)),
                    L(2f),
                )
            }
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0x80000000), Color.Transparent, Color(0x66000000))
                ),
                topLeft = Offset(X(model.left - 40f), Y(model.top + 22f)),
                size = Size(L(74f), L(model.bottom - model.top - 40f)),
            )
        }

        // 前端镜片
        drawOval(
            brush = Brush.horizontalGradient(
                listOf(Color(0xFF0E2231), Color(0xFF2C6E8C), Color(0xFF9BE6FF), Color(0xFF103040))
            ),
            topLeft = Offset(X(model.right - 14f), Y(model.top + 6f)),
            size = Size(L(38f), L(model.bottom - model.top - 12f)),
        )
        drawOval(
            color = Color(0xAAE6FBFF),
            topLeft = Offset(X(model.right - 14f), Y(model.top + 6f)),
            size = Size(L(38f), L(model.bottom - model.top - 12f)),
            style = Stroke(width = L(1.4f)),
        )

        // 镜筒本体
        drawPath(
            bodyPath,
            Brush.verticalGradient(
                listOf(Color(0xFF242B34), Color(0xFF626D7A), Color(0xFF3B4551), Color(0xFF181E26)),
            ),
        )
        clipPath(bodyPath) {
            // 顶部高光带：随 yaw 轻微视差
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x24E8F6FF), Color(0x08FFFFFF), Color.Transparent),
                    startY = Y(model.top + 4f),
                    endY = Y(model.top + 40f),
                ),
                topLeft = Offset(X(model.left + 4f) + yaw * 2.4f, Y(model.top + 4f)),
                size = Size(L(model.right - model.left - 8f), L(36f)),
            )
            // 底部冷色反射边光
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0x33CBEFFF)),
                    startY = Y(model.bottom - 30f),
                    endY = Y(model.bottom),
                ),
                topLeft = Offset(X(model.left + 4f), Y(model.bottom - 30f)),
                size = Size(L(model.right - model.left - 8f), L(30f)),
            )
        }

        // 信息皮肤
        drawPath(
            skinPath,
            Brush.verticalGradient(
                listOf(Color(0xFF37414D), Color(0xFF76828F), Color(0xFF4C5865), Color(0xFF252D37)),
            ),
        )
        clipPath(skinPath) {
            // 两端压暗、中部留光，形成圆柱面的横向明暗分区
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(Color(0x66000000), Color.Transparent, Color(0x59000000))
                ),
                topLeft = Offset(X(model.skinLeft), Y(model.top)),
                size = Size(L(model.skinRight - model.skinLeft), L(model.bottom - model.top)),
            )
            for (gx in model.skinLeft.toInt()..model.skinRight.toInt() step 8) {
                drawLine(
                    Color(0x1AFFFFFF),
                    Offset(X(gx.toFloat()) + yaw * 1.5f, Y(model.top + 2f)),
                    Offset(X(gx.toFloat()) + yaw * 1.5f, Y(model.bottom - 2f)),
                    L(1f),
                )
            }
            for (gx in 612..700 step 6) {
                drawLine(
                    Color(0x44000000),
                    Offset(X(gx.toFloat()), Y(model.top + 6f)),
                    Offset(X(gx.toFloat()), Y(model.bottom - 6f)),
                    L(1f),
                )
            }
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0x38D4EEFF), Color.Transparent)),
                topLeft = Offset(X(model.skinLeft) + yaw * 4f, Y(model.top + 4f)),
                size = Size(L(model.skinRight - model.skinLeft - 40f), L(34f)),
            )
        }
        drawPath(skinPath, Color(0x42C8E4F5), style = Stroke(width = L(1.2f)))

        // 轮廓边光 + 台面反射，强化金属体积
        drawPath(bodyPath, Color(0x33E8F6FF), style = Stroke(width = L(1.6f)))
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0x1F56D6FF), Color.Transparent)),
            topLeft = Offset(X(model.left + 30f), Y(model.bottom + 2f)),
            size = Size(L(model.right - model.left - 60f), L(40f)),
            cornerRadius = CornerRadius(L(20f)),
        )

        // 刮开的孔洞内渲染剖面
        if (strokes.isNotEmpty() && heal > 0.001f) {
            val holes = Path()
            strokes.forEach { point ->
                holes.addOval(Rect(center = Offset(X(point.x), Y(point.y)), radius = L(30f) * heal))
            }
            clipPath(holes) {
                drawRect(Color(0xFF08131F))
                for (gx in 380..920 step 22) {
                    drawLine(
                        Color(0x1A4FD1FF),
                        Offset(X(gx.toFloat()), Y(model.top)),
                        Offset(X(gx.toFloat()), Y(model.bottom)),
                        L(1f),
                    )
                }

                // 卡口螺纹剖面
                val mount = model.byId(RegionId.MOUNT)
                for (k in 0..7) {
                    drawLine(
                        Color(0xCCA9B7C6),
                        Offset(X(mount.xStart + 2f), Y(model.top + 42f + k * 18f)),
                        Offset(X(mount.xEnd - 4f), Y(model.top + 42f + k * 18f)),
                        L(2.4f),
                    )
                }

                // 镜片组
                val glass = model.byId(RegionId.GLASS)
                val halfBase = (model.bottom - model.top) / 2f - 10f
                model.elementXs.forEachIndexed { index, cx ->
                    val half = halfBase - index * 4f
                    drawOval(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0x332FD6FF), Color(0xCC7FE9FF), Color(0x5528A9D4))
                        ),
                        topLeft = Offset(X(cx - 12f), Y(midY - half)),
                        size = Size(L(24f), L(half * 2f)),
                    )
                    drawOval(
                        color = Color(0xCCE2FAFF),
                        topLeft = Offset(X(cx - 12f), Y(midY - half)),
                        size = Size(L(24f), L(half * 2f)),
                        style = Stroke(width = L(1.4f)),
                    )
                }

                // 光圈叶片
                for (k in 0..9) {
                    val rad = Math.toRadians((k * 36f).toDouble())
                    drawLine(
                        Color(0xDDC3CFDD),
                        Offset(X(model.apertureX) + L(7f) * cos(rad).toFloat(), Y(midY) + L(7f) * sin(rad).toFloat()),
                        Offset(X(model.apertureX) + L(40f) * cos(rad).toFloat(), Y(midY) + L(40f) * sin(rad).toFloat()),
                        L(2.2f),
                    )
                }

                // 对焦马达线圈
                for (k in 0..6) {
                    drawLine(
                        Color(0xDDC58A4E),
                        Offset(X(model.motorX - 28f), Y(midY - 38f + k * 13f)),
                        Offset(X(model.motorX + 28f), Y(midY - 38f + k * 13f)),
                        L(2.4f),
                    )
                }

                // 防抖组件
                drawRoundRect(
                    color = Color(0x332FD6FF),
                    topLeft = Offset(X(model.oisX - 32f), Y(midY - 54f)),
                    size = Size(L(64f), L(108f)),
                    cornerRadius = CornerRadius(L(10f)),
                )
                drawRoundRect(
                    color = Color(0xCC7FE9FF),
                    topLeft = Offset(X(model.oisX - 32f), Y(midY - 54f)),
                    size = Size(L(64f), L(108f)),
                    cornerRadius = CornerRadius(L(10f)),
                    style = Stroke(width = L(1.6f)),
                )
                drawCircle(Color(0xFFD6F8FF), radius = L(8f), center = Offset(X(model.oisX), Y(midY)))

                for (gx in 380..900 step 40) {
                    drawLine(
                        Color(0x44FFFFFF),
                        Offset(X(gx.toFloat()), Y(model.bottom - 18f)),
                        Offset(X(gx.toFloat()), Y(model.bottom - 6f)),
                        L(1f),
                    )
                }
            }
            drawPath(holes, Accent.copy(alpha = 0.55f), style = Stroke(width = L(1.4f)))

            // 已读分区剖面边缘按同一拍点向外扩散；画在 clipPath 外，静止时不留环
            if (scraping) {
                model.regions.forEach { region ->
                    if ((coverage[region.id] ?: 0f) < READ_THRESHOLD) return@forEach
                    val cx = X((region.xStart + region.xEnd) / 2f)
                    val cy = Y(midY)
                    val radius = L(30f) + L(6f) * beatFraction
                    drawCircle(
                        color = (if (region.flagged) Warn else Accent)
                            .copy(alpha = (1f - beatFraction) * 0.5f),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = L(2f)),
                    )
                }
            }
            }

            // 可刮擦带
            drawRoundRect(
                color = Accent.copy(alpha = 0.34f),
                topLeft = Offset(X(model.skinLeft + 6f), Y(model.skinTop)),
                size = Size(L(model.skinRight - model.skinLeft - 12f), L(model.skinBottom - model.skinTop)),
                cornerRadius = CornerRadius(L(14f)),
                style = Stroke(
                    width = L(1.4f),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(L(10f), L(7f))),
                ),
            )

            traces.forEach { point ->
                drawCircle(
                    color = Color(0x33FFFFFF),
                    radius = L(7f),
                    center = Offset(X(point.x), Y(point.y)),
                    style = Stroke(width = L(1f)),
                )
            }

            model.regions.forEach { region ->
                val value = coverage[region.id] ?: 0f
                if (value < READ_THRESHOLD) return@forEach
                val cx = X((region.xStart + region.xEnd) / 2f)
                val cy = Y(model.skinTop - 16f)
                val color = if (region.flagged) Warn else Accent
                drawCircle(color.copy(alpha = 0.22f), radius = L(9f), center = Offset(cx, cy))
                drawCircle(color, radius = L(9f), center = Offset(cx, cy), style = Stroke(width = L(1.6f)))
                drawLine(color, Offset(cx - L(4f), cy), Offset(cx - L(1f), cy + L(3f)), L(1.6f))
                drawLine(color, Offset(cx - L(1f), cy + L(3f)), Offset(cx + L(4f), cy - L(3f)), L(1.6f))
            }
            }

            // 朝向观察者一端的投影截面，体现 3D 旋转
            val capAlpha = abs(sin(yawRad)).toFloat()
            if (capAlpha > 0.02f) {
                val endDesignX = if (facingFront) model.right - 8f else model.left + 8f
                val cx = bodyCenterPx.x + (X(endDesignX) - bodyCenterPx.x) * sxBody
                val halfH = L(model.bottom - model.top) / 2f
                val halfW = halfH * capAlpha
                drawOval(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF0E2231), Color(0xFF2C6E8C), Color(0xFF9BE6FF), Color(0xFF103040))
                    ),
                    topLeft = Offset(cx - halfW, Y(model.top)),
                    size = Size(halfW * 2f, halfH * 2f),
                )
                drawOval(
                    color = Color(0xCCE6FBFF),
                    topLeft = Offset(cx - halfW, Y(model.top)),
                    size = Size(halfW * 2f, halfH * 2f),
                    style = Stroke(width = L(1.4f)),
                )
                // 端盖金属环
                drawOval(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF7D8EA3), Color(0xFFEAF7FF), Color(0xFF546274)),
                    ),
                    topLeft = Offset(cx - halfW, Y(model.top)),
                    size = Size(halfW * 2f, halfH * 2f),
                    style = Stroke(width = L(3f)),
                )
                for (k in 1..3) {
                    val f = 1f - k * 0.22f
                    drawOval(
                        color = Color(0x664FD1FF),
                        topLeft = Offset(cx - halfW * f, Y(midY) - halfH * f),
                        size = Size(halfW * 2f * f, halfH * 2f * f),
                        style = Stroke(width = L(1.2f)),
                    )
                }
            }
        }
    }

    // 节奏柱：基准高度=磨损归一化，颜色=三态；每拍统一冲到满格再按 exp(-6t) 衰减
    val beatBump = if (scraping) exp(-6f * beatFraction) else 0f
    model.regions.forEachIndexed { k, region ->
        val wearNorm = 0.35f + region.wear / 100f * 0.65f
        val baseH = L(52f) * wearNorm
        val peakH = L(58f)
        val barH = baseH + (peakH - baseH) * beatBump
        val read = (coverage[region.id] ?: 0f) >= READ_THRESHOLD
        val color = when {
            read && region.flagged -> Warn
            read -> Accent
            else -> TextDim
        }
        drawRoundRect(
            color = color.copy(alpha = 0.55f + 0.35f * beatBump),
            topLeft = Offset(X(1032f + k * 14f), Y(258f - barH)),
            size = Size(L(7f), barH),
            cornerRadius = CornerRadius(L(3f)),
        )
    }
}

/** 专业全息拆解工坊背景：全息地面网格 + 投影光环 + HUD 角标 + 扫描光带。 */

internal fun DrawScope.drawHoloWorkshop(pulseLevel: Float) {
    val w = size.width
    val h = size.height

    // 暖白渐变底：远 → 中 → 近
    drawRect(
        Brush.verticalGradient(listOf(StageBg.Far, StageBg.Mid, StageBg.Near)),
    )

    // 中心偏上暖顶光
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x14FFE9C8), Color.Transparent),
            center = Offset(w * 0.5f, h * 0.34f),
            radius = size.maxDimension * 0.55f,
        ),
        radius = size.maxDimension * 0.55f,
        center = Offset(w * 0.5f, h * 0.34f),
    )

    // 台面线：全屏唯一一条实体横线
    val deckY = h * 0.735f
    drawLine(
        Ink.Tertiary.copy(alpha = 0.10f),
        Offset(w * 0.06f, deckY),
        Offset(w * 0.94f, deckY),
        2f,
    )

    // 24 条刻度，alpha ≤6%
    for (i in 0..23) {
        val x = w * 0.08f + i * (w * 0.84f / 23f)
        val tall = i % 4 == 0
        val top = deckY + h * 0.012f
        drawLine(
            Ink.Tertiary.copy(alpha = if (tall) 0.06f else 0.035f),
            Offset(x, top),
            Offset(x, top + if (tall) h * 0.020f else h * 0.011f),
            1f,
        )
    }

    // 暖光呼吸：5% ~ 11%，只做整体提亮，不产生局部跳变
    drawRect(color = Color(0xFFFFE9C8).copy(alpha = 0.05f + 0.06f * pulseLevel))
}

/** 单个对象音源 + 实时 PCM 合成，避免为每次拖动重复创建播放器。 */
