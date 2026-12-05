package com.example.lensinspect.content

/**
 * 判定规则（唯一真源）。
 *
 * 之前阈值 65 只以字面量散落在 `LensRegion.flagged` 里，报告只能输出「复查」两个字，
 * 评委无法核对「为什么」。这里把规则抽成常量 + 可序列化的依据对象：
 * 屏幕上的每一行结论、导出的 txt/json、单测都消费同一份依据，避免三处口径漂移。
 */

/** 磨损阈值：达到即进入复查。 */
const val FLAG_THRESHOLD = 65

/** 拆修史：一旦为真，无论磨损多少都直接进复查（一票制）。 */
const val REPAIR_IS_VETO = true

/**
 * 一个分区的判据分解。[overBy] 只在超阈值时大于 0，直接支撑
 * 「磨损 70% ≥ 阈值 65%，超 5pt」这类可审查文案。
 */
data class FlagBasis(
    val thresholdHit: Boolean,
    val overBy: Int,
    val repairedHit: Boolean,
) {
    val triggered: Boolean get() = thresholdHit || repairedHit

    /** 机器可读的原因码，写进 json，方便下游按规则筛。 */
    val code: String
        get() = when {
            thresholdHit && repairedHit -> "WEAR_AND_REPAIR"
            thresholdHit -> "WEAR_OVER_THRESHOLD"
            repairedHit -> "REPAIR_HISTORY"
            else -> "WITHIN_TOLERANCE"
        }

    /** 一句话依据；[wear] 由调用方给，保证文案与原始数据一致。 */
    fun describe(wear: Int): String {
        val wearPart = if (overBy > 0) {
            "磨损 $wear% > 阈值 $FLAG_THRESHOLD%，超 $overBy pt"
        } else {
            "磨损 $wear% 达到阈值 $FLAG_THRESHOLD%"
        }
        return when {
            thresholdHit && repairedHit -> "$wearPart，且有拆修史"
            thresholdHit -> wearPart
            repairedHit -> "有拆修史，按一票制直接复查（磨损 $wear% 未超阈值）"
            else -> "磨损 $wear% < 阈值 $FLAG_THRESHOLD%，公差内"
        }
    }
}

fun flagBasisOf(wear: Int, repaired: Boolean): FlagBasis = FlagBasis(
    thresholdHit = wear >= FLAG_THRESHOLD,
    overBy = (wear - FLAG_THRESHOLD).coerceAtLeast(0),
    repairedHit = repaired && REPAIR_IS_VETO,
)

/** 一次报告的依据摘要，右栏一行话 + 展开三条规则。 */
data class BasisSummary(
    val flaggedCount: Int,
    val overThresholdCount: Int,
    val repairOnlyCount: Int,
    val unreadCount: Int,
    val maxOverBy: Int,
) {
    /** 形如 `2 处触发 · 最大超 13pt · 1 处拆修史 · 0 项未读`。 */
    val line: String
        get() = buildString {
            append("$flaggedCount 处触发")
            if (maxOverBy > 0) append(" · 最大超 ${maxOverBy}pt")
            if (repairOnlyCount > 0) append(" · $repairOnlyCount 处仅拆修史")
            append(" · $unreadCount 项未读")
        }
}

fun basisSummaryOf(findings: List<RegionFinding>): BasisSummary = BasisSummary(
    flaggedCount = findings.count { it.flagged },
    overThresholdCount = findings.count { it.overBy > 0 },
    repairOnlyCount = findings.count { it.flagged && it.overBy == 0 },
    unreadCount = findings.count { !it.read },
    maxOverBy = findings.filter { it.read }.maxOfOrNull { it.overBy } ?: 0,
)
