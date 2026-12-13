package com.ren.baiju

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 朱印的歪斜档：真的钤印没有正正当当的，一格歪一分，
 * 八档轮着用，同一格按日序固定，不会刷新就变。
 */
private val TILTS = listOf(-0.9f, 0.6f, -0.35f, 1.0f, -0.65f, 0.25f, 0.8f, -1.15f)

/** 印面上盖的日数，用汉字：一 二 …… 三十一。跟日历一样，一格一个字或两个字。
 *  二十以后照常写「二十」「二十五」，不改成「廿」—— 老写法认的人少，
 *  印面上三个字横着放不下，就竖着排，真印本来也是竖的。 */
private fun dayHan(n: Int): String = when {
    n in 1..10 -> "一二三四五六七八九十"[n - 1].toString()
    n in 11..19 -> "十" + "一二三四五六七八九"[n - 11]
    n == 20 -> "二十"
    n in 21..29 -> "二十" + "一二三四五六七八九"[n - 21]
    n == 30 -> "三十"
    else -> "三十一"
}

/** 月印上盖的字：十二个月的旧称，一月就是「正」。 */
private val MONTH_CH = listOf("正", "二", "三", "四", "五", "六", "七", "八", "九", "十", "冬", "腊")

/**
 * 一枚月印。写得少的那月印是虚的 —— 框断、墨薄、透纸、内底缩一圈；
 * 写得多就压得实。虚实不靠换颜色，靠同一块印石按得轻重，这才是印。
 */
