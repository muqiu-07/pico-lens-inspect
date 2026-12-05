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
internal fun StageDockPanel(
    model: LensModel,
    coverage: Map<RegionId, Float>,
    poseDemoRunning: Boolean,
    onPoseDemo: () -> Unit,
    onGenerateReport: () -> Unit,
) {
    val readCount = model.regions.count { (coverage[it.id] ?: 0f) >= READ_THRESHOLD }
    val canGenerate = readCount > 0
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Card.Top, Card.Bottom)),
                RoundedCornerShape(20.dp),
            )
            .border(1.dp, Card.Edge, RoundedCornerShape(20.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 30.dp, vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // 左：已读计数 + 五分区圆点
            Row(
                modifier = Modifier.weight(2f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(text = "已读", color = TextDim, fontSize = 12.sp)
                    Text(text = "$readCount/5", color = Ink.Primary, fontSize = 30.sp)
                }
                Spacer(modifier = Modifier.width(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    model.regions.forEach { region ->
                        val read = (coverage[region.id] ?: 0f) >= READ_THRESHOLD
                        val color = when {
                            read && region.flagged -> Warn
                            read -> Accent
                            else -> Card.Edge
                        }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(color, CircleShape),
                        )
                    }
                }
            }

            // 中：五段进度条
            Column(modifier = Modifier.weight(3f)) {
                Text(text = "剖面触读进度", color = TextDim, fontSize = 11.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    model.regions.forEach { region ->
                        val read = (coverage[region.id] ?: 0f) >= READ_THRESHOLD
                        val color = when {
                            read && region.flagged -> Warn
                            read -> Accent
                            else -> Color(0x1A000000)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .background(color, RoundedCornerShape(3.dp)),
                        )
                    }
                }
            }

            // 右：位姿演示 + 主 CTA
            Row(
                modifier = Modifier.weight(2f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .background(Card.InnerHi, RoundedCornerShape(14.dp))
                        .border(1.dp, Card.Edge, RoundedCornerShape(14.dp))
                        .clickable(enabled = !poseDemoRunning, onClick = onPoseDemo),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (poseDemoRunning) "演示中…" else "位姿演示",
                        color = if (poseDemoRunning) TextDim else Ink.Primary,
                        fontSize = 14.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1.5f)
                        .height(44.dp)
                        .background(
                            if (canGenerate) Accent else Card.Inner,
                            RoundedCornerShape(14.dp),
                        )
                        .clickable(enabled = canGenerate, onClick = onGenerateReport),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "生成验收报告",
                        color = if (canGenerate) Ink.OnAccent else TextDim,
                        fontSize = 15.sp,
                    )
                }
            }
        }
    }
}
