package com.ren.baiju

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WritePage() {
    val ctx = LocalContext.current
    val repo = remember { Store.get(ctx) }
    var openEntry by remember { mutableStateOf<DiaryEntry?>(null) }

    if (openEntry != null) {
        EntryDetail(entry = openEntry!!, repo = repo, onBack = { openEntry = null })
        return
    }

    var version by remember { mutableIntStateOf(0) }
    val recent = remember(version) { repo.entries(5) }
    val days = repo.entryCount()
    val shownDays = countUpNumber(days, start = true)
    // 今天写的几条：一天可以有多篇。进页面默认接着写今天最近那条，点「再写一条」才另起一篇
    var editingId by remember {
        mutableStateOf(repo.entriesOfDay(repo.todayKey()).firstOrNull()?.id)
    }

    DiaryScreen {
        // ① 首行是日期，不是巨标题 —— 原型 01 屏第一行就是「十二月九日 · 周三」，
        // 一行衬线、宽字距（letter-spacing:.22em）的日期，右边一行小字
        Row(
            Modifier.fallingIn(0).fillMaxWidth().padding(bottom = 14.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                cnDateLabel(),
                fontSize = 14.sp, fontFamily = T.serif, letterSpacing = 3.sp, color = T.ink
            )
            Spacer(Modifier.weight(1f))
            Text("共记 $shownDays 篇", fontSize = 11.5.sp, color = T.sub)
        }

        // ② 墨卡：时刻轨 + 今日一字 + 白驹朱印（原型 .hero.ink，底 #2C2721）
        OneCharInkCard(repo = repo, dateKey = repo.todayKey(), index = 1)
        Spacer(Modifier.height(14.dp))

        // ③ 纸卡：日记正文（h3 带 7dp 红点 + 元信息 + 标题 + 正文）
        Row(
            Modifier.fillMaxWidth().padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(T.brand))
            Spacer(Modifier.width(9.dp))
            Text("日记正文", fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink)
            Spacer(Modifier.width(9.dp))
            val todayN = repo.entriesOfDay(repo.todayKey()).size
            Text(if (todayN > 1) "今日 $todayN 则" else "今日一则", fontSize = 11.5.sp, color = T.sub)
        }
        DiaryEditor(
            repo = repo, dateKey = repo.todayKey(), index = 4,
            editingId = editingId,
            onSaved = { newId -> editingId = newId; version++ }
        )
        Spacer(Modifier.height(12.dp))

        // ④ 通栏砖红按钮：原型那颗 .btn（48dp 高、圆角 14、字距 .04em）
        Box(
            Modifier.fillMaxWidth().height(48.dp)
                .clip(RoundedCornerShape(14.dp)).background(T.brand)
                .clickable { editingId = null },
            contentAlignment = Alignment.Center
        ) {
            Text(
                "写今日", fontSize = 14.5.sp, fontWeight = FontWeight.Bold,
                color = Color.White, letterSpacing = 0.6.sp
            )
        }
        Spacer(Modifier.height(22.dp))

        // 往回翻（真实历史）
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("往回翻", fontSize = 19.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink)
            Spacer(Modifier.weight(1f))
            Text("$days 篇", fontSize = Type.tiny, color = T.sub)
        }
        Spacer(Modifier.height(4.dp))
        if (recent.isEmpty()) {
            Text("还没有写过。上面写第一篇吧。", fontSize = Type.bodyS, color = T.sub, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            recent.forEach { e ->
                Row(
                    Modifier.fillMaxWidth().clickable { openEntry = e }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        dateLabel(e.dateKey),
                        fontSize = Type.tiny,
                        color = T.sub,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.width(60.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(e.title.ifEmpty { firstLine(e.body) }, fontSize = Type.body, color = T.ink, maxLines = 1)
                        Spacer(Modifier.height(3.dp))
                        Text("${e.body.length} 字 · ${writtenLabel(e.updatedAt)}", fontSize = Type.tiny, color = T.sub.copy(0.8f))
                    }
                    Text("›", fontSize = 18.sp, color = T.sub.copy(0.5f))
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun OneCharCard(repo: Repo, dateKey: String, index: Int = 0) {
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf(false) }
    var ch by remember(dateKey) { mutableStateOf(repo.char(dateKey)?.ch ?: "") }
    var reason by remember(dateKey) { mutableStateOf(repo.char(dateKey)?.reason ?: "") }
    var draft by remember(dateKey) { mutableStateOf("") }
    var editingReason by remember(dateKey) { mutableStateOf(false) }

    // 换字动画：淡出缩小 -> 换字 -> 淡入
    var visible by remember { mutableStateOf(true) }
    val alpha by animateFloatAsState(if (visible) 1f else 0f, animationSpec = tween(210), label = "ziAlpha")
    val scale by animateFloatAsState(if (visible) 1f else 0.9f, animationSpec = tween(210), label = "ziScale")
    val zPool = listOf("熬", "雪", "窗", "灯", "风", "夜", "雨", "慢", "静", "归")

    fun changeZi() {
        visible = false
        scope.launch {
            delay(210)
            val i = zPool.indexOf(ch)
            ch = zPool[(i + 1).coerceAtLeast(0) % zPool.size]
            repo.saveChar(dateKey, ch, reason)
            visible = true
        }
    }

    Column(
        Modifier.fallingIn(index).fillMaxWidth().paperCard(T.paperA)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("今日一字", fontSize = Type.tiny, color = T.sub)
            Text("一年攒成一墙", fontSize = Type.tiny, color = T.sub.copy(0.6f))
        }
        if (ch.isEmpty() || picking) {
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                BasicTextField(
                    value = draft, onValueChange = { if (it.length <= 1) draft = it },
                    modifier = Modifier.width(160.dp),
                    textStyle = TextStyle(fontSize = 96.sp, fontFamily = T.calli, color = T.ink),
                    cursorBrush = SolidColor(T.brand),
                    decorationBox = { inner ->
                        if (draft.isEmpty()) Text("字", fontSize = 96.sp, fontFamily = T.calli, color = T.ink)
                        inner()
                    }
                )
            }
            Spacer(Modifier.height(2.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("写下今天的一个字", fontSize = Type.sub, color = T.sub)
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                PillButton("定下", true) {
                    if (draft.isNotEmpty()) {
                        ch = draft; repo.saveChar(dateKey, draft, reason); picking = false
                    }
                }
            }
        } else {
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(ch, fontSize = Type.zi, fontFamily = T.calli,
                    color = T.ink, modifier = Modifier.graphicsLayer(alpha = alpha, scaleX = scale, scaleY = scale))
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (editingReason) {
                    BasicTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        modifier = Modifier.fillMaxWidth(0.8f),
                        textStyle = TextStyle(fontSize = Type.sub, color = T.ink2, textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                        cursorBrush = SolidColor(T.brand),
                        decorationBox = { inner ->
                            if (reason.isEmpty()) Text("为什么是这个字？", fontSize = Type.sub, color = T.sub.copy(0.5f),
                                modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            inner()
                        }
                    )
                } else {
                    Text(if (reason.isNotBlank()) reason else "今天，是这个字。", fontSize = Type.sub, color = T.sub)
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                PillButton("换一个字", true) { changeZi() }
                Spacer(Modifier.width(12.dp))
                PillButton(if (editingReason) "存下理由" else "写一句理由", false) {
                    if (editingReason) { repo.saveChar(dateKey, ch, reason); editingReason = false }
                    else editingReason = true
                }
            }
        }
    }
}

@Composable
private fun PillButton(text: String, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(T.rChip))
            .background(if (filled) T.brand else Color.Transparent)
            .then(if (!filled) Modifier.border(1.dp, T.hair, RoundedCornerShape(T.rChip)) else Modifier)
            .pressClickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 12.dp)
    ) {
        Text(text, fontSize = Type.sub, color = if (filled) Color.White else T.ink2,
            fontWeight = if (filled) FontWeight.Medium else FontWeight.Normal)
    }
}

