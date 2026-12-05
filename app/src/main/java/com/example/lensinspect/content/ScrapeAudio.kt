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

internal class SpatialScrapeAudio {
    private data class SoundProfile(
        val freqHz: Int,
        val wear: Int,
        val repaired: Boolean,
        val f1Hz: Float,
        val f2Hz: Float,
        val amHz: Float,
    )

    /** 手写 RBJ 带通 biquad，只由音频回调线程访问。 */
    private class Biquad {
        private var b0 = 1f
        private var b1 = 0f
        private var b2 = 0f
        private var a1 = 0f
        private var a2 = 0f
        private var x1 = 0f
        private var x2 = 0f
        private var y1 = 0f
        private var y2 = 0f

        fun setBandpass(freqHz: Float, q: Float) {
            val w0 = 2.0 * PI * freqHz / SAMPLE_RATE
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            b0 = (alpha / a0).toFloat()
            b1 = 0f
            b2 = (-alpha / a0).toFloat()
            a1 = (-2.0 * cos(w0) / a0).toFloat()
            a2 = ((1.0 - alpha) / a0).toFloat()
        }

        fun process(input: Float): Float {
            val output = b0 * input + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = input
            y2 = y1
            y1 = output
            return output
        }
    }

    private var source: Entity? = null
    private var controller: AudioStreamPlayerController? = null

    @Volatile
    private var profile = SoundProfile(320, 0, false, 4_000f, 6_000f, 0f)

    @Volatile
    private var audible = false

    @Volatile
    private var ringPending = false

    // 以下状态只由音频回调线程访问
    private val random = Random(0x1E05)
    private val formantA = Biquad()
    private val formantB = Biquad()
    private var appliedF1 = 0f
    private var appliedF2 = 0f
    private var phase = 0.0
    private var filteredNoise = 0f
    private var envelope = 0f
    private var ringing = 0f
    private var ringSamplesLeft = 0
    private var frameIndex = 0L
    private var pcmLogged = false

    fun attach(content: SpatialViewContent) {
        if (source != null) return
        runCatching {
            val audioSource = Entity().apply {
                setName("inspection_scrape_audio")
                components[TransformComponent::class.java] = TransformComponent().apply {
                    setPosition(Vector3(0f, 1.35f, -1.18f))
                }
                components[ObjectAudioComponent::class.java] = ObjectAudioComponent().apply {
                    volume = 0.7f
                    reverbVolume = 0.04f
                    distanceAttenuationMode = DistanceAttenuationMode.FIXED
                }
            }
            content.addEntity(audioSource)
            source = audioSource

            val config = AudioStreamConfig(
                AudioChannelLayoutType.STANDARD,
                "",
                AudioChannelLayout.OUTPUT_LAYOUT_MONO,
                AmbisonicsType.NONE,
                AudioFormat(
                    AudioFormat.AudioChannelDataType.INT16,
                    SAMPLE_RATE,
                    true,
                    true,
                ),
            )
            controller = audioSource.prepareAudioStream(
                config,
                object : AudioStreamDataCallback {
                    override fun onMoreData(data: AudioStreamBufferData) = fillPcm(data)
                },
            )
            Log.i(TAG, "audio stream attached, controller=${controller != null}")
        }.onFailure {
            Log.e(TAG, "audio stream attach failed", it)
        }
    }

    fun start(region: LensRegion, x: Float) {
        Log.i(TAG, "start request ${region.id}, source=${source != null}, controller=${controller != null}")
        val formant = formantsFor(region.id)
        profile = SoundProfile(
            freqHz = region.hapticFreqHz,
            wear = region.wear,
            repaired = region.repaired,
            f1Hz = formant.first,
            f2Hz = formant.second,
            amHz = formant.third,
        )
        source?.components?.get(TransformComponent::class.java)?.setPosition(
            Vector3(x, 1.35f, -1.18f)
        )
        audible = true
        val player = controller
        if (player == null) {
            Log.w(TAG, "start deferred: controller not ready")
            return
        }
        runCatching {
            val wasPlaying = player.isPlaying()
            if (!wasPlaying) player.play()
            Log.i(
                TAG,
                "start ${region.id}, wasPlaying=$wasPlaying, playing=${player.isPlaying()}, " +
                    "freq=${region.hapticFreqHz}, wear=${region.wear}, x=$x",
            )
        }.onFailure {
            Log.e(TAG, "audio stream start failed", it)
        }
    }

