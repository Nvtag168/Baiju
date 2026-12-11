package com.ren.baiju

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 时间囊：一屏铺满（时光信件 + 焚化炉 + 打脸日历），全部真数据 */
@Composable
fun TimeCapsulePage() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val repo = remember { Store.get(ctx) }
    val now = System.currentTimeMillis()

    DiaryScreen {
        Row(Modifier.fallingIn(0).fillMaxWidth().padding(bottom = 22.dp), verticalAlignment = Alignment.Bottom) {
            Text("时间囊", fontSize = 40.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink)
            Spacer(Modifier.weight(1f))
        }

        LettersSection(repo, now, 1)
        Spacer(Modifier.height(24.dp))
        BurnSection(repo, now, 2)
        Spacer(Modifier.height(24.dp))
        FlagsSection(repo, 3)
        Spacer(Modifier.height(40.dp))
    }
}

private fun fmtDay(ms: Long): String = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date(ms))
private fun daysLeft(ms: Long, now: Long): Long = Math.max(0, (ms - now) / 86400000L)
private fun daysSpan(from: Long, to: Long): Long = Math.max(0, (to - from) / 86400000L)

/**
 * 封条：一条压在深卡上的斜纹纸带，中间一句「封 · N 天后开」。
 * 深色卡上不能用橙色或大面积纯色（会显脏），所以底色只比卡面亮一点点，靠 45° 细斜纹说明「封住了」。
 */