@Composable
private fun DiaryEditor(
    repo: Repo, dateKey: String, onSaved: (String?) -> Unit, index: Int = 0,
    editingId: String? = null
) {
    var title by remember(editingId, dateKey) { mutableStateOf("") }
    var body by remember(editingId, dateKey) { mutableStateOf("") }
    var ready by remember(editingId, dateKey) { mutableStateOf(false) }
    var status by remember(editingId, dateKey) { mutableStateOf("已自动保存") }
    var currentId by remember(editingId, dateKey) { mutableStateOf<String?>(editingId) }
    var written by remember(editingId, dateKey) { mutableStateOf<Long>(0L) }
    // 载入时的原文：跟它一样就不写库，免得只是打开看看也把「最后书写」时间刷成现在
    var baseline by remember(editingId, dateKey) { mutableStateOf("" to "") }

    LaunchedEffect(editingId, dateKey) {
        val e = if (editingId != null) repo.entryById(editingId) else null
        if (e != null) { title = e.title; body = e.body; written = e.updatedAt; baseline = e.title to e.body }
        ready = true
    }
    LaunchedEffect(title, body, ready) {
        if (!ready) return@LaunchedEffect
        if (title == baseline.first && body == baseline.second) { status = "已自动保存"; return@LaunchedEffect }
        if (title.isBlank() && body.isBlank()) { status = "已自动保存"; return@LaunchedEffect }
        val t0 = title; val b0 = body
        status = "保存中…"
        delay(700)
        if (title == t0 && body == b0) {
            val id = currentId
            if (id == null) {
                // 第一次写就新建一条，同一天再写会再建一条新的
                val newId = repo.newEntry(dateKey, t0, b0)
                currentId = newId
                written = System.currentTimeMillis()
                baseline = t0 to b0
                onSaved(newId)
            } else {
                repo.saveEntryById(id, t0, b0)
                written = System.currentTimeMillis()
                baseline = t0 to b0
                onSaved(id)
            }
            status = "已自动保存"
        }
    }

    Column(
        Modifier.fallingIn(index).fillMaxWidth().paperCard().padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(status, fontSize = Type.tiny, color = T.brandTx)
            if (written > 0) {
                Spacer(Modifier.width(8.dp))
                Text("最后书写 ${writtenLabel(written)}", fontSize = Type.tiny, color = T.sub.copy(0.75f))
            }
            Spacer(Modifier.weight(1f))
            Text("${title.length + body.length} 字", fontSize = Type.tiny, color = T.sub)
        }
        Spacer(Modifier.height(14.dp))
        BasicTextField(
            value = title, onValueChange = { if ('\n' !in it) title = it }, modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink, lineHeight = 30.sp),
            cursorBrush = SolidColor(T.brand),
            decorationBox = { inner -> if (title.isEmpty()) Text("给今天起个标题", fontSize = 22.sp, fontFamily = T.serif, color = T.sub.copy(0.5f)); inner() }
        )
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
        Spacer(Modifier.height(14.dp))
        BasicTextField(
            value = body, onValueChange = { body = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 92.dp),
            textStyle = TextStyle(fontSize = Type.bodyS, color = T.ink2, lineHeight = 24.sp),
            cursorBrush = SolidColor(T.brand),
            decorationBox = { inner -> if (body.isEmpty()) Text("今天发生了什么……写下来会自动存好。", fontSize = Type.bodyS, color = T.sub.copy(0.5f)); inner() }
        )
    }
}

