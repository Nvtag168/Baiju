package com.ren.baiju

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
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
        alpha = 70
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
    // 暗底：所有纹理一律压到四成多，受光压到两成，暗角干脆不画。
    // 不压的话，帘纹和颗粒在墨色底上会变成一道道划痕
    val dk = Toggles.dark

    // ④ 顶部受光：radial-gradient(130% 80% at 50% -10%, rgba(255,251,240,.55), transparent 55%)
    drawRect(
        Brush.radialGradient(
            colors = listOf(if (dk) Color(0x0AFFF3DD) else Color(0x46FFFBF0), Color.Transparent),
            center = Offset(w * .5f, -h * .10f),
            radius = w * 1.3f
        )
    )

    // 底部沉影：radial-gradient(150% 100% at 50% 118%, rgba(154,116,64,.09), transparent 62%)
    drawRect(
        Brush.radialGradient(
            colors = listOf(if (dk) Color(0x06000000) else Color(0x0C9A7440), Color.Transparent),
            center = Offset(w * .5f, h * 1.18f),
            radius = w * 1.5f
        )
    )

    // ① 横向行线：1dp / 5dp，rgba(146,116,72,.03)
    // 屏上只有 1 个物理像素宽，.03 会被抗锯齿吃掉一半，这里提到 .047（0x0C）才和原型一个分量
    val rowGap = 6.dp.toPx()
    val lw = 1.dp.toPx()
    val rowCol = Color.Transparent   // 试验：横格线整层关掉，看"旧"是不是它给的
    val colCol = Color.Transparent   // 试验：竖链纹同关
    var y = rowGap
    while (y < h) {
        drawLine(rowCol, Offset(0f, y), Offset(w, y), lw)
        y += rowGap
    }

    // ② 纵向链纹：1dp / 30dp，rgba(146,116,72,.022)
    val colGap = 30.dp.toPx()
    var x = colGap
    while (x < w) {
        drawLine(colCol, Offset(x, 0f), Offset(x, h), lw)
        x += colGap
    }

    // ③ 竖向柔光带：16% 处起、42% 最亮、74% 收，rgba(255,252,244,.34)
    drawRect(
        Brush.horizontalGradient(
            0.00f to Color.Transparent,
            0.16f to Color.Transparent,
            0.42f to Color(if (dk) 0x0AFFFCF4 else 0x2CFFFCF4),
            0.74f to Color.Transparent,
            1.00f to Color.Transparent
        )
    )

    // ⑤ 四周暗角：inset 0 0 36px rgba(140,105,60,.10)
    // 四条边各画一道渐变，角上会叠一次，正好比直线稍深一点，接近原型的 inset 阴影
    // 暗底不画：底色本来就暗，再压一圈就成了四周发黑的隧道
    if (!dk) {
        val edge = 36.dp.toPx()
        val shade = Color(0x0D8C693C)
        drawRect(Brush.verticalGradient(listOf(shade, Color.Transparent), 0f, edge))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, shade), h - edge, h))
        drawRect(Brush.horizontalGradient(listOf(shade, Color.Transparent), 0f, edge))
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, shade), w - edge, w))
    }

    // ⑥ 纸的颗粒：最后压一层，全屏平铺，噪点比纸深一点点
    // 暗底跳过：这张噪点图只有暗点，压在墨色上没有纹理，只剩脏
    if (!dk) {
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawRect(0f, 0f, w, h, GRAIN_PAINT)
        }
    }
}

/**
 * 器物材质 · 宣纸片
 *
 * 字墙这张卡不是普通纸卡，是「印谱」的一页 —— 一枚枚朱印钤在同一张纸上。
 * 所以它的底要更实、更暖，而且必须有三样只有宣纸才有的东西：
 *   1. 帘纹：抄纸时竹帘留下的平行细线，竖向等距，是判断「这是纸不是色块」的第一眼
 *   2. 纤维：纸浆里没打散的短纤维，横七竖八，长短不一
 *   3. 边缘沉：纸有厚度，四边会压出一圈极淡的暗，中间反而最亮
 *
 * 印泥压在这样一张纸上，红才有依附；压在纯米色卡上，红就是浮着的。
 */