@Composable
private fun MonthSeal(month: Int, days: Int, count: Int, seed: Int,
                      onClick: () -> Unit, mod: Modifier = Modifier) {
    val weak = when {
        days <= 0 -> 1f
        days <= 9 -> .72f
        days <= 20 -> .34f
        else -> 0f
    }
    Column(mod.clickable { onClick() }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            if (days <= 0) {
                // 空月：只留四角短线。这是个印位，等人来盖
                Box(Modifier.fillMaxSize().drawBehind {
                    val l = size.width * .17f
                    val c = Color(0x33A08A63)
                    val sw = 1.3.dp.toPx()
                    val w = size.width
                    val h = size.height
                    drawLine(c, Offset(0f, 0f), Offset(l, 0f), sw)
                    drawLine(c, Offset(0f, 0f), Offset(0f, l), sw)
                    drawLine(c, Offset(w - l, 0f), Offset(w, 0f), sw)
                    drawLine(c, Offset(w, 0f), Offset(w, l), sw)
                    drawLine(c, Offset(0f, h - l), Offset(0f, h), sw)
                    drawLine(c, Offset(0f, h), Offset(l, h), sw)
                    drawLine(c, Offset(w - l, h), Offset(w, h), sw)
                    drawLine(c, Offset(w, h - l), Offset(w, h), sw)
                })
            } else {
                Box(Modifier.fillMaxSize().sealCell(seed, TILTS[month % TILTS.size], weak = weak),
                    contentAlignment = Alignment.Center) {
                    Text(
                        MONTH_CH[month - 1],
                        // 印面字要够大才立得住，但四周留一线透气
                        fontSize = 30.sp,
                        fontFamily = T.calli,
                        // 盖虚时字也跟着淡，但要比印面亮一丝，不然糊进红里
                        color = Color(0xFFFBF3E4).copy(alpha = 1f - .22f * weak)
                    )
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            "${month}月",
            fontSize = 12.sp,
            fontFamily = T.serif,
            color = if (days > 0) T.ink else T.sub.copy(alpha = .75f)
        )
        // 空月也占这一行，十二枚才排成整齐的阵，不会参差
        Text(
            if (days > 0) "$days 天 · $count 篇" else " ",
            fontSize = 10.sp,
            color = T.sub
        )
    }
}

/**
 * 十二枚月印的总览。全年不是 365 个格，是十二枚印 ——
 * 印本来就是一枚一枚盖的，不是把小方块拼成大块。
 * 写得少的那月盖得虚，写得多的压得实。
 */
@Composable
private fun MonthSealGrid(year: Int, entries: List<DiaryEntry>, onOpen: (Int) -> Unit) {
    val thisYear = entries.filter { it.dateKey.startsWith("$year-") }
    // 一天写两篇，只能算一天写过 —— 所以按 dateKey 去重
    val daysByMonth = thisYear.groupBy { it.dateKey.substring(5, 7) }
        .mapValues { (_, v) -> v.map { it.dateKey }.toSet() }
    val cntByMonth = thisYear.groupBy { it.dateKey.substring(5, 7) }
        .mapValues { (_, v) -> v.size }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        (0 until 3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                (0 until 4).forEach { col ->
                    val month = row * 4 + col + 1
                    val mk = "%02d".format(month)
                    MonthSeal(
                        month = month,
                        days = daysByMonth[mk]?.size ?: 0,
                        count = cntByMonth[mk] ?: 0,
                        seed = year * 100 + month,
                        onClick = { onOpen(month) },
                        mod = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * 某个月的三十格。月印点开之后原位换成这个，收起时再换回十二枚。
 */
@Composable
private fun MonthGrid(year: Int, month: Int, written: Set<String>) {
    val days = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.YEAR, year)
        set(java.util.Calendar.MONTH, month - 1)
        set(java.util.Calendar.DAY_OF_MONTH, 1)
    }.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
    val now = java.util.Calendar.getInstance()
    val todayKey = "%04d-%02d-%02d".format(
        now.get(java.util.Calendar.YEAR),
        now.get(java.util.Calendar.MONTH) + 1,
        now.get(java.util.Calendar.DAY_OF_MONTH))
    val cols = 7
    // 缝要明显比印里面那道白缝宽，不然十三道红挤在一起，分不清哪枚是哪枚
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        (0 until (days + cols - 1) / cols).forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (0 until cols).forEach { c ->
                    val day = r * cols + c
                    if (day < days) {
                        val key = "%04d-%02d-%02d".format(year, month, day + 1)
                        // 印泥的歪斜：八档，按日序轮，同一格常年不变
                        val tilt = TILTS[day % TILTS.size]
                        Box(Modifier.weight(1f).aspectRatio(1f)) {
                            if (key in written) {
                                Box(Modifier.fillMaxSize().sealCell(seed = key.hashCode(), tiltDeg = tilt),
                                    contentAlignment = Alignment.Center) {
                                    val s = dayHan(day + 1)
                                    if (s.length >= 3) {
                                        // 三个字横着塞不进印面，改成竖排一个字一行 —— 真印本来也是竖着的
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            s.forEach {
                                                Text(
                                                    it.toString(),
                                                    // 竖排三字，字号比横排小一号才不顶边
                                                    fontSize = 11.sp,
                                                    lineHeight = 11.sp,
                                                    fontFamily = T.calli,
                                                    color = Color(0xFFFBF3E4).copy(alpha = .90f)
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            s,
                                            fontSize = if (s.length == 1) 19.sp else 11.sp,
                                            lineHeight = 26.sp,
                                            fontFamily = T.calli,
                                            color = Color(0xFFFBF3E4).copy(alpha = .90f)
                                        )
                                    }
                                }
                            } else {
                                // 没写：留一个空印位 —— 不是线框，是一块极淡的实心。
                                // 有印是红块，没印是淡块，形状一样，只是没沾墨。
                                // 画成线框就成了表格，一格一格的括号拼起来比印还抢眼
                                // 夜里这层也得压下去，不然黑底上一片浅灰方块，像开了个表格
                                Box(Modifier.fillMaxSize().background(
                                    if (Toggles.dark) Color(0x0AFFF3DD) else Color(0x0EA08A63),
                                    RoundedCornerShape(2.dp)))
                            }
                            if (key == todayKey) {
                                // 今天那一格单独圈一道金线，别的格没有
                                Box(Modifier.fillMaxSize().border(
                                    if (Toggles.dark) 1.1.dp else 1.5.dp,
                                    if (Toggles.dark) Color(0xFF8A6626) else Color(0xFFD9A441),
                                    RoundedCornerShape(1.5.dp)))
                            }
                        }
                    } else Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 年底那枚大印。三百六十五天一天没断，才盖得出来 —— 一整年的字收进这一方。
 * 印面刻「白驹」二字，竖排，白文。
 */
@Composable
private fun YearSeal(year: Int, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .sealCell(seed = year * 31 + 7, tiltDeg = .4f, weak = 0f),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.offset(y = (-6).dp)) {
                listOf("白", "驹").forEach {
                    Text(
                        it,
                        fontSize = 72.sp,
                        lineHeight = 74.sp,
                        fontFamily = T.calli,
                        color = Color(0xFFFBF3E4).copy(alpha = .93f)
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("$year 年 · 三百六十五天，一天没断", fontSize = 12.5.sp, fontFamily = T.serif, color = T.ink2)
        Text("点这方印，看十二枚月印", fontSize = 10.sp, color = T.sub.copy(alpha = .8f))
    }
}

@Composable
fun MinePage() {
    val ctx = LocalContext.current
    val repo = remember { Store.get(ctx) }
    var version by remember { mutableIntStateOf(0) }
    // 之前是 remember(version){ repo.entryCount() }，但 version 从来不 ++，
    // 所以写成第一次的值后永远不重算，切页回来数字就不变。
    // 改成 LaunchedEffect 驱动：进页面读一次真实值，countUpNumber 再从 0 滚到它。
    var count by remember { mutableIntStateOf(0) }
    var charCount by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(version) {
        count = repo.entryCount()
        charCount = repo.char(repo.todayKey())?.ch
    }
    val shownCount = countUpNumber(count, start = true)
    var showSettings by remember { mutableStateOf(false) }

    val letters = remember(version) { repo.letters() }
    val burns = remember(version) { repo.burns() }
    val entries = remember(version) { repo.entries(2000) }
    val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
    // 字墙的分子是「这一年写过几天」，不是「有几天定了每日一字」
    // —— 之前写成后者，写满一个月也只显示三天
    val charDays = remember(version) {
        entries.map { it.dateKey }.distinct().count { it.startsWith("$year-") }
    }
    // 十二小段刻度：这一个月写过没有
    val monthDays = remember(version) {
        (1..12).map { m ->
            entries.count { it.dateKey.startsWith("$year-") && it.dateKey.substring(5, 7).toInt() == m }
        }
    }
    val streak = remember(version) {
        val days = entries.map { it.dateKey }.distinct().sorted()
        var cur = 0
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        var expect = fmt.format(java.util.Date())
        val daySet = days.toSet()
        while (expect in daySet) {
            cur++
            val d = fmt.parse(expect)!!.time - 86400000L
            expect = fmt.format(java.util.Date(d))
        }
        cur
    }

    Box(Modifier.fillMaxSize()) {
    DiaryScreen {
        PageHead("白驹 · 我的", "写下来的，都还算数。", index = 0) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(T.surface)
                    .border(1.dp, T.hair, RoundedCornerShape(12.dp))
                    .clickable(interactionSource = null, indication = null) { showSettings = !showSettings },
                contentAlignment = Alignment.Center
            ) {
                GearIcon(if (showSettings) T.brand else T.sub)
            }
        }

        // 原型 05 hero 墨卡
        Column(
            Modifier.fallingIn(1).fillMaxWidth()
                .inkCard()
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$shownCount", fontSize = 52.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                    color = T.onDeep, lineHeight = 54.sp)
                Spacer(Modifier.width(6.dp))
                Text("篇", fontSize = 14.sp, color = T.onDeep2, modifier = Modifier.padding(bottom = 8.dp))
                Spacer(Modifier.weight(1f))
                Text("白 驹", fontSize = 15.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                    color = T.onDeep.copy(0.85f), letterSpacing = 4.sp,
                    modifier = Modifier.padding(bottom = 8.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (streak > 0) "写到今天 · 连续 $streak 天没断过" else "写到今天 · 今天还没写",
                fontSize = 12.5.sp, color = T.onDeep2
            )
            Spacer(Modifier.height(14.dp))
            // 十二小段刻度：一年十二格，写了就点亮。比「x/365」多一件事 ——
            // 一眼看出哪几个月空着，不用在脑子里做除法。
            // 不做成通栏的等分长条：那会读成一条虚线。十二个小短柱，右对齐，才像刻度
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("这一年的字", fontSize = 11.sp, color = T.onDeep3)
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(12) { i ->
                        val on = monthDays[i] > 0
                        Box(
                            Modifier.size(width = 4.dp, height = 9.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(T.onDeep.copy(if (on) 0.72f else 0.16f))
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        var wallYear by rememberSaveable { mutableStateOf(false) }
        // 全年视图里点开的那一枚月印。0 = 还是十二枚总览
        var openMonth by rememberSaveable { mutableIntStateOf(0) }
        // 年印盖上之后，点一下可以翻回十二枚月印看
        var showMonthSeals by rememberSaveable { mutableStateOf(false) }
        val written = entries.map { it.dateKey }.toSet()
        val calNow = java.util.Calendar.getInstance()
        val yearNow = calNow.get(java.util.Calendar.YEAR)
        val monthNow = calNow.get(java.util.Calendar.MONTH) + 1
        // 一年写满：这一年的每一天都有字，才配盖那枚年印
        val yearSealed = remember(version) {
            val daysInYear = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.YEAR, year)
                set(java.util.Calendar.DAY_OF_YEAR, 1)
            }.getActualMaximum(java.util.Calendar.DAY_OF_YEAR)
            entries.map { it.dateKey }.distinct().count { it.startsWith("$year-") } >= daysInYear
        }
        if (Toggles.inkTrace) {
            InkTrace(repo, version, yearNow, index = 1, onVersion = { version++ })
            Spacer(Modifier.height(14.dp))
        }

        // 字墙：默认当月，点右上角切全年
        Column(Modifier.fillMaxWidth().xuanPaper().padding(18.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    when {
                        openMonth > 0 -> "${MONTH_CH[openMonth - 1]}月 · 日印"
                        wallYear -> "月印"
                        else -> "日印"
                    },
                    fontSize = 17.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold, color = T.ink)
                Spacer(Modifier.weight(1f))
                Box(Modifier.clip(RoundedCornerShape(999.dp))
                    .background(if (wallYear) T.brand else T.tint)
                    .clickable {
                        if (openMonth > 0) openMonth = 0 else wallYear = !wallYear
                    }
                    .padding(horizontal = 12.dp, vertical = 5.dp)) {
                    Text(
                        when {
                            openMonth > 0 -> "返回全年"
                            wallYear -> "$charDays / 365"
                            else -> "看全年"
                        },
                        fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        color = if (wallYear) Color.White else T.brand)
                }
            }
            Spacer(Modifier.height(14.dp))
            if (wallYear) {
                Crossfade(targetState = openMonth, animationSpec = tween(220), label = "monthSeal",
                    modifier = Modifier.animateContentSize()) { m ->
                    when {
                        m == 0 && yearSealed && !showMonthSeals -> YearSeal(yearNow, onClick = { showMonthSeals = true })
                        m == 0 -> MonthSealGrid(yearNow, entries, onOpen = {
                            if (yearSealed) showMonthSeals = true
                            openMonth = it
                        })
                        else -> MonthGrid(yearNow, m, written)
                    }
                }
            } else {
                MonthGrid(yearNow, monthNow, written)
            }
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                listOf("$streak" to "连续天数", "$count" to "累计日记", "${letters.size}" to "时光信件").forEach { (v, l) ->
                    Column(Modifier.weight(1f)) {
                        Text(v, fontSize = 30.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                            color = T.ink, lineHeight = 34.sp)
                        Text(l, fontSize = 11.sp, color = T.sub)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("烦恼 ${burns.size} 件 · 记忆盲盒 ${entries.size} 篇可抽 · 信件 ${letters.count { it.unlockAt <= System.currentTimeMillis() }} 封可读",
                fontSize = Type.tiny, color = T.sub)
        }
        Spacer(Modifier.height(14.dp))

        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("想调设置、看更新日志，点右上角的齿轮", fontSize = Type.tiny, color = T.sub)
        }
        Spacer(Modifier.height(40.dp))
    }

    if (showSettings) {
        SettingsOverlay(
            repo = repo,
            version = version,
            onVersion = { version++ },
            onClose = { showSettings = false }
        )
    }
    }
}

@Composable
private fun YearStatMine(modifier: Modifier, value: String, label: String) {
    Column(modifier.height(98.dp).paperCard().padding(16.dp)) {
        Text(value, fontSize = 24.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
            color = T.ink, lineHeight = 28.sp, maxLines = 1)
        Spacer(Modifier.height(5.dp))
        Text(label, fontSize = 11.5.sp, color = T.sub, lineHeight = 16.sp)
    }
}

@Composable
private fun SettingsOverlay(repo: Repo, version: Int, onVersion: () -> Unit, onClose: () -> Unit) {
    var poolOpen by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize().background(Color(0x66000000)).clickable(
        interactionSource = null, indication = null) { onClose() })
    Column(
        Modifier.fillMaxWidth().fillMaxHeight(0.88f)
            .align(Alignment.BottomCenter)
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(T.bg).paperTexture()
            .clickable(interactionSource = null, indication = null) {}
            .padding(horizontal = 22.dp)
            .padding(top = 18.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(Modifier.fallingIn(0).fillMaxWidth().padding(bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("设置与日志", fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink)
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(T.surface)
                .border(1.dp, T.hair, RoundedCornerShape(10.dp))
                .clickable(interactionSource = null, indication = null) { onClose() },
                contentAlignment = Alignment.Center) {
                Text("×", fontSize = 20.sp, color = T.sub)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TogglesCard(onOpenPool = { poolOpen = true })
            SyncCard(repo = repo, onVersion = onVersion)
            Column(Modifier.fallingIn(2).fillMaxWidth().paperCard()
                .border(1.dp, T.hair, RoundedCornerShape(T.rCard)).padding(horizontal = 18.dp, vertical = 6.dp)) {
                var demoN by remember { mutableStateOf(repo.demoCount()) }
                var demoMsg by remember { mutableStateOf("") }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("示例数据", fontSize = Type.tiny, color = T.sub)
                    Spacer(Modifier.weight(1f))
                    Text(if (demoN > 0) "现在有 $demoN 条" else "已经没有示例了", fontSize = Type.tiny, color = T.sub.copy(0.85f))
                }
                SettingRow("重新载入示例") {
                    repo.seedDemoIfEmpty(force = true)
                    demoN = repo.demoCount(); demoMsg = ""
                    onVersion(); onClose()
                }
                Divider()
                SettingRow(if (demoMsg.isEmpty()) "清除示例数据" else demoMsg) {
                    val n = repo.clearDemo()
                    demoN = repo.demoCount()
                    demoMsg = if (n > 0) "清掉了 $n 条示例" else "本来就没有示例"
                    onVersion()
                }
                Divider()
                var confirm by remember { mutableStateOf(false) }
                SettingRow(if (confirm) "再点一次确认清空" else "清空全部数据", danger = true) {
                    if (confirm) { repo.clearAll(); onVersion(); onClose() } else confirm = true
                }
            }
            Column(Modifier.fallingIn(3).fillMaxWidth().paperCard()
                .border(1.dp, T.hair, RoundedCornerShape(T.rCard)).padding(18.dp)) {
                Text("关于", fontSize = Type.bodyS, fontWeight = FontWeight.Bold, color = T.ink)
                Spacer(Modifier.height(8.dp))
                Text("白驹 $CURRENT_VERSION", fontSize = Type.bodyS, color = T.ink2)
                Spacer(Modifier.height(4.dp))
                Text("白驹过隙，写下来就留住了。数据只存本机，不上传、不外传。", fontSize = Type.sub, color = T.sub, lineHeight = 20.sp)
            }
            Column(Modifier.fallingIn(4).fillMaxWidth().paperCard()
                .border(1.dp, T.hair, RoundedCornerShape(T.rCard)).padding(18.dp)) {
                Text("更新日志", fontSize = Type.bodyS, fontWeight = FontWeight.Bold, color = T.ink)
                // 默认只摊开最新这一版。以前从 v1.8.3.0 一直铺到 v1.7.x，
                // 设置页要多滚七八屏，日志把设置本身挤没了
                var logOpen by remember { mutableStateOf(false) }
                val older = RELEASES.drop(1)
                val arrow by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (logOpen) 180f else 0f,
                    animationSpec = tween(250),
                    label = "logArrow"
                )
                ReleaseBlock(RELEASES.first(), first = true)
                if (older.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp)
                            .clickable(interactionSource = null, indication = null) { logOpen = !logOpen }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (logOpen) "收起旧版本" else "还有 ${older.size} 个旧版本",
                            fontSize = Type.tiny, color = T.brand, fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "⌄", fontSize = 13.sp, color = T.brand,
                            modifier = Modifier.graphicsLayer { rotationZ = arrow }
                        )
                    }
                    AnimatedVisibility(logOpen) {
                        Column(Modifier.animateContentSize(tween(250))) {
                            older.forEach { rel ->
                                Divider()
                                Spacer(Modifier.height(14.dp))
                                ReleaseBlock(rel, first = false)
                            }
                        }
                    }
                }
            }
        }
        // 底部给导航胶囊留出位置：日志最后一行「还有 N 个旧版本」不能被它压住
        Spacer(Modifier.height(112.dp))
    }
    }

    if (poolOpen) CharPoolSheet(onClose = { poolOpen = false })
}

/** 更新日志里的一版：版本号 + 日期 + 逐条 */
@Composable
private fun ReleaseBlock(rel: Release, first: Boolean) {
    if (first) Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(rel.version, fontSize = Type.tiny, fontWeight = FontWeight.Bold, color = T.brand)
        Spacer(Modifier.width(8.dp))
        Text(rel.date, fontSize = Type.tiny, color = T.sub.copy(0.7f))
    }
    Spacer(Modifier.height(6.dp))
    rel.points.forEach { pt ->
        Row(Modifier.padding(bottom = 3.dp)) {
            Text("·", fontSize = Type.sub, color = T.hair, modifier = Modifier.padding(end = 6.dp))
            Text(pt, fontSize = Type.sub, color = T.sub, lineHeight = 19.sp)
        }
    }
}

/** 设置最上面那张：所有会影响行为的开关，一组一行 */
@Composable
private fun TogglesCard(onOpenPool: () -> Unit) {
    val ctx = LocalContext.current
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    val night = (cfg.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
        android.content.res.Configuration.UI_MODE_NIGHT_YES
    val poolN = CharPool.list(ctx).size

    Column(
        Modifier.fallingIn(1).fillMaxWidth().paperCard()
            .border(1.dp, T.hair, RoundedCornerShape(T.rCard))
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("功能开关", fontSize = Type.bodyS, fontWeight = FontWeight.Bold, color = T.ink)
            Spacer(Modifier.weight(1f))
            Text("拨了就生效", fontSize = Type.tiny, color = T.sub.copy(0.65f))
        }

        ToggleGroup("写作")
        ToggleRow("今日一字", "写日记页顶上那张墨卡", Toggles.oneChar) { Toggles.oneChar = it }
        ToggleRow("正文自动保存", "停手一秒多自己存；关掉就得自己点存档", Toggles.autoSave) { Toggles.autoSave = it }
        ToggleRow("随机字池", "关掉后「随一个」不给字，只能自己写", Toggles.charPool) { Toggles.charPool = it }
        SettingRow("字池 · $poolN 个字") { onOpenPool() }
        ToggleRow("一天一篇", "过点把当天写的几段并成一则；关掉就一天多篇各存各的", Toggles.oneADay) {
            Toggles.oneADay = it
        }

        // 一天从几点算起：这是「零点还在写，算昨天」的那条线。默认零点，最大 5 点
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("一天从几点算起", fontSize = Type.bodyS, color = T.ink2)
                Spacer(Modifier.height(3.dp))
                Text("过了这条线才算新的一天", fontSize = 10.5.sp, color = T.sub.copy(0.72f))
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            (0..5).forEach { i ->
                val on = Toggles.dayStart == i
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .background(if (on) T.brand else T.surface)
                        .border(1.dp, if (on) T.brand else T.hair, RoundedCornerShape(8.dp))
                        .clickable(interactionSource = null, indication = null) {
                            Toggles.dayStart = i
                            // 改完当场对表：页面上的「今天」和日印跟着挪
                            Day.refresh()
                        }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (i == 0) "零点" else "$i 点",
                        fontSize = 10.5.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        color = if (on) Color.White else T.ink2,
                        maxLines = 1
                    )
                }
            }
        }

        ToggleGroup("外观")
        ToggleRow("黑夜模式", "暖墨底、米白字，晚上不刺眼", Toggles.dark) {
            Toggles.dark = it
            // 手动拨过就断开跟随，免得系统一变又把它拨回去
            if (it) Toggles.followSystem = false
        }
        ToggleRow("跟随系统", "系统进深色就自动切黑夜", Toggles.followSystem) {
            Toggles.followSystem = it
            if (it) Toggles.dark = night
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("正文字号", fontSize = Type.bodyS, color = T.ink2)
                Spacer(Modifier.height(4.dp))
                Text("只管日记正文，标题不动", fontSize = 10.5.sp, color = T.sub.copy(0.72f))
            }
            listOf("小", "中", "大").forEachIndexed { i, label ->
                val on = Toggles.bodySize == i
                Box(
                    Modifier.padding(start = 6.dp).clip(RoundedCornerShape(8.dp))
                        .background(if (on) T.brand else T.surface)
                        .border(1.dp, if (on) T.brand else T.hair, RoundedCornerShape(8.dp))
                        .clickable(interactionSource = null, indication = null) { Toggles.bodySize = i }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Text(label, fontSize = Type.sub, fontWeight = FontWeight.Medium,
                        color = if (on) Color.White else T.ink2)
                }
            }
        }

        ToggleGroup("浏览")
        ToggleRow("往回翻自动折叠", "写日记页底部先收成一行，点了再展开", Toggles.foldHistory) { Toggles.foldHistory = it }
        ToggleRow("焚化炉", "回望页里烧掉日记那一节", Toggles.burn) { Toggles.burn = it }
        ToggleRow("墨痕", "「我的」页上那面一天一个字的墙", Toggles.inkTrace) { Toggles.inkTrace = it }
        ToggleRow("墨痕可编辑", "墨痕卡右上角给一个「编辑」，能把不想要的字抹掉", Toggles.inkEdit) {
            Toggles.inkEdit = it
        }

        ToggleGroup("手感")
        ToggleRow("触感反馈", "落字、盖章时轻震一下", Toggles.haptic) { Toggles.haptic = it }
        ToggleRow("动效", "关掉后不落下、不翻砖、不呼吸", Toggles.motion) { Toggles.motion = it }
    }
}

