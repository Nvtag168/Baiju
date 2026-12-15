package com.ren.baiju

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 日记正式版 · 设计令牌（沿用样张 v7 的视觉语言）
 *
 * 每个颜色都是 getter，不是常量。读的时候顺手读一下 [Toggles.dark]，
 * 关掉灯，全站的颜色跟着换 —— 调用处一行都不用改，`T.bg` 还是 `T.bg`。
 *
 * 暗色是暖墨，不是纯黑：纯黑配朱红会脏，而且纸的质感一点都留不住。
 */
object T {
    private val dk: Boolean get() = Toggles.dark

    private fun c(light: Long, night: Long): Color = Color(if (dk) night else light)

    val bg: Color get() = c(0xFFF5EEDC, 0xFF1A1613)
    val bgTop: Color get() = c(0xFFFFFFFF, 0xFF2A241F)
    val surface: Color get() = c(0xCCFFFDF7, 0xCC2A241F) // 原型 --card rgba(255,253,247,.80)
    val surface2: Color get() = c(0xFFFAF6EE, 0xFF262019)
    // 页头卡：比纸底沉一档的旧纸。页头卡要「压印」而不是「浮起」，所以它得比纸面暗，
    // 不能比纸面白 —— 白就是又一张浮起来的卡，五页顶上还是顶着同一种卡
    val head: Color get() = c(0xFFF0E6CE, 0xFF221D18)
    val tint: Color get() = c(0xFFF0E6D4, 0xFF2E2820)

    val ink: Color get() = c(0xFF2C2721, 0xFFEDE3D2)
    val ink2: Color get() = c(0xFF4A3C2C, 0xFFC6BAA4)
    val sub: Color get() = c(0xFF6B655B, 0xFF8C8272) // 原型 --mut
    val hair: Color get() = c(0xFFE0D5BA, 0xFF3A322A) // 原型 --cline
    val track: Color get() = c(0x213A2816, 0x33EDE3D2)

    // 朱红不动。暗底上它反而更立得住，换成浅一点的红就成粉了
    val brand: Color get() = Color(0xFFA63F2C) // 原型 #B4432F 大面积用显鲜艳，压深一档
    val brandTx: Color get() = c(0xFF85401F, 0xFFD9765A)
    val soft: Color get() = c(0x21B25C33, 0x2ED9765A)

    // 墨卡：往纯墨靠，去掉原来那层红棕。红棕的底配灰米字，两层都在暖褐区间里，叠起来就是「脏」。
    // 暗底仍要提亮一档，否则和背景糊成一片
    val deep: Color get() = c(0xFF211D19, 0xFF2A241F)
    val onDeep: Color get() = c(0xFFF7F0E1, 0xFFF1E7D6)
    // 墨卡上的次级 / 弱化文字：比原来各提亮一档，减灰。以前 #C4B7A2 压在深底上像蒙了尘
    val onDeep2: Color get() = c(0xFFCFC3AE, 0xFFD3C7B3)
    val onDeep3: Color get() = c(0xFF9E9280, 0xFF9A8E7C)
    // 墨卡描边：以前 7% 白，等于在深底上又糊一条灰边；降到 6%，只留一线卡边
    val deepLine: Color get() = c(0x0FFFFFFF, 0x14FFFFFF)
    // 内侧上缘一道极淡的暗：卡是「沉」进纸里的，不是浮在上面
    val deepInset: Color get() = Color(0x26000000)
    val paperA: Color get() = c(0xFFFFFCF2, 0xFF241F1B)
    val paperB: Color get() = c(0xFFF7F0DF, 0xFF201B17)

    val signal: Color get() = c(0xFFC08A48, 0xFFCB9A5C)
    val danger: Color get() = c(0xFFA8433A, 0xFFC9584E)

    val rCard = 20.dp
    val rIn = 20.dp
    val rChip = 10.dp
    val navBg: Color get() = c(0xFFFCF8EE, 0xFF221D18) // 原型 --navbg 同纸提亮实色

    val serif = FontFamily.Serif
    val calli = FontFamily(androidx.compose.ui.text.font.Font(com.ren.baiju.R.font.mashanzheng))
    val sans = FontFamily.Default
}

object Type {
    val h1 = 27.sp
    val h2 = 21.sp
    val body = 13.5.sp
    /** 日记正文：跟着设置里的三档走，标题不跟 */
    val bodyS: androidx.compose.ui.unit.TextUnit get() = Toggles.bodyText
    val sub = 11.5.sp
    val tiny = 11.sp
    val stat = 40.sp
    val zi = 112.sp
}