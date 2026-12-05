package com.example.lensinspect.content

/** 镜头被刮擦后可读的五个语义分区。 */
enum class RegionId(val displayName: String) {
    MOUNT("卡口螺纹"),
    GLASS("镜片组"),
    APERTURE("光圈叶片"),
    AF_MOTOR("对焦马达"),
    OIS("防抖组件"),
}

/** 分区所属部件类别，用于把已读项按类别归档。 */
enum class RegionCategory(val displayName: String) {
    OPTICAL("光学件"),
    MECHANICAL("机械件"),
}

val RegionId.category: RegionCategory
    get() = when (this) {
        RegionId.GLASS, RegionId.APERTURE -> RegionCategory.OPTICAL
        RegionId.MOUNT, RegionId.AF_MOTOR, RegionId.OIS -> RegionCategory.MECHANICAL
    }

/**
 * 一个分区的验货数据。触觉编码规则：
 * - hapticFreqHz -> 脉冲基频，对应精度/公差等级（光学中高频，机械低频）
 * - wear         -> 脉冲强度
 * - repaired     -> 节奏是否规律（拆修史会插入不规则间歇）
 */
data class LensRegion(
    val id: RegionId,
    val xStart: Float,
    val xEnd: Float,
    val toleranceMm: Float,
    val wear: Int,
    val repaired: Boolean,
    val hapticFreqHz: Int,
    val pulseRateHz: Float,
    val note: String,
) {
    val basis: FlagBasis get() = flagBasisOf(wear, repaired)
    val flagged: Boolean get() = basis.triggered
    val toleranceText: String get() = "公差 ±%.2f mm".format(toleranceMm)
    val wearText: String get() = "磨损 $wear%"
    val repairText: String get() = if (repaired) "拆修史：有" else "拆修史：无"
    /** 形如 `磨损 78% ≥ 阈值 65%（超 13 pt），且有拆修史`。 */
    val reasonText: String get() = basis.describe(wear)
}

/**
 * 一款可验货的镜头。几何参数同时决定 3D 造型（镜身长度、粗细、镜片数量），
 * 五个分区的磨损/拆修数据决定触觉编码与验收结论。
 */
class LensModel(
    val key: String,
    val name: String,
    val spec: String,
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
    val elementCount: Int,
    wearProfile: List<Int>,
    private val mountRepaired: Boolean,
    private val oisRepaired: Boolean,
) {
    val skinLeft = left + 64f
    val skinRight = right - 44f
    val skinTop = top + 12f
    val skinBottom = skinTop + 112f

    val regions: List<LensRegion> = run {
        val slice = (skinRight - skinLeft) / 5f
        RegionId.entries.mapIndexed { index, id ->
            val wear = wearProfile[index]
            val repaired = when (id) {
                RegionId.MOUNT -> mountRepaired
                RegionId.OIS -> oisRepaired
                else -> false
            }
            LensRegion(
                id = id,
                xStart = skinLeft + slice * index,
                xEnd = skinLeft + slice * (index + 1),
                toleranceMm = toleranceOf(id),
                wear = wear,
                repaired = repaired,
                hapticFreqHz = freqOf(id),
                pulseRateHz = rateOf(id),
                note = noteOf(wear, repaired),
            )
        }
    }

    val elementXs: List<Float> = run {
        val region = byId(RegionId.GLASS)
        val span = region.xEnd - region.xStart
        List(elementCount) { index -> region.xStart + (index + 1) * span / (elementCount + 1) }
    }

    val apertureX: Float get() = center(RegionId.APERTURE)
    val motorX: Float get() = center(RegionId.AF_MOTOR)
    val oisX: Float get() = center(RegionId.OIS)

    fun regionAt(x: Float): LensRegion? = regions.firstOrNull { x >= it.xStart && x < it.xEnd }

    fun byId(id: RegionId): LensRegion = regions.first { it.id == id }

    private fun center(id: RegionId): Float = byId(id).let { (it.xStart + it.xEnd) / 2f }

    companion object {
        private fun toleranceOf(id: RegionId) = when (id) {
            RegionId.MOUNT -> 0.03f
            RegionId.GLASS -> 0.02f
            RegionId.APERTURE -> 0.05f
            RegionId.AF_MOTOR -> 0.08f
            RegionId.OIS -> 0.10f
        }

        private fun freqOf(id: RegionId) = when (id) {
            RegionId.MOUNT -> 90
            RegionId.GLASS -> 320
            RegionId.APERTURE -> 260
            RegionId.AF_MOTOR -> 200
            RegionId.OIS -> 150
        }

        private fun rateOf(id: RegionId) = when (id) {
            RegionId.MOUNT -> 4f
            RegionId.GLASS -> 12f
            RegionId.APERTURE -> 9f
            RegionId.AF_MOTOR -> 7f
            RegionId.OIS -> 5f
        }

        private fun noteOf(wear: Int, repaired: Boolean) = when {
            repaired -> "拆修痕迹明显，建议重点复查"
            wear >= FLAG_THRESHOLD -> "磨损偏高，建议复查"
            wear >= 35 -> "中度磨损，可继续观察"
            else -> "状态良好"
        }
    }
}

