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
internal fun RightPanelHost(
    model: LensModel,
    coverage: Map<RegionId, Float>,
    lastRecord: InspectionRecordV2?,
    history: List<InspectionRecordV2>,
    page: RightPage,
    onPage: (RightPage) -> Unit,
    onGenerateReport: () -> Unit,
    onExport: (InspectionRecordV2) -> Unit,
) {
    // 换页淡入：内容立即替换、alpha 0.35→1，180ms。比交叉淡出少一层合成，
    // 在模拟器 2K 面板上也没测出掉帧。
    val fade = remember { Animatable(1f) }
    LaunchedEffect(page, model.key) {
        fade.snapTo(0.35f)
        fade.animateTo(1f, tween(180))
    }
    val tabs: @Composable () -> Unit = { RightTabs(page, onPage) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade.value },
    ) {
        when (page) {
            RightPage.REPORT -> InspectionReportPanel(
                model = model,
                coverage = coverage,
                lastRecord = lastRecord,
                history = history,
                tabs = tabs,
                onGenerateReport = onGenerateReport,
                onExport = onExport,
            )

            RightPage.COMPARE -> ComparePanel(
                initialKey = model.key,
                tabs = tabs,
                onPage = onPage,
            )

            RightPage.ASSIST -> AssistantPanel(
                model = model,
                coverage = coverage,
                tabs = tabs,
            )
        }
    }
}

/**
 * 验收助手：完全本地规则推理，不联网、不新增依赖。
 * 三类追问覆盖「能不能过 / 该复检哪一处 / 后续磨损」——与右栏数据同源，答案随刮擦实时变化。
 */

