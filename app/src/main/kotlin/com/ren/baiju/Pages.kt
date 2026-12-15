package com.ren.baiju

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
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
        // 页头卡回来了：卡这个形式留着，但不铺墨底 —— 浅纸卡，墨字，数字当主角
        val allLetters = remember { repo.letters() }
        val unopened = allLetters.filter { dayKeyOf(it.unlockAt) > Day.key }
        PageHead("信件", "写给未来的，也替过去保管。", index = 0)
        Column(
            Modifier.fallingIn(1).fillMaxWidth()
                .headCard()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${unopened.size}", fontSize = 34.sp, fontFamily = T.serif,
                    fontWeight = FontWeight.Bold, color = T.ink, lineHeight = 36.sp
                )
                Spacer(Modifier.width(6.dp))
                Text("封未拆", fontSize = 12.5.sp, color = T.ink2)
                Spacer(Modifier.weight(1f))
                Text(
                    when {
                        allLetters.isEmpty() -> "还一封没写"
                        unopened.isEmpty() -> "都已解锁"
                        // 一句话只说一遍：几封未拆已经在左边，这里只报最近那封什么时候开
                        else -> "最近一封 ${daysLeft(unopened.minOf { it.unlockAt }, System.currentTimeMillis())} 天后开"
                    },
                    fontSize = 12.sp, color = T.sub
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        LettersSection(repo, 2)
        Spacer(Modifier.height(16.dp))
        BlindBoxSection(repo, index = 3) { opened = it }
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

    // 卡外不再挂「记忆盲盒」标题，名字写进卡里那行提示
    Column(
        Modifier.fallingIn(index).fillMaxWidth().paperCard()
            .animateContentSize(tween(durationMillis = 340, easing = ease))
            .padding(18.dp)
    ) {
        if (pick == null) {
            Column(
                Modifier.fillMaxWidth().height(86.dp)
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
                Text("?", fontSize = 30.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                    color = T.brand.copy(0.55f), lineHeight = 32.sp)
                Spacer(Modifier.height(6.dp))
                Text(if (entries.isEmpty()) "还没有日记可抽" else "记忆盲盒 · 点一下，抽一条过去",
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
                Spacer(Modifier.height(8.dp))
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
    var sub by rememberSaveable { mutableStateOf<String?>(null) }

    if (opened != null) {
        DiaryDetailView(entry = opened!!, repo = repo, onBack = { opened = null })
        return
    }
    val mp = memoryPlace
    if (mp != null) {
        MemoryPage(repo = repo, placeKey = mp, onBack = { memoryPlace = null; version++ })
        return
    }

    // 往年今日按逻辑日算：日界线设在 4 点，凌晨一点打开，看到的还是「昨天」那一组
    val todayKey = Day.key
    val today = todayKey.substring(5)
    val sameDay = entries.filter { it.dateKey.substring(5) == today && it.dateKey != todayKey }
    val flags = remember(version) { repo.flags() }
    val photoCount = remember(version) { repo.memories().size }

    // 三个附属功能收成一级卡：点进来才是完整内容
    when (sub) {
        "temp" -> SubPage("回忆温度计", "往年今日写下了什么", back = "回望", onBack = { sub = null }) {
            ThermoSection(sameDay) { opened = it }
        }
        "flags" -> FlagsSubPage(repo) { sub = null; version++ }
        "memory" -> SubPage("记忆浮现", "同一个地方，不同的日子", back = "回望", onBack = { sub = null }) {
            MemorySection(repo = repo, refreshKey = version, onChanged = { version++ },
                onOpenGroup = { memoryPlace = it })
        }
    }
    if (sub != null) return

    DiaryScreen {
        PageHead("回望", "往年今日，和那些烧掉的、立过的。", index = 0)

        // 烦恼焚化炉排在最前：攒着不说的事比「往年今日」更压人，先给个出口
        if (Toggles.burn) {
            BurnSection(repo, 1)
            Spacer(Modifier.height(16.dp))
        }

        // 下面三块原来各占一张卡，回望页要滚两屏才见底。改成一级卡：一行说清有什么，点进去看
        // 打脸日历不折了 —— 这一页本来就空，把它直接摆出来，页面上才有第二件实事
        FlagsOnPage(flags, index = 2,
            onToggle = { f ->
                repo.toggleFlag(f.id, if (f.done == 1) 0 else 1)
                version++
            },
            onAdd = { t, d ->
                repo.addFlag(t, d)
                version++
            },
            onOpen = { sub = "flags" })
        Spacer(Modifier.height(16.dp))

        // 剩下两件装进同一张卡：三张独立卡各自带影，会飘在纸上下不来，页尾还留一大块空
        GroupCard(index = 3) {
            RowCardRow(
                "回忆温度计",
                if (sameDay.isEmpty()) "往年今天还没有记录" else "往年今日 ${sameDay.size} 条 · 点开看"
            ) { sub = "temp" }
            RowCardRow(
                "记忆浮现",
                if (photoCount == 0) "同一个地方的照片还没攒起来" else "同一个地方 · $photoCount 张照片",
                last = true
            ) { sub = "memory" }
        }

        // 底栏是浮在内容上的，末段留够高度，否则按钮被它压住
        Spacer(Modifier.height(112.dp))
    }
}

/** 回忆温度计的内容体：往年同一天写过的几篇（二级页里展开） */
@Composable
private fun ThermoSection(sameDay: List<DiaryEntry>, onOpen: (DiaryEntry) -> Unit) {
    Column(Modifier.fillMaxWidth().paperCard().padding(horizontal = 20.dp, vertical = 8.dp)) {
        if (sameDay.isEmpty()) {
            Column(Modifier.padding(vertical = 14.dp)) {
                Text("往年今天还没有记录。", fontSize = 16.sp, fontFamily = T.serif,
                    fontWeight = FontWeight.Bold, color = T.ink)
                Spacer(Modifier.height(6.dp))
                Text("攒着，明年今日再来看。", fontSize = Type.bodyS, color = T.sub, lineHeight = 21.sp)
            }
        } else {
            sameDay.forEachIndexed { i, e ->
                Column(Modifier.fillMaxWidth().pressClickable { onOpen(e) }.padding(vertical = 12.dp)) {
                    Text(e.title.ifEmpty { firstLine(e.body) }, fontSize = 19.sp,
                        fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink, lineHeight = 26.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("${dateLabel(e.dateKey)} · ${e.body.length} 字", fontSize = Type.tiny, color = T.sub)
                    if (e.body.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(e.body, fontSize = Type.bodyS, color = T.ink2, lineHeight = 21.sp, maxLines = 3)
                    }
                }
                if (i < sameDay.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
            }
        }
    }
}

/** 04 年谱：墨 hero + 十二个月格 + 这一年的四个数 + 重读 */
@Composable
fun YearPage() {
    val ctx = LocalContext.current
    val repo = remember { Store.get(ctx) }
    val entries = remember { repo.entries(2000) }
    // 年谱的「今年」「这个月」也跟逻辑日走，读 Day.key 跨过日界线会自己重组
    val todayKey = Day.key
    var opened by remember { mutableStateOf<DiaryEntry?>(null) }
    var monthPick by rememberSaveable { mutableStateOf<Int?>(todayKey.substring(5, 7).toInt()) }
    var monthsOpen by rememberSaveable { mutableStateOf(false) }
    var sub by rememberSaveable { mutableStateOf<String?>(null) }
    if (opened != null) {
        DiaryDetailView(entry = opened!!, repo = repo, onBack = { opened = null })
        return
    }
    val year = todayKey.substring(0, 4).toInt()
    val thisYear = entries.filter { it.dateKey.startsWith("$year-") }
    val byMonth = (1..12).map { m -> thisYear.filter { it.dateKey.substring(5, 7).toInt() == m } }
    val monthWord = byMonth.map { list ->
        list.map { it.dateKey }.distinct().mapNotNull { repo.char(it)?.ch }.groupingBy { it }.eachCount()
            .maxByOrNull { it.value }?.key ?: "·"
    }
    val monthNames = listOf("正月","二月","三月","四月","五月","六月","七月","八月","九月","十月","冬月","腊月")
    val totalChars = thisYear.sumOf { it.title.length + it.body.length }
    val daysWritten = thisYear.map { it.dateKey }.distinct().size
    val streak = longestStreak(thisYear.map { it.dateKey }.distinct().sorted())
    val topChar = thisYear.map { it.dateKey }.distinct().mapNotNull { repo.char(it)?.ch }
        .groupingBy { it }.eachCount().maxByOrNull { it.value }
    val photoCount = remember { repo.memories().size }
    val currentMonth = todayKey.substring(5, 7).toInt()

    // ① 每月的篇数：年谱要说的是「写了多少」，月印说的是「盖没盖」，两件事
    val monthCount = byMonth.map { it.size }
    // ② 按 createdAt 的小时分五段。「午后」和「下午」原来各占一段，读者分不清，
    // 现在合成一段 11–16，剩下按清晨/上午/傍晚/深夜断开
    val hourBuckets = remember(thisYear) {
        val b = IntArray(5)
        val hc = java.util.Calendar.getInstance()
        thisYear.forEach { e ->
            hc.timeInMillis = e.createdAt
            val h = hc.get(java.util.Calendar.HOUR_OF_DAY)
            b[when {
                h <= 5 -> 0
                h <= 10 -> 1
                h <= 16 -> 2
                h <= 22 -> 3
                else -> 4
            }]++
        }
        b
    }
    // ③ 最长的一次停笔：相邻两个书写日之间最大的间隔
    val gap = remember(thisYear) { longestGap(thisYear.map { it.dateKey }.distinct().sorted()) }
    val flags = remember(entries) { repo.flags() }

    // 年底结算收成一张一级卡，点进来才是那本账
    if (sub == "flags") {
        SubPage("年底结算", "立过的事，到期的账", back = "年谱", onBack = { sub = null }) {
            SettlementCard(flags, index = 0)
        }
        return
    }
    // 墙槽只在进场那一下露出来，砖一块块从槽里翻出后隐掉，静止时看不出墙是空的
    var slotsOn by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1300)
        slotsOn = false
    }

    DiaryScreen {
        // 页头卡回来了，改成浅纸卡：只报「今年几篇」这一件四宫格里没有的事，
        // 总字数 / 最长连续 / 最常写的字交给下面那张四宫格，别两套仪表盘
        PageHead("年谱", "一年摊开看：几个数，几篇还想再读的字。", index = 0)
        Column(
            Modifier.fallingIn(1).fillMaxWidth()
                .headCard()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${thisYear.size}", fontSize = 34.sp, fontFamily = T.serif,
                    fontWeight = FontWeight.Bold, color = T.ink, lineHeight = 36.sp
                )
                Spacer(Modifier.width(6.dp))
                Text("篇", fontSize = 12.5.sp, color = T.ink2)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.width(1.dp).height(16.dp).background(T.hair))
                Spacer(Modifier.width(12.dp))
                Text("$year 年", fontSize = 12.5.sp, color = T.ink2, letterSpacing = 0.6.sp)
                Spacer(Modifier.weight(1f))
                Text(
                    if (thisYear.isEmpty()) "今年还没写" else "写了 $daysWritten 天",
                    fontSize = 12.sp, color = T.sub
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // 四个数是一件事，就放在一张卡里。四张卡各自带影、各自圆角，读起来像四件不相干的东西
        Column(Modifier.fallingIn(2).fillMaxWidth().paperCard()) {
            Row(Modifier.fillMaxWidth()) {
                YearStat(Modifier.weight(1f), "%,d".format(totalChars),
                    "总字数" + if (daysWritten > 0) " · 日均 ${totalChars / daysWritten}" else "")
                Box(Modifier.width(1.dp).height(88.dp).background(T.hair))
                YearStat(Modifier.weight(1f), "$streak 天", "最长连续")
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
            Row(Modifier.fillMaxWidth()) {
                YearStat(Modifier.weight(1f), topChar?.key ?: "—",
                    "最常写的字" + if (topChar != null) " · ${topChar.value} 次" else "")
                Box(Modifier.width(1.dp).height(88.dp).background(T.hair))
                YearStat(Modifier.weight(1f), "$photoCount", "照片 · 都留在本机")
            }
        }
        Spacer(Modifier.height(8.dp))
        // 下面三块（节律 / 何时写 / 结算）合成一张「这一年的账」：
        // 分开是三张卡三道影，合起来是一件事的三个切面，每块自己带名字
        Column(Modifier.fallingIn(3).fillMaxWidth().paperCard()) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                Text("每月写了几篇", fontSize = 11.5.sp, color = T.sub, letterSpacing = 0.4.sp)
                Spacer(Modifier.height(10.dp))
                RhythmBars(monthCount, currentMonth)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                HourCard(hourBuckets, Modifier.weight(1f), index = 3)
                Box(Modifier.width(1.dp).fillMaxHeight().background(T.hair))
                GapCard(gap, Modifier.weight(1f), index = 3)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
            Row(
                Modifier.fillMaxWidth().pressClickable { sub = "flags" }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("年底结算", fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        fontFamily = T.serif, color = T.ink, letterSpacing = 0.4.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (flags.isEmpty()) "还没立过 flag · 点进去给自己立一件事"
                        else "立了 ${flags.size} 件 · 兑现 ${flags.count { it.done == 1 }} 件 · " +
                            "还有 ${flags.count { it.done == 0 && it.dueDate >= todayKey }} 件没到期",
                        fontSize = 11.5.sp, color = T.sub, lineHeight = 16.sp
                    )
                }
                Text("›", fontSize = 20.sp, color = T.sub.copy(0.65f))
            }
        }
        Spacer(Modifier.height(16.dp))
        val reread = remember(entries, todayKey) {
            val today = todayKey.substring(5)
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
            Column(Modifier.fillMaxWidth().paperCard().padding(horizontal = 18.dp).padding(top = 16.dp, bottom = 6.dp)) {
                // 卡里先给这块起个名字，跟别的卡一致：不看标题也该知道这是「重读」，不是又一串日记
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("重读", fontSize = 16.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                        color = T.ink, letterSpacing = 0.4.sp)
                    Spacer(Modifier.weight(1f))
                    Text("${reread.size} 条 · 随手翻", fontSize = Type.tiny, color = T.sub.copy(0.8f))
                }
                Spacer(Modifier.height(2.dp))
                reread.forEachIndexed { i, (label, e) ->
                    Row(
                        Modifier.fillMaxWidth().clickable { opened = e }.padding(vertical = 12.dp),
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
        Spacer(Modifier.height(112.dp))
    }
}

/**
 * 回望页上的打脸日历：不折成一行入口，直接把立过的事摆出来。
 *
 * 这一页本来只有四件事，全折成一级卡之后下半屏是空的 ——
 * 「立过什么」是回望里最该看见的一件，摆出来既填了页面，也真的有用：
 * 到期的就在首页看得见，不用点进去才知道该答一句了。
 *
 * 右边那个「做到了？」是真按钮：点了当场记上，不再只是把人送进二级页。
 */
@Composable
private fun FlagsOnPage(flags: List<Flag>, index: Int = 0, onToggle: (Flag) -> Unit,
                        onAdd: (String, String) -> Unit, onOpen: () -> Unit) {
    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    // 到期与否按逻辑日算；读 Day.key 跨过日界线会自己重组
    val today = Day.key
    val doneN = flags.count { it.done == 1 }
    val dueN = flags.count { it.done == 0 && it.dueDate <= today }
    // 一级页当场就能立一个：以前这里写着「立一个 flag」，点下去却只是跳二级页，等于假按钮
    var composing by remember { mutableStateOf(false) }
    Column(Modifier.fallingIn(index).fillMaxWidth().paperCard()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("打脸日历", fontSize = 16.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                color = T.ink, letterSpacing = 0.4.sp)
            Spacer(Modifier.weight(1f))
            Text(
                if (flags.isEmpty()) "空的" else "立了 ${flags.size} 件 · 兑现 $doneN 件",
                fontSize = Type.tiny, color = T.sub.copy(0.8f)
            )
        }
        if (flags.isEmpty()) {
            Text(
                "立一件、写个日子。到期那天它会自己跳出来问一句：做到了没？只问不罚。",
                fontSize = Type.bodyS, color = T.sub, lineHeight = 21.sp,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 14.dp)
            )
        } else {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                val sorted = flags.sortedBy { it.dueDate }
                sorted.forEachIndexed { i, f ->
                    val due = f.dueDate <= today
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen() }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(f.title, fontSize = Type.body, color = T.ink, maxLines = 1)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                when {
                                    f.done == 1 -> "${f.dueDate} · 兑现了"
                                    due -> "${f.dueDate} · 到期了，就等这一句"
                                    else -> {
                                        val left = runCatching {
                                            daysLeft(fmt.parse(f.dueDate)!!.time, System.currentTimeMillis())
                                        }.getOrDefault(0L)
                                        "${f.dueDate} · 还有 $left 天"
                                    }
                                },
                                fontSize = Type.tiny, color = T.sub
                            )
                        }
                        // 真按钮：点了当场记上。以前这里是个长得像按钮的字，一点只是进二级页
                        if (f.done == 1) {
                            Box(
                                Modifier.clip(RoundedCornerShape(T.rChip)).background(T.brand)
                                    .clickable(interactionSource = null, indication = null) { onToggle(f) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("✓ 做到了", fontSize = Type.tiny, color = Color.White,
                                    fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Box(
                                Modifier.clip(RoundedCornerShape(T.rChip))
                                    .border(1.dp, if (due) T.brand else T.hair, RoundedCornerShape(T.rChip))
                                    .clickable(interactionSource = null, indication = null) { onToggle(f) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    if (due) "做到了？" else "记一笔",
                                    fontSize = Type.tiny,
                                    color = if (due) T.brand else T.sub,
                                    fontWeight = if (due) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                    if (i < sorted.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
        }
        if (composing) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
                FlagForm(
                    onSubmit = { t, d -> onAdd(t, d); composing = false },
                    onCancel = { composing = false }
                )
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("＋ 快速立一个 flag", fontSize = Type.body, color = T.brandTx,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.pressClickable { composing = true }.padding(vertical = 2.dp))
                Spacer(Modifier.weight(1f))
                Text(
                    if (dueN > 0) "有 $dueN 件到期的" else "到期那天问你一句",
                    fontSize = Type.tiny, color = T.sub.copy(0.8f)
                )
                Spacer(Modifier.width(12.dp))
                Text("看日历 ›", fontSize = Type.tiny, color = T.brandTx,
                    modifier = Modifier.pressClickable { onOpen() }.padding(vertical = 2.dp))
            }
        }
    }
}

/** 立 flag 的表单：写一句 + 在日历上点一天。一级页和二级页共用同一份，行为不会两样 */
@Composable
fun FlagForm(onSubmit: (String, String) -> Unit, onCancel: () -> Unit) {
    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    var title by remember { mutableStateOf("") }
    // 不再自动往后填七天：日期得自己挑，挑哪天就哪天到期
    var date by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth()) {
        Field("要做到什么") {
            BasicTextField(
                value = title, onValueChange = { title = it },
                modifier = Modifier.fillMaxWidth(),
                textStyle = TextStyle(fontSize = Type.body, color = T.ink),
                cursorBrush = SolidColor(T.brand),
                decorationBox = { inner ->
                    if (title.isEmpty()) Text("例：这周每天 12 点前睡", fontSize = Type.body,
                        color = T.sub.copy(0.55f))
                    inner()
                }
            )
        }
        Spacer(Modifier.height(14.dp))
        DatePickerField(date) { date = it }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SolidBtn("立下") {
                val d = date
                if (title.isNotBlank() && d != null) onSubmit(title.trim(), d)
            }
            GhostBtn("取消") { onCancel() }
            Spacer(Modifier.weight(1f))
            if (title.isNotBlank() && date == null) {
                Text("先在上面的日历点一天", fontSize = Type.tiny, color = T.sub.copy(0.9f))
            }
        }
    }
}

/** 「哪天检查」：点开就是一张月历，点哪天算哪天 */
@Composable
private fun DatePickerField(value: String?, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(value == null) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().pressClickable { open = !open }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("哪天检查", fontSize = Type.tiny, color = T.sub)
            Spacer(Modifier.weight(1f))
            Text(
                if (value == null) "在日历上点一天" else
                    "${value.substring(0, 4)} 年 ${value.substring(5, 7).toInt()} 月 ${value.substring(8, 10).toInt()} 日",
                fontSize = 13.sp, fontFamily = T.serif,
                color = if (value == null) T.sub.copy(0.7f) else T.ink
            )
            Spacer(Modifier.width(6.dp))
            Text(if (open) "⌃" else "⌄", fontSize = Type.tiny, color = T.sub)
        }
        if (open) {
            Spacer(Modifier.height(4.dp))
            MonthPicker(selected = value ?: "", onPick = { onPick(it); open = false })
        }
    }
}

/** 一张可点的月历：定高格子、周一开头、今天带金边、选中的那天砖红实心 */
@Composable
private fun MonthPicker(selected: String, onPick: (String) -> Unit) {
    // 默认停在逻辑日这个月；今天那格的金边也认逻辑日
    val todayKey = Day.key
    val base = if (selected.length >= 7) selected else todayKey.take(7)
    var ym by remember { mutableStateOf(base.take(7)) }
    val y = ym.substring(0, 4).toInt()
    val m = ym.substring(5, 7).toInt()
    val c = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.YEAR, y); set(java.util.Calendar.MONTH, m - 1); set(java.util.Calendar.DAY_OF_MONTH, 1)
    }
    val days = c.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
    val firstDow = ((c.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7)

    fun shift(delta: Int) {
        val n = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.YEAR, y); set(java.util.Calendar.MONTH, m - 1); set(java.util.Calendar.DAY_OF_MONTH, 1)
            add(java.util.Calendar.MONTH, delta)
        }
        ym = "%04d-%02d".format(n.get(1), n.get(2) + 1)
    }

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .background(T.surface2.copy(0.85f)).padding(horizontal = 10.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            Text("‹", fontSize = 15.sp, color = T.sub,
                modifier = Modifier.pressClickable { shift(-1) }.padding(horizontal = 10.dp, vertical = 2.dp))
            Text("$y 年 $m 月", fontSize = 12.sp, fontFamily = T.serif, color = T.ink2)
            Text("›", fontSize = 15.sp, color = T.sub,
                modifier = Modifier.pressClickable { shift(1) }.padding(horizontal = 10.dp, vertical = 2.dp))
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach {
                Text(it, fontSize = 9.5.sp, color = T.sub.copy(0.65f),
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(4.dp))
        val rows = (days + firstDow + 6) / 7
        (0 until rows).forEach { r ->
            Row(Modifier.fillMaxWidth()) {
                (0 until 7).forEach { col ->
                    val day = r * 7 + col - firstDow + 1
                    Box(Modifier.weight(1f).height(36.dp).padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center) {
                        if (day in 1..days) {
                            val key = "%04d-%02d-%02d".format(y, m, day)
                            val sel = key == selected
                            Box(
                                Modifier.fillMaxSize().clip(RoundedCornerShape(7.dp))
                                    .background(if (sel) T.brand else Color.Transparent)
                                    .then(
                                        if (!sel && key == todayKey) Modifier.border(
                                            1.dp, if (Toggles.dark) Color(0xFF8A6626) else Color(0xFFD9A441),
                                            RoundedCornerShape(7.dp)) else Modifier
                                    )
                                    .pressClickable { onPick(key) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "$day", fontSize = 12.sp, fontFamily = T.serif,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                    color = if (sel) Color.White else T.ink
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 打脸日历的二级页：上头一张真的月历，把这一个月里立过的事按日子钉在格子上，
 * 月底给一句统计（这个月立了几件、兑现几件、兑现率）。下面是原来的清单。
 */
@Composable
private fun FlagsSubPage(repo: Repo, onBack: () -> Unit) {
    var v by remember { mutableIntStateOf(0) }
    SubPage("打脸日历", "立过的事，兑现了没有", back = "回望", onBack = onBack) {
        val flags = remember(v) { repo.flags() }
        FlagCalendar(flags) { f ->
            repo.toggleFlag(f.id, if (f.done == 1) 0 else 1)
            v++
        }
        Spacer(Modifier.height(16.dp))
        FlagsSection(repo = repo, index = 1, head = false, refreshKey = v, onChanged = { v++ })
    }
}

@Composable
private fun FlagCalendar(flags: List<Flag>, onToggle: (Flag) -> Unit) {
    // 默认停在逻辑日这个月，今天那格的金边也认逻辑日
    val todayKey = Day.key
    var ym by rememberSaveable { mutableStateOf(todayKey.take(7)) }
    val y = ym.substring(0, 4).toInt()
    val m = ym.substring(5, 7).toInt()
    val c = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.YEAR, y)
        set(java.util.Calendar.MONTH, m - 1)
        set(java.util.Calendar.DAY_OF_MONTH, 1)
    }
    val days = c.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
    // 周一开头：中文习惯里一格一格看，礼拜一在最左
    val firstDow = ((c.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7)
    val byDay = flags.filter { it.dueDate.startsWith(ym) }.groupBy { it.dueDate.takeLast(2).toInt() }
    val monthFlags = byDay.values.flatten()
    val doneN = monthFlags.count { it.done == 1 }
    val rate = if (monthFlags.isEmpty()) 0 else doneN * 100 / monthFlags.size

    fun shift(delta: Int) {
        val n = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.YEAR, y); set(java.util.Calendar.MONTH, m - 1); set(java.util.Calendar.DAY_OF_MONTH, 1)
            add(java.util.Calendar.MONTH, delta)
        }
        ym = "%04d-%02d".format(n.get(1), n.get(2) + 1)
    }

    Column(Modifier.fallingIn(0).fillMaxWidth().paperCard().padding(horizontal = 18.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("到期日历", fontSize = 16.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                color = T.ink, letterSpacing = 0.4.sp)
            Spacer(Modifier.weight(1f))
            Text("‹", fontSize = 16.sp, color = T.sub,
                modifier = Modifier.clickable { shift(-1) }.padding(horizontal = 10.dp, vertical = 2.dp))
            Text("$y 年 $m 月", fontSize = 12.5.sp, color = T.ink2, fontFamily = T.serif)
            Text("›", fontSize = 16.sp, color = T.sub,
                modifier = Modifier.clickable { shift(1) }.padding(horizontal = 10.dp, vertical = 2.dp))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach {
                Text(it, fontSize = 10.sp, color = T.sub.copy(0.7f),
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(6.dp))
        val rows = (days + firstDow + 6) / 7
        (0 until rows).forEach { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                (0 until 7).forEach { col ->
                    val idx = r * 7 + col
                    val day = idx - firstDow + 1
                    // 格子定高，不按宽度拉成正方：七列铺满屏时正方格一张日历就有 1100px 高，
                    // 把下面的清单全推到屏外去了
                    Box(Modifier.weight(1f).height(38.dp).padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center) {
                        if (day in 1..days) {
                            val key = "%04d-%02d-%02d".format(y, m, day)
                            val fl = byDay[day].orEmpty()
                            val allDone = fl.isNotEmpty() && fl.all { it.done == 1 }
                            val hasDue = fl.any { it.done == 0 && it.dueDate <= todayKey }
                            Box(
                                Modifier.fillMaxSize()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        when {
                                            fl.isEmpty() -> Color.Transparent
                                            allDone -> T.soft
                                            hasDue -> T.brand.copy(0.13f)
                                            else -> T.tint.copy(0.75f)
                                        }
                                    )
                                    .then(
                                        if (fl.isNotEmpty()) Modifier.clickable(
                                            interactionSource = null, indication = null
                                        ) { fl.first().let(onToggle) } else Modifier
                                    )
                                    .then(
                                        if (key == todayKey) Modifier.border(
                                            1.2.dp, if (Toggles.dark) Color(0xFF8A6626) else Color(0xFFD9A441),
                                            RoundedCornerShape(7.dp)) else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "$day",
                                    fontSize = 12.sp,
                                    fontFamily = T.serif,
                                    fontWeight = if (fl.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        allDone -> T.brand
                                        hasDue -> T.brand
                                        fl.isNotEmpty() -> T.ink
                                        else -> T.sub.copy(0.75f)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
        Spacer(Modifier.height(12.dp))
        if (monthFlags.isEmpty()) {
            Text("这个月还没立过什么。点下面的「立一个 flag」，写个日子。",
                fontSize = Type.bodyS, color = T.sub, lineHeight = 21.sp)
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$doneN", fontSize = 24.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                    color = T.ink, lineHeight = 26.sp)
                Text("/ ${monthFlags.size} 件兑现", fontSize = Type.tiny,
                    color = T.sub, modifier = Modifier.padding(bottom = 2.dp))
                Spacer(Modifier.weight(1f))
                Text("兑现率 $rate%", fontSize = 12.sp, color = if (rate >= 50) T.brand else T.sub,
                    modifier = Modifier.padding(bottom = 2.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text("这个月立了 ${monthFlags.size} 件，兑了 $doneN 件，还剩 ${monthFlags.size - doneN} 件。格子里点一下就能改。",
                fontSize = Type.tiny, color = T.sub.copy(0.9f), lineHeight = 17.sp)
        }
    }
}

@Composable
private fun YearStat(modifier: Modifier, value: String, label: String) {    Column(modifier.height(88.dp).padding(horizontal = 16.dp, vertical = 14.dp)) {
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

// ══════════════ 年谱 · 三块实质内容 ══════════════

private val MONTH_NAME = listOf("正月","二月","三月","四月","五月","六月","七月","八月","九月","十月","冬月","腊月")

/**
 * ① 这一年的节律
 *
 * 十二根柱子，柱高就是当月写了几篇；空月不画柱，只留一道极淡的基线 ——
 * 断掉的那几个月要看得出来断了，不是拿一根零高度的柱假装它存在。
 */
@Composable
private fun RhythmBars(counts: List<Int>, currentMonth: Int) {
    val maxV = (counts.maxOrNull() ?: 0).coerceAtLeast(1)
    Column(Modifier.fillMaxWidth()) {
        Row(
            // 柱区收到 56dp：月份空着的时候 78dp 就是一大片白，柱子全趴在底线下面
            Modifier.fillMaxWidth().height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            counts.forEachIndexed { i, v ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                    if (v == 0) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
                    } else {
                        val h = (54f * v / maxV).coerceAtLeast(4f)
                        Box(
                            // 柱身收窄到 11dp：一根柱子撑满整格，会像一块红砖立在纸上
                            Modifier.width(11.dp).height(h.dp)
                                .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp, bottomStart = 1.dp, bottomEnd = 1.dp))
                                // 当年那个月点得实一点，其余淡一档：一眼知道现在站在哪
                                .background(T.brand.copy(alpha = if (i + 1 == currentMonth) 0.92f else 0.62f))
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        // 只标五个字。十二个全标会挤成一排蚂蚁，读的人还是只知道「十二月」
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            counts.indices.forEach { i ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        if (i == 0 || i == 3 || i == 6 || i == 9 || i == 11) MONTH_NAME[i].take(1) else "",
                        fontSize = 9.5.sp, color = T.sub
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(rhythmLine(counts), fontSize = 12.sp, color = T.ink2, lineHeight = 19.sp)
    }
}

private fun rhythmLine(counts: List<Int>): String {
    val total = counts.sum()
    if (total == 0) return "今年还没有落笔。写下一篇，这里就立起第一根柱子。"
    val best = counts.maxOrNull() ?: 0
    val bi = counts.indexOf(best)
    val empty = counts.indices.filter { counts[it] == 0 }
    val head = "${MONTH_NAME[bi]}最勤，写过 $best 篇"
    val tail = when {
        empty.isEmpty() -> "每个月都有落笔。"
        empty.size <= 3 -> "${empty.joinToString("、") { MONTH_NAME[it] }}断了，一篇没有。"
        else -> "另有 ${empty.size} 个月空着。"
    }
    return "$head；$tail"
}

private val HOUR_LABELS = listOf("凌晨", "早上", "午后", "晚上", "深夜")

/** ② 左：常在几点写。五根横条，条长就是那个时段的篇数 */
@Composable
private fun HourCard(b: IntArray, modifier: Modifier, index: Int) {
    val maxV = (b.maxOrNull() ?: 0).coerceAtLeast(1)
    val peak = b.indices.maxByOrNull { b[it] } ?: 0
    Column(modifier.fallingIn(index).padding(14.dp)) {
        Text("常在几点写", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = T.ink)
        Spacer(Modifier.height(8.dp))
        b.indices.forEach { i ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(HOUR_LABELS[i], fontSize = 9.5.sp, color = T.sub, modifier = Modifier.width(26.dp))
                Box(
                    Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(999.dp))
                        .background(T.hair.copy(0.5f))
                ) {
                    if (b[i] > 0) {
                        Box(
                            Modifier.fillMaxWidth(b[i] / maxV.toFloat()).fillMaxHeight()
                                .background(T.brand.copy(alpha = 0.76f))
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Text("${b[i]}", fontSize = 9.5.sp, color = T.sub, modifier = Modifier.width(16.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (b.sum() == 0) "还没写，看不出规律。"
            else "${HOUR_LABELS[peak]}最多 · ${b[peak]} 篇",
            fontSize = 10.5.sp, color = T.brandTx, maxLines = 1
        )
    }
}

private data class Gap(val days: Int, val from: String, val to: String, val nDays: Int)

/** 相邻两个书写日之间最多停了几天（中间空着的整天数） */
private fun longestGap(days: List<String>): Gap {
    if (days.size < 2) return Gap(0, "", "", days.size)
    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    var best = 0
    var from = ""
    var to = ""
    for (i in 1 until days.size) {
        val a = fmt.parse(days[i - 1])!!.time
        val b = fmt.parse(days[i])!!.time
        val d = ((b - a) / 86400000L).toInt() - 1
        if (d > best) { best = d; from = days[i - 1]; to = days[i] }
    }
    return Gap(best, from, to, days.size)
}

/** ② 右：最长停笔。不是「坚持了几天」，是「断过多久」—— 断过才是真的 */
@Composable
private fun GapCard(gap: Gap, modifier: Modifier, index: Int) {
    val big = when {
        gap.nDays < 2 -> "—"
        else -> "${gap.days} 天"
    }
    val sub = when {
        gap.nDays < 2 -> "还看不出来，多写几天。"
        gap.days <= 0 -> "写过的日子都接上了，一天没断。"
        else -> "${dateLabel(gap.from)} 到 ${dateLabel(gap.to)}"
    }
    Column(modifier.fallingIn(index).fillMaxHeight().padding(14.dp)) {
        Text("最长停笔", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = T.ink)
        Spacer(Modifier.height(12.dp))
        Text(
            big, fontSize = 30.sp,
            fontFamily = T.serif, fontWeight = FontWeight.Bold, color = T.ink,
            lineHeight = 34.sp, maxLines = 1
        )
        Spacer(Modifier.height(6.dp))
        Text(sub, fontSize = 10.5.sp, color = T.sub, lineHeight = 16.sp)
    }
}

/** ③ 年底结算：只给结论，逐条清单在回望页 */
@Composable
private fun SettlementCard(flags: List<Flag>, index: Int) {
    val total = flags.size
    val done = flags.count { it.done == 1 }
    val today = Day.key
    val pending = flags.count { it.done == 0 && it.dueDate >= today }
    val overdue = flags.count { it.done == 0 && it.dueDate < today }
    Column(Modifier.fallingIn(index).fillMaxWidth().paperCard().padding(18.dp)) {
        if (total == 0) {
            Text("还没立过 flag。", fontSize = 16.sp, fontFamily = T.serif, color = T.ink)
            Spacer(Modifier.height(7.dp))
            Text("回望页可以给自己立一件事；到期那天，这里会替你算账。",
                fontSize = 11.5.sp, color = T.sub, lineHeight = 18.sp)
        } else {
            Text(
                "立了 $total 件 · 兑现 $done 件" +
                    if (pending > 0) " · 还有 $pending 件没到期" else " · 都到期了",
                fontSize = 14.sp, fontFamily = T.serif, color = T.ink, lineHeight = 22.sp
            )
            Spacer(Modifier.height(14.dp))
            // 一条极细的朱线：兑现了多少，一眼量出来，不用读数字
            Box(
                Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(999.dp))
                    .background(T.hair.copy(0.6f))
            ) {
                if (done > 0) {
                    Box(
                        Modifier.fillMaxWidth(done.toFloat() / total).fillMaxHeight()
                            .background(T.brand.copy(0.85f))
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(
                    when {
                        overdue > 0 -> "$overdue 件过了期还没做"
                        pending > 0 -> "剩下的还在路上"
                        else -> "都结了"
                    },
                    fontSize = 11.sp, color = if (overdue > 0) T.signal else T.sub
                )
                Spacer(Modifier.weight(1f))
                Text("$done / $total", fontSize = 11.sp, color = T.sub)
            }
        }
    }
}

/**
 * 回望 / 年谱里点开的旧文。
 * 具体长相和编辑逻辑在 Common.kt 的 [EntryEditor] 里 —— 与写日记页「往回翻」共用一套，
 * 免得一处能改、一处看着像只读。
 */
@Composable
fun DiaryDetailView(entry: DiaryEntry, repo: Repo, onBack: () -> Unit) =
    EntryEditor(entry = entry, repo = repo, onBack = onBack)

/** 砖墙一块砖：正面月份字，背面代表字；进场翻 180°，越深越慢；当前月未选中时极慢呼吸 */
@Composable
private fun Engraved(
    text: String, size: TextUnit, color: Color, eng: Float, eng2: Float,
    alpha: Float = 1f, lineHeight: TextUnit = TextUnit.Unspecified
) {
    // 压痕的位移：原型给的是 1px，但在 2.6 倍屏、68px 高的字上，1px 的错位根本读不出来。
    // 按字号给到 1.6~2px（26sp 约 0.7dp），字腔才有纵深。
    val sh = (size.value / 26f * 0.7f).coerceIn(0.34f, 0.9f).dp
    Box {
        Text(
            text, fontSize = size, fontFamily = T.calli,
            color = Color(0xFF1A0601).copy(alpha = eng * alpha), lineHeight = lineHeight,
            modifier = Modifier.offset(y = -sh)
        )
        Text(
            text, fontSize = size, fontFamily = T.calli,
            color = Color(0xFFFFFCF6).copy(alpha = eng2 * alpha), lineHeight = lineHeight,
            modifier = Modifier.offset(y = sh)
        )
        Text(
            text, fontSize = size, fontFamily = T.calli,
            color = color.copy(alpha = alpha), lineHeight = lineHeight
        )
    }
}

@Composable
private fun Brick(
    modifier: Modifier, month: Int, days: Int, word: String,
    picked: Boolean, isCurrent: Boolean, slotOn: Boolean, onClick: () -> Unit
) {
    val tier = when {
        days == 0 -> 0; days <= 3 -> 1; days <= 6 -> 2; days <= 9 -> 3
        days <= 13 -> 4; days <= 18 -> 5; days <= 24 -> 6; else -> 7
    }
    val face = listOf(
        // 没写的月份不是一块浅色的砖，是墙上空着的槽：砖还没嵌进去，墙和位子都还在。
        // 之前给它浅米面 + 亮压痕，读成了「凸起的白字」，11 块连成一片格子板
        Color(0xFFE7DBC0), Color(0xFFD46E4E), Color(0xFFBC5236), Color(0xFFA03B27),
        Color(0xFF7E2A1C), Color(0xFF5C1C12), Color(0xFF3C100A), Color(0xFF1E0402)
    )[tier]
    val ink = when {
        // 素砖上的字不是「另一种颜色」，是砖自身凹下去的那块阴。用砖色的加深版，
        // 不用独立的暖黄褐，否则读成「写上去的字」而不是「刻进去的痕」。
        // 槽里的字要比槽暗，比槽亮就成了浮雕
        tier == 0 -> Color(0xFFA1926F)
        tier <= 4 -> Color(0xFFFBF4E6)
        else -> Color(0xFFF0E3CB)
    }
    // 磨砂强度：砖比纸重，颜色越深颗粒越密；槽不是烧出来的砖，只有石头的粉
    val grain = listOf(.10f, .34f, .36f, .38f, .42f, .46f, .46f, .46f)[tier]
    // 压痕强度：暗上沿压得实、亮下沿补得轻，深砖压得更重，否则读不出凹刻
    val eng = listOf(.62f, .52f, .58f, .62f, .66f, .70f, .70f, .70f)[tier]
    // 槽里几乎不给亮下沿：一给亮，字就从「凿进去」翻成「鼓出来」
    val eng2 = listOf(.02f, .30f, .32f, .34f, .36f, .38f, .38f, .38f)[tier]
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
    // 槽：砖翻到侧面时露出来的那道凹坑，只在进场那一下亮着，墙砌完就隐掉
    Box(
        modifier.height(66.dp).clip(RoundedCornerShape(1.dp))
            .background(if (slotOn) Color(0xFFDCCDAE) else Color.Transparent)
    ) {
        Box(
            Modifier.fillMaxSize()
                // 不投 elevation 阴影：Compose 的 1.5dp 阴影会在砖顶留一道白键光，
                // 砖看着像浮起来的卡片。砖落墙的影改由 brickFace 底部内沉来给。
                .shadow(if (picked) 9.dp else 0.dp, RoundedCornerShape(1.dp))
                .clip(RoundedCornerShape(1.dp))
                .then(
                    // 空月什么都不画。整整一块填色，无论多浅都是一张格子板，十二块连起来
                    // 比砖还重；连一道上沿都不要，一画就成十二根断开的横线。
                    // 空只以一个极淡的刻字存在，位子靠对齐读出来
                    if (tier == 0) Modifier else Modifier.brickFace(face, grain)
                )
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
                Engraved(frontChar, 26.sp, ink, eng, eng2, alpha = if (tier == 0) 0.40f else 0.55f)
            } else {
                Column(
                    Modifier.graphicsLayer { rotationY = 180f },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (word == "·") {
                        Engraved(monthNames[month - 1], 23.sp, ink, eng, eng2, alpha = if (tier == 0) 0.38f else 0.5f)
                    } else {
                        Engraved(word, 35.sp, ink, eng, eng2, lineHeight = 38.sp)
                        Spacer(Modifier.height(4.dp))
                        Engraved(
                            "${monthNames[month - 1]}·${days}天", 9.sp, ink, eng, eng2,
                            alpha = 0.72f
                        )
                    }
                }
            }
        }
    }
}