@Composable
private fun ToggleGroup(title: String) {
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = Type.tiny, color = T.brand, letterSpacing = 2.sp)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f).height(1.dp).background(T.hair.copy(0.7f)))
    }
}

@Composable
private fun ToggleRow(label: String, hint: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null
        ) { onChange(!on) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, fontSize = Type.bodyS, color = T.ink2)
            Spacer(Modifier.height(3.dp))
            Text(hint, fontSize = 10.5.sp, color = T.sub.copy(0.72f), lineHeight = 15.sp)
        }
        Spacer(Modifier.width(10.dp))
        MiniSwitch(on, onChange)
    }
}

@Composable
private fun SyncCard(repo: Repo, onVersion: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf(Sync.getHost(ctx)) }
    var token by remember { mutableStateOf(Sync.getToken(ctx)) }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    Column(Modifier.fallingIn(1).fillMaxWidth().clip(RoundedCornerShape(T.rCard))
        .background(T.surface).border(1.dp, T.hair, RoundedCornerShape(T.rCard)).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("局域网同步", fontSize = Type.bodyS, fontWeight = FontWeight.Bold, color = T.ink)
            Spacer(Modifier.weight(1f))
            Box(Modifier.clip(RoundedCornerShape(T.rChip)).background(T.soft).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text("连电脑", fontSize = Type.tiny, color = T.brandTx)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("电脑地址（同一 WiFi）", fontSize = Type.tiny, color = T.sub)
        Spacer(Modifier.height(4.dp))
        BasicTextField(
            value = host,
            onValueChange = { host = it },
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(T.surface2).padding(horizontal = 12.dp, vertical = 10.dp),
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = Type.bodyS, color = T.ink),
            decorationBox = { inner -> if (host.isEmpty()) Text("例：192.168.1.100", fontSize = Type.bodyS, color = T.sub.copy(0.5f)); inner() }
        )
        Spacer(Modifier.height(6.dp))
        Text("热点 IP 每次会变，先点下面的「自动找电脑」，不用手填", fontSize = Type.tiny, color = T.brandTx)
        Spacer(Modifier.height(12.dp))
        Text("同步口令（和电脑端设的一致）", fontSize = Type.tiny, color = T.sub)
        Spacer(Modifier.height(4.dp))
        BasicTextField(
            value = token,
            onValueChange = { token = it; Sync.setToken(ctx, it) },
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(T.surface2).padding(horizontal = 12.dp, vertical = 10.dp),
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = Type.bodyS, color = T.ink),
            decorationBox = { inner -> if (token.isEmpty()) Text("填电脑端设的口令", fontSize = Type.bodyS, color = T.sub.copy(0.5f)); inner() }
        )
        Spacer(Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).clip(RoundedCornerShape(T.rChip)).background(T.brandTx)
                    .clickable(interactionSource = null, indication = null) {
                        if (busy) return@clickable
                        busy = true; status = "正在找电脑…"
                        scope.launch {
                            val r = Sync.discover(ctx)
                            status = when (r) { is Sync.Result.Ok -> r.msg; is Sync.Result.Fail -> r.msg }
                            if (r is Sync.Result.Ok) host = Sync.getHost(ctx)
                            busy = false
                        }
                    }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) { Text("自动找电脑", fontSize = Type.sub, color = Color.White) }
                Box(Modifier.weight(1f).clip(RoundedCornerShape(T.rChip)).background(T.surface2)
                    .clickable(interactionSource = null, indication = null) {
                        Sync.setHost(ctx, host); Sync.setToken(ctx, token)
                        busy = true; status = "测试中…"
                        scope.launch { val r = Sync.ping(ctx); status = when (r) { is Sync.Result.Ok -> r.msg; is Sync.Result.Fail -> r.msg }; busy = false }
                    }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) { Text("测试连接", fontSize = Type.sub, color = T.ink2) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f).clip(RoundedCornerShape(T.rChip)).background(T.brand)
                    .clickable(interactionSource = null, indication = null) {
                        if (busy) return@clickable
                        Sync.setHost(ctx, host); Sync.setToken(ctx, token)
                        busy = true; status = "上传中…"
                        scope.launch { val r = Sync.upload(ctx, repo); status = when (r) { is Sync.Result.Ok -> r.msg; is Sync.Result.Fail -> r.msg }; busy = false }
                    }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) { Text("上传到电脑", fontSize = Type.sub, color = Color.White) }
                Box(Modifier.weight(1f).clip(RoundedCornerShape(T.rChip)).background(T.brandTx)
                    .clickable(interactionSource = null, indication = null) {
                        if (busy) return@clickable
                        Sync.setHost(ctx, host); Sync.setToken(ctx, token)
                        busy = true; status = "下载中…"
                        scope.launch { val r = Sync.download(ctx, repo); status = when (r) { is Sync.Result.Ok -> r.msg; is Sync.Result.Fail -> r.msg }; busy = false; onVersion() }
                    }.padding(vertical = 10.dp), contentAlignment = Alignment.Center) { Text("从电脑拉取", fontSize = Type.sub, color = Color.White) }
            }
        }
        if (status.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text(status, fontSize = Type.sub, color = T.brandTx, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text("同一篇两边都改过，按修改时间新的那份为准。口令自己设，别用默认的。",
            fontSize = Type.tiny, color = T.sub.copy(0.7f), lineHeight = 18.sp)
    }
}