@Composable
private fun EntryDetail(entry: DiaryEntry, repo: Repo, onBack: () -> Unit) {
    var title by remember { mutableStateOf(entry.title) }
    var body by remember { mutableStateOf(entry.body) }
    var written by remember { mutableStateOf(entry.updatedAt) }
    var baseline by remember { mutableStateOf(entry.title to entry.body) }
    LaunchedEffect(title, body) {
        if (title != baseline.first || body != baseline.second) {
            delay(700)
            repo.saveEntryById(entry.id, title, body)
            written = System.currentTimeMillis()
            baseline = title to body
        }
    }
    DiaryScreen {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹ 返回", fontSize = Type.body, color = T.brandTx, modifier = Modifier.clickable { onBack() })
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(dateLabel(entry.dateKey), fontSize = Type.tiny, color = T.sub)
                Spacer(Modifier.height(2.dp))
                Text("最后书写 ${writtenLabel(written)}", fontSize = Type.tiny, color = T.sub.copy(0.75f))
            }
        }
        Spacer(Modifier.height(16.dp))
        BasicTextField(
            value = title, onValueChange = { if ('\n' !in it) title = it }, modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink),
            cursorBrush = SolidColor(T.brand)
        )
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
        Spacer(Modifier.height(14.dp))
        BasicTextField(
            value = body, onValueChange = { body = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp),
            textStyle = TextStyle(fontSize = Type.bodyS, color = T.ink2, lineHeight = 24.sp),
            cursorBrush = SolidColor(T.brand)
        )
    }
}

