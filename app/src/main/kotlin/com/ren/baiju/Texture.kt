package com.ren.baiju

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp

/**
 * 器物材质 · 纸的颗粒（原型里那一层 --grain）
 *
 * 原型 body 和 .screen::after 都铺了一张 200×200 的 SVG feTurbulence 噪点，
 * opacity .04、mix-blend-mode: multiply —— 这是「纸」区别于「色块」的最后一道：
 * 只有它能让屏幕看起来是磨过的，而不是打印出来的纯色。
 *
 * Compose 里没有现成的 noise 笔刷，就自己搓一张 128×128 的噪点小图，
 * 用 ImageShader 平铺。点是深棕（92,70,44）随机的透明度，最重 13%，平均 6%。
 */
private val GRAIN_TILE: android.graphics.Bitmap by lazy {
    val n = 128
    val bmp = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888)
    val rnd = java.util.Random(20261211L)
    for (y in 0 until n) {
        for (x in 0 until n) {
            bmp.setPixel(x, y, android.graphics.Color.argb(rnd.nextInt(46), 92, 70, 44))
        }
    }
    bmp
}

private val GRAIN_PAINT: android.graphics.Paint by lazy {
    android.graphics.Paint().apply {
        shader = android.graphics.BitmapShader(
            GRAIN_TILE,
            android.graphics.Shader.TileMode.REPEAT,
            android.graphics.Shader.TileMode.REPEAT
        )
        alpha = 140
    }
}

/**
 * 器物材质 · 白驹的纸
 *
 * 原型 .scr-baiju 一共给背景叠了五层极淡的东西（v11.11「纸玉质感」那一段，L725-733）：
 *   1. 横向 1dp、间隔 5dp 的行线 —— 信笺的行
 *   2. 纵向 1dp、间隔 30dp 的链纹 —— 手工纸的帘纹
 *   3. 中间一道竖向柔光带 —— 纸不会整屏一样亮
 *   4. 顶部受光 + 底部沉影 —— 纸被光压出一点弧面
 *   5. 四周 36dp 的暗角（原型那句 inset 0 0 36px）
 *
 * 每层强度只有 2%~9%，单独看几乎看不见；叠齐了，整块屏才从「一块米色」变成「一张纸」。
 * 透明度全部按原型换算：rgba(x,.03)=0x08、.022=0x06、.55=0x8C、.09=0x17、.10=0x1A、.34=0x57。
 *
 * 用法：贴在根容器上，排在 background 之后、内容之前
 *   Box(Modifier.fillMaxSize().background(T.bg).paperTexture())
 */
fun Modifier.paperTexture(): Modifier = drawBehind {
    val w = size.width
    val h = size.height

    // ④ 顶部受光：radial-gradient(130% 80% at 50% -10%, rgba(255,251,240,.55), transparent 55%)
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color(0x8CFFFBF0), Color.Transparent),
            center = Offset(w * .5f, -h * .10f),
            radius = w * 1.3f
        )
    )

    // 底部沉影：radial-gradient(150% 100% at 50% 118%, rgba(154,116,64,.09), transparent 62%)
    drawRect(
        Brush.radialGradient(
            colors = listOf(Color(0x179A7440), Color.Transparent),
            center = Offset(w * .5f, h * 1.18f),
            radius = w * 1.5f
        )
    )

    // ① 横向行线：1dp / 5dp，rgba(146,116,72,.03)
    // 屏上只有 1 个物理像素宽，.03 会被抗锯齿吃掉一半，这里提到 .047（0x0C）才和原型一个分量
    val rowGap = 6.dp.toPx()
    val lw = 1.dp.toPx()
    var y = rowGap
    while (y < h) {
        drawLine(Color(0x14927448), Offset(0f, y), Offset(w, y), lw)
        y += rowGap
    }

    // ② 纵向链纹：1dp / 30dp，rgba(146,116,72,.022)
    val colGap = 30.dp.toPx()
    var x = colGap
    while (x < w) {
        drawLine(Color(0x10927448), Offset(x, 0f), Offset(x, h), lw)
        x += colGap
    }

    // ③ 竖向柔光带：16% 处起、42% 最亮、74% 收，rgba(255,252,244,.34)
    drawRect(
        Brush.horizontalGradient(
            0.00f to Color.Transparent,
            0.16f to Color.Transparent,
            0.42f to Color(0x57FFFCF4),
            0.74f to Color.Transparent,
            1.00f to Color.Transparent
        )
    )

    // ⑤ 四周暗角：inset 0 0 36px rgba(140,105,60,.10)
    // 四条边各画一道渐变，角上会叠一次，正好比直线稍深一点，接近原型的 inset 阴影
    val edge = 36.dp.toPx()
    val shade = Color(0x1A8C693C)
    drawRect(Brush.verticalGradient(listOf(shade, Color.Transparent), 0f, edge))
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, shade), h - edge, h))
    drawRect(Brush.horizontalGradient(listOf(shade, Color.Transparent), 0f, edge))
    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, shade), w - edge, w))

    // ⑥ 纸的颗粒：最后压一层，全屏平铺，噪点比纸深一点点
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawRect(0f, 0f, w, h, GRAIN_PAINT)
    }
}

