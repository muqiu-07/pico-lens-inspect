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

@Composable
internal fun InspectionBench(
    model: LensModel,
    coverage: MutableMap<RegionId, Float>,
    audio: SpatialScrapeAudio,
    autoStartDelayMs: Long = 9_000L,
    onScrapeStart: () -> Unit = {},
    onAutoDemoEnd: () -> Unit = {},
) {
    val haptic = LocalHandControllerHaptic.current
    val scope = rememberCoroutineScope()

    var yaw by remember { mutableStateOf(0f) }
    var pitch by remember { mutableStateOf(0f) }
    var scraping by remember { mutableStateOf(false) }
    var lastScrape by remember { mutableStateOf<Offset?>(null) }
    var activeRegion by remember { mutableStateOf<RegionId?>(null) }
    var lastRead by remember { mutableStateOf<RegionId?>(null) }
    var locked by remember { mutableStateOf<RegionId?>(null) }
    var hint by remember { mutableStateOf("推荐：先刮三个参考区，建立触觉锚点") }

    val strokes = remember { mutableStateListOf<Offset>() }
    val traces = remember { mutableStateListOf<Offset>() }
    val cells = remember { mutableStateMapOf<RegionId, MutableSet<Int>>() }

    val heal = remember { Animatable(1f) }
    val pulse = remember { Animatable(0f) }
    // 放大用弹性曲线：高级感主要来自曲线而非颜色（V7）
    val zoom by animateFloatAsState(
        targetValue = if (locked != null) 1.35f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
    )
    // 三感共用的绝对时间节拍：触觉按 t0 + n*interval 对齐，视觉读同一相位
    val beatClock = remember { BeatClock() }
    val beatFraction by produceState(0f, scraping, activeRegion) {
        if (!scraping) {
            value = 0f
            return@produceState
        }
        while (true) {
            withFrameNanos { value = beatClock.fraction(SystemClock.uptimeMillis()) }
        }
    }

    // 切换机型时清空该机的检查状态，避免上一支镜头的标记串台
    LaunchedEffect(model.key) {
        strokes.clear()
        traces.clear()
        cells.clear()
        coverage.clear()
        lastRead = null
        locked = null
        yaw = 0f
        pitch = 0f
        lastScrape = null
        hint = "${model.name} · ${model.spec}"
        heal.snapTo(1f)
    }

    fun mark(region: LensRegion, point: Offset) {
        val set = cells.getOrPut(region.id) { mutableSetOf() }
        val cx = ((point.x - region.xStart) / 14f).toInt()
        val cy = ((point.y - model.skinTop) / 14f).toInt()
        if (!set.add(cy * 200 + cx)) return
        val area = (region.xEnd - region.xStart) * (model.skinBottom - model.skinTop)
        val value = (set.size * 14f * 14f / area).coerceIn(0f, 1f)
        coverage[region.id] = value
        if (value >= READ_THRESHOLD) lastRead = region.id
    }

    fun markAt(p: Offset) {
        if (p.x !in model.skinLeft..model.skinRight) return
        if (p.y !in model.skinTop..model.skinBottom) return
        val region = model.regionAt(p.x) ?: return
        activeRegion = region.id
        if (strokes.none { (it - p).getDistance() < 6f }) {
            // 上限 240 点：超出后按 2:1 均匀抽稀，保留首尾（P5.1）
            if (strokes.size >= MAX_STROKES) {
                val tail = strokes.last()
                val kept = ArrayList<Offset>(strokes.size / 2 + 2)
                kept.add(strokes.first())
                var i = 1
                while (i < strokes.size - 1) {
                    kept.add(strokes[i])
                    i += 2
                }
                kept.add(tail)
                strokes.clear()
                strokes.addAll(kept)
            }
            strokes.add(p)
        }
        mark(region, p)
    }

    fun addScrape(point: Offset) {
        // 垂直方向吸附进可刮擦带，避免鼠标略微偏移就滑出框外
        val clamped = Offset(point.x, point.y.coerceIn(model.skinTop, model.skinBottom))
        val prev = lastScrape
        if (prev == null || (clamped - prev).getDistance() < 0.5f) {
            markAt(clamped)
        } else {
            // 在上一采样点与当前点之间插值补点，快速拖动也不会跳格漏读
            val steps = ((clamped - prev).getDistance() / 5f).toInt().coerceAtLeast(1)
            for (i in 1..steps) {
                val t = i / steps.toFloat()
                markAt(Offset(prev.x + (clamped.x - prev.x) * t, prev.y + (clamped.y - prev.y) * t))
            }
        }
        lastScrape = clamped
    }

    fun finishScrape() {
        if (!scraping) return
        scraping = false
        activeRegion = null
        scope.launch {
            heal.animateTo(0f, tween(420))
            strokes.forEachIndexed { index, point -> if (index % 4 == 0) traces.add(point) }
            while (traces.size > MAX_TRACES) traces.removeAt(0)
            strokes.clear()
            heal.snapTo(1f)
        }
    }

    fun runDemo() {
        scope.launch {
            if (scraping) return@launch
            heal.snapTo(1f)
            strokes.clear()
            val center = (model.skinTop + model.skinBottom) / 2f + 14f
            for (rid in listOf(RegionId.MOUNT, RegionId.GLASS, RegionId.APERTURE, RegionId.AF_MOTOR, RegionId.OIS)) {
                val region = model.byId(rid)
                activeRegion = region.id
                scraping = true
                for (row in listOf(-32f, 0f, 32f)) {
                    var x = region.xStart + 6f
                    while (x < region.xEnd - 6f) {
                        val point = Offset(x, center + row)
                        strokes.add(point)
                        mark(region, point)
                        x += 9f
                        delay(30)
                    }
                }
            }
            delay(10000)
            finishScrape()
            // 刮擦演示收尾后接一段位姿演示：录屏无人操作也能展示「面板可拖动 + 撞界钳制 + 平滑复位」
            onAutoDemoEnd()
        }
    }

    LaunchedEffect(model.key) {
        delay(autoStartDelayMs)
        if (traces.isEmpty() && !scraping) runDemo()
    }

    LaunchedEffect(scraping, activeRegion) {
        if (!scraping) return@LaunchedEffect
        val region = activeRegion?.let { model.byId(it) } ?: return@LaunchedEffect
        val pattern = region.hapticPattern()
        beatClock.start(SystemClock.uptimeMillis(), pattern.intervalMs)
        var index = 0L
        while (scraping) {
            val skip = pattern.skipEvery > 0 && index % pattern.skipEvery == pattern.skipEvery - 1L
            val firedAt = SystemClock.uptimeMillis()
            if (!skip) {
                runCatching {
                    haptic.feedback(
                        HandControllerHapticType.custom(
                            pattern.level,
                            pattern.freqHz,
                            pattern.durationMs,
                        ),
                        HandController.Right,
                    )
                }
                Log.i(BEAT_TAG, "haptic idx=$index at=$firedAt fraction=${beatClock.fraction(firedAt)}")
            }
            index++
            // 按绝对拍点对齐，而非 delay(interval) 累加；错过的拍直接跳过
            val nextAt = beatClock.advanceTo(beatClock.beatAt(index), SystemClock.uptimeMillis())
            delay(maxOf(0L, nextAt - SystemClock.uptimeMillis()))
        }
    }

    // 音源实体随分区横向移动；PCM 合成复用分区的频率、磨损和拆修参数
    LaunchedEffect(scraping, activeRegion, model.key) {
        val region = activeRegion?.let { model.byId(it) }
        if (scraping && region != null) {
            val center = (region.xStart + region.xEnd) * 0.5f
            val progress = (center - model.skinLeft) / (model.skinRight - model.skinLeft)
            audio.start(region, (progress - 0.5f) * 0.64f)
        } else {
            audio.stop()
        }
    }

    // P5.3 帧时间埋点：连续采 300 帧打 p50/p95，供性能验收对照
    LaunchedEffect(Unit) {
        val deltas = ArrayList<Long>(920)
        var prev = 0L
        while (deltas.size < 900) {
            withFrameNanos { now ->
                if (prev != 0L) deltas.add(now - prev)
                prev = now
            }
        }
        deltas.sort()
        val p50 = deltas[deltas.size / 2] / 1_000_000.0
        val p95 = deltas[(deltas.size * 95) / 100] / 1_000_000.0
        Log.i("FrameStats", "p50=%.2fms p95=%.2fms n=%d".format(p50, p95, deltas.size))
    }

    // 环境背景以 4.4 秒一轮缓慢呼吸；与触觉频率解耦，避免高对比局部闪烁
    LaunchedEffect(scraping) {
        if (!scraping) {
            pulse.animateTo(0f, tween(900, easing = FastOutSlowInEasing))
            return@LaunchedEffect
        }
        while (scraping) {
            pulse.animateTo(1f, tween(2200, easing = FastOutSlowInEasing))
            pulse.animateTo(0f, tween(2200, easing = FastOutSlowInEasing))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val w = maxWidth.value
        val h = maxHeight.value
        val scale = min(w / LensSpec.DESIGN_W, h / LensSpec.DESIGN_H) * CONTENT_ZOOM
        val originX = (w - LensSpec.DESIGN_W * scale) / 2f
        val originY = (h - LensSpec.DESIGN_H * scale) / 2f

        val readRegions = model.regions.filter { (coverage[it.id] ?: 0f) >= READ_THRESHOLD }

        Box(
            modifier = Modifier.fillMaxSize(),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(scale, originX, originY, model.key) {
                        val pxScale = scale * density.density
                        val oxPx = originX * density.density
                        val oyPx = originY * density.density
                        val midYPx = oyPx + (model.top + model.bottom) / 2f * pxScale
                        val bodyCenterPx = Offset(
                            oxPx + (model.left + model.right) / 2f * pxScale,
                            midYPx,
                        )
                        // 逆向还原与绘制完全一致的三层变换：scale(zoom) → rotate(pitch) → scale(sx)
                        fun toDesign(value: Offset): Offset {
                            val zoomPivotPx = locked?.let { id ->
                                val region = model.byId(id)
                                Offset(
                                    oxPx + (region.xStart + region.xEnd) / 2f * pxScale,
                                    midYPx,
                                )
                            } ?: bodyCenterPx
                            return ViewMapping(
                                scale = pxScale,
                                originX = oxPx,
                                originY = oyPx,
                                bodyCenter = bodyCenterPx,
                                zoomPivot = zoomPivotPx,
                                zoom = zoom,
                                pitchDeg = pitch,
                                yawDeg = yaw,
                            ).screenToDesign(value)
                        }
                        detectDragGestures(
                            onDragStart = { position ->
                                val point = toDesign(position)
                                // 带容差的命中判定：轻微越过边界也按刮擦处理，减少误触发旋转
                                val hit = point.x in (model.skinLeft - 8f)..(model.skinRight + 8f) &&
                                    point.y in (model.skinTop - 18f)..(model.skinBottom + 18f)
                                scraping = hit
                                if (scraping) {
                                    lastScrape = null
                                    addScrape(point)
                                    // 用户第一次真正下刀 → 收起引导，避免气泡挡着他刮
                                    onScrapeStart()
                                } else {
                                    locked = null
                                }
                            },
                            onDrag = { change, amount ->
                                if (scraping) {
                                    addScrape(toDesign(change.position))
                                } else {
                                    yaw = ((yaw + amount.x * 0.30f + 180f) % 360f + 360f) % 360f - 180f
                                    pitch = (pitch + amount.y * 0.10f).coerceIn(-22f, 22f)
                                }
                            },
                            onDragEnd = { finishScrape(); lastScrape = null },
                            onDragCancel = { finishScrape(); lastScrape = null },
                        )
                    },
            ) {
                drawScene(
                    model = model,
                    yaw = yaw,
                    pitch = pitch,
                    strokes = strokes,
                    traces = traces,
                    coverage = coverage,
                    lockedId = locked,
                    zoom = zoom,
                    heal = heal.value,
                    pulseLevel = pulse.value,
                    beatFraction = beatFraction,
                    scraping = scraping,
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LensMark()
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(text = "LENS VERDICT", color = Ink.Primary, fontSize = 11.sp)
                            Text(text = "镜头验收台 · v0.6", color = Ink.Tertiary, fontSize = 10.sp)
                        }
                    }
                    Text(
                        text = "剖面触读 · 精密商品验货台",
                        color = Ink.Primary,
                        fontSize = 28.sp,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    Text(
                        text = "刮擦镜筒 → 透视剖面 + 触觉编码 → 松手愈合",
                        color = TextDim,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = "02 / 验货台", color = Accent, fontSize = 14.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = if (readRegions.isEmpty()) "—" else "${readRegions.size}",
                            color = when {
                                readRegions.isEmpty() -> Ink.Tertiary
                                readRegions.any { it.flagged } -> Warn
                                else -> Pass
                            },
                            fontSize = 54.sp,
                        )
                        Text(
                            text = " / 5",
                            color = Ink.Tertiary,
                            fontSize = 20.sp,
                            modifier = Modifier.padding(bottom = 9.dp),
                        )
                    }
                }
            }

            // 极简 3D 标注：紧凑横条，避免压住镜身
            val detailId = locked ?: lastRead
            detailId?.let { id ->
                val region = model.byId(id)
                val tint = if (region.flagged) Warn else Accent
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 152.dp)
                        .background(Color(0xF7FBF7F1), RoundedCornerShape(12.dp))
                        .border(1.dp, tint.copy(alpha = 0.38f), RoundedCornerShape(12.dp))
                        .clickable { locked = if (locked == id) null else id }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(
                                text = "${region.id.displayName}${if (locked == id) " · 已锁定" else ""}",
                                color = if (region.flagged) Warn else Ink.Primary,
                                fontSize = 15.sp,
                            )
                            Text(
                                text = "${region.wearText} · ${region.repairText}",
                                color = TextDim,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(20.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(text = region.toleranceText, color = Accent, fontSize = 13.sp)
                            Text(
                                text = "脉冲 ${region.hapticFreqHz}Hz · ${region.pulseRateHz.toInt()}次/秒",
                                color = TextDim,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }

            val chips = listOf(
                Triple("原厂", HapticPattern(130, 320, 25, 70L, 0), "原厂：规律 · 中高频 · 轻强度"),
                Triple("轻磨损", HapticPattern(190, 200, 45, 110L, 0), "轻磨损：规律 · 中频 · 中强度"),
                Triple("拆修", HapticPattern(220, 110, 60, 140L, 3), "拆修：跳拍 · 低频 · 强脉冲"),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(28.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    model.regions.forEach { region ->
                        val cov = (coverage[region.id] ?: 0f).coerceIn(0f, 1f)
                        val read = cov >= READ_THRESHOLD
                        val tint = when {
                            read && region.flagged -> Warn
                            read -> Pass
                            else -> Ink.Tertiary
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = region.id.displayName,
                                    color = Ink.Secondary,
                                    fontSize = 10.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(text = "${(cov * 100).toInt()}%", color = tint, fontSize = 10.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .padding(top = 5.dp)
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .background(Card.Edge, RoundedCornerShape(2.dp)),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(cov)
                                        .fillMaxHeight()
                                        .background(tint, RoundedCornerShape(2.dp)),
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.padding(top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "触觉校准", color = TextDim, fontSize = 14.sp)
                    chips.forEach { (label, pattern, description) ->
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .background(Card.Inner, RoundedCornerShape(8.dp))
                                .border(1.dp, Accent.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                                .clickable {
                                    hint = description
                                    scope.launch {
                                        repeat(4) {
                                            runCatching {
                                                haptic.feedback(
                                                    HandControllerHapticType.custom(
                                                        pattern.level,
                                                        pattern.freqHz,
                                                        pattern.durationMs,
                                                    ),
                                                    HandController.Right,
                                                )
                                            }
                                            delay(pattern.intervalMs)
                                        }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(text = label, color = Ink.Primary, fontSize = 14.sp)
                        }
                    }
                }
                Text(
                    text = hint,
                    color = TextDim,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}
