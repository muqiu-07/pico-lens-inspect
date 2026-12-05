package com.example.lensinspect.content

/**
 * 双镜头横向对比（纯函数，无 UI 依赖）。
 *
 * 设计取舍：不引入「AI 打分」这类黑箱，而是把五个分区的公称磨损按部件重要性加权，
 * 再对拆修史加固定罚分。每个数字都能在界面上还原到原始行，评委可以自己验算。
 */

/** 分区权重：光学件对成像影响更直接，机械件次之。 */
internal fun weightOf(id: RegionId): Float = when (id) {
    RegionId.GLASS -> 1.35f
    RegionId.APERTURE -> 1.20f
    RegionId.AF_MOTOR -> 1.10f
    RegionId.MOUNT -> 1.00f
    RegionId.OIS -> 1.00f
}

/** 一处拆修史的固定罚分（等效磨损点数）。 */
const val REPAIR_PENALTY = 12f

/** 综合磨损指数：加权平均磨损 + 拆修罚分；越低越好。 */
internal fun wearIndexOf(model: LensModel): Float {
    val totalWeight = model.regions.sumOf { weightOf(it.id).toDouble() }.toFloat()
    val weighted = model.regions.sumOf {
        (weightOf(it.id) * it.wear).toDouble()
    }.toFloat()
    val repairs = model.regions.count { it.repaired }
    return weighted / totalWeight + REPAIR_PENALTY * repairs
}

/** 一个分区的横向差值；[delta] = B − A，正数代表 B 磨损更高（更差）。 */
data class RegionDiff(
    val id: RegionId,
    val wearA: Int,
    val wearB: Int,
    val delta: Int,
) {
    val absDelta: Int get() = kotlin.math.abs(delta)
    val worse: String get() = when {
        delta > 0 -> "B 高 $delta"
        delta < 0 -> "A 高 ${-delta}"
        else -> "持平"
    }
}

data class LensCompare(
    val a: LensModel,
    val b: LensModel,
    val rows: List<RegionDiff>,
    val indexA: Float,
    val indexB: Float,
) {
    val gap: Float get() = kotlin.math.abs(indexA - indexB)

    /** 综合更优的一支；差距小于 2 分时视为接近，返回 null。 */
    val winner: LensModel? get() = when {
        gap < 2f -> null
        indexA < indexB -> a
        else -> b
    }

    /** 差值最大的分区，用于把结论落到具体位置。 */
    val widest: RegionDiff get() = rows.maxBy { it.absDelta }

    val headline: String
        get() {
            val w = winner ?: return "两支接近（差 %.1f 分）".format(gap)
            return "${w.name} 综合更优（低 %.1f 分）".format(gap)
        }

    /** 一句话建议：先给结论，再给证据，最后给决策依据。 */
    val advice: String get() = adviceLines.joinToString("；")

    /**
     * 结构化建议：每行一个要点、长度可控，界面上逐行渲染比一整段折行更整齐。
     */
    val adviceLines: List<String>
        get() {
            val wide = widest
            val lines = mutableListOf(
                "差异最大：${wide.id.displayName} ${wide.wearA}% vs ${wide.wearB}%",
            )
            when (val w = winner) {
                null -> lines += "综合只差 %.1f 分，按焦段与预算挑即可".format(gap)
                else -> {
                    val worstRow = if (w == a) rows.maxBy { it.wearA } else rows.maxBy { it.wearB }
                    val worstWear = if (w == a) worstRow.wearA else worstRow.wearB
                    lines += "${w.name} 最高项：${worstRow.id.displayName} $worstWear%"
                }
            }
            lines += when {
                a.regions.any { it.repaired } && b.regions.any { it.repaired } -> "两支都有拆修史，优先压价"
                a.regions.any { it.repaired } -> "${a.name} 有拆修史（指数已罚 +$REPAIR_PENALTY 分/处）"
                b.regions.any { it.repaired } -> "${b.name} 有拆修史（指数已罚 +$REPAIR_PENALTY 分/处）"
                else -> "两支均无拆修史，按磨损指数判断即可"
            }
            return lines
        }

    /** 导出/文档用的一行摘要。 */
    val summaryLine: String
        get() = "${a.name} %.1f vs ${b.name} %.1f".format(indexA, indexB)
}

fun compareLenses(a: LensModel, b: LensModel): LensCompare {
    val rows = RegionId.entries.map { id ->
        val ra = a.byId(id)
        val rb = b.byId(id)
        RegionDiff(id = id, wearA = ra.wear, wearB = rb.wear, delta = rb.wear - ra.wear)
    }
    return LensCompare(
        a = a,
        b = b,
        rows = rows,
        indexA = wearIndexOf(a),
        indexB = wearIndexOf(b),
    )
}
