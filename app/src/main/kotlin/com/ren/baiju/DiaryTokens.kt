package com.ren.baiju

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 日记正式版 · 设计令牌（沿用样张 v7 的视觉语言） */
object T {
    val bg = Color(0xFFF5EEDC)
    val bgTop = Color(0xFFFFFFFF)
    val surface = Color(0xCCFFFDF7) // 原型 --card rgba(255,253,247,.80)
    val surface2 = Color(0xFFFAF6EE)
    val tint = Color(0xFFF0E6D4)

    val ink = Color(0xFF2C2721)
    val ink2 = Color(0xFF4A3C2C)
    val sub = Color(0xFF6B655B) // 原型 --mut
    val hair = Color(0xFFE0D5BA) // 原型 --cline
    val track = Color(0x213A2816)

    val brand = Color(0xFFA63F2C) // 原型 #B4432F 大面积用显鲜艳，压深一档
    val brandTx = Color(0xFF85401F)
    val soft = Color(0x21B25C33)

    val deep = Color(0xFF2C2721) // 原型 --inkc 褐墨
    val onDeep = Color(0xFFF8F2E3) // 原型墨上米白
    val paperA = Color(0xFFFFFCF2)
    val paperB = Color(0xFFF7F0DF)

    val signal = Color(0xFFC08A48)
    val danger = Color(0xFFA8433A)

    val rCard = 20.dp
    val rIn = 20.dp
    val rChip = 10.dp
    val navBg = Color(0xFFFCF8EE) // 原型 --navbg 同纸提亮实色

    val serif = FontFamily.Serif
    val calli = FontFamily(androidx.compose.ui.text.font.Font(com.ren.baiju.R.font.mashanzheng))
    val sans = FontFamily.Default
}

object Type {
    val h1 = 27.sp
    val h2 = 21.sp
    val body = 13.5.sp
    val bodyS = 13.5.sp
    val sub = 11.5.sp
    val tiny = 11.sp
    val stat = 40.sp
    val zi = 112.sp
}