// ══════════════ 01 屏的器物件（照原型 .hero.ink / .h-rail / .seal-name 逐条实现）══════════════

/** 中文数字：12 → 十二，23 → 二十三 */
private fun cnNum(n: Int): String {
    val d = listOf("零", "一", "二", "三", "四", "五", "六", "七", "八", "九")
    return when {
        n < 10 -> d[n]
        n == 10 -> "十"
        n < 20 -> "十" + d[n - 10]
        n % 10 == 0 -> d[n / 10] + "十"
        else -> d[n / 10] + "十" + d[n % 10]
    }
}

/** 首行日期：十二月十一日 · 周五 */
private fun cnDateLabel(): String {
    val c = java.util.Calendar.getInstance()
    val m = c.get(java.util.Calendar.MONTH) + 1
    val day = c.get(java.util.Calendar.DAY_OF_MONTH)
    val w = listOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")[c.get(java.util.Calendar.DAY_OF_WEEK) - 1]
    return "${cnNum(m)}月${cnNum(day)}日 · $w"
}

/**
 * 时刻轨（原型 .h-rail）
 * 6 到 23 点每格一个点，6/9/12/18/23 是主刻度带数字，当前时刻是一颗 6dp 的橙点。
 * 原型字号 8px、主刻度 4px、细点 3px、now 6px、颜色 #C87A68 / #D9822B。
 */
@Composable
private fun HourRail(nowHour: Int) {
    Row(Modifier.fillMaxWidth().height(18.dp), verticalAlignment = Alignment.CenterVertically) {
        for (h in 6..23) {
            val major = h == 6 || h == 9 || h == 12 || h == 18 || h == 23
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                when {
                    major -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$h", fontSize = 8.sp, color = Color(0xFFC87A68).copy(alpha = .62f))
                        Spacer(Modifier.height(3.dp))
                        Box(
                            Modifier.size(4.dp).clip(CircleShape)
                                .background(Color(0xFFC87A68).copy(alpha = .72f))
                        )
                    }
                    h == nowHour -> Box(
                        Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFD9822B))
                    )
                    else -> Box(
                        Modifier.size(3.dp).clip(CircleShape)
                            .background(Color(0xFFC87A68).copy(alpha = .28f))
                    )
                }
            }
        }
    }
}

/**
 * 朱印（原型 .seal-name）：46dp 方块、圆角 5dp、竖排两字、旋转 -1.5°。
 * 这是白驹的身份记号，墨卡里那一抹砖红。
 */
@Composable
private fun SealName(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier.rotate(-1.5f).size(46.dp)
            .clip(RoundedCornerShape(5.dp)).background(T.brand),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text.chunked(1).joinToString("\n"),
            fontSize = 18.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
            color = Color.White, textAlign = TextAlign.Center,
            lineHeight = 21.sp, letterSpacing = 1.sp
        )
    }
}

/** 墨卡里的小按钮：原型规矩是墨卡上的按钮用主题色 */
@Composable
private fun InkSmallBtn(text: String, onClick: () -> Unit) {
    Box(
        Modifier.height(28.dp).clip(RoundedCornerShape(9.dp))
            .background(T.brand.copy(alpha = .92f)).clickable { onClick() }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = .95f))
    }
}

/**
 * 今日一字 · 墨卡
 * 原型 01 屏的 .hero.ink：底 #2C2721，顶上一条时刻轨，左边 84px 大字（墨卡里是米白 #F8F2E3），
 * 右边一枚「白驹」朱印，底下两行说明。
 */