/**
 * 器物材质 · 墨卡
 *
 * 深色卡不是「黑一点的纸卡」：它是压在纸上的一块墨。所以边要轻（一道 6% 白，
 * 不是厚描边），上缘还要有一线极淡的内影 —— 卡缘沉下去，人才读得出它比纸低半点。
 * 四张墨卡共用这一个入口，颜色和边只在这里定义一次。
 */
fun Modifier.inkCard(shape: RoundedCornerShape = RoundedCornerShape(20.dp)): Modifier = this
    .clip(shape)
    .background(T.deep)
    .drawWithContent {
        drawContent()
        // 上缘 1.5dp 的内影：只压住卡边，不碰正文
        drawRect(
            Brush.verticalGradient(listOf(T.deepInset, Color.Transparent), 0f, 1.5.dp.toPx())
        )
    }
    .border(1.dp, T.deepLine, shape)

/**
 * 连体卡：一张卡里两个分区（上半墨、下半纸），中间不裂缝。
 *
 * 以前「摘要 + 明细」是两张卡上下摞着，中间 14dp 的缝会把一件事拆成两件。
 * 合到一张卡里只看一眼就知道「上面是结论，下面是条目」—— 攻玉那边就是这么用的。
 */
fun Modifier.splitCard(): Modifier = this
    .shadow(
        9.dp, RoundedCornerShape(T.rCard), clip = false,
        ambientColor = Color(0xFF3A2C1A).copy(alpha = .16f),
        spotColor = Color(0xFF3A2C1A).copy(alpha = .26f)
    )
    .clip(RoundedCornerShape(T.rCard))
    .border(1.dp, T.hair, RoundedCornerShape(T.rCard))

fun Modifier.xuanPaper(bg: Color = Color(0xFFFBF3E1)): Modifier = this
    .shadow(
        // 纸和桌纸（页底）同色系，全靠这道影和纸边分层；影浅了就糊成一片
        11.dp, RoundedCornerShape(T.rCard), clip = false,
        ambientColor = Color(0xFF3A2C1A).copy(alpha = .18f),
        spotColor = Color(0xFF3A2C1A).copy(alpha = .32f)
    )
    .clip(RoundedCornerShape(T.rCard))
    .background(if (Toggles.dark) Color(0xFF26201B) else bg)
    .drawBehind {
        val w = size.width
        val h = size.height
        val dk = Toggles.dark

        // ① 帘纹：竖线，16dp 一道，淡到要凑近才看得见。太明显就成了方格纸
        val gap = 16.dp.toPx()
        val lw = 1.dp.toPx()
        var x = gap
        while (x < w) {
            drawLine(if (dk) Color(0x0BEDE3D2) else Color(0x0B9A7B45), Offset(x, 0f), Offset(x, h), lw)
            x += gap
        }

        // ② 云斑：纸浆厚薄不匀，一页纸上总有几处偏暗偏亮。不做就是一块死平的白
        val clouds = listOf(
            Triple(.22f, .18f, .55f),
            Triple(.78f, .62f, .48f),
            Triple(.45f, .88f, .42f)
        )
        clouds.forEach { (fx, fy, fr) ->
            drawRect(
                Brush.radialGradient(
                    listOf(if (dk) Color(0x10EDE3D2) else Color(0x12A8834C), Color.Transparent),
                    center = Offset(w * fx, h * fy),
                    radius = w * fr
                )
            )
        }

        // ② 纤维：横的短丝，密而淡。seed 固定，每次重组长一样
        val rnd = java.util.Random(20261213L)
        val n = (w * h / (520f * 520f) * 160f).toInt().coerceIn(90, 260)
        repeat(n) {
            val y = rnd.nextFloat() * h
            val xx = rnd.nextFloat() * w
            val len = (2f + rnd.nextFloat() * 9f) * (w / 900f).coerceIn(.7f, 1.6f)
            val dy = (rnd.nextFloat() - .5f) * 2.2f
            drawLine(
                if (dk) Color(0x10EDE3D2) else Color(0x168A6A38),
                Offset(xx, y), Offset(xx + len, y + dy),
                strokeWidth = (0.7f + rnd.nextFloat() * 0.7f) * (w / 900f).coerceIn(.7f, 1.5f),
                cap = StrokeCap.Round
            )
        }

        // ③ 边缘沉：四边各一道极淡的渐变，纸才有厚度
        val edge = 26.dp.toPx()
        val shade = if (dk) Color(0x14000000) else Color(0x1C8A6534)
        drawRect(Brush.verticalGradient(listOf(shade, Color.Transparent), 0f, edge))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, shade), h - edge, h))
        drawRect(Brush.horizontalGradient(listOf(shade, Color.Transparent), 0f, edge))
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, shade), w - edge, w))

        // ④ 纸的颗粒：比普通纸卡轻一半，重了会盖住印泥的颗粒
        if (!dk) drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, w, h, XUAN_GRAIN) }
    }
    .border(1.dp, if (Toggles.dark) Color(0xFF3E352C) else Color(0xFFDCC69C), RoundedCornerShape(T.rCard))

