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

internal val Accent = Brand.Accent
internal val Warn = Brand.Warn
internal val Pass = Brand.Pass
internal val TextDim = Ink.Secondary
internal const val READ_THRESHOLD = 0.22f
internal const val BEAT_TAG = "LensBeat"
/** 中窗内容放大倍率：让镜筒占满面板宽度（V4：纵向占比≥32%）。 */
internal const val CONTENT_ZOOM = 1.45f
/** 刮擦笔画点数上限（P5.1）：超出按 2:1 抽稀，避免长刮时 Path 无限增长。 */
internal const val MAX_STROKES = 240
/** 愈合后残留痕迹上限。 */
internal const val MAX_TRACES = 120
/** 引导完成标记：独立 prefs，清应用数据即回到首次状态。 */
internal const val GUIDE_PREFS = "lens_guide"
internal const val GUIDE_DONE_KEY = "done_v1"

internal fun verdictColor(verdict: Verdict): Color = when (verdict) {
    Verdict.PASS -> Pass
    Verdict.REVIEW -> Warn
    Verdict.INCOMPLETE -> TextDim
}

/** 左栏历史条目的"与上次比"标记。 */

internal fun changeText(record: InspectionRecordV2): String = when {
    record.newFlags.isNotEmpty() -> "新增复查 ${record.newFlags.joinToString("、")}"
    record.wearDeltaFromPrevious == null -> "首次验货"
    record.wearDeltaFromPrevious > 0 -> "较上次 +${record.wearDeltaFromPrevious}% 磨损"
    record.wearDeltaFromPrevious < 0 -> "较上次 ${record.wearDeltaFromPrevious}% 磨损"
    else -> "与上次持平"
}

internal fun recordTime(record: InspectionRecordV2): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(record.timestamp))

/** pico 的 Text 不做自动换行，长句按字数手动折行（14sp 下 16 字约 224dp，小于可用宽度）。 */

internal fun foldLines(text: String, perLine: Int = 16): String =
    if (text.length <= perLine) text else text.chunked(perLine).joinToString("\n")

/**
 * 磨损特写圆（P4-C）：程序化纹理，不使用任何图片资源。
 * 划痕条数随磨损增加（3~5 条），霉斑以 region.id 为种子，保证同一分区每次渲染一致。
 */

@Composable
internal fun WearMacro(region: LensRegion, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val d = size.minDimension
        val r = d / 2f
        val circle = Path().apply { addOval(Rect(0f, 0f, d, d)) }
        clipPath(circle) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF5A5044), Color(0xFF2A241E)),
                    center = Offset(r, r * 0.75f),
                    radius = r,
                ),
                radius = r,
                center = Offset(r, r),
            )
            // 霉斑 / 油污：12 个随机小圆，同分区稳定
            val rnd = Random(region.id.hashCode())
            repeat(12) {
                val cx = rnd.nextFloat() * d
                val cy = rnd.nextFloat() * d
                val rr = d * (0.02f + rnd.nextFloat() * 0.05f)
                drawCircle(
                    color = Color(0xFFD8C6A6).copy(alpha = 0.08f + rnd.nextFloat() * 0.14f),
                    radius = rr,
                    center = Offset(cx, cy),
                )
            }
            // 划痕：条数由磨损决定
            val count = (3 + region.wear / 35).coerceIn(3, 5)
            val denom = (count - 1).coerceAtLeast(1)
            repeat(count) { i ->
                val y0 = d * (0.22f + 0.56f * i / denom)
                val dir = if (i % 2 == 0) 1f else -1f
                val scratch = Path().apply {
                    moveTo(d * 0.06f, y0)
                    quadraticBezierTo(d * 0.42f, y0 + d * 0.10f * dir, d * 0.94f, y0 + d * 0.05f * dir)
                }
                drawPath(
                    path = scratch,
                    color = Color(0xFFF2ECE1).copy(alpha = 0.55f),
                    style = Stroke(width = d * 0.014f + i * d * 0.004f),
                )
            }
        }
        // 局部放大圈
        drawCircle(
            color = Brand.Warn.copy(alpha = 0.35f),
            radius = r - 1f,
            style = Stroke(width = 1.5f),
        )
    }
}

/** 品牌符号：双同心圆 + 缺口，取光圈叶片意象；全 Canvas 绘制，不使用图片资源。 */

@Composable
internal fun LensMark(tint: Color = Brand.Accent) {
    Canvas(modifier = Modifier.size(26.dp)) {
        val d = this.size.minDimension
        val r = d / 2f
        val w = d * 0.070f
        drawArc(
            color = tint,
            startAngle = 34f,
            sweepAngle = 292f,
            useCenter = false,
            topLeft = Offset(w / 2f, w / 2f),
            size = Size(d - w, d - w),
            style = Stroke(w),
        )
        drawCircle(
            color = tint.copy(alpha = 0.55f),
            radius = r * 0.42f,
            style = Stroke(w * 0.8f),
        )
    }
}

/** 面板顶部 56dp 拖拽条：拖动改世界位姿，双击复位。 */

@Composable
internal fun PanelDragBar(
    onDrag: (Float, Float) -> Unit,
    onReset: () -> Unit,
) {
    val view = LocalView.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 10.dp)
                .width(48.dp)
                .height(4.dp)
                .background(TextDim.copy(alpha = 0.4f), RoundedCornerShape(2.dp)),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { view.parent?.requestDisallowInterceptTouchEvent(true) },
                        onDragEnd = { view.parent?.requestDisallowInterceptTouchEvent(false) },
                        onDragCancel = { view.parent?.requestDisallowInterceptTouchEvent(false) },
                    ) { change, amount ->
                        change.consume()
                        onDrag(amount.x, amount.y)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { onReset() })
                },
        )
    }
}

/** 给任意面板内容叠加拖拽条，不改变原有内部布局。 */

@Composable
internal fun PanelChrome(
    onDrag: (Float, Float) -> Unit,
    onReset: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        content()
        PanelDragBar(onDrag = onDrag, onReset = onReset)
    }
}

@Composable
internal fun SidePanel(
    eyebrow: String,
    title: String,
    subtitle: String,
    tabs: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val outerShape = RoundedCornerShape(26.dp)
    val innerShape = RoundedCornerShape(17.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Card.Rim, outerShape)
            .padding(11.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(Card.Top, Card.Bottom)),
                    innerShape,
                ),
        ) {
            // 顶端 1dp 白渐隐线：卡片上沿受光
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, Color(0xB3FFFFFF), Color.Transparent),
                        ),
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(26.dp),
            ) {
                Text(text = eyebrow, color = Accent, fontSize = 13.sp)
                Text(
                    text = title,
                    color = Ink.Primary,
                    fontSize = 27.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    text = subtitle,
                    color = Ink.Secondary,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 6.dp, bottom = if (tabs == null) 24.dp else 16.dp),
                )
                tabs?.invoke()
                content()
            }
        }
    }
}