@Composable
internal fun AssistantPanel(
    model: LensModel,
    coverage: Map<RegionId, Float>,
    tabs: @Composable () -> Unit,
) {
    val read = model.regions.filter { (coverage[it.id] ?: 0f) >= READ_THRESHOLD }
    val flagged = read.filter { it.flagged }
    var picked by remember(model.key) { mutableStateOf(0) }

    val questions = listOf("这台能不能过？", "最该复检哪一处？", "再拍 5k 次会怎样？")
    val answers = listOf(
        when {
            read.isEmpty() -> "还没开始读。刮开任意一个分区，我就能给出判断。"
            read.size < model.regions.size -> {
                val missing = model.regions.filter { r -> read.none { it.id == r.id } }
                "现在还不能下结论：${missing.size} 个分区没读（${missing.joinToString("、") { it.id.displayName }}）。" +
                    if (flagged.isEmpty()) {
                        "已读的 ${read.size} 项都在公差内。"
                    } else {
                        "已读的 ${read.size} 项里有 ${flagged.size} 处超阈值：${flagged.joinToString("、") { "${it.id.displayName} ${it.wear}%" }}。"
                    }
            }
            flagged.isEmpty() -> {
                val t = read.maxBy { it.wear }
                "可以放行。五项全部在公差内，最接近上限的是 ${t.id.displayName}（磨损 ${t.wear}%）。建议归档为「初检通过」。"
            }
            else -> {
                val w = flagged.maxBy { it.wear }
                "不建议直接放行。${flagged.size} 处超阈值：${flagged.joinToString("、") { "${it.id.displayName} ${it.wear}%" }}；" +
                    "其中 ${w.id.displayName} 最严重（磨损 ${w.wear}%${if (w.repaired) "，且有拆修史" else ""}）。"
            }
        },
        run {
            val t = flagged.maxByOrNull { it.wear } ?: read.maxByOrNull { it.wear }
            if (t == null) {
                "先刮开至少一个分区。"
            } else {
                "${t.id.displayName}：磨损 ${t.wear}%，${if (t.repaired) "有拆修史" else "无拆修史"}，${t.toleranceText}。" +
                    if (t.flagged) "已超 65% 阈值，建议优先复检。" else "当前未超阈值，但已是本机最高，属重点关注项。"
            }
        },
        run {
            val t = read.maxByOrNull { it.wear }
            if (t == null) {
                "先刮开至少一个分区。"
            } else {
                val w5 = projectWear(t.wear, 5000)
                val w20 = projectWear(t.wear, 20000)
                "${t.id.displayName} 是磨损最高、增长最快的位置：现在 ${t.wear}%，再拍 5k 次约 ${w5}%，20k 次约 ${w20}%。" +
                    if (w5 >= 65) "5k 次后就会进入复查区，建议在那之前安排拆检。" else "短期内仍在公差内，可按正常周期送检。"
            }
        },
    )

    SidePanel(
        eyebrow = "03 / AI ASSISTANT",
        title = "验收助手",
        subtitle = "本地规则推理 · 不联网 · 数据不出设备",
        tabs = tabs,
    ) {
        questions.forEachIndexed { i, q ->
            val active = i == picked
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .background(
                        if (active) Brand.Accent.copy(alpha = 0.10f) else Card.Inner,
                        RoundedCornerShape(10.dp),
                    )
                    .clickable { picked = i }
                    .padding(horizontal = 13.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = q,
                    color = if (active) Brand.Accent else Ink.Primary,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (active) "●" else "○",
                    color = if (active) Brand.Accent else Ink.Tertiary,
                    fontSize = 11.sp,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Card.InnerHi, RoundedCornerShape(14.dp))
                .padding(16.dp),
        ) {
            Column {
                Text(text = questions[picked], color = Ink.Secondary, fontSize = 11.sp)
                Text(
                    text = foldLines(answers[picked]),
                    color = Ink.Primary,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .padding(top = 9.dp)
                        .fillMaxWidth(),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = foldLines("结论来自当前机型的磨损参数与已读分区，不构成正式质检判定。", 22),
            color = Ink.Tertiary,
            fontSize = 10.sp,
        )
    }
}

@Composable
internal fun InspectionReportPanel(
    model: LensModel,
    coverage: Map<RegionId, Float>,
    lastRecord: InspectionRecordV2?,
    history: List<InspectionRecordV2>,
    tabs: @Composable () -> Unit,
    onGenerateReport: () -> Unit,
    onExport: (InspectionRecordV2) -> Unit,
) {
    val readRegions = model.regions.filter { (coverage[it.id] ?: 0f) >= READ_THRESHOLD }
    val flaggedRegions = readRegions.filter { it.flagged }
    val previousRecord = lastRecord?.let { current ->
        history.firstOrNull { it.modelKey == current.modelKey && it.id != current.id }
    }
    var showBasis by remember(lastRecord?.id) { mutableStateOf(true) }

    SidePanel(
        eyebrow = "03 / INSPECTION REPORT",
        title = model.name,
        subtitle = model.spec,
        tabs = tabs,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (lastRecord == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Card.InnerHi, RoundedCornerShape(14.dp))
                        .padding(16.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text(text = "已读分区", color = TextDim, fontSize = 13.sp)
                            Text(
                                text = "${readRegions.size}/5",
                                color = Accent,
                                fontSize = 30.sp,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(text = "重点复查", color = TextDim, fontSize = 13.sp)
                            Text(
                                text = "${flaggedRegions.size} 处",
                                color = if (flaggedRegions.isEmpty()) Ink.Primary else Warn,
                                fontSize = 24.sp,
                                modifier = Modifier.padding(top = 7.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    RegionCategory.entries.forEach { category ->
                        val regions = model.regions.filter { it.id.category == category }
                        val readCount = regions.count { (coverage[it.id] ?: 0f) >= READ_THRESHOLD }
                        Text(
                            text = "${category.displayName} $readCount/${regions.size}",
                            color = TextDim,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(end = 14.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            model.regions.forEach { region ->
                val read = (coverage[region.id] ?: 0f) >= READ_THRESHOLD
                val marker = when {
                    read && region.flagged -> "◉ 复查"
                    read -> "● 已检"
                    else -> "○ 待检"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = if (read && region.flagged) 8.dp else 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (read && region.flagged) {
                        WearMacro(region = region, modifier = Modifier.size(60.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Column {
                        Text(text = region.id.displayName, color = Ink.Primary, fontSize = 13.sp)
                        if (read && region.flagged) {
                            Text(
                                text = "${region.wearText} · 特写 ×3",
                                color = Brand.Warn,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = marker,
                        color = when {
                            read && region.flagged -> Warn
                            read -> Accent
                            else -> TextDim
                        },
                        fontSize = 12.sp,
                    )
                }
            }
            if (readRegions.isEmpty()) {
                // 引导型空状态：给下一步动作，而不是只报「不能生成」
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .background(Card.Inner, RoundedCornerShape(12.dp))
                        .padding(13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LensMark(tint = Accent)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(text = "先去中间镜身刮开一处", color = Ink.Primary, fontSize = 12.sp)
                        Text(
                            text = foldLines("横向拖动即可；单个分区读满 22% 才计入已检", 20),
                            color = TextDim,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        } else {
            val pass = lastRecord.verdict == Verdict.PASS
            val titleColor = if (pass) Brand.Pass else verdictColor(lastRecord.verdict)
            val bodyColor = if (pass) Pass else Ink.Primary
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (pass) Color(0xFFE7F0EA) else Card.Inner, RoundedCornerShape(12.dp))
                    .border(
                        1.dp,
                        if (pass) Brand.Pass.copy(alpha = 0.35f) else verdictColor(lastRecord.verdict).copy(alpha = 0.45f),
                        RoundedCornerShape(12.dp),
                    )
                    .padding(14.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = lastRecord.verdict.label,
                            color = titleColor,
                            fontSize = 20.sp,
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "已检 ${lastRecord.readCount}/${lastRecord.totalRegions}",
                            color = if (pass) Ink.Secondary else TextDim,
                            fontSize = 11.sp,
                        )
                    }
                    Text(
                        text = foldLines(lastRecord.conclusionText, 18),
                        color = bodyColor,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 5.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    lastRecord.regions.forEach { finding ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = finding.summaryLine,
                                    color = if (finding.flagged) Warn else bodyColor,
                                    fontSize = 12.sp,
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                Text(
                                    text = when {
                                        finding.flagged -> "复查"
                                        finding.read -> "已检"
                                        else -> "未检"
                                    },
                                    color = when {
                                        finding.flagged -> Warn
                                        finding.read -> if (pass) Brand.Pass else Accent
                                        else -> TextDim
                                    },
                                    fontSize = 11.sp,
                                )
                            }
                            // A4：把「为什么复查」摊到每一行，不需要点开就能核对
                            if (finding.flagged) {
                                Text(
                                    text = foldLines("依据：${finding.basisText}", 22),
                                    color = Warn.copy(alpha = 0.90f),
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                        }
                    }

                    lastRecord.wearDeltaFromPrevious?.let { delta ->
                        val sign = if (delta >= 0) "+" else ""
                        val previousWear = previousRecord?.maxReadWear
                        val compare = if (previousWear != null) {
                            "上次 ${recordTime(previousRecord)} · 最高磨损 $previousWear% → ${lastRecord.maxReadWear}%（$sign$delta）"
                        } else {
                            "较上次 $sign$delta% 磨损"
                        }
                        Text(
                            text = compare,
                            color = if (pass) Ink.Secondary else TextDim,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    val current = lastRecord.maxReadWear
                    val projected = listOf(
                        "当前" to current,
                        "再 5k" to projectWear(current, 5_000),
                        "再 20k" to projectWear(current, 20_000),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        projected.forEach { (label, value) ->
                            Column(modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .background(Color(0x1A000000), RoundedCornerShape(2.dp)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((value / 100f).coerceIn(0.04f, 1f))
                                            .fillMaxHeight()
                                            .background(
                                                Brush.horizontalGradient(listOf(Accent, Warn)),
                                                RoundedCornerShape(2.dp),
                                            ),
                                    )
                                }
                                Text(
                                    text = "$label $value%",
                                    color = if (pass) Ink.Secondary else TextDim,
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(top = 3.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "听感映射（刻意可听化 ×4）：卡口 360 · 镜片 1.28k · 光圈 1.04k · 马达 800 · 防抖 600 Hz",
                        color = if (pass) Ink.Secondary else TextDim,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )

                    // A4：判定依据可审查 —— 默认一行摘要，点开给三条规则原文
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 9.dp)
                            .clickable { showBasis = !showBasis },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = "判定依据", color = Ink.Secondary, fontSize = 10.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = lastRecord.basisSummary.line,
                            color = TextDim,
                            fontSize = 9.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (showBasis) "▴" else "▾",
                            color = Ink.Secondary,
                            fontSize = 10.sp,
                        )
                    }
                    if (showBasis) {
                        Column(modifier = Modifier.padding(top = 5.dp)) {
                            Text(
                                text = foldLines("· 磨损 ≥ $FLAG_THRESHOLD% → 复查，超出的整数点记作 pt", 26),
                                color = TextDim,
                                fontSize = 9.sp,
                            )
                            Text(
                                text = foldLines("· 拆修史：有 → 一票复查，与磨损高低无关", 26),
                                color = TextDim,
                                fontSize = 9.sp,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                            Text(
                                text = foldLines("· 未读分区 > 0 → 结论降级为「未完成检验」", 26),
                                color = TextDim,
                                fontSize = 9.sp,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(
                        if (lastRecord == null) Card.Inner else Card.InnerHi,
                        RoundedCornerShape(12.dp),
                    )
                    .border(
                        1.dp,
                        if (lastRecord == null) Color.Transparent else Accent.copy(alpha = 0.35f),
                        RoundedCornerShape(12.dp),
                    )
                    .clickable(enabled = lastRecord != null) { lastRecord?.let(onExport) }
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "导出报告",
                    color = if (lastRecord == null) TextDim else Accent,
                    fontSize = 14.sp,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(
                        if (readRegions.isEmpty()) Card.Inner else Accent.copy(alpha = 0.20f),
                        RoundedCornerShape(12.dp),
                    )
                    .border(
                        1.dp,
                        if (readRegions.isEmpty()) Color.Transparent else Accent.copy(alpha = 0.55f),
                        RoundedCornerShape(12.dp),
                    )
                    .clickable(enabled = readRegions.isNotEmpty(), onClick = onGenerateReport)
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (lastRecord != null) "更新报告" else "生成报告",
                    color = if (readRegions.isEmpty()) TextDim else Accent,
                    fontSize = 14.sp,
                )
            }
        }
    }
}
}
