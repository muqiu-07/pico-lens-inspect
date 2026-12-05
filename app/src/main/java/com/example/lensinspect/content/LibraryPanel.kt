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
internal fun ModelLibraryPanel(
    selectedKey: String,
    history: List<InspectionRecordV2>,
    onSelect: (String) -> Unit,
    onReplayGuide: () -> Unit,
) {
    SidePanel(
        eyebrow = "01 / LENS LIBRARY",
        title = "选择待验镜头",
        subtitle = "载入独立检测数据，开始触读",
    ) {
        // 关于行常驻 header 下方：版本、许可证、数据边界一眼可见，不随历史列表滚走
        Text(
            text = "v1.0.0 · Apache-2.0",
            color = Ink.Tertiary,
            fontSize = 10.sp,
        )
        Text(
            text = "本地规则推理 · 无网络请求 · 数据不出设备",
            color = Ink.Tertiary,
            fontSize = 9.sp,
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .clickable(onClick = onReplayGuide),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "第一次用？看三步引导", color = Accent, fontSize = 11.sp)
            Spacer(modifier = Modifier.weight(1f))
            Text(text = "›", color = Accent, fontSize = 13.sp)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
        LensSpec.models.forEach { item ->
            val selected = item.key == selectedKey
            val shape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (selected) Accent.copy(alpha = 0.15f) else Card.InnerHi,
                        shape,
                    )
                    .border(
                        1.dp,
                        if (selected) Accent.copy(alpha = 0.70f) else Card.Edge,
                        shape,
                    )
                    .clickable { onSelect(item.key) }
                    .padding(16.dp),
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.name,
                            color = if (selected) Accent else Ink.Primary,
                            fontSize = 19.sp,
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = if (selected) "● 当前" else "○",
                            color = if (selected) Accent else TextDim,
                            fontSize = 13.sp,
                        )
                    }
                    Text(
                        text = item.spec,
                        color = TextDim,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "验货历史", color = Ink.Primary, fontSize = 20.sp)
            Spacer(modifier = Modifier.weight(1f))
            Text(text = "${history.size} 条", color = TextDim, fontSize = 13.sp)
        }
        Spacer(modifier = Modifier.height(12.dp))

        if (history.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Card.Inner, RoundedCornerShape(12.dp))
                    .padding(16.dp),
            ) {
                Column {
                    Text(text = "暂无验货记录", color = Ink.Primary, fontSize = 15.sp)
                    Text(
                        text = "生成验收结论后自动归档",
                        color = TextDim,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        } else {
            var expandedKey by remember(selectedKey) { mutableStateOf<String?>(null) }
            val grouped = history.groupBy { it.modelKey }
            // 只保留最近两组：面板可用高度约 825dp，4 组全展开必然溢出（HANDOFF §7.11）
            val groupKeys = LensSpec.models.map { it.key }
                .filter { grouped.containsKey(it) }
                .sortedByDescending { k -> grouped.getValue(k).maxOf { it.timestamp } }
            groupKeys.take(2).forEach { key ->
                val records = grouped.getValue(key)
                val expanded = key == expandedKey
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .background(Card.Inner, RoundedCornerShape(10.dp))
                        .clickable { expandedKey = if (expanded) null else key }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = records.first().modelName, color = Ink.Primary, fontSize = 15.sp)
                    Text(
                        text = " ${records.size} 次",
                        color = Accent,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = if (expanded) "收起" else "展开",
                        color = TextDim,
                        fontSize = 11.sp,
                    )
                }
                if (expanded) {
                    records.take(2).forEach { record ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .background(Card.InnerHi, RoundedCornerShape(8.dp))
                                .clickable { onSelect(record.modelKey) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = recordTime(record),
                                    color = Ink.Primary,
                                    fontSize = 12.sp,
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                Text(
                                    text = record.verdict.label,
                                    color = verdictColor(record.verdict),
                                    fontSize = 12.sp,
                                )
                            }
                            Text(
                                text = "已检 ${record.readCount}/${record.totalRegions} · 复查 ${record.flaggedCount} · ${changeText(record)}",
                                color = TextDim,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
            }
        }

        }
    }

/** 右栏宿主：三个页签共享同一份数据，切换只换内容层。 */
