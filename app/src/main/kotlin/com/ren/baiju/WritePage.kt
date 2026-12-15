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
import androidx.compose.ui.text.input.TextFieldValue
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
        EntryEditor(entry = openEntry!!, repo = repo, onBack = { openEntry = null })
        return
    }

    var version by remember { mutableIntStateOf(0) }
    // 今天到底是哪天：跟着日界线走，而且跨点会自动重组。
    // 直接调 repo.todayKey() 只在组合那一刻算一次，过了零点页面还停在昨天
    val todayKey = Day.key
    val recent = remember(version) { repo.entries(80) }
    val days = repo.entryCount()
    val shownDays = countUpNumber(days, start = true)
    // 今天写的几条：一天可以有多篇。进页面默认接着写今天最近那条，点「再写一条」才另起一篇
    var editingId by remember {
        mutableStateOf(repo.entriesOfDay(Day.key).firstOrNull()?.id)
    }
    // 编辑器的重置键。只有点「再写一条」才 +1 —— 不能拿 editingId 当键，见 DiaryEditor 里的注释
    var session by remember { mutableIntStateOf(0) }
    // 「往回翻」要不要展开：默认按设置里的开关折成一行
    var historyOpen by remember { mutableStateOf(!Toggles.foldHistory) }

    val todayCount = remember(version, todayKey) { repo.entriesOfDay(todayKey).size }
    // 今天一条都还没有时不摆「再写一条」：上面那个空编辑器就是第一条，再摆一个按钮自相矛盾
    val canAddMore = editingId != null || todayCount > 0

    DiaryScreen {
        // ① 首行是日期，不是巨标题 —— 原型 01 屏第一行就是「十二月九日 · 周三」，
        // 一行衬线、宽字距（letter-spacing:.22em）的日期，右边那枚白驹朱印
        Row(
            Modifier.fallingIn(0).fillMaxWidth().padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                cnDateLabel(todayKey),
                fontSize = 13.sp, fontFamily = T.serif, letterSpacing = 3.sp, color = T.sub
            )
            Spacer(Modifier.weight(1f))
            // 印章回了页头卡的右上角，这一行只留日期，不再放第二枚
        }

        // ② 页头卡：今日一字。浅纸卡，不铺墨底
        if (Toggles.oneChar) {
            OneCharInkCard(repo = repo, dateKey = todayKey, index = 1)
            Spacer(Modifier.height(16.dp))
        }

        // ③ 纸卡：日记正文。卡与卡之间不再夹标题行 —— 卡里的「已自动保存 / 字数」已经说清这是什么
        DiaryEditor(
            repo = repo, dateKey = todayKey, index = 4,
            editingId = editingId,
            session = session,
            // 只刷列表，不改 editingId —— 一改就会把编辑器整块重建，光标丢
            onSaved = { version++ },
            onAddAnother = if (canAddMore) ({ editingId = null; session++ }) else null
        )
        Spacer(Modifier.height(8.dp))

        // 往回翻：整段装进一张白卡，卡内第一行就是它的名字。
        // 以前列表是裸铺在纸底上的，跟上面那张正文卡分不开，看起来像卡下面拖了一串行
        val folded = Toggles.foldHistory && !historyOpen
        Column(Modifier.fillMaxWidth().paperCard()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 卡内功能名跟别的卡同一个规格：16sp 宋体加粗，不再是 11.5sp 的灰标签。
                // 一页只有一个页面标题，卡里的名字得立得住，才认得出这是哪一块
                Text("往回翻", fontSize = 16.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                    color = T.ink, letterSpacing = 0.4.sp)
                Spacer(Modifier.weight(1f))
                Text("共 $days 篇", fontSize = Type.tiny, color = T.sub.copy(0.8f))
            }
            if (recent.isEmpty()) {
                Text(
                    "还没有写过。上面写第一篇吧。",
                    fontSize = Type.bodyS, color = T.sub,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 14.dp)
                )
            } else {
                val shown = if (folded) recent.take(3) else recent
                Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                    shown.forEach { e ->
                        Row(
                            Modifier.fillMaxWidth().clickable { openEntry = e }
                                .padding(vertical = 11.dp),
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
                if (folded && recent.size > 3) {
                    // 折叠行做成列表里的一行：左边说还有几篇，右边给「展开」。
                    // 只把「展开」推到右边，会孤零零挂在空白里，像页尾的收尾语
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(interactionSource = null, indication = null) { historyOpen = true }
                            .padding(horizontal = 18.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("还有 ${recent.size - 3} 篇", fontSize = Type.bodyS, color = T.sub)
                        Spacer(Modifier.weight(1f))
                        Text("展开", fontSize = Type.tiny, color = T.sub)
                        Text(" ⌄", fontSize = Type.tiny, color = T.sub)
                    }
                } else if (!folded && Toggles.foldHistory) {
                    // 标题行撤掉之后，展开/收起就只剩列表头尾这两行，两种状态都得给得回来
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable(interactionSource = null, indication = null) { historyOpen = false }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("都在这里了", fontSize = Type.tiny, color = T.sub)
                        Spacer(Modifier.weight(1f))
                        Text("收起", fontSize = Type.tiny, color = T.sub)
                        Text(" ⌃", fontSize = Type.tiny, color = T.sub)
                    }
                }
            }
        }
        Spacer(Modifier.height(112.dp))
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
    editingId: String? = null, session: Int = 0,
    // 传了就在卡里长一条「再写一条」：按钮属于这张卡，不该浮在两张卡中间当第三个物件
    onAddAnother: (() -> Unit)? = null
) {
    // 重置键是 session，不是 editingId。
    // 以前拿 editingId 当 key：第一次存下会把 id 回写，key 一变整块编辑器被重建，
    // 标题里打的字还没落定就被扔回行首 —— 就是「自动保存一下，光标跳走了」那个毛病。
    // 这一段是从哪天开始的。跨零点时不能让这个值变 —— 一变，编辑器的 remember 全部重建，
    // 正在打的字会被扔回行首，甚至清空。所以它只在「再写一条」时重新取
    val anchor = remember(session) { dayKeyOf(System.currentTimeMillis()) }
    var title by remember(session, anchor) { mutableStateOf(TextFieldValue("")) }
    var body by remember(session, anchor) { mutableStateOf(TextFieldValue("")) }
    var ready by remember(session, anchor) { mutableStateOf(false) }
    var status by remember(session, anchor) { mutableStateOf("已自动保存") }
    var currentId by remember(session, anchor) { mutableStateOf<String?>(editingId) }
    var written by remember(session, anchor) { mutableStateOf<Long>(0L) }
    // 这段第一次落字的时刻。归属哪一天按它算，不按打开页面的时刻 ——
    // 23:50 打开、00:30 才写第一个字，算新的一天；23:50 已经在打、00:10 停笔，算昨天
    var firstAt by remember(session, editingId) { mutableStateOf(0L) }
    // 载入时的原文：跟它一样就不写库，免得只是打开看看也把「最后书写」时间刷成现在
    var baseline by remember(session, anchor) { mutableStateOf("" to "") }

    fun persist(force: Boolean = false) {
        val t0 = title.text
        val b0 = body.text
        if (t0.isBlank() && b0.isBlank()) return
        if (!force && t0 == baseline.first && b0 == baseline.second) return
        val id = currentId
        if (id == null) {
            // 第一次写就新建一条，同一天再写会再建一条新的。
            // 日期按第一次落字的时刻算，所以熬到零点以后才动笔的那段不会挂到前一天
            val saveKey = if (firstAt > 0L) dayKeyOf(firstAt) else anchor
            val newId = repo.newEntry(saveKey, t0, b0)
            currentId = newId
            onSaved(newId)
        } else {
            repo.saveEntryById(id, t0, b0)
        }
        written = System.currentTimeMillis()
        baseline = t0 to b0
        status = if (Toggles.autoSave) "已自动保存" else "已存"
    }

    LaunchedEffect(session, editingId) {
        val e = if (editingId != null) repo.entryById(editingId) else null
        if (e != null) {
            title = TextFieldValue(e.title)
            body = TextFieldValue(e.body)
            written = e.updatedAt
            baseline = e.title to e.body
        }
        ready = true
    }

    // 离开这一页（切 tab、开别的条目）时兜一次：关掉自动保存的人，也不会因为忘了点存档丢字
    DisposableEffect(Unit) {
        onDispose { if (ready) persist() }
    }

    LaunchedEffect(title.text, body.text, ready) {
        if (!ready) return@LaunchedEffect
        if (!Toggles.autoSave) {
            status = if (title.text == baseline.first && body.text == baseline.second) "已存" else "未存 · 点此存档"
            return@LaunchedEffect
        }
        if (title.text == baseline.first && body.text == baseline.second) {
            status = "已自动保存"
            return@LaunchedEffect
        }
        if (title.text.isBlank() && body.text.isBlank()) {
            status = "已自动保存"
            return@LaunchedEffect
        }
        val t0 = title.text
        val b0 = body.text
        status = "保存中…"
        delay(1100)
        // 这一秒多里又动了就不存，等下一轮 —— 边打字边落库，光标容易被打断
        if (title.text == t0 && body.text == b0) persist()
    }

    Column(
        Modifier.fallingIn(index).fillMaxWidth().paperCard(shadow = false).padding(24.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val dirty = title.text != baseline.first || body.text != baseline.second
            if (!Toggles.autoSave && dirty) {
                Text(
                    "未存 · 点此存档",
                    fontSize = Type.tiny, color = T.brand, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(
                        interactionSource = null, indication = null
                    ) { persist(force = true) }
                )
            } else {
                // 状态行是标签不是内容：以前用砖红，跟卡里那行「＋ 再写一条」抢同一个色位，
                // 一进页面眼睛先落到「已自动保存」上。改成灰的，红只留给真正能点的动作
                Text(status, fontSize = Type.tiny, color = T.sub.copy(0.9f))
            }
            if (written > 0) {
                Spacer(Modifier.width(8.dp))
                Text("最后书写 ${writtenLabel(written)}", fontSize = Type.tiny, color = T.sub.copy(0.75f))
            }
            Spacer(Modifier.weight(1f))
            Text("${title.text.length + body.text.length} 字", fontSize = Type.tiny, color = T.sub)
        }
        Spacer(Modifier.height(14.dp))
        BasicTextField(
            value = title, onValueChange = {
                if ('\n' !in it.text) {
                    if (firstAt == 0L) firstAt = System.currentTimeMillis()
                    title = it
                }
            },
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink, lineHeight = 29.sp),
            cursorBrush = SolidColor(T.brand),
            decorationBox = { inner ->
                if (title.text.isEmpty()) Text("给今天起个标题", fontSize = 22.sp, fontFamily = T.serif, color = T.sub.copy(0.5f))
                inner()
            }
        )
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
        Spacer(Modifier.height(14.dp))
        BasicTextField(
            value = body, onValueChange = {
                if (firstAt == 0L) firstAt = System.currentTimeMillis()
                body = it
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 92.dp),
            textStyle = TextStyle(fontSize = Type.bodyS, color = T.ink2, lineHeight = Toggles.bodyText * 1.72f),
            cursorBrush = SolidColor(T.brand),
            decorationBox = { inner ->
                if (body.text.isEmpty()) Text("今天发生了什么……写下来会自动存好。", fontSize = Type.bodyS, color = T.sub.copy(0.5f))
                inner()
            }
        )
        if (onAddAnother != null) {
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().pressClickable(onClick = onAddAnother).padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("＋ 再写一条", fontSize = Type.body, color = T.brandTx, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Text("同一天可以写多篇", fontSize = Type.tiny, color = T.sub.copy(0.8f))
            }
        }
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

/** 首行日期：十二月十一日 · 周五。按 dateKey 算，不按手机的钟 —— 日界线设到 4 点，凌晨 1 点抬头还写着昨天 */
private fun cnDateLabel(dateKey: String): String {
    val parts = dateKey.split("-")
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 1
    val day = parts.getOrNull(2)?.toIntOrNull() ?: 1
    val cal = java.util.Calendar.getInstance().apply {
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(dateKey)?.let { time = it }
    }
    val w = listOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1]
    return "${cnNum(m)}月${cnNum(day)}日 · $w"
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

/** 墨卡里的小按钮：主按钮实心朱红，次按钮米白线框。灰色那颗是「这会儿按不了」 */
@Composable
private fun InkSmallBtn(
    text: String,
    filled: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        Modifier.height(30.dp).clip(shape)
            .background(
                when {
                    !enabled -> Color(0x14FFFFFF)
                    filled -> T.brand.copy(alpha = .92f)
                    else -> Color(0x0AFFFFFF)
                }
            )
            .then(
                if (enabled && !filled) Modifier.border(1.dp, Color(0x3AFFFFFF), shape)
                else Modifier
            )
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, fontSize = 11.sp,
            fontWeight = if (filled) FontWeight.SemiBold else FontWeight.Normal,
            color = when {
                !enabled -> Color.White.copy(alpha = .36f)
                filled -> Color.White.copy(alpha = .95f)
                else -> Color(0xFFEFE7D6)
            }
        )
    }
}