/**
 * 器物材质 · 白驹的卡片
 *
 * 原型那句：「纸压纸：卡只靠一层极轻的影子和 1px 边站起来，不用纯白也不用投影塑料感」
 * box-shadow: inset 0 1px 0 rgba(255,255,255,.75), 0 8px 16px -14px rgba(58,44,26,.45)
 *
 * 换成 Compose 就是三件事：贴在纸上的软影、顶端一线高光、1px 纸边。
 * 卡片底用半透明的 T.surface，底下的纸纹能透上来一点，卡和纸才是同一种料。
 */
fun Modifier.paperCard(bg: Color = T.surface): Modifier = this
    .shadow(
        7.dp, RoundedCornerShape(T.rCard), clip = false,
        ambientColor = Color(0xFF3A2C1A).copy(alpha = .16f),
        spotColor = Color(0xFF3A2C1A).copy(alpha = .26f)
    )
    .clip(RoundedCornerShape(T.rCard))
    .background(bg)
    .border(1.dp, T.hair, RoundedCornerShape(T.rCard))
    .drawWithContent {
        drawContent()
        val h = 1.dp.toPx()
        drawLine(
            Color.White.copy(alpha = .75f),
            Offset(0f, h / 2f), Offset(size.width, h / 2f), strokeWidth = h
        )
    }

/**
 * 器物材质 · 年谱的砖面
 *
 * 砖不是色块。三样东西叠起来才像一块砌在墙上的砖：
 *   1. 底色 —— 按当月有字天数落到八档之一
 *   2. 上暗下亮 —— 光从上方来，砖面有一道极淡的起伏（2% 亮、6% 沉）
 *   3. 磨砂颗粒 —— 复用纸的噪点图，强度比纸重：素砖轻、写过的中、深的更密
 *
 * 颗粒是砖和「色卡」唯一的区别，别省。
 */

/**
 * 砖的磨砂颗粒。
 *
 * 不能用纸那张噪点图：纸的噪点只有暗点，强度低了看不见，一高整块砖就被压暗发灰，
 * 看着像水泥而不是磨砂。这里一半像素偏暗、一半偏亮，平均明度不动，
 * 所以强度可以给到满格 —— 颗粒清楚，砖色本身不变。
 */
private val BRICK_TILE: android.graphics.Bitmap by lazy {
    val n = 128
    val bmp = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888)
    val rnd = java.util.Random(20261212L)
    for (y in 0 until n) {
        for (x in 0 until n) {
            val a = 6 + rnd.nextInt(26)
            bmp.setPixel(
                x, y,
                if (rnd.nextBoolean()) android.graphics.Color.argb(a, 74, 52, 30)
                else android.graphics.Color.argb(a, 255, 250, 236)
            )
        }
    }
    bmp
}

private fun brickGrainPaint(a: Int) = android.graphics.Paint().apply {
    shader = android.graphics.BitmapShader(
        BRICK_TILE,
        android.graphics.Shader.TileMode.REPEAT,
        android.graphics.Shader.TileMode.REPEAT
    ).apply {
        // 128px 的噪点图缩到 51px 再平铺：一块砖上出现 3~4 个循环，
        // 颗粒比纸细一档，读起来是砂纸面而不是雪花点。
        setLocalMatrix(android.graphics.Matrix().apply { setScale(.4f, .4f) })
    }
    alpha = a
}

// 噪点本身每像素只有 8~45 的 alpha，叠上 paint 的 alpha 才是最终强度。
// 现在是暗点亮点各半，明度中性，可以给满：素砖 200、写过 230、深砖 250。
private val BRICK_GRAIN_LIGHT by lazy { brickGrainPaint(200) }
private val BRICK_GRAIN_MID by lazy { brickGrainPaint(230) }
private val BRICK_GRAIN_DEEP by lazy { brickGrainPaint(250) }

fun Modifier.brickFace(face: Color, grain: Float): Modifier = drawBehind {
    drawRect(face)
    // 受光起伏只给底部：顶部再补亮层就把砖提成塑料了，砖面该是沉的
    drawRect(
        Brush.verticalGradient(
            0f to Color(0x00000000),
            .42f to Color(0x00000000),
            1f to Color(0x082C0E04)
        )
    )
    val p = when {
        grain >= .44f -> BRICK_GRAIN_DEEP
        grain >= .34f -> BRICK_GRAIN_MID
        else -> BRICK_GRAIN_LIGHT
    }
    drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, size.width, size.height, p) }
    // 砖底压一道内沉（原型 inset 0 -10px 16px），让砖落进墙缝而不是贴上去
    val deep = 14.dp.toPx()
    drawRect(
        Brush.verticalGradient(
            0f to Color(0x00000000),
            1f to Color(0x0E2C0E04),
            startY = size.height - deep,
            endY = size.height
        )
    )
    // 一层极淡的墨把红砖的塑料感压掉：真砖烧出来是浊的，不会这么干净
    drawRect(Color(0x0A2C2721))
}