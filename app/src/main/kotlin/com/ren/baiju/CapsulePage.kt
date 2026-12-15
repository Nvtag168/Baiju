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

fun fmtDay(ms: Long): String = SimpleDateFormat("yyyy.MM.dd", Locale.US).format(Date(ms))
/** 还有几天到期。按逻辑日数，不按零点，也不按 86,400,000 毫秒硬除 */
fun daysLeft(ms: Long, now: Long): Long = Math.max(0, logicalDaysBetween(now, ms))
fun daysSpan(from: Long, to: Long): Long = Math.max(0, logicalDaysBetween(from, to))

/**
 * 封条：一条压在深卡上的斜纹纸带，中间一句「封 · N 天后开」。
 * 深色卡上不能用橙色或大面积纯色（会显脏），所以底色只比卡面亮一点点，靠 45° 细斜纹说明「封住了」。
 */
@Composable
private fun SealBand(days: Long) {
    // 暗色下 onDeep 从深棕变成了米白，同一套 alpha 在深底上会亮出一块明显的灰砖，
    // 所以夜里把底和线都压掉一半，只留「这里封着」的意思。
    // 白天也从 7.5% 压到 5.5%：墨卡换纯墨之后，这道封条再亮一档就成了灰胶带
    val bandA = if (Toggles.dark) 0.03f else 0.055f
    val lineA = if (Toggles.dark) 0.06f else 0.075f
    Box(
        Modifier.fillMaxWidth().height(34.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(T.onDeep.copy(bandA))
            .drawBehind {
                val step = 9.dp.toPx()
                var x = -size.height
                while (x < size.width) {
                    drawLine(
                        color = T.onDeep.copy(alpha = lineA),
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
fun LettersSection(repo: Repo, index: Int = 0) {
    var version by remember { mutableIntStateOf(0) }
    val letters = remember(version) { repo.letters() }
    // 信封开没开、还有几天，全按逻辑日算；读 Day.key 才能在跨过日界线时自己重组
    val todayKey = Day.key
    var composing by remember { mutableStateOf(false) }

    // 不再另起「时光信件」小标题：墨段顶上那行灰字就是它的名字，两行名字隔 200px 是重复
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
                    if (body.isNotBlank()) { repo.addLetter(title, body, System.currentTimeMillis() + (days.toLongOrNull() ?: 30) * 86400000L); composing = false; version++ }
                }
            }
        }
        return
    }

    // 墨卡独立一张，信封列表另起一张白卡。
    // 试过把黑白两块拼成一张卡：卡里那道黑白的接缝怎么看都像印歪了，墨就得是墨、纸就得是纸
    val lockedLetters = letters.filter { dayKeyOf(it.unlockAt) > todayKey }
    val readable = letters.filter { dayKeyOf(it.unlockAt) <= todayKey }
    val nearest = lockedLetters.minByOrNull { it.unlockAt }
    Column(
        Modifier.fallingIn(index).fillMaxWidth().inkCard().padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Text("时光信件", fontSize = 12.sp, color = T.onDeep3, letterSpacing = 0.3.sp)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${lockedLetters.size}", fontSize = 52.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                color = T.onDeep, lineHeight = 54.sp)
            Spacer(Modifier.width(6.dp))
            Text("封未拆", fontSize = 14.sp, color = T.onDeep2, modifier = Modifier.padding(bottom = 8.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            when {
                letters.isEmpty() -> "还没有信。给未来的自己写句话，定个日子再打开。"
                nearest != null -> "共 ${letters.size} 封 · ${readable.size} 封已解锁可读 · 最近一封还有 ${daysLeft(nearest.unlockAt, System.currentTimeMillis())} 天到期"
                else -> "共 ${letters.size} 封 · 都已解锁可读"
            },
            fontSize = 12.5.sp, color = T.onDeep2, lineHeight = 19.sp
        )
    }
    // 拆成两张卡之后，缝要够：8dp 那张还是连在一起，16dp 才读得出是墨在上、纸在下
    Spacer(Modifier.height(16.dp))

    // 信封 + 写信入口装在同一个白卡里，卡里第一行就是它的名字
    Column(Modifier.fillMaxWidth().paperCard()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("信封", fontSize = 16.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                color = T.ink, letterSpacing = 0.4.sp)
            Spacer(Modifier.weight(1f))
            Text(
                if (letters.isEmpty()) "空的" else "${letters.size} 封 · 按解锁日排",
                fontSize = Type.tiny, color = T.sub.copy(0.8f)
            )
        }
        if (letters.isEmpty()) {
            Text(
                "写完定个日子，到期那天它自己会开。",
                fontSize = Type.bodyS, color = T.sub, lineHeight = 21.sp,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 14.dp)
            )
        } else {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                letters.sortedBy { it.unlockAt }.forEachIndexed { i, l ->
                    val locked = dayKeyOf(l.unlockAt) > todayKey
                    Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(30.dp).clip(CircleShape).background(if (locked) T.track else T.soft), contentAlignment = Alignment.Center) {
                            Text(if (locked) "封" else "启", fontSize = 12.sp, color = if (locked) T.sub else T.brand)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(l.title.ifEmpty { "一封信" }, fontSize = Type.body, color = T.ink,
                                fontWeight = if (locked) FontWeight.Normal else FontWeight.Medium, maxLines = 1)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                if (locked) "${fmtDay(l.unlockAt)} 解锁 · 写于 ${fmtDay(l.createdAt)} · 还有 ${daysLeft(l.unlockAt, System.currentTimeMillis())} 天"
                                else "${fmtDay(l.createdAt)} · 已解锁 · 可重读",
                                fontSize = Type.tiny, color = T.sub
                            )
                            if (!locked && l.body.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(l.body, fontSize = Type.bodyS, color = T.ink2, lineHeight = 21.sp, maxLines = 4)
                            }
                        }
                    }
                    if (i < letters.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
                }
            }
        }

        Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
        }
        Row(
            Modifier.fillMaxWidth()
                .pressClickable { composing = true }
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("＋ 写一封给未来", fontSize = Type.body, color = T.brandTx, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            Text("定个日子再打开", fontSize = Type.tiny, color = T.sub.copy(0.8f))
        }
    }
}