@Composable
private fun SealBand(days: Long) {
    Box(
        Modifier.fillMaxWidth().height(34.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(T.onDeep.copy(0.075f))
            .drawBehind {
                val step = 9.dp.toPx()
                var x = -size.height
                while (x < size.width) {
                    drawLine(
                        color = T.onDeep.copy(alpha = 0.095f),
                        start = Offset(x, size.height),
                        end = Offset(x + size.height, 0f),
                        strokeWidth = 1.dp.toPx()
                    )
                    x += step
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            "封 · ${if (days <= 0) "今天开" else "$days 天后开"}",
            fontSize = 11.5.sp, color = T.onDeep.copy(0.7f)
        )
    }
}

@Composable
private fun LettersSection(repo: Repo, now: Long, index: Int = 0) {
    var version by remember { mutableIntStateOf(0) }
    val letters = remember(version) { repo.letters() }
    var composing by remember { mutableStateOf(false) }

    Text("时光信件", fontSize = 19.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink)
    Spacer(Modifier.height(10.dp))

    if (composing) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var days by remember { mutableStateOf("30") }
        Column(Modifier.fillMaxWidth().paperCard()
            .border(1.dp, T.hair, RoundedCornerShape(T.rCard)).padding(18.dp)) {
            Field("写给") { BasicTextField(value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth(), textStyle = TextStyle(fontSize = Type.body, color = T.ink), cursorBrush = SolidColor(T.brand)) }
            Spacer(Modifier.height(10.dp))
            Field("内容") { BasicTextField(value = body, onValueChange = { body = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp), textStyle = TextStyle(fontSize = Type.bodyS, color = T.ink2, lineHeight = 22.sp), cursorBrush = SolidColor(T.brand)) }
            Spacer(Modifier.height(10.dp))
            Field("多少天后解锁") { BasicTextField(value = days, onValueChange = { days = it.filter { c -> c.isDigit() } }, modifier = Modifier.fillMaxWidth(), textStyle = TextStyle(fontSize = Type.body, color = T.ink), cursorBrush = SolidColor(T.brand)) }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GhostBtn("取消") { composing = false }
                SolidBtn("存进时间囊") {
                    if (body.isNotBlank()) { repo.addLetter(title, body, now + (days.toLongOrNull() ?: 30) * 86400000L); composing = false; version++ }
                }
            }
        }
        return
    }

    // 最新一封：深色大卡
    val latest = letters.maxByOrNull { it.unlockAt }
    if (latest == null) {
        // 空态：深色引导卡，保持视觉分量
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(T.rCard)).background(T.deep).padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.clip(RoundedCornerShape(T.rChip)).background(Color.White.copy(0.12f)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                    Text("还没有信", fontSize = Type.tiny, color = T.onDeep.copy(0.85f))
                }
                Text("写给未来", fontSize = Type.tiny, color = T.onDeep.copy(0.5f))
            }
            Spacer(Modifier.height(14.dp))
            Text("给未来的自己写句话，\n定个日子再打开。", fontSize = 17.sp, color = T.onDeep, lineHeight = 28.sp)
            Spacer(Modifier.height(10.dp))
            Text("到期之前，它一直封着。", fontSize = Type.tiny, color = T.onDeep.copy(0.45f))
        }
        Spacer(Modifier.height(12.dp))
    }
    if (latest != null) {
        val locked = latest.unlockAt > now
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(T.rCard)).background(T.deep).padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.clip(RoundedCornerShape(T.rChip)).background(Color.White.copy(0.12f)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                    Text(if (locked) "未解锁" else "可打开", fontSize = Type.tiny, color = T.onDeep.copy(0.85f))
                }
                if (locked) {
                    // 对齐 HTML：倒计时就在深卡右上角，数字用宋体 19sp 加重，不再单开一张白卡
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("还有 ", fontSize = 13.sp, color = T.onDeep.copy(0.8f))
                        Text("${daysLeft(latest.unlockAt, now)}", fontSize = 19.sp, fontWeight = FontWeight.Bold,
                            fontFamily = T.serif, color = T.onDeep, lineHeight = 19.sp)
                        Text(" 天", fontSize = 13.sp, color = T.onDeep.copy(0.8f))
                    }
                } else {
                    Text("已到期", fontSize = Type.tiny, color = T.onDeep.copy(0.55f))
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(latest.title.ifEmpty { "一封信用" }, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = T.onDeep)
            Spacer(Modifier.height(5.dp))
            Text("${fmtDay(latest.unlockAt)} 解锁 · 写于 ${fmtDay(latest.createdAt)}", fontSize = Type.tiny, color = T.onDeep.copy(0.5f))
            if (!locked) {
                Spacer(Modifier.height(10.dp))
                Text(latest.body, fontSize = Type.bodyS, color = T.onDeep.copy(0.85f), lineHeight = 22.sp, maxLines = 6)
            }
        }
        Spacer(Modifier.height(9.dp))
    }

    // 信件列表
    letters.sortedBy { it.unlockAt }.forEach { l ->
        val locked = l.unlockAt > now
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).clip(CircleShape).background(if (locked) T.track else T.soft), contentAlignment = Alignment.Center) {
                Text(if (locked) "封" else "启", fontSize = 12.sp, color = if (locked) T.sub else T.brand)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(l.title.ifEmpty { "一封信用" }, fontSize = Type.body, color = T.ink, fontWeight = if (locked) FontWeight.Normal else FontWeight.Medium)
                Spacer(Modifier.height(3.dp))
                Text(if (locked) "还有 ${daysLeft(l.unlockAt, now)} 天" else "已解锁 · 可重读", fontSize = Type.tiny, color = T.sub)
            }
            Text("›", fontSize = 18.sp, color = T.sub.copy(0.5f))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
    }
    Spacer(Modifier.height(12.dp))
    SolidBtn("写一封给未来") { composing = true }
}