object LensSpec {
    const val DESIGN_W = 1280f
    const val DESIGN_H = 800f

    val models: List<LensModel> = listOf(
        LensModel(
            key = "24mm",
            name = "24mm 广角",
            spec = "短镜身 · 9 片 7 组",
            left = 330f,
            right = 910f,
            top = 356f,
            bottom = 506f,
            elementCount = 5,
            wearProfile = listOf(34, 10, 26, 18, 30),
            mountRepaired = false,
            oisRepaired = false,
        ),
        LensModel(
            key = "50mm",
            name = "50mm 标准",
            spec = "标准镜身 · 7 片 6 组",
            left = 320f,
            right = 920f,
            top = 340f,
            bottom = 520f,
            elementCount = 4,
            wearProfile = listOf(78, 12, 38, 22, 68),
            mountRepaired = true,
            oisRepaired = false,
        ),
        LensModel(
            key = "85mm",
            name = "85mm 人像",
            spec = "长镜身 · 9 片 8 组",
            left = 300f,
            right = 930f,
            top = 336f,
            bottom = 524f,
            elementCount = 5,
            wearProfile = listOf(22, 30, 48, 36, 20),
            mountRepaired = false,
            oisRepaired = true,
        ),
        LensModel(
            key = "100mm",
            name = "100mm 微距",
            spec = "最长镜身 · 11 片 9 组",
            left = 300f,
            right = 940f,
            top = 330f,
            bottom = 530f,
            elementCount = 6,
            wearProfile = listOf(12, 6, 70, 52, 24),
            mountRepaired = false,
            oisRepaired = false,
        ),
    )

    fun byKey(key: String): LensModel = models.firstOrNull { it.key == key } ?: models[1]
}

/** 驱动一次触觉脉冲的物理参数。 */
data class HapticPattern(
    val level: Int,
    val freqHz: Int,
    val durationMs: Int,
    val intervalMs: Long,
    /** 每 N 次脉冲跳过一拍，用来编码拆修史的“不规律节奏”；0 表示规律。 */
    val skipEvery: Int,
)

fun LensRegion.hapticPattern(): HapticPattern {
    val level = (90 + wear * 1.5f).toInt().coerceIn(40, 255)
    val duration = (30 + wear / 4).coerceIn(20, 120)
    val interval = (1000f / pulseRateHz).toLong().coerceAtLeast(40L)
    return HapticPattern(
        level = level,
        freqHz = hapticFreqHz,
        durationMs = duration,
        intervalMs = interval,
        skipEvery = if (repaired) 3 else 0,
    )
}
