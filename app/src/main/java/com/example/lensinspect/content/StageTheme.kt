package com.example.lensinspect.content

import androidx.compose.ui.graphics.Color

/**
 * 设计令牌 —— 浅色卡纸体系（对齐参考片 spatialsdk.mp4 的视觉语言）。
 *
 * 三条不可协商的原则：
 * 1. 面板是「不透明暖白卡片 + 白色厚边框」，不是深色玻璃；
 * 2. 全屏只有一个强调色（深玫红），出现次数 ≤5；
 * 3. 深色只留给镜筒本体与剖面（Brand.Slate），其余一律浅底。
 */

/** 文字：暖黑体系，对 #F1ECE4 底对比度约 14:1 */
internal object Ink {
    val Primary = Color(0xFF1C1A17)
    val Secondary = Color(0xFF6B6459)
    val Tertiary = Color(0xFF9C9488)
    val OnAccent = Color(0xFFFFFBF7)
}

/** 卡片：暖白，不用纯白（纯白在 passthrough 环境里会"发光过头"） */
internal object Card {
    val Top = Color(0xFFFFFEFB)
    val Bottom = Color(0xFFF5F0E8)
    val Inner = Color(0xFFF0EBE2)
    val InnerHi = Color(0xFFF8F4EC)
    val Rim = Color(0xFFFFFFFF)   // 唯一允许的纯白：面板外框
    val Edge = Color(0xFFE3DBD0)
}

/** 品牌：一个强调色，一个警示色，一个合格色，一个深色 */
internal object Brand {
    val Accent = Color(0xFF9E1B32)   // 深玫红，全屏 ≤5 处
    val Warn = Color(0xFFAE5416)     // 白底可读的琥珀
    val Pass = Color(0xFF2C6B4A)     // 合格绿
    val Slate = Color(0xFF14181E)    // 唯一允许的深色：镜筒本体/剖面
}

/** 场景背景：暖白渐变的三档（刻意压暗，保证面板 90%+ 亮度形成明度阶梯） */
internal object StageBg {
    val Far = Color(0xFFF7F2E8)
    val Mid = Color(0xFFEBE4D6)
    val Near = Color(0xFFDCD3C2)
}