@Composable
private fun BurnSection(repo: Repo, now: Long, index: Int = 0) {
    var version by remember { mutableIntStateOf(0) }
    val burns = remember(version) { repo.burns() }
    var composing by remember { mutableStateOf(false) }

    Text("烦恼焚化炉", fontSize = 19.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink)
    Spacer(Modifier.height(10.dp))

    if (composing) {
        var body by remember { mutableStateOf("") }
        Column(Modifier.fillMaxWidth().paperCard()
            .border(1.dp, T.hair, RoundedCornerShape(T.rCard)).padding(18.dp)) {
            Field("写下来，锁一周") { BasicTextField(value = body, onValueChange = { body = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp), textStyle = TextStyle(fontSize = Type.bodyS, color = T.ink2, lineHeight = 22.sp), cursorBrush = SolidColor(T.brand)) }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GhostBtn("取消") { composing = false }
                SolidBtn("扔进去 · 锁 7 天") { if (body.isNotBlank()) { repo.addBurn(body, now + 7 * 86400000L); composing = false; version++ } }
            }
        }
        return
    }

    // 到期前彻底锁着：正文一个字都不显示，也不能烧。
    // 时间到了才「打开」，打开以后才让人决定：烧掉，还是留下。
    val locked = burns.filter { it.kept == 0 && it.unlockAt > now }
    val due = burns.filter { it.kept == 0 && it.unlockAt <= now }
    val kept = burns.filter { it.kept == 1 }

    // ── 焚化炉：照 HTML .furnace 重写 ──
    // 关键差别：HTML 用 clip-path 把整块文字从下往上裁掉；之前 Compose 版是逐行改 height，
    // 等于把字压扁，所以看着「字在跳」。这里改成 drawWithContent + clipRect，行高永远不变。
    var phase by remember { mutableIntStateOf(0) } // 0 常态 / 1 燃烧 / 2 烧完 / 3 退场
    val burn = remember { Animatable(0f) }
    val afterA = remember { Animatable(0f) }
    val afterY = remember { Animatable(9f) }
    val backA = remember { Animatable(1f) }
    val backY = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun burnIt(note: BurnNote) {
        if (phase != 0) return
        scope.launch {
            phase = 1
            burn.snapTo(0f)
            // 900ms 走完：再长的话，正文裁光之后那块空卡会停在那儿，像卡死了
            burn.animateTo(1f, tween(durationMillis = 900, easing = LinearEasing))
            phase = 2
            afterA.snapTo(0f)
            afterY.snapTo(9f)
            val intro = launch { afterY.animateTo(0f, tween(850, easing = CubicBezierEasing(0.2f, 0.7f, 0.3f, 1f))) }
            afterA.animateTo(1f, tween(850))
            intro.join()
            delay(2980)                      // 1420 → 4400 停留
            phase = 3                        // 「烧掉了」退场 0.46s
            val outro = launch { afterY.animateTo(-5f, tween(460)) }
            afterA.animateTo(0f, tween(460))
            outro.join()
            // 眼睛看到「烧掉了」，这一刻才真的从库里删掉。以前只演动画不删数据，是假的。
            repo.deleteBurn(note.id)
            version++
            phase = 0
            burn.snapTo(0f)
            backA.snapTo(0f)
            backY.snapTo(10f)
            val back = launch { backY.animateTo(0f, tween(800, easing = CubicBezierEasing(0.22f, 0.8f, 0.24f, 1f))) }
            backA.animateTo(1f, tween(800))
            back.join()
        }
    }

    val furnaceBg by animateColorAsState(
        targetValue = if (phase >= 2) Color(0xFF0A0605) else T.deep,
        animationSpec = tween(800), label = "furnaceBg"
    )
    // 炉里/到期那两行小字：燃烧 860ms 后开始淡出
    val metaA by animateFloatAsState(
        targetValue = if (phase == 0) 1f else 0f,
        animationSpec = tween(380, delayMillis = if (phase == 0) 0 else 860),
        label = "furnaceMeta"
    )

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(furnaceBg)
            .animateContentSize(tween(340, easing = CubicBezierEasing(0.2f, 0.7f, 0.3f, 1f)))
            .padding(horizontal = 18.dp, vertical = if (phase >= 2) 20.dp else 18.dp)
    ) {
        if (phase >= 2) {
            Column(
                Modifier.fillMaxWidth().heightIn(min = 84.dp)
                    .graphicsLayer { alpha = afterA.value; translationY = afterY.value.dp.toPx() },
                verticalArrangement = Arrangement.Center
            ) {
                Text("烧掉了。", fontSize = 21.sp, fontFamily = T.serif, color = T.onDeep.copy(0.82f))
                Spacer(Modifier.height(10.dp))
                Text("这一条不会再回来了。", fontSize = 12.5.sp, color = T.onDeep.copy(0.4f))
            }
        } else {
            Row(
                Modifier.fillMaxWidth().graphicsLayer { alpha = metaA },
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("炉里", fontSize = 11.5.sp, color = T.onDeep.copy(0.5f))
                Text(
                    when {
                        due.isNotEmpty() -> "${due.size} 件到期，等你决定"
                        locked.isNotEmpty() -> "${locked.size} 件锁着"
                        else -> "空着"
                    },
                    fontSize = 11.5.sp, color = Color(0xFFC8794F)
                )
            }
            Spacer(Modifier.height(12.dp))

            val bodyAlpha = if (phase == 0) backA.value else 1f
            val bodyY = if (phase == 0) backY.value else 0f

            when {
                // ① 到期了：炉口自己打开，字露出来，看完了才给两个选择
                due.isNotEmpty() -> {
                    val top = due.first()
                    Column(
                        Modifier.fillMaxWidth()
                            .graphicsLayer { alpha = bodyAlpha; translationY = bodyY.dp.toPx() }
                            .drawWithContent {
                                if (phase == 1) {
                                    // 整块文字随灼边自下而上被裁掉，行高不变，字不会被压扁
                                    val keep = 1f - burn.value
                                    clipRect(left = 0f, top = 0f, right = size.width, bottom = size.height * keep) {
                                        this@drawWithContent.drawContent()
                                    }
                                    drawBurnEdge(size.height * keep, edgeScale(burn.value), edgeAlpha(burn.value))
                                } else this@drawWithContent.drawContent()
                            }
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.clip(RoundedCornerShape(T.rChip))
                                    .background(Color.White.copy(0.13f))
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text("已开封", fontSize = Type.tiny, color = T.onDeep.copy(0.88f))
                            }
                            Spacer(Modifier.weight(1f))
                            if (due.size > 1) {
                                Text("还有 ${due.size - 1} 条", fontSize = Type.tiny, color = T.onDeep.copy(0.45f))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            top.body, fontSize = 17.sp, fontFamily = T.serif, color = T.onDeep,
                            lineHeight = 28.sp, maxLines = 12
                        )
                        Spacer(Modifier.height(10.dp))
                        val held = daysSpan(top.createdAt, now)
                        Text(
                            "写于 ${fmtDay(top.createdAt)}" + if (held >= 1) " · 封了 $held 天" else "",
                            fontSize = Type.tiny, color = T.onDeep.copy(0.42f)
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Box(
                                Modifier.clip(RoundedCornerShape(T.rChip)).background(T.brand)
                                    .pressClickable { repo.keepBurn(top.id); version++ }
                                    .padding(horizontal = 20.dp, vertical = 10.dp)
                            ) {
                                Text("留下", fontSize = Type.sub, color = Color.White)
                            }
                            Box(
                                Modifier.clip(RoundedCornerShape(T.rChip)).background(Color.White.copy(0.09f))
                                    .pressClickable { burnIt(top) }
                                    .padding(horizontal = 20.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    if (phase == 1) "正在烧…" else "烧掉",
                                    fontSize = Type.sub, color = T.onDeep.copy(0.72f)
                                )
                            }
                        }
                    }
                }

                // ② 还锁着：只给一条封条，正文一个字都不露
                locked.isNotEmpty() -> {
                    val next = locked.minOf { it.unlockAt }
                    Column(
                        Modifier.fillMaxWidth()
                            .graphicsLayer { alpha = bodyAlpha; translationY = bodyY.dp.toPx() }
                    ) {
                        SealBand(daysLeft(next, now))
                        Spacer(Modifier.height(13.dp))
                        Text(
                            "锁着的时候，里面的字看不见。", fontSize = 12.5.sp,
                            color = T.onDeep.copy(0.45f)
                        )
                    }
                }

                else -> {
                    Text("炉子是空的。", fontSize = Type.bodyS, color = T.onDeep.copy(0.7f))
                    Spacer(Modifier.height(5.dp))
                    Text("写下不想留着的，锁几天。", fontSize = 12.5.sp, color = T.onDeep.copy(0.4f))
                }
            }

            Spacer(Modifier.height(13.dp))
            Text(
                when {
                    due.isNotEmpty() -> "看完了再决定：烧掉，或者留下。"
                    locked.isNotEmpty() -> "到期那天它会自己打开，在那之前烧不了。"
                    else -> "到期那天它会自己回来。"
                },
                fontSize = 11.5.sp, color = T.onDeep.copy(0.38f),
                modifier = Modifier.graphicsLayer { alpha = metaA }
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    SolidBtn("扔进去 · 锁 7 天") { composing = true }

    if (locked.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        // 对齐 HTML .countdown：无底色无边框，大号砖红数字压在灰字上方
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            locked.take(2).forEach { b ->
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${daysLeft(b.unlockAt, now)}", fontSize = 40.sp, fontWeight = FontWeight.Bold,
                            color = T.brand, lineHeight = 40.sp)
                        Spacer(Modifier.width(4.dp))
                        Text("天", fontSize = 12.sp, color = T.sub, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("${fmtDay(b.unlockAt)} 开 · 还封着", fontSize = 12.sp, color = T.sub, lineHeight = 18.sp)
                }
            }
        }
    }
    if (kept.isNotEmpty()) {
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text("留下的", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = T.ink)
            Spacer(Modifier.weight(1f))
            Text("${kept.size} 条", fontSize = Type.tiny, color = T.sub)
        }
        Spacer(Modifier.height(8.dp))
        kept.take(3).forEach { b ->
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Text(b.body, fontSize = Type.bodyS, color = T.ink2, lineHeight = 21.sp, maxLines = 4)
                Spacer(Modifier.height(5.dp))
                Text("留于 ${fmtDay(b.unlockAt)}", fontSize = Type.tiny, color = T.sub.copy(0.8f))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
        }
    }
}

@Composable
private fun FlagsSection(repo: Repo, index: Int = 0) {
    var version by remember { mutableIntStateOf(0) }
    val flags = remember(version) { repo.flags() }
    var composing by remember { mutableStateOf(false) }
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    Text("打脸日历", fontSize = 19.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink)
    Spacer(Modifier.height(10.dp))

    if (composing) {
        var title by remember { mutableStateOf("") }
        var date by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() + 7 * 86400000L))) }
        Column(Modifier.fillMaxWidth().paperCard()
            .border(1.dp, T.hair, RoundedCornerShape(T.rCard)).padding(18.dp)) {
            Field("要做到什么") { BasicTextField(value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth(), textStyle = TextStyle(fontSize = Type.body, color = T.ink), cursorBrush = SolidColor(T.brand)) }
            Spacer(Modifier.height(10.dp))
            Field("哪天检查（yyyy-MM-dd）") { BasicTextField(value = date, onValueChange = { date = it }, modifier = Modifier.fillMaxWidth(), textStyle = TextStyle(fontSize = Type.body, color = T.ink), cursorBrush = SolidColor(T.brand)) }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GhostBtn("取消") { composing = false }
                SolidBtn("立下") { if (title.isNotBlank()) { repo.addFlag(title, date); composing = false; version++ } }
            }
        }
        return
    }

    val due = flags.filter { it.dueDate <= today }
    due.forEach { f ->
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(T.rCard)).background(T.deep).padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${f.dueDate} 立", fontSize = Type.tiny, color = T.onDeep.copy(0.6f))
                Text("到期", fontSize = Type.tiny, color = T.brand)
            }
            Spacer(Modifier.height(10.dp))
            Text(f.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = T.onDeep)
            Spacer(Modifier.height(6.dp))
            Text("只问一句：做到了没？不罚。", fontSize = Type.tiny, color = T.onDeep.copy(0.5f))
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.clip(RoundedCornerShape(T.rChip)).background(if (f.done == 1) T.brand else Color.White)
                    .clickable { repo.toggleFlag(f.id, if (f.done == 1) 0 else 1); version++ }
                    .padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(if (f.done == 1) "✓ 做到了" else "做到了", fontSize = Type.tiny, color = if (f.done == 1) Color.White else T.ink)
                }
            }
        }
        Spacer(Modifier.height(9.dp))
    }

    if (flags.isEmpty()) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(T.rCard)).background(T.paperA)
            .border(1.dp, T.hair, RoundedCornerShape(T.rCard)).padding(20.dp)) {
            Text("还没有 flag", fontSize = Type.bodyS, fontWeight = FontWeight.Bold, color = T.ink)
            Spacer(Modifier.height(6.dp))
            Text("立一个，写上日期。到期那天它会跳出来问你一句：做到了没？只问不罚，不记仇。",
                fontSize = Type.bodyS, color = T.ink2, lineHeight = 22.sp)
        }
        Spacer(Modifier.height(12.dp))
    }

    val pending = flags.filter { it.dueDate > today }
    if (pending.isNotEmpty()) {
        Text("还没到期的", fontSize = Type.bodyS, fontWeight = FontWeight.Bold, color = T.ink)
        Spacer(Modifier.height(4.dp))
        pending.forEach { f ->
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(18.dp).clip(RoundedCornerShape(4.dp)).border(1.2.dp, T.sub.copy(0.4f), RoundedCornerShape(4.dp)))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(f.title, fontSize = Type.body, color = T.ink)
                    Spacer(Modifier.height(3.dp))
                    Text("${f.dueDate} · 还有 ${daysLeft(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(f.dueDate)!!.time, nowMillis())} 天问", fontSize = Type.tiny, color = T.sub)
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
        }
    }
    Spacer(Modifier.height(12.dp))
    SolidBtn("立一个 flag") { composing = true }
}