    fun stop() {
        if (!audible) return
        audible = false
        // 松手后由音频线程续上一段 250ms、τ≈320ms 的振铃尾音
        ringPending = true
        Log.i(TAG, "stop")
    }

    fun close() {
        audible = false
        runCatching { controller?.close() }.onFailure {
            Log.w(TAG, "audio stream close failed", it)
        }
        controller = null
        source = null
    }

    private fun fillPcm(data: AudioStreamBufferData) {
        val buffer = data.buffer
        val current = profile
        if (current.f1Hz != appliedF1 || current.f2Hz != appliedF2) {
            formantA.setBandpass(current.f1Hz, 2.2f)
            formantB.setBandpass(current.f2Hz, 3.0f)
            appliedF1 = current.f1Hz
            appliedF2 = current.f2Hz
        }
        if (ringPending) {
            ringPending = false
            ringing = envelope * 0.10f
            ringSamplesLeft = (RING_DURATION_S * SAMPLE_RATE).toInt()
        }
        buffer.clear()
        buffer.order(ByteOrder.LITTLE_ENDIAN)
        repeat(data.frameCount.toInt()) {
            val target = if (audible) 1f else 0f
            envelope += (target - envelope) * if (audible) ATTACK_COEF else RELEASE_COEF

            val white = random.nextFloat() * 2f - 1f
            val brightness = 0.08f + current.freqHz / 320f * 0.28f + current.wear / 100f * 0.08f
            filteredNoise += brightness * (white - filteredNoise)

            // 双共振峰：两段手写 biquad 塑造分区的金属 / 玻璃 / 线圈音色
            val formant = formantA.process(white) * 0.9f + formantB.process(white) * 0.6f
            val am = if (current.amHz > 0f) {
                val t = frameIndex / SAMPLE_RATE.toDouble()
                (1f + 0.35f * sin(2.0 * PI * current.amHz * t)).toFloat()
            } else {
                1f
            }

            // 刻意可听化映射：音高 = 触觉基频 ×4，抬到人耳中频段；常数不改，只做文档化对照
            phase = (phase + current.freqHz * 4.0 / SAMPLE_RATE) % 1.0
            val tone = sin(phase * 2.0 * PI).toFloat()

            if (ringSamplesLeft > 0) {
                ringing *= RING_DECAY
                ringSamplesLeft--
            }
            val ringTone =
                (sin(phase * 2.0 * PI) * 0.7 + sin(phase * 4.0 * PI) * 0.3).toFloat() * ringing

            // 有拆修史的分区每 400ms 插入一个 100ms 的低音量间歇
            val gate = if (current.repaired && frameIndex % 19_200L >= 14_400L) 0.18f else 1f
            val texture = filteredNoise * 0.42f +
                white * (0.02f + current.wear * 0.00025f) +
                formant * 0.85f * am +
                tone * 0.07f
            val gain = (0.14f + current.wear * 0.0012f) * gate * envelope
            val sample = (texture * gain + ringTone).coerceIn(-1f, 1f)
            buffer.putShort((sample * Short.MAX_VALUE).toInt().toShort())
            frameIndex++
        }
        if (!pcmLogged && data.frameCount > 0) {
            pcmLogged = true
            Log.i(TAG, "pcm callback frames=${data.frameCount}, audible=$audible, envelope=$envelope")
        }
    }

    private fun formantsFor(id: RegionId): Triple<Float, Float, Float> = when (id) {
        RegionId.MOUNT -> Triple(1_800f, 3_200f, 0f)
        RegionId.GLASS -> Triple(4_000f, 6_000f, 0f)
        RegionId.APERTURE -> Triple(2_400f, 4_800f, 0f)
        RegionId.AF_MOTOR -> Triple(900f, 1_600f, 7f)
        RegionId.OIS -> Triple(600f, 1_200f, 5f)
    }

    private companion object {
        const val TAG = "LensAudio"
        const val SAMPLE_RATE = 48_000
        const val RING_DURATION_S = 0.25

        // 起音 8ms / 释放 240ms / 尾音 τ≈320ms
        val ATTACK_COEF = (1.0 - exp(-1.0 / (0.008 * SAMPLE_RATE))).toFloat()
        val RELEASE_COEF = (1.0 - exp(-1.0 / (0.240 * SAMPLE_RATE))).toFloat()
        val RING_DECAY = exp(-1.0 / (0.320 * SAMPLE_RATE)).toFloat()
    }
}