private val XUAN_GRAIN: android.graphics.Paint by lazy {
    android.graphics.Paint().apply {
        shader = android.graphics.BitmapShader(
            GRAIN_TILE,
            android.graphics.Shader.TileMode.REPEAT,
            android.graphics.Shader.TileMode.REPEAT
        )
        alpha = 78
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
/**
 * 页头卡：每页顶上那块「这页有多少」的汇总。日记是今日一字，信件是几封未拆，
 * 年谱是几篇几百字，我的是几篇连几天。
 *
 * 原来它叫 inkCard，是深墨底 —— 五页翻过去，每页头顶都压一块黑，读起来像每页都顶着
 * 同一个仪表盘，而且全页最重的色压在「提醒」上，正文反而轻。
 *
 * 现在换成压印的浅纸卡：底色比纸面深一档、贴着纸不浮起、只有一道细描边。
 * 不上浮这一点很关键 —— 它不立起来，就不会跟下面那张真正要读的纸卡抢「谁是主角」。
 * 章节是有手感的，页头也应该有，只是不该用黑来表达。
 */
fun Modifier.headCard(): Modifier = this
    .clip(RoundedCornerShape(20.dp))
    .background(T.head)
    .border(1.dp, T.hair, RoundedCornerShape(20.dp))
    .drawWithContent {
        drawContent()
        // 顶端一线内高光，像纸被压过一道：不是亮刮痕，压到 0.5 就够
        val h = 1.dp.toPx()
        drawLine(
            Color.White.copy(alpha = if (Toggles.dark) .05f else .55f),
            Offset(0f, h / 2f), Offset(size.width, h / 2f), strokeWidth = h
        )
    }

fun Modifier.paperCard(bg: Color = T.surface, shadow: Boolean = true): Modifier = this
    .then(
        // 同一屏里两张卡都带影，两张就都"立"起来了，焦点会被摊平。需要降级的那张传 shadow = false
        if (shadow) Modifier.shadow(
            7.dp, RoundedCornerShape(T.rCard), clip = false,
            ambientColor = Color(0xFF3A2C1A).copy(alpha = .16f),
            spotColor = Color(0xFF3A2C1A).copy(alpha = .26f)
        ) else Modifier
    )
    .clip(RoundedCornerShape(T.rCard))
    .background(bg)
    .border(1.dp, T.hair, RoundedCornerShape(T.rCard))
    .drawWithContent {
        drawContent()
        // 暗底那道“顶端一线高光”要压下去，白线在墨面上是一道亮刮痕
        val h = 1.dp.toPx()
        drawLine(
            Color.White.copy(alpha = if (Toggles.dark) .07f else .75f),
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

/**
 * 印章的红。参考的是真印泥钤在宣纸上的正红，
 * 比界面主色 T.brand（砖红）艳一档 —— 印章本来就是点睛的那一下。
 */
private val SEAL_RED = Color(0xFFD5230F)

/**
 * 印泥的颗粒：朱色不能是平涂，压到纸上得有一层细砂。
 * 复用砖面的中性噪点（暗亮各半），压得很轻，只让红「浊」一点。
 */
private val SEAL_GRAIN by lazy { brickGrainPaint(130) }

/**
 * 朱印一格：外框 + 白缝 + 内底，三层。
 *
 * 按真的是印章钤在纸上来的：
 *  1. 外面一道粗红框，四条边的粗细各不一样，还有断口和外侧的毛刺
 *  2. 框和内底之间留一条纸色的细缝 —— 这是「章」和「色块」的分界
 *  3. 内底不是齐边的方块，边上有吃墨的起伏，中间压一层细颗粒
 *
 * 内底上的字由调用方叠 Text，这里只画印面。
 * seed 取日期串，同一格每次重组长相固定，不会刷新就换一张脸。
 *
 * weak 是「盖得虚不虚」：0 是印石压得实，1 是印泥不够、按得轻。
 * 月印就靠它分档 —— 写得少的那一个月，印是虚的、断的、透纸的；
 * 写得多的，框满、墨实、边上挤得出毛。同一个画法，一个参数。
 */
fun Modifier.sealCell(
    seed: Int,
    tiltDeg: Float,
    ink: Color = SEAL_RED,
    weak: Float = 0f
): Modifier = this
    .graphicsLayer(rotationZ = tiltDeg)
    .drawWithCache {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@drawWithCache onDrawBehind { }
        val rnd = java.util.Random((seed.toLong() and 0xFFFFFFFFL) * 7919L + 13L)

        // 抖动幅度要按实际尺寸封顶：小印抖一两像素正好，整卡大的年印抖十来像素就歪了
        val ampO = (w * .013f).coerceAtMost(2.6f.dp.toPx())
        val ampI = (w * .015f).coerceAtMost(2.0f.dp.toPx())
        val stepsI = 12
        val nSide = 10

        // 内底：缩进 10.8% —— 外框 6.4%、白缝 4.4%、内底 78%，这个比例是照真印量的
        // 盖得虚时内底再缩一圈：按得轻，墨只吃到中间
        val inset = w * (.105f + .040f * weak)
        val innerPts = ArrayList<Offset>(stepsI * 4)
        fun innerEdge(x0: Float, y0: Float, x1: Float, y1: Float) {
            for (i in 0 until stepsI) {
                val t = i.toFloat() / stepsI
                innerPts.add(Offset(
                    x0 + (x1 - x0) * t + (rnd.nextFloat() - .5f) * 2f * ampI,
                    y0 + (y1 - y0) * t + (rnd.nextFloat() - .5f) * 2f * ampI))
            }
        }
        innerEdge(inset, inset, w - inset, inset)
        innerEdge(w - inset, inset, w - inset, h - inset)
        innerEdge(w - inset, h - inset, inset, h - inset)
        innerEdge(inset, h - inset, inset, inset)
        val inner = Path().apply {
            moveTo(innerPts[0].x, innerPts[0].y)
            for (i in 1 until innerPts.size) lineTo(innerPts[i].x, innerPts[i].y)
            close()
        }

        /**
         * 外框不是描出来的线，是一圈填出来的环。
         *
         * 描边做不出「粗细不匀」：线宽一改，接缝处就鼓成一串珠子。
         * 真的印石边是刻刀走出来的，一边走一边颤，宽度连续地变 ——
         * 所以按周长取点，每点算一个厚度，外圈走一遍、内圈倒着走一遍，
         * 中间那块填上，就是一整圈连续变宽的墨。
         */
        val arm = w * .050f
        val baseW = w * .078f
        val sides4 = listOf(
            Triple(Offset(arm, arm), Offset(w - arm, arm), Offset(0f, -1f)),
            Triple(Offset(w - arm, arm), Offset(w - arm, h - arm), Offset(1f, 0f)),
            Triple(Offset(w - arm, h - arm), Offset(arm, h - arm), Offset(0f, 1f)),
            Triple(Offset(arm, h - arm), Offset(arm, arm), Offset(-1f, 0f))
        )
        // 厚度 = 两条不同频率的正弦叠起来（走刀的颤），再挖一处断口
        val ph1 = rnd.nextFloat() * 6.2832f
        val ph2 = rnd.nextFloat() * 6.2832f
        val k1 = 1.2f + rnd.nextFloat() * .9f
        val k2 = 3.4f + rnd.nextFloat() * 1.6f
        // 崩口只落在边的中段，不落在角上：角一崩，印就不是印了，是被擦掉一块的贴纸
        // t 是沿周长归一化的位置，四个角正好在 0 / .25 / .5 / .75 —— 所以先挑一条边，再在边内取点
        val notchAt = if (rnd.nextFloat() < .34f + .52f * weak)
            (rnd.nextInt(4) + .18f + rnd.nextFloat() * .64f) * .25f else -1f
        // 缺口按绝对宽度算（三到六 dp），不然整卡大的年印上会崩成一条大豁口
        val notchHalf = ((3f + rnd.nextFloat() * 3f) * (1f + .6f * weak)).dp.toPx() / (4f * w)
        val notch2 = if (rnd.nextInt(2) == 0)
            (rnd.nextInt(4) + .20f + rnd.nextFloat() * .60f) * .25f else -1f
        val notch2Half = 3f.dp.toPx() / (4f * w)
        fun thickAt(t: Float): Float {
            var th = baseW * (1f + .24f * kotlin.math.sin(ph1 + t * 6.2832f * k1) +
                .10f * kotlin.math.sin(ph2 + t * 6.2832f * k2))
            // 崩口：走刀断了一下，那一段只剩一丝
            if (notchAt >= 0f && kotlin.math.abs(t - notchAt) < notchHalf) th *= .22f
            if (notch2 >= 0f && kotlin.math.abs(t - notch2) < notch2Half) th *= .35f
            return th.coerceAtLeast(baseW * .12f)
        }
        // 采样点跟着尺寸走：巴掌大的日印二十六点就够，整卡大的年印得密，
        // 不然一圈边成了折线，像多边形不像是刻出来的
        val nPer = (w / 5f).toInt().coerceIn(26, 120)
        val total = nPer * 4
        val outerPts = ArrayList<Offset>(total)
        val innerRing = ArrayList<Offset>(total)
        // 碎抖幅度：外圈比内圈大，毛口朝外长
        // 抖多少要看相邻两点隔多远，不能按整枚印的比例来 ——
        // 小印两点隔一毫米，抖一毫米正好；年印两点隔九毫米还抖一毫米就太少了，
        // 可按比例抖七毫米又抖成齿锯。所以按点距给。
        val stepW = w / nPer
        val roughO = stepW * .9f
        var jit = 0f
        var idx = 0
        for ((a, b, nrm) in sides4) {
            for (i in 0 until nPer) {
                val t = idx.toFloat() / total
                val f = i.toFloat() / nPer
                // 中线本身也抖一丝，不然四条边像尺子
                val wob = (rnd.nextFloat() - .5f) * ampO * .7f
                val cx = a.x + (b.x - a.x) * f + nrm.x * wob
                val cy = a.y + (b.y - a.y) * f + nrm.y * wob
                val half = thickAt(t) / 2f
                // 内外圈共用同一个抖动：整条边一起起伏，框的宽度不变。
                // 各抖各的会把厚度也抖乱，大印上就成了蕾丝边。
                // 四点换一次，不逐点换 —— 逐点是锯齿，四点一次才是手按下去的那点不匀
                if (idx % 4 == 0) jit = (rnd.nextFloat() - .5f) * roughO
                outerPts.add(Offset(cx + nrm.x * (half + jit), cy + nrm.y * (half + jit)))
                innerRing.add(Offset(cx - nrm.x * (half + jit), cy - nrm.y * (half + jit)))
                idx++
            }
        }
        val frame = Path().apply {
            moveTo(outerPts[0].x, outerPts[0].y)
            for (i in 1 until outerPts.size) lineTo(outerPts[i].x, outerPts[i].y)
            close()
            // 内圈倒着走，环绕方向相反，nonzero 才挖得空
            val rev = innerRing.asReversed()
            moveTo(rev[0].x, rev[0].y)
            for (i in 1 until rev.size) lineTo(rev[i].x, rev[i].y)
            close()
        }
        // 盖得虚：毛刺少、墨薄、内底透纸
        // 毛刺按尺寸给：小印十几根已经密，大印得跟着长
        val barbBase = (w / 11f).toInt().coerceIn(10, 80)
        val barbN = (barbBase * (1f - .6f * weak)).toInt().coerceAtLeast(3)
        val barbs = List(barbN) {
            val side = rnd.nextInt(4)
            val t = .06f + rnd.nextFloat() * .88f
            // 毛刺是纸上的细丝，粗细长度都得按死尺寸来。
            // 跟着印放大就成了十三像素粗的圆头棍，一圈排下来像串珠
            val len = (1.2f + rnd.nextFloat() * 2.4f).dp.toPx()
            val lean = (rnd.nextFloat() - .5f) * .9f * len
            when (side) {
                0 -> Offset(w * t, arm) to Offset(w * t + lean, arm - len)
                1 -> Offset(w - arm, h * t) to Offset(w - arm + len, h * t + lean)
                2 -> Offset(w * t, h - arm) to Offset(w * t + lean, h - arm + len)
                else -> Offset(arm, h * t) to Offset(arm - len, h * t + lean)
            }
        }
        // 渗墨：印泥从框里溢进白缝的那几丝，破了缝的干净
        val bleeds = List(3 + rnd.nextInt(3)) {
            val side = rnd.nextInt(4)
            val t = .12f + rnd.nextFloat() * .76f
            val len = (1.6f + rnd.nextFloat() * 2.4f).dp.toPx()
            val from = baseW * .40f
            when (side) {
                0 -> Offset(w * t, arm + from) to Offset(w * t + (rnd.nextFloat() - .5f) * len, arm + from + len)
                1 -> Offset(w - arm - from, h * t) to Offset(w - arm - from - len, h * t + (rnd.nextFloat() - .5f) * len)
                2 -> Offset(w * t, h - arm - from) to Offset(w * t + (rnd.nextFloat() - .5f) * len, h - arm - from - len)
                else -> Offset(arm + from, h * t) to Offset(arm + from + len, h * t + (rnd.nextFloat() - .5f) * len)
            }
        }
        val load = (.965f + (kotlin.math.abs(seed) % 5) * .008f) * (1f - .26f * weak)

        onDrawBehind {
            // 内底：实心，但压一层径向的深浅，不是一块死平的红
            // 印泥是盖在纸上的，一旦透出底色，红就被纸的米黄拉土了 —— 所以压到近乎实心
            // 唯独 weak 大的时候要故意透：那是没按实，纸该露出来
            // 只让墨薄一点，别让深浅变成两种红 —— 同一块印泥，压得轻是薄，不是换色
            val inside = load * (1f - .17f * weak)
            drawPath(inner, Brush.radialGradient(
                0f to ink.copy(alpha = .95f * inside),
                .72f to ink.copy(alpha = inside),
                1f to ink.copy(alpha = inside),
                center = Offset(w / 2f, h / 2f),
                radius = kotlin.math.max(w, h) * .80f))
            clipPath(inner) {
                drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, w, h, SEAL_GRAIN) }
            }
            // 外框：一整圈连续变宽的墨
            drawPath(frame, ink.copy(alpha = load * .97f))
            clipPath(frame) {
                drawIntoCanvas { it.nativeCanvas.drawRect(0f, 0f, w, h, SEAL_GRAIN) }
            }
            // 外侧毛刺：印泥从边上挤出去的那几丝。一股不到一毫米粗
            barbs.forEach { (a, b) ->
                drawLine(ink.copy(alpha = .70f * load), a, b,
                    strokeWidth = 1.1f.dp.toPx(), cap = StrokeCap.Round)
            }
            // 渗进白缝的墨丝
            bleeds.forEach { (a, b) ->
                drawLine(ink.copy(alpha = .55f * load), a, b,
                    strokeWidth = .9f.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }