package com.ren.baiju

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    val charDays = remember(version) {
        entries.map { it.dateKey }.distinct().count { repo.char(it) != null }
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
                .clip(RoundedCornerShape(20.dp)).background(T.deep)
                .border(1.dp, Color(0x12FFFFFF), RoundedCornerShape(20.dp))
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$shownCount", fontSize = 52.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                    color = T.onDeep, lineHeight = 54.sp)
                Spacer(Modifier.width(6.dp))
                Text("篇", fontSize = 14.sp, color = Color(0xFFC4B7A2), modifier = Modifier.padding(bottom = 8.dp))
                Spacer(Modifier.weight(1f))
                Text("白 驹", fontSize = 15.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold,
                    color = T.onDeep.copy(0.85f), letterSpacing = 4.sp,
                    modifier = Modifier.padding(bottom = 8.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (streak > 0) "写到今天 · 连续 $streak 天没断过" else "写到今天 · 今天还没写",
                fontSize = 12.5.sp, color = Color(0xFFC4B7A2)
            )
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(0.12f)))
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("这一年的字墙", fontSize = 12.sp, color = Color(0xFFC4B7A2))
                Text("$charDays / 365", fontSize = 12.sp, color = T.onDeep)
            }
        }
        Spacer(Modifier.height(14.dp))

        var wallYear by rememberSaveable { mutableStateOf(false) }
        // 字墙：默认当月，点右上角切全年
        Column(Modifier.fillMaxWidth().paperCard().padding(18.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(if (wallYear) "全年字墙" else "当月字墙", fontSize = 17.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold, color = T.ink)
                Spacer(Modifier.weight(1f))
                Box(Modifier.clip(RoundedCornerShape(999.dp))
                    .background(if (wallYear) T.brand else T.tint)
                    .clickable { wallYear = !wallYear }
                    .padding(horizontal = 12.dp, vertical = 5.dp)) {
                    Text(if (wallYear) "$charDays / 365" else "365",
                        fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        color = if (wallYear) Color.White else T.brand)
                }
            }
            Spacer(Modifier.height(14.dp))
            val written = entries.map { it.dateKey }.toSet()
            val yearNow = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            val monthNow = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH)
            val daysInMonth = java.util.Calendar.getInstance()
                .getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
            val cols = if (wallYear) 20 else 7
            val total = if (wallYear) 365 else daysInMonth
            Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                (0 until (total + cols - 1) / cols).forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        (0 until cols).forEach { c ->
                            val day = r * cols + c
                            if (day < total) {
                                val cal = java.util.Calendar.getInstance().apply {
                                    if (wallYear) { set(yearNow, 0, 1); add(java.util.Calendar.DAY_OF_YEAR, day) }
                                    else set(yearNow, monthNow, day + 1)
                                }
                                val key = "%04d-%02d-%02d".format(
                                    cal.get(java.util.Calendar.YEAR),
                                    cal.get(java.util.Calendar.MONTH) + 1,
                                    cal.get(java.util.Calendar.DAY_OF_MONTH))
                                val todayKey = "%04d-%02d-%02d".format(yearNow,
                                    java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1,
                                    java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH))
                                Box(Modifier.weight(1f).aspectRatio(1f)
                                    .clip(RoundedCornerShape(1.5.dp))
                                    .background(if (key in written) T.brand else Color.Transparent)
                                    .border(if (key == todayKey) 1.5.dp else 1.dp,
                                        when { key == todayKey -> Color(0xFFD9A441)
                                               key in written -> T.brand
                                               else -> T.hair.copy(0.8f) },
                                        RoundedCornerShape(1.5.dp)))
                            } else Spacer(Modifier.weight(1f))
                        }
                    }
                }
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
                RELEASES.forEachIndexed { i, rel ->
                    Spacer(Modifier.height(if (i == 0) 12.dp else 14.dp))
                    if (i > 0) { Divider(); Spacer(Modifier.height(14.dp)) }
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
            }
        }
        Spacer(Modifier.height(40.dp))
    }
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

/** 这一年的字墙 */
@Composable
private fun WordWall(repo: Repo, version: Int, index: Int = 0) {
    val chars = remember(version) {
        val e = repo.entries(100)
        val list = mutableListOf<String>()
        repo.char(repo.todayKey())?.ch?.let { list.add(it) }
        e.forEach { entry ->
            val s = entry.title.ifEmpty { entry.body }
            if (s.isNotEmpty()) list.add(s.first().toString())
        }
        list.distinct().take(24)
    }
    Column(
        Modifier.fallingIn(index).fillMaxWidth().clip(RoundedCornerShape(T.rCard))
            .background(T.deep).padding(20.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("这一年的字", fontSize = Type.bodyS, fontWeight = FontWeight.Bold, color = T.onDeep)
            Text("${chars.size} 个", fontSize = Type.tiny, color = T.onDeep.copy(0.5f))
        }
        Spacer(Modifier.height(16.dp))
        val rows = chars.chunked(6)
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEachIndexed { idx, c ->
                    Text(
                        c,
                        fontSize = (20 + ((idx + rows.indexOf(row)) % 3) * 6).sp,
                        fontFamily = T.serif, fontWeight = FontWeight.Bold,
                        color = T.onDeep.copy(0.55f + ((idx * 7) % 4) * 0.12f)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text("一天一个字，慢慢攒成一墙。", fontSize = Type.tiny, color = T.onDeep.copy(0.45f))
    }
}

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
