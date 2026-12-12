package com.ren.baiju

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random
import kotlinx.coroutines.launch

/**
 * 原型五页结构（v11.29）：
 * 01 日记 WritePage / 02 信件 LettersPage / 03 回望 ReviewPage / 04 年谱 YearPage / 05 我的 MinePage
 * 数据逻辑全部沿用 Repo，这里只重排界面构成。
 */

/** 02 信件：页眉 + 时光信件墨卡 + 信封列表 + 记忆盲盒（纸卡） */
@Composable
fun LettersPage() {
    val ctx = LocalContext.current
    val repo = remember { Store.get(ctx) }
    var opened by remember { mutableStateOf<DiaryEntry?>(null) }
    if (opened != null) {
        DiaryDetailView(entry = opened!!, repo = repo, onBack = { opened = null })
        return
    }
    DiaryScreen {
        PageHead("信件", "写给未来的，也替过去保管。", index = 0)
        LettersSection(repo, System.currentTimeMillis(), 1)
        Spacer(Modifier.height(22.dp))
        BlindBoxSection(repo, index = 2) { opened = it }
        Spacer(Modifier.height(40.dp))
    }
}

/** 记忆盲盒：原型 02 的纸卡区块，点一下抽一条过去 */
@Composable
private fun BlindBoxSection(repo: Repo, index: Int = 0, onOpen: (DiaryEntry) -> Unit) {
    val entries = remember { repo.entries(500) }
    var pick by remember { mutableStateOf<DiaryEntry?>(null) }
    val pickAnim = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val ease = CubicBezierEasing(0.2f, 0.8f, 0.25f, 1f)

    BlockTitle("记忆盲盒", "${entries.size} 篇")
    Column(
        Modifier.fallingIn(index).fillMaxWidth().paperCard()
            .animateContentSize(tween(durationMillis = 340, easing = ease))
            .padding(18.dp)
    ) {
        if (pick == null) {
            Column(
                Modifier.fillMaxWidth().height(120.dp)
                    .clickable {
                        if (entries.isNotEmpty()) scope.launch {
                            pickAnim.snapTo(0f)
                            pick = entries[Random.nextInt(entries.size)]
                            pickAnim.animateTo(1f, tween(durationMillis = 440, easing = ease))
                        }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("?", fontSize = 44.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                    color = T.brand.copy(0.55f), lineHeight = 46.sp)
                Spacer(Modifier.height(8.dp))
                Text(if (entries.isEmpty()) "还没有日记可抽" else "点一下，抽一条过去",
                    fontSize = 11.5.sp, color = T.sub)
            }
        } else {
            Column(
                Modifier.fillMaxWidth()
                    .graphicsLayer {
                        alpha = pickAnim.value
                        translationY = (1f - pickAnim.value) * 9.dp.toPx()
                    }
                    .clickable { onOpen(pick!!) }
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("刚抽到 · ${dateLabel(pick!!.dateKey)}", fontSize = 11.sp, color = T.sub)
                    Text("记忆盲盒", fontSize = 11.sp, color = T.brand)
                }
                Spacer(Modifier.height(10.dp))
                Text(pick!!.title.ifEmpty { firstLine(pick!!.body) }, fontSize = 20.sp,
                    fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink, lineHeight = 27.sp)
                Spacer(Modifier.height(8.dp))
                Text(pick!!.body, fontSize = 13.5.sp, color = T.ink2, lineHeight = 22.sp, maxLines = 5)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                SolidBtn("摇一摇，再抽一条") {
                    if (entries.isNotEmpty()) scope.launch {
                        pickAnim.snapTo(0f)
                        pick = entries[Random.nextInt(entries.size)]
                        pickAnim.animateTo(1f, tween(durationMillis = 440, easing = ease))
                    }
                }
                GhostBtn("打开这篇") { onOpen(pick!!) }
            }
        }
    }
}

