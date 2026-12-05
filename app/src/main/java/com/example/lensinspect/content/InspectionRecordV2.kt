package com.example.lensinspect.content

/** 一次验收的最终判定。 */
enum class Verdict(val label: String) {
    PASS("初检通过"),
    REVIEW("建议复查"),
    INCOMPLETE("未完成检验"),
}

/** 单个分区的验货明细，随报告一起落盘，保证报告离开应用后仍可复现。 */
data class RegionFinding(
    val id: String,
    val name: String,
    val wear: Int,
    val toleranceMm: Float,
    val repaired: Boolean,
    val read: Boolean,
    val flagged: Boolean,
    val conclusion: String,
    /** 超阈值点数；0 表示未超（或未读）。与 [FlagBasis.overBy] 同源。 */
    val overBy: Int = 0,
    /** 是否因拆修史触发复查。 */
    val repairHit: Boolean = false,
) {
    /** 形如 `卡口螺纹 · 78% · ±0.03mm`，右栏明细行使用。 */
    val summaryLine: String
        get() = "$name · $wear% · ±" + "%.2f".format(toleranceMm) + "mm"

    val basis: FlagBasis
        get() = FlagBasis(thresholdHit = overBy > 0, overBy = overBy, repairedHit = repairHit)

    /** 可审查的一句话依据，报告与导出共用。 */
    val basisText: String get() = basis.describe(wear)
}

/**
 * 记录 schema v2：从"刮完给个数字"升级为可带走、可对比、可复检的报告。
 * 只描述一次验货的结果，不持有 UI 状态。
 */
data class InspectionRecordV2(
    val id: String,
    val modelKey: String,
    val modelName: String,
    val modelSpec: String,
    val timestamp: Long,
    val operator: String,
    val readCount: Int,
    val totalRegions: Int,
    val flaggedCount: Int,
    val verdict: Verdict,
    val conclusionText: String,
    val regions: List<RegionFinding>,
    /** 与同机型上一条记录的"已检分区最高磨损差"；首次验货为 null。 */
    val wearDeltaFromPrevious: Int?,
    /** 本次相对上一条新增的复查分区名。 */
    val newFlags: List<String>,
) {
    val flaggedFindings: List<RegionFinding> get() = regions.filter { it.flagged }
    val maxReadWear: Int get() = regions.filter { it.read }.maxOfOrNull { it.wear } ?: 0
    /** 判定依据摘要，报告页底部一行。 */
    val basisSummary: BasisSummary get() = basisSummaryOf(regions)
}

/** 判定规则：未读分区 > 0 → INCOMPLETE；否则 flagged > 0 → REVIEW；否则 PASS。 */
internal fun verdictOf(totalRegions: Int, readCount: Int, flaggedCount: Int): Verdict = when {
    readCount < totalRegions -> Verdict.INCOMPLETE
    flaggedCount > 0 -> Verdict.REVIEW
    else -> Verdict.PASS
}

/** 给人看的一句话结论。单点复查带上分区备注，多点复查只列分区名。 */
internal fun conclusionOf(verdict: Verdict, flagged: List<RegionFinding>): String = when (verdict) {
    Verdict.INCOMPLETE -> when {
        flagged.isEmpty() -> "仍有分区未检，结论待补全"
        else -> "仍有分区未检；已检部分建议复查 ${flagged.size} 处：${flagged.joinToString("、") { it.name }}"
    }
    Verdict.REVIEW -> if (flagged.size == 1) {
        "建议复查 ${flagged[0].name}：${flagged[0].conclusion}"
    } else {
        "建议复查 ${flagged.size} 处：${flagged.joinToString("、") { it.name }}"
    }
    Verdict.PASS -> "五项全合格，无复查项，可交割"
}

/**
 * 磨损外推：再跑 [shutterDelta] 次快门后的预测磨损。
 * 系数取 6%/5k 次并按当前基线放大，越旧的镜头磨得越快。
 */
internal fun projectWear(current: Int, shutterDelta: Int): Int =
    (current + shutterDelta / 5000f * 6f * (1f + current / 100f)).toInt().coerceAtMost(100)
