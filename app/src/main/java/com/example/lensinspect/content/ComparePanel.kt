package com.example.lensinspect.content

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text

/** 右栏的三个页签；顺序即视觉顺序，避免用下标魔法值。 */
internal enum class RightPage(val label: String) {
    REPORT("验收报告"),
    COMPARE("横向对比"),
    ASSIST("验收助手"),
}

/** 页签条：选中项用 2dp 深玫红下划线，未选中用卡片描边色，保持单一强调色。 */
@Composable
internal fun RightTabs(page: RightPage, onSelect: (RightPage) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RightPage.entries.forEach { item ->
            val active = item == page
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(item) },
            ) {
                Text(
                    text = item.label,
                    color = if (active) Ink.Primary else Ink.Secondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(if (active) Accent else Card.Edge),
                )
            }
        }
    }
}

/**
 * 双镜头横向对比页（右栏第二个页签）。
 *
 * 只消费 [LensCompare] 的纯函数结果，界面不参与打分：
 * 评委看到的每个差值都能在五行原始磨损里对上。
 */
@Composable
internal fun ComparePanel(
    initialKey: String,
    tabs: @Composable () -> Unit,
    onPage: (RightPage) -> Unit,
) {
    var leftKey by remember(initialKey) { mutableStateOf(initialKey) }
    var rightKey by remember(initialKey) {
        mutableStateOf(LensSpec.models.first { it.key != initialKey }.key)
    }
    val a = LensSpec.byKey(leftKey)
    val b = LensSpec.byKey(rightKey)
    val compare = remember(leftKey, rightKey) { compareLenses(a, b) }

    SidePanel(
        eyebrow = "04 / SIDE BY SIDE",
        title = "双镜头对比",
        subtitle = "同一套公差，横向比两支",
        tabs = tabs,
    ) {
        // 左右选择：点一下在候选里循环，跳过对面已选，避免 A=B
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LensChip(
                tag = "A",
                model = a,
                tint = Accent,
                modifier = Modifier.weight(1f),
                onClick = { leftKey = nextKey(exclude = rightKey, current = leftKey) },
            )
            Text(text = "vs", color = Ink.Tertiary, fontSize = 11.sp)
            LensChip(
                tag = "B",
                model = b,
                tint = Ink.Secondary,
                modifier = Modifier.weight(1f),
                onClick = { rightKey = nextKey(exclude = leftKey, current = rightKey) },
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 综合指数：数字大、单位小，低者更优
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Card.InnerHi, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "综合磨损指数", color = TextDim, fontSize = 10.sp)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(text = "%.1f".format(compare.indexA), color = Accent, fontSize = 28.sp)
                    Text(text = " 分", color = TextDim, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "相差", color = TextDim, fontSize = 10.sp)
                Text(
                    text = "%.1f".format(compare.gap),
                    color = if (compare.winner == null) TextDim else Warn,
                    fontSize = 18.sp,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "综合磨损指数", color = TextDim, fontSize = 10.sp)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(text = "%.1f".format(compare.indexB), color = Ink.Primary, fontSize = 28.sp)
                    Text(text = " 分", color = TextDim, fontSize = 11.sp, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "指数越低越好 · 低者胜出需领先 2 分以上",
            color = Ink.Secondary,
            fontSize = 10.sp,
        )

        Spacer(modifier = Modifier.height(12.dp))

        // 五行分区对比
        compare.rows.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = row.id.displayName,
                    color = Ink.Primary,
                    fontSize = 12.sp,
                    modifier = Modifier.width(72.dp),
                )
                WearColumn(
                    wear = row.wearA,
                    tint = Accent,
                    flagged = row.wearA >= FLAG_THRESHOLD,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                WearColumn(
                    wear = row.wearB,
                    tint = Ink.Secondary,
                    flagged = row.wearB >= FLAG_THRESHOLD,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = when {
                        row.delta > 0 -> "+${row.delta}"
                        row.delta < 0 -> "${row.delta}"
                        else -> "0"
                    },
                    color = if (row.delta == 0) Ink.Tertiary else Warn,
                    fontSize = 10.sp,
                    modifier = Modifier.width(32.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Card.Inner, RoundedCornerShape(12.dp))
                .border(1.dp, Accent.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                .padding(13.dp),
        ) {
            Column {
                Text(text = compare.headline, color = if (compare.winner == null) Ink.Primary else Accent, fontSize = 15.sp)
                compare.adviceLines.forEach { line ->
                    Text(
                        text = foldLines(line, 24),
                        color = Ink.Secondary,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 5.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = foldLines("指数 = 加权平均磨损（玻璃 1.35 / 光圈 1.2 / 马达 1.1）+ 每处拆修 +12 分", 24),
            color = Ink.Tertiary,
            fontSize = 9.sp,
        )
    }
}

/** 一支镜头的选择 chip：点一下换下一支。 */
@Composable
private fun LensChip(
    tag: String,
    model: LensModel,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .background(Card.InnerHi, RoundedCornerShape(10.dp))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = tag, color = tint, fontSize = 11.sp)
        Spacer(modifier = Modifier.width(6.dp))
        Column {
            Text(text = model.name, color = Ink.Primary, fontSize = 12.sp)
            Text(text = "点击切换", color = Ink.Tertiary, fontSize = 9.sp)
        }
    }
}

/** 单支磨损柱：数字在上、4dp 条在下，超阈值数字转警示色。 */
@Composable
private fun WearColumn(
    wear: Int,
    tint: androidx.compose.ui.graphics.Color,
    flagged: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = "$wear%",
            color = if (flagged) Warn else tint,
            fontSize = 12.sp,
        )
        Box(
            modifier = Modifier
                .padding(top = 3.dp)
                .fillMaxWidth()
                .height(4.dp)
                .background(Card.Edge, RoundedCornerShape(2.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((wear / 100f).coerceIn(0.04f, 1f))
                    .fillMaxHeight()
                    .background(tint, RoundedCornerShape(2.dp)),
            )
        }
    }
}

/** 在四支镜头里找下一支，跳过对面已选的那支。 */
internal fun nextKey(exclude: String, current: String): String {
    val keys = LensSpec.models.map { it.key }
    var index = (keys.indexOf(current) + 1) % keys.size
    var guard = 0
    while (keys[index] == exclude && guard < keys.size) {
        index = (index + 1) % keys.size
        guard++
    }
    return keys[index]
}