/** 03 回望：温度计纸 hero + 焚化炉（本页唯一墨）+ 打脸日历 + 记忆复现 */
@Composable
fun ReviewPage() {
    val ctx = LocalContext.current
    val repo = remember { Store.get(ctx) }
    var version by remember { mutableIntStateOf(0) }
    val entries = remember(version) { repo.entries(500) }
    var opened by remember { mutableStateOf<DiaryEntry?>(null) }
    var memoryPlace by rememberSaveable { mutableStateOf<String?>(null) }

    if (opened != null) {
        DiaryDetailView(entry = opened!!, repo = repo, onBack = { opened = null })
        return
    }
    val mp = memoryPlace
    if (mp != null) {
        MemoryPage(repo = repo, placeKey = mp, onBack = { memoryPlace = null; version++ })
        return
    }

    DiaryScreen {
        PageHead("回望", "往年今日，和那些烧掉的、立过的。", index = 0)

        // 回忆温度计 · 往年今日（原型纸 hero）
        val today = java.text.SimpleDateFormat("MM-dd", java.util.Locale.US).format(java.util.Date())
        val sameDay = entries.filter { it.dateKey.substring(5) == today && it.dateKey != repo.todayKey() }
        BlockTitle("回忆温度计", "往年今日")
        Column(Modifier.fallingIn(1).fillMaxWidth().paperCard().padding(18.dp)) {
            if (sameDay.isEmpty()) {
                Text("往年今天还没有记录。攒着，明年今日再来看。",
                    fontSize = Type.bodyS, color = T.sub, lineHeight = 21.sp)
            } else {
                sameDay.forEachIndexed { i, e ->
                    Column(Modifier.fillMaxWidth().clickable { opened = e }.padding(vertical = 4.dp)) {
                        Text(e.title.ifEmpty { firstLine(e.body) }, fontSize = 19.sp,
                            fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink, lineHeight = 26.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("${dateLabel(e.dateKey)} · ${e.body.length} 字", fontSize = Type.tiny, color = T.sub)
                        if (e.body.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(e.body, fontSize = Type.bodyS, color = T.ink2, lineHeight = 21.sp, maxLines = 3)
                        }
                    }
                    if (i < sameDay.size - 1) {
                        Spacer(Modifier.height(8.dp))
                        Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))

        BurnSection(repo, System.currentTimeMillis(), 2)
        Spacer(Modifier.height(22.dp))
        FlagsSection(repo, 3)
        Spacer(Modifier.height(22.dp))

        BlockTitle("记忆浮现", "同一个地方")
        MemorySection(
            repo = repo,
            refreshKey = version,
            onChanged = { version++ },
            onOpenGroup = { memoryPlace = it }
        )
        Spacer(Modifier.height(40.dp))
    }
}

/** 04 年谱：墨 hero + 十二个月格 + 这一年的四个数 + 重读 */
@Composable
fun YearPage() {
    val ctx = LocalContext.current
    val repo = remember { Store.get(ctx) }
    val entries = remember { repo.entries(2000) }
    var opened by remember { mutableStateOf<DiaryEntry?>(null) }
    var monthPick by rememberSaveable { mutableStateOf<Int?>(java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1) }
    var monthsOpen by rememberSaveable { mutableStateOf(false) }
    if (opened != null) {
        DiaryDetailView(entry = opened!!, repo = repo, onBack = { opened = null })
        return
    }
    val cal = java.util.Calendar.getInstance()
    val year = cal.get(java.util.Calendar.YEAR)
    val thisYear = entries.filter { it.dateKey.startsWith("$year-") }
    val byMonth = (1..12).map { m -> thisYear.filter { it.dateKey.substring(5, 7).toInt() == m } }
    val monthWord = byMonth.map { list ->
        list.map { it.dateKey }.distinct().mapNotNull { repo.char(it)?.ch }.groupingBy { it }.eachCount()
            .maxByOrNull { it.value }?.key ?: "·"
    }
    val totalChars = thisYear.sumOf { it.title.length + it.body.length }
    val daysWritten = thisYear.map { it.dateKey }.distinct().size
    val streak = longestStreak(thisYear.map { it.dateKey }.distinct().sorted())
    val topChar = thisYear.map { it.dateKey }.distinct().mapNotNull { repo.char(it)?.ch }
        .groupingBy { it }.eachCount().maxByOrNull { it.value }
    val photoCount = remember { repo.memories().size }
    val currentMonth = cal.get(java.util.Calendar.MONTH) + 1

    DiaryScreen {
        PageHead("年谱", "一年摊开看，是一面墙上的十二块砖。深浅只看当月写了多少天。", index = 0)

        // 墨 hero
        Column(
            Modifier.fallingIn(1).fillMaxWidth()
                .clip(RoundedCornerShape(20.dp)).background(T.deep)
                .border(1.dp, Color(0x12FFFFFF), RoundedCornerShape(20.dp))
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${thisYear.size}", fontSize = 52.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                    color = T.onDeep, lineHeight = 54.sp)
                Spacer(Modifier.width(6.dp))
                Text("篇", fontSize = 14.sp, color = Color(0xFFC4B7A2), modifier = Modifier.padding(bottom = 8.dp))
                Spacer(Modifier.weight(1f))
                Text("年 谱", fontSize = 15.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                    color = T.onDeep.copy(0.85f), letterSpacing = 4.sp,
                    modifier = Modifier.padding(bottom = 8.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (thisYear.isEmpty()) "今年还没写。第一篇写下，年谱就开始了。"
                else "从 ${dateLabel(thisYear.minOf { it.dateKey })} 写到现在 · 写了 $daysWritten 天",
                fontSize = 12.5.sp, color = Color(0xFFC4B7A2), lineHeight = 19.sp
            )
        }
        Spacer(Modifier.height(22.dp))

        BlockTitle("十二个月", "点一块 · 翻面看当月")
        // 砖墙（豆包设计 v4）：十二块砖 3×4，深浅按当月有字的天数分八档，点砖翻面
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                .background(Color(0xFFB9A585)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            (0 until 4).forEach { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    (1..3).forEach { c ->
                        val m = r * 3 + c
                        val days = byMonth[m - 1].map { it.dateKey }.distinct().size
                        Brick(
                            modifier = Modifier.weight(1f),
                            month = m,
                            days = days,
                            word = monthWord[m - 1],
                            picked = monthPick == m,
                            isCurrent = m == currentMonth
                        ) { monthPick = if (monthPick == m) null else m }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Spacer(Modifier.height(6.dp))
        val pickedMonth = monthPick
        if (pickedMonth != null) {
            Spacer(Modifier.height(14.dp))
            val list = byMonth[pickedMonth - 1]
            if (list.isEmpty()) {
                Text("${pickedMonth}月还没有日记。", fontSize = Type.bodyS, color = T.sub,
                    modifier = Modifier.padding(vertical = 8.dp))
            } else {
                Column(Modifier.fillMaxWidth().paperCard().padding(horizontal = 18.dp, vertical = 6.dp)) {
                    list.forEachIndexed { i, e ->
                        Row(
                            Modifier.fillMaxWidth().clickable { opened = e }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(dateLabel(e.dateKey), fontSize = Type.tiny, color = T.sub,
                                maxLines = 1, softWrap = false, modifier = Modifier.width(64.dp))
                            Column(Modifier.weight(1f)) {
                                Text(e.title.ifEmpty { firstLine(e.body) }, fontSize = Type.body,
                                    color = T.ink, maxLines = 1)
                                Spacer(Modifier.height(3.dp))
                                Text("${e.body.length} 字", fontSize = Type.tiny, color = T.sub.copy(0.8f))
                            }
                            Text("›", fontSize = 18.sp, color = T.sub.copy(0.5f))
                        }
                        if (i < list.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
                    }
                }
            }
        }
        Spacer(Modifier.height(22.dp))

        BlockTitle("这一年的四个数", "${cal.get(java.util.Calendar.MONTH) + 1}.${cal.get(java.util.Calendar.DAY_OF_MONTH)} 结算")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YearStat(Modifier.weight(1f), "%,d".format(totalChars),
                    "总字数" + if (daysWritten > 0) " · 日均 ${totalChars / daysWritten}" else "")
                YearStat(Modifier.weight(1f), "$streak 天", "最长连续")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YearStat(Modifier.weight(1f), topChar?.key ?: "—",
                    "最常写的字" + if (topChar != null) " · ${topChar.value} 次" else "")
                YearStat(Modifier.weight(1f), "$photoCount", "照片 · 都留在本机")
            }
        }
        Spacer(Modifier.height(22.dp))

        BlockTitle("重读", "挑三篇")
        val reread = remember(entries) {
            val today = java.text.SimpleDateFormat("MM-dd", java.util.Locale.US).format(java.util.Date())
            val lastYear = entries.firstOrNull { it.dateKey.substring(5) == today && !it.dateKey.startsWith("$year-") }
            val longest = entries.maxByOrNull { it.body.length }
            val oldest = entries.minByOrNull { it.dateKey }
            listOfNotNull(
                lastYear?.let { "去年今日" to it },
                longest?.let { "写得最长" to it },
                oldest?.let { "第一篇" to it }
            ).distinctBy { it.second.id }
        }
        if (reread.isEmpty()) {
            Text("写下第一篇，这里就会有可重读的。", fontSize = Type.bodyS, color = T.sub)
        } else {
            Column(Modifier.fillMaxWidth().paperCard().padding(horizontal = 18.dp, vertical = 6.dp)) {
                reread.forEachIndexed { i, (label, e) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { opened = e }.padding(vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(label, fontSize = 11.sp, color = T.brand)
                            Spacer(Modifier.height(3.dp))
                            Text(e.title.ifEmpty { firstLine(e.body) }, fontSize = Type.body,
                                color = T.ink, maxLines = 1)
                        }
                        Text(dateLabel(e.dateKey), fontSize = Type.tiny, color = T.sub)
                    }
                    if (i < reread.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
                }
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun YearStat(modifier: Modifier, value: String, label: String) {
    Column(modifier.height(102.dp).paperCard().padding(16.dp)) {
        Text(value, fontSize = 26.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
            color = T.ink, lineHeight = 30.sp, maxLines = 1)
        Spacer(Modifier.height(5.dp))
        Text(label, fontSize = 11.5.sp, color = T.sub, lineHeight = 16.sp)
    }
}

private fun longestStreak(sortedDays: List<String>): Int {
    if (sortedDays.isEmpty()) return 0
    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    var best = 1; var cur = 1
    for (i in 1 until sortedDays.size) {
        val prev = fmt.parse(sortedDays[i - 1])!!.time
        val now = fmt.parse(sortedDays[i])!!.time
        cur = if (now - prev == 86400000L) cur + 1 else 1
        if (cur > best) best = cur
    }
    return best
}

@Composable
fun DiaryDetailView(entry: DiaryEntry, repo: Repo, onBack: () -> Unit) {
    var title by remember { mutableStateOf(entry.title) }
    var body by remember { mutableStateOf(entry.body) }
    var baseline by remember { mutableStateOf(entry.title to entry.body) }
    LaunchedEffect(title, body) {
        if (title != baseline.first || body != baseline.second) {
            kotlinx.coroutines.delay(700)
            repo.saveEntryById(entry.id, title, body)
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
                Text("最后书写 ${writtenLabel(entry.updatedAt)}", fontSize = Type.tiny, color = T.sub.copy(0.75f))
            }
        }
        Spacer(Modifier.height(16.dp))
        BasicTextField(
            value = title, onValueChange = { if ('\n' !in it) title = it }, modifier = Modifier.fillMaxWidth(),
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(T.brand)
        )
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
        Spacer(Modifier.height(14.dp))
        BasicTextField(
            value = body, onValueChange = { body = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 400.dp),
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = Type.body, color = T.ink2, lineHeight = 26.sp),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(T.brand)
        )
    }
}

/** 砖墙一块砖：正面月份字，背面代表字；进场翻 180°，越深越慢；当前月未选中时极慢呼吸 */
@Composable
private fun Brick(
    modifier: Modifier, month: Int, days: Int, word: String,
    picked: Boolean, isCurrent: Boolean, onClick: () -> Unit
) {
    val tier = when {
        days == 0 -> 0; days <= 3 -> 1; days <= 6 -> 2; days <= 9 -> 3
        days <= 13 -> 4; days <= 18 -> 5; days <= 24 -> 6; else -> 7
    }
    val face = listOf(
        Color(0xFFE6DAC0), Color(0xFFD46E4E), Color(0xFFBC5236), Color(0xFFA03B27),
        Color(0xFF7E2A1C), Color(0xFF5C1C12), Color(0xFF3C100A), Color(0xFF1E0402)
    )[tier]
    val ink = when {
        tier == 0 -> Color(0xFFC4B294)
        tier <= 4 -> Color(0xFFFBF4E6)
        else -> Color(0xFFF0E3CB)
    }
    val monthNames = listOf("正月","二月","三月","四月","五月","六月","七月","八月","九月","十月","冬月","腊月")
    val frontChar = listOf("正","二","三","四","五","六","七","八","九","十","冬","腊")[month - 1]
    val easing = CubicBezierEasing(0.2f, 0.72f, 0.16f, 1f)
    val enterDur = listOf(290, 560, 660, 750, 840, 930, 1020, 1100)[tier]
    val angle = remember { Animatable(180f) }
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        angle.animateTo(if (picked) 180f else 0f, tween(enterDur, easing = easing))
        entered = true
    }
    LaunchedEffect(picked) {
        if (entered) angle.animateTo(if (picked) 180f else 0f, tween(640, easing = easing))
    }
    val breathe = remember { Animatable(0.82f) }
    LaunchedEffect(isCurrent, picked) {
        if (isCurrent && !picked) {
            while (true) {
                breathe.animateTo(0.86f, tween(2750, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                breathe.animateTo(0.78f, tween(2750, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            }
        } else breathe.snapTo(1f)
    }
    val a = angle.value
    Box(
        modifier.height(66.dp)
            .shadow(if (picked) 9.dp else 1.5.dp, RoundedCornerShape(1.dp))
            .clip(RoundedCornerShape(1.dp)).background(face)
            .graphicsLayer {
                rotationY = a
                cameraDistance = 12f * density
                translationY = if (picked) -2f * density else 0f
                alpha = breathe.value
            }
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (a <= 90f) {
            Text(frontChar, fontSize = 26.sp, fontFamily = T.calli, color = ink.copy(alpha = 0.55f))
        } else {
            Column(
                Modifier.graphicsLayer { rotationY = 180f },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (word == "·") {
                    Text(monthNames[month - 1], fontSize = 23.sp, fontFamily = T.calli,
                        color = ink.copy(alpha = 0.5f))
                } else {
                    Text(word, fontSize = 35.sp, fontFamily = T.calli, color = ink, lineHeight = 38.sp)
                    Text("${monthNames[month - 1]}·${days}天", fontSize = 9.sp,
                        fontFamily = T.calli, color = ink.copy(alpha = 0.72f))
                }
            }
        }
    }
}