/**
 * 今日一字 · 墨卡
 * 原型 01 屏的 .hero.ink：底 #2C2721，顶上一条时刻轨，左边 84px 大字（墨卡里是米白 #F8F2E3），
 * 右边一枚「白驹」朱印，底下两行说明。
 *
 * 没落字就是空的 —— 不再替人填一个「熬」。空着的时候大字位换成两句提示，
 * 不摆虚框也不摆淡块：这块地方本来就是「还没写」，不该长出一个像按钮的东西。
 */
@Composable
private fun OneCharInkCard(repo: Repo, dateKey: String, index: Int = 1) {
    val ctx = LocalContext.current
    var oc by remember(dateKey) { mutableStateOf(repo.char(dateKey)) }
    var editing by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var writing by remember { mutableStateOf(false) }
    var chDraft by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val pool = CharPool.list(ctx)
    val ch = oc?.ch?.takeIf { it.isNotEmpty() }.orEmpty()
    val nowHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val haptic = rememberTapFeedback()

    fun saveChar(v: String) {
        repo.saveChar(dateKey, v, oc?.reason.orEmpty())
        oc = repo.char(dateKey)
        note = ""
        haptic()
    }

    // 页头卡：功能一样不少，只是不再用墨色压一整块。
    // headCard 是贴纸的浅卡（不浮起），所以它不会跟下面那张写字的纸卡抢主角
    Column(
        Modifier.fallingIn(index).fillMaxWidth()
            .headCard()
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        // 顶上那排时刻刻度去掉了：黄点在墨底上跳，看着像没对齐的进度条，跟「今天落一个字」没关系
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.height(52.dp), contentAlignment = Alignment.CenterStart) {
                if (ch.isNotEmpty()) {
                    // 一张卡里只留一个字，所以字要够大：52sp 撑住这条题头，不用别的装饰
                    Text(ch, fontSize = 48.sp, fontFamily = T.calli,
                        color = T.ink, lineHeight = 48.sp,
                        modifier = Modifier.clickable { chDraft = ""; writing = true })
                } else {
                    Column {
                        Text("今日还没落字", fontSize = 19.sp, fontFamily = T.serif,
                            color = T.ink2)
                        // 「写一个字，今天就算落下了。」这句删了：下面那颗朱红按钮自己会说话，
                        // 一句提示加一个按钮讲同一件事，是两遍
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            // 朱印还是压在页头卡的右上角：它是这一页的落款，浅卡上正好，不用黑底衬
            SealName("白驹", Modifier.padding(top = 2.dp))
        }
        // 标签和理由并成一行：以前「今日一字」和理由两行小灰字，同一张卡里两行同构，谁也记不住
        if (ch.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("今日一字", fontSize = 11.sp, color = T.sub, letterSpacing = 0.6.sp)
                val reason = oc?.reason.orEmpty()
                if (reason.isNotBlank()) {
                    Text(" · ", fontSize = 11.sp, color = T.sub)
                    // 理由用衬线，和上面的标签拉开：一句人话，不是一行说明
                    Text(reason, fontSize = 12.5.sp, fontFamily = T.serif,
                        color = T.ink2, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        // 这三件事原来收成一行 11sp 灰字「自己写 · 随一个 · 写一句理由」，
        // 和上面那句提示同色同重，看着像说明文，点了才发现是按钮 —— 功能等于没露出来。
        // 换成三颗小胶囊：写字那颗朱红实心当主按钮，另两颗浅底
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.clip(RoundedCornerShape(T.rChip)).background(T.brand)
                    .pressClickable { chDraft = ""; writing = true }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(if (ch.isEmpty()) "写一个字" else "换一个字", fontSize = 12.sp,
                    color = Color.White, fontWeight = FontWeight.Medium)
            }
            val poolOn = Toggles.charPool && pool.isNotEmpty()
            // 浅底那颗原来跟卡底同色，搁在浅纸上就等于没有按钮的形状：
            // 换成本色纸 + 一道细边，在卡里看得出是能按的东西
            Box(
                Modifier.clip(RoundedCornerShape(T.rChip))
                    .background(T.paperA.copy(if (poolOn) 1f else 0.5f))
                    .border(1.dp, T.hair.copy(if (poolOn) 1f else 0.5f), RoundedCornerShape(T.rChip))
                    .then(
                        if (poolOn) Modifier.pressClickable {
                            // 同一天按日期取，不会点一下换一个；第二天自己变
                            val seed = kotlin.math.abs(dateKey.hashCode())
                            val pick = pool[seed % pool.size]
                            val next = if (pick == ch) pool[(seed + 1) % pool.size] else pick
                            saveChar(next)
                        } else Modifier
                    )
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text("随一个", fontSize = 12.sp, color = T.ink2.copy(if (poolOn) 1f else 0.45f))
            }
            Box(
                Modifier.clip(RoundedCornerShape(T.rChip))
                    .background(T.paperA.copy(if (ch.isNotEmpty()) 1f else 0.5f))
                    .border(1.dp, T.hair.copy(if (ch.isNotEmpty()) 1f else 0.5f), RoundedCornerShape(T.rChip))
                    .then(
                        if (ch.isNotEmpty()) Modifier.pressClickable {
                            draft = oc?.reason.orEmpty()
                            editing = true
                        } else Modifier
                    )
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text("写一句理由", fontSize = 12.sp, color = T.ink2.copy(if (ch.isNotEmpty()) 1f else 0.45f))
            }
        }
        if (note.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(note, fontSize = 11.sp, color = T.signal)
        }
        if (!Toggles.charPool) {
            Spacer(Modifier.height(8.dp))
            Text("字池关了，想换字只能自己写。", fontSize = 11.sp, color = T.sub)
        } else if (pool.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("字池空了，去设置里加几个字。", fontSize = 11.sp, color = T.sub)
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
                        if (v.isNotEmpty()) saveChar(v) else note = "一个字都没写"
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
