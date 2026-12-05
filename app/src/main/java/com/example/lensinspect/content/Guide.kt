package com.example.lensinspect.content

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text

/**
 * 首次进入的三步引导。
 *
 * 三块面板各自独立渲染，无法做跨面板的聚光灯，所以把「第几步」做成全局状态，
 * 同一时刻只有一块面板显示气泡，视觉上仍然是一条顺序动线：
 * 中栏（刮）→ 左栏（拖）→ 右栏（看结论）。
 */
internal enum class GuideStep(val order: Int, val title: String, val body: String) {
    SCRAPE(1, "先刮一刀", "在中间镜身上横向拖动，五个分区会逐段亮起"),
    DRAG(2, "面板能拖", "按住任意面板顶部的短横条拖动；双击同一处复位"),
    READ(3, "右栏看结论", "读完分区就能出判定，依据与差值都能核对"),
}

/** 气泡卡：步骤号 + 标题 + 两句说明 + 下一步/跳过。 */
@Composable
internal fun GuideBubble(
    step: GuideStep,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .width(300.dp)
            .background(Card.Rim, RoundedCornerShape(14.dp))
            .border(1.dp, Accent.copy(alpha = 0.40f), RoundedCornerShape(14.dp))
            .padding(13.dp),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(Accent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "${step.order}", color = Ink.OnAccent, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = step.title, color = Ink.Primary, fontSize = 14.sp)
            Text(
                text = foldLines(step.body, 17),
                color = Ink.Secondary,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(modifier = Modifier.padding(top = 9.dp)) {
                Box(
                    modifier = Modifier
                        .background(Accent, RoundedCornerShape(7.dp))
                        .clickable(onClick = onNext)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(text = if (step.order == 3) "开始验货" else "下一步", color = Ink.OnAccent, fontSize = 11.sp)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "跳过",
                    color = Ink.Tertiary,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clickable(onClick = onSkip)
                        .padding(vertical = 6.dp),
                )
            }
        }
    }
}