@Composable
private fun BigStat(modifier: Modifier, label: String, value: String, unit: String) {
    val t = T
    Column(
        modifier.clip(RoundedCornerShape(t.rCard)).background(t.surface)
            .border(1.dp, t.hair, RoundedCornerShape(t.rCard)).padding(18.dp)
    ) {
        Text(label, fontSize = Type.tiny, color = t.sub)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            // 数字和单个字统一字号，视觉一致
            Text(value, fontSize = 42.sp, fontWeight = FontWeight.Bold, fontFamily = t.serif,
                color = t.brand, lineHeight = 42.sp)
            Spacer(Modifier.width(4.dp))
            Text(unit, fontSize = Type.sub, color = t.sub, modifier = Modifier.padding(bottom = 6.dp))
        }
    }
}

/**
 * 墨痕：这一年每天真正选定的那个字，按日子一路铺下来。
 * 不是签到格 —— 格是「你来了没有」，这里是「你留下了哪个字」。
 * 字少的月份字大，攒到一年就缩成一整面墙：远看是纹，近看是字。
 */
@Composable
private fun InkTrace(repo: Repo, version: Int, year: Int, index: Int = 0, onVersion: () -> Unit = {}) {
    // 留着 date_key：编辑态点中一个字，得知道抹哪一天的那一痕
    val marks = remember(version) {
        repo.charMap().filterKeys { it.startsWith("$year-") }.toSortedMap().toList()
    }
    val n = marks.size
    // 编辑态故意不跟 version 重建：抹掉一痕会 version++，
    // 跟着重建的话刚擦完就自动退出编辑态，连擦第二痕都得重按一次「编辑」
    var editing by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<String, String>?>(null) }
    // 字越多，列越密、字越小，卡片高度始终压在一屏内，换来的是「墙」的面积
    val cols = when {
        n <= 4 -> n.coerceAtLeast(1)
        n <= 8 -> 8
        n <= 32 -> 8
        n <= 96 -> 12
        else -> 16
    }
    val sz = when {
        n <= 4 -> 36f
        n <= 8 -> 32f
        n <= 32 -> 26f
        n <= 60 -> 20f
        n <= 140 -> 15f
        else -> 11f
    }
    Box(Modifier.fallingIn(index).fillMaxWidth()) {
        Column(
            // 用回墨卡：字是墨落在深色底上的，和纸面上的墨卡同一套。
            // 和 hero 区分靠内边距与字号，不靠换材质 —— 一页两张深卡，读起来是连贯的，不是叠了两层
            Modifier.fillMaxWidth().inkCard().padding(20.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("墨痕", fontSize = 17.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                    color = T.onDeep, letterSpacing = 1.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 编辑入口只在「有字可擦」且设置里开着的时候给，空墙上不给一个点了没用的按钮
                    if (Toggles.inkEdit && n > 0) {
                        Text(
                            if (editing) "完成" else "编辑",
                            Modifier.clickable(interactionSource = null, indication = null) {
                                editing = !editing
                                pending = null
                            },
                            fontSize = Type.tiny,
                            fontWeight = if (editing) FontWeight.Bold else FontWeight.Normal,
                            color = if (editing) T.onDeep else T.onDeep3.copy(0.92f)
                        )
                        Spacer(Modifier.width(14.dp))
                    }
                    Text("$n 字", fontSize = Type.tiny, color = T.onDeep3)
                }
            }
            Spacer(Modifier.height(16.dp))
            if (n == 0) {
                Text("今天还没落字。写下一句，这里就有第一痕。",
                    fontSize = Type.tiny, color = T.onDeep3)
            } else {
                Column(
                    // 字少的时候别让它们摊满整张纸：三痕字拉成三等分，看着像三个孤零零的标记，不像一墙
                    modifier = if (n <= 4) Modifier.fillMaxWidth(0.7f).align(Alignment.CenterHorizontally)
                    else Modifier,
                    verticalArrangement = Arrangement.spacedBy((sz * 0.42f).dp)
                ) {
                    marks.chunked(cols).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { (dk, c) ->
                                // 每一痕的墨色都不该一样：真写过的一年，深浅是乱的。
                                // 但都在墨色里乱，不是灰里乱 —— 纸上只有墨，最浅也要立得住
                                // 墨色统一到一档。以前按行列抖 alpha（0.66–1.0），
                                // 挨着的两个字深浅不同，看着像字没印上去、脏了
                                // 编辑态压暗一档，是「这一刻它能被点」的提示，不是另一种墨色
                                Box(
                                    Modifier.weight(1f).then(
                                        if (editing) Modifier.clickable(
                                            interactionSource = null, indication = null
                                        ) { pending = dk to c } else Modifier
                                    ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        c, fontSize = sz.sp, fontFamily = T.serif,
                                        fontWeight = FontWeight.Bold,
                                        color = T.onDeep.copy(if (editing) 0.6f else 0.9f)
                                    )
                                }
                            }
                            // 末行补齐空位，各行的字才对得上列
                            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                if (editing) "点一个字就抹掉它。当天的日记不动。"
                else "一天一个字，慢慢攒成一墙。",
                fontSize = Type.tiny, color = T.onDeep3.copy(0.85f)
            )
        }

        pending?.let { (dk, c) ->
            AlertDialog(
                onDismissRequest = { pending = null },
                shape = RoundedCornerShape(T.rCard),
                containerColor = T.paperA,
                titleContentColor = T.ink,
                textContentColor = T.ink,
                title = {
                    Text("抹掉 ${monthDayOf(dk)} 的「$c」？",
                        fontSize = 15.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold)
                },
                text = { Text("墙上少一痕，当天的日记不动。", fontSize = 13.sp, color = T.ink2) },
                confirmButton = {
                    Text(
                        "抹掉",
                        Modifier.clickable {
                            repo.deleteChar(dk)
                            pending = null
                            onVersion()
                        },
                        fontSize = 14.sp, color = T.danger, fontWeight = FontWeight.Bold
                    )
                },
                dismissButton = {
                    Text("算了", Modifier.clickable { pending = null }, fontSize = 14.sp, color = T.sub)
                }
            )
        }
    }
}