@Composable
private fun OneCharInkCard(repo: Repo, dateKey: String, index: Int = 1) {
    var oc by remember(dateKey) { mutableStateOf(repo.char(dateKey)) }
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var writing by remember { mutableStateOf(false) }
    var chDraft by remember { mutableStateOf("") }
    val pool = listOf("熬", "雪", "窗", "灯", "风", "雨", "慢", "静", "归")
    val ch = oc?.ch?.takeIf { it.isNotEmpty() } ?: "熬"
    val nowHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)

    Column(
        Modifier.fallingIn(index).fillMaxWidth()
            .clip(RoundedCornerShape(20.dp)).background(Color(0xFF2C2721))
            .border(1.dp, Color(0x12FFFFFF), RoundedCornerShape(20.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        HourRail(nowHour)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Top) {
            Box {
                Text(ch, fontSize = 88.sp, fontFamily = T.calli,
                    color = Color(0xFFF8F2E3), lineHeight = 86.sp,
                    modifier = Modifier.clickable { chDraft = ""; writing = true })
            }
            Spacer(Modifier.weight(1f))
            SealName("白驹", Modifier.padding(top = 14.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text("今日一字", fontSize = 12.sp, color = Color(0xFFB7AC9B), letterSpacing = 0.3.sp)
        val reason = oc?.reason.orEmpty()
        if (reason.isNotBlank()) {
            Text(
                reason, fontSize = 12.5.sp, fontFamily = T.serif,
                color = Color(0xFF8E8474), lineHeight = 19.sp
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            InkSmallBtn("自己写") { chDraft = ""; writing = true }
            Spacer(Modifier.width(8.dp))
            InkSmallBtn("换一个字") {
                val next = pool.filter { it != ch }.random()
                repo.saveChar(dateKey, next, oc?.reason.orEmpty())
                oc = repo.char(dateKey)
            }
            Spacer(Modifier.width(8.dp))
            InkSmallBtn("写一句理由") {
                draft = oc?.reason.orEmpty()
                editing = true
            }
        }
    }

    if (writing) {
        val fr = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(420)
            runCatching { fr.requestFocus() }
        }
        AlertDialog(
            onDismissRequest = { writing = false },
            shape = RoundedCornerShape(T.rCard),
            containerColor = T.paperA,
            titleContentColor = T.ink,
            textContentColor = T.ink,
            title = { Text("今天写哪个字", fontSize = 15.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.clickable { runCatching { fr.requestFocus() } }) {
                    BasicTextField(
                        value = chDraft, onValueChange = { chDraft = it.take(1) },
                        textStyle = TextStyle(fontSize = 44.sp, fontFamily = T.calli, color = T.ink),
                        cursorBrush = SolidColor(T.brand),
                        modifier = Modifier.fillMaxWidth().height(62.dp).focusRequester(fr),
                        decorationBox = { inner ->
                            if (chDraft.isEmpty()) {
                                Text("字", fontSize = 44.sp, fontFamily = T.calli, color = T.sub.copy(0.45f))
                            }
                            inner()
                        }
                    )
                    Text("只写一个字", fontSize = 12.sp, color = T.sub)
                }
            },
            confirmButton = {
                Text(
                    "定下",
                    Modifier.clickable {
                        val v = chDraft.trim().take(1)
                        if (v.isNotEmpty()) {
                            repo.saveChar(dateKey, v, oc?.reason.orEmpty())
                            oc = repo.char(dateKey)
                        }
                        writing = false
                    },
                    fontSize = 14.sp, color = T.brand, fontWeight = FontWeight.Bold
                )
            },
            dismissButton = {
                Text("算了", Modifier.clickable { writing = false }, fontSize = 14.sp, color = T.sub)
            }
        )
    }

    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            shape = RoundedCornerShape(T.rCard),
            containerColor = T.paperA,
            titleContentColor = T.ink,
            textContentColor = T.ink,
            title = { Text("给「$ch」写一句理由", fontSize = 15.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold) },
            text = {
                BasicTextField(
                    value = draft, onValueChange = { draft = it },
                    textStyle = TextStyle(fontSize = 14.sp, color = T.ink),
                    modifier = Modifier.fillMaxWidth().height(76.dp)
                )
            },
            confirmButton = {
                Text(
                    "存下",
                    Modifier.clickable {
                        repo.saveChar(dateKey, ch, draft.trim())
                        oc = repo.char(dateKey)
                        editing = false
                    },
                    fontSize = 14.sp, color = T.brand, fontWeight = FontWeight.Bold
                )
            },
            dismissButton = {
                Text("算了", Modifier.clickable { editing = false }, fontSize = 14.sp, color = T.sub)
            }
        )
    }
}