private fun nowMillis(): Long = System.currentTimeMillis()

/** 灼边横向呼吸：对应 HTML edgeRun 关键帧里的 7 段 scaleX */
private fun edgeScale(p: Float): Float = when {
    p < 0.06f -> 0.60f + 0.26f * (p / 0.06f)
    p < 0.26f -> 0.86f - 0.14f * ((p - 0.06f) / 0.20f)
    p < 0.52f -> 0.72f + 0.18f * ((p - 0.26f) / 0.26f)
    p < 0.78f -> 0.90f - 0.20f * ((p - 0.52f) / 0.26f)
    p < 0.93f -> 0.70f + 0.14f * ((p - 0.78f) / 0.15f)
    else -> 0.84f - 0.18f * ((p - 0.93f) / 0.07f)
}

/** 灼边透明度：6% 淡入，93% 之后收掉 */
private fun edgeAlpha(p: Float): Float = when {
    p < 0.06f -> p / 0.06f
    p < 0.93f -> 1f
    else -> (1f - (p - 0.93f) / 0.07f).coerceIn(0f, 1f)
}

/** 在 y 处画一道会呼吸的灼边：中间近白、两端渐隐的一条细线。深色卡上任何大范围柔光都会糊成脏块，所以不画光晕 */
private fun DrawScope.drawBurnEdge(y: Float, scaleX: Float, alpha: Float) {
    if (alpha <= 0.01f) return
    val w = (size.width * scaleX).coerceAtLeast(1f)
    val x0 = (size.width - w) / 2f
    val c0 = Color(0xFFFFC092)
    val h = 2.dp.toPx()
    drawRect(
        brush = Brush.horizontalGradient(
            0f to c0.copy(alpha = 0f),
            0.20f to c0.copy(alpha = 0.30f * alpha),
            0.5f to Color(0xFFFFF0DC).copy(alpha = 0.94f * alpha),
            0.80f to c0.copy(alpha = 0.30f * alpha),
            1f to c0.copy(alpha = 0f)
        ),
        topLeft = Offset(x0, y - h / 2f),
        size = Size(w, h)
    )
}