@Composable
fun BurnSection(repo: Repo, index: Int = 0) {
    var version by remember { mutableIntStateOf(0) }
    val burns = remember(version) { repo.burns() }
    // 开没开封、封了几天，全按逻辑日算；读 Day.key 才能在跨过日界线时自己重组
    val todayKey = Day.key
    var composing by remember { mutableStateOf(false) }

    // 卡外不再挂「烦恼焚化炉」标题：名字写进墨卡顶那一行
    if (composing) {
        var body by remember { mutableStateOf("") }
        Column(Modifier.fillMaxWidth().paperCard()
            .border(1.dp, T.hair, RoundedCornerShape(T.rCard)).padding(18.dp)) {
            Field("写下来，锁一周") { BasicTextField(value = body, onValueChange = { body = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp), textStyle = TextStyle(fontSize = Type.bodyS, color = T.ink2, lineHeight = 22.sp), cursorBrush = SolidColor(T.brand)) }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GhostBtn("取消") { composing = false }
                SolidBtn("扔进去 · 锁 7 天") { if (body.isNotBlank()) { repo.addBurn(body, System.currentTimeMillis() + 7 * 86400000L); composing = false; version++ } }
            }
        }
        return
    }

    // 到期前彻底锁着：正文一个字都不显示，也不能烧。
    // 时间到了才「打开」，打开以后才让人决定：烧掉，还是留下。
    val locked = burns.filter { it.kept == 0 && dayKeyOf(it.unlockAt) > todayKey }
    val due = burns.filter { it.kept == 0 && dayKeyOf(it.unlockAt) <= todayKey }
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
                Text("烦恼焚化炉", fontSize = 11.5.sp, color = T.onDeep.copy(0.66f))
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
                        val held = daysSpan(top.createdAt, System.currentTimeMillis())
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
                    // 说明压到一行：封条自己已经说了「几号开」，再补两行小灰字，这块墨就只剩字了
                    Column(
                        Modifier.fillMaxWidth()
                            .graphicsLayer { alpha = bodyAlpha; translationY = bodyY.dp.toPx() }
                    ) {
                        SealBand(daysLeft(next, System.currentTimeMillis()))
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
                    locked.isNotEmpty() -> "锁着的时候看不见字，到期它自己开。"
                    else -> "到期那天它会自己回来。"
                },
                fontSize = 11.5.sp, color = T.onDeep.copy(0.58f),
                modifier = Modifier.graphicsLayer { alpha = metaA }
            )

            // 按钮长在墨卡里：它属于炉子，浮到卡下面就是第三个物件了
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(0.10f)))
            Row(
                Modifier.fillMaxWidth().pressClickable { composing = true }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("＋ 扔进去", fontSize = Type.body, color = T.onDeep.copy(0.92f),
                    fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Text(
                    if (locked.isNotEmpty()) "锁 7 天 · 下一封 ${daysLeft(locked.minOf { it.unlockAt }, System.currentTimeMillis())} 天后开"
                    else "锁 7 天 · 到期才回来",
                    fontSize = Type.tiny, color = T.onDeep.copy(0.42f)
                )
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
fun FlagsSection(repo: Repo, index: Int = 0, head: Boolean = true,
                 refreshKey: Int = 0, onChanged: () -> Unit = {}) {
    var version by remember { mutableIntStateOf(0) }
    val flags = remember(version, refreshKey) { repo.flags() }
    var composing by remember { mutableStateOf(false) }
    val today = Day.key

    // 进二级页时页头已经写了「打脸日历」，这里再挂一个小标题就是同一个词出现两遍
    if (head) BlockTitle("打脸日历", "${flags.size} 个 flag")

    if (composing) {
        // 一级页和这一页共用同一份表单：日期改成在日历上点，不再自动往后填七天
        Column(Modifier.fillMaxWidth().paperCard()
            .border(1.dp, T.hair, RoundedCornerShape(T.rCard)).padding(18.dp)) {
            FlagForm(
                onSubmit = { t, d ->
                    repo.addFlag(t, d); composing = false; version++; onChanged()
                },
                onCancel = { composing = false }
            )
        }
        return
    }

    val due = flags.filter { it.dueDate <= today }
    due.forEach { f ->
        Column(Modifier.fillMaxWidth().paperCard().padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${f.dueDate} 立", fontSize = Type.tiny, color = T.sub)
                Text("到期", fontSize = Type.tiny, color = T.brand)
            }
            Spacer(Modifier.height(10.dp))
            Text(f.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink)
            Spacer(Modifier.height(6.dp))
            Text("只问一句：做到了没？不罚。", fontSize = Type.tiny, color = T.sub)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.clip(RoundedCornerShape(T.rChip)).background(if (f.done == 1) T.brand else T.surface2)
                    .clickable { repo.toggleFlag(f.id, if (f.done == 1) 0 else 1); version++; onChanged() }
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