/** 「2026-12-10」→「12 月 10 日」，弹窗里说人话，不摆日期键 */
private fun monthDayOf(dk: String): String = runCatching {
    "${dk.substring(5, 7).toInt()} 月 ${dk.substring(8, 10).toInt()} 日"
}.getOrDefault(dk)

@Composable
private fun QuoteCard(count: Int, index: Int = 0) {
    val line = when {
        count == 0 -> "从今天写下第一句开始。"
        count < 7 -> "才开始，慢慢写，不着急。"
        count < 30 -> "已经攒下一些日子了，继续。"
        count < 100 -> "这些写下的字，都是你走过的日子。"
        else -> "一页一页，你把时间捡了起来。"
    }
    Column(
        Modifier.fallingIn(index).fillMaxWidth().clip(RoundedCornerShape(T.rCard))
            .background(T.paperA).border(1.dp, T.hair, RoundedCornerShape(T.rCard))
            .padding(20.dp)
    ) {
        Text("白驹", fontSize = Type.tiny, color = T.brandTx)
        Spacer(Modifier.height(10.dp))
        Text(line, fontSize = 19.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
            color = T.ink, lineHeight = 30.sp)
    }
}

@Composable
private fun SettingRow(label: String, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = Type.bodyS, color = if (danger) T.danger else T.ink2)
        Spacer(Modifier.weight(1f))
        Text("›", fontSize = 18.sp, color = T.sub.copy(0.5f))
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
}

@Composable
private fun GearIcon(color: Color) {
    // 精细齿轮：8 齿的封闭轮廓 + 中心圆，照样张豆包版重画
    androidx.compose.foundation.Canvas(Modifier.size(20.dp)) {
        val cx = size.width / 2; val cy = size.height / 2
        val outer = size.minDimension * 0.42f
        val inner = size.minDimension * 0.32f
        val teeth = 8
        val path = androidx.compose.ui.graphics.Path()
        for (i in 0 until teeth * 2) {
            val a = i * Math.PI.toFloat() / teeth - Math.PI.toFloat() / 2
            val r = if (i % 2 == 0) outer else inner
            val x = cx + kotlin.math.cos(a) * r
            val y = cy + kotlin.math.sin(a) * r
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(1.6f))
        drawCircle(color, radius = size.minDimension * 0.12f,
            center = androidx.compose.ui.geometry.Offset(cx, cy),
            style = androidx.compose.ui.graphics.drawscope.Stroke(1.6f))
    }
}
