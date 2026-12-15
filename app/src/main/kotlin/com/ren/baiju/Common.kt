package com.ren.baiju

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 今天的中文日期：M月d日 周X。按逻辑日算，跟日界线一致 */
fun todayLabel(): String {
    val key = Day.key
    val now = Calendar.getInstance().apply {
        time = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(key)!!
    }
    val md = SimpleDateFormat("M月d日", Locale.CHINA).format(now.time)
    val week = when (now.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "周一"
        Calendar.TUESDAY -> "周二"
        Calendar.WEDNESDAY -> "周三"
        Calendar.THURSDAY -> "周四"
        Calendar.FRIDAY -> "周五"
        Calendar.SATURDAY -> "周六"
        else -> "周日"
    }
    return "$md $week"
}

/** 页面外壳：整体滚动 + 顶部状态栏留白 */
@Composable
fun DiaryScreen(content: @Composable ColumnScope.() -> Unit) {
    // 以前这里是「白 → 米」的竖向渐变，屏幕上半截是纯白，纸的质感全被白盖掉了。
    // 原型是一整张 #F5EEDC 的信笺，亮暗靠材质层里的顶部受光 + 底部沉影来给，不靠白色渐变
    Box(
        Modifier.fillMaxSize().background(T.bg).paperTexture()
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.statusBarsPadding().height(22.dp))
            content()
            Spacer(Modifier.height(100.dp))
        }
    }
}

/** 页标题：左大标题衬线 + 右小字 */
@Composable
fun PageTitle(title: String, sub: String = "") {
    Row(Modifier.fillMaxWidth().padding(bottom = 22.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, fontSize = 40.sp, fontWeight = FontWeight.Bold,
            fontFamily = T.serif, color = T.ink)
        Spacer(Modifier.weight(1f))
        if (sub.isNotEmpty()) Text(sub, fontSize = Type.tiny, color = T.sub,
            modifier = Modifier.padding(bottom = 8.dp))
    }
}

/** 占位卡：后面步骤替换成真功能 */
@Composable
fun PlaceholderCard(name: String, note: String = "") {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(T.rCard))
            .background(T.surface)
            .padding(18.dp)
    ) {
        Text(name, fontSize = Type.body, fontWeight = FontWeight.Bold, color = T.ink)
        Spacer(Modifier.height(4.dp))
        Text(if (note.isEmpty()) "待接入" else note, fontSize = Type.sub, color = T.sub)
    }
    Spacer(Modifier.height(10.dp))
}

/** 表单一行：小标签 + 输入区 */
@Composable
fun Field(label: String, field: @Composable () -> Unit) {
    Text(label, fontSize = Type.tiny, color = T.sub)
    Spacer(Modifier.height(4.dp))
    field()
}

/** 砖红实心按钮 */
@Composable
fun SolidBtn(text: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(T.rChip)).background(T.brand).pressClickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp)
    ) {
        Text(text, fontSize = Type.sub, color = Color.White)
    }
}

/** 浅底幽灵按钮 */
@Composable
fun GhostBtn(text: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(T.rChip)).background(T.surface2).pressClickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp)
    ) {
        Text(text, fontSize = Type.sub, color = T.sub)
    }
}

/** 原型页眉：27sp 宋体标题 + 12.5sp 副题（.ptitle/.psub），右侧可放齿轮等 */
@Composable
fun PageHead(title: String, sub: String = "", index: Int = 0, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fallingIn(index).fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 27.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif,
                color = T.ink, letterSpacing = 1.3.sp, lineHeight = 32.sp)
            if (sub.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Text(sub, fontSize = 12.5.sp, color = T.sub, lineHeight = 21.sp)
            }
        }
        trailing()
    }
}

/** 原型区块标题：主色圆点 + 16sp 宋体 + 右侧小字 */
@Composable
fun BlockTitle(title: String, right: String = "") {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(androidx.compose.foundation.shape.CircleShape).background(T.brand))
        Spacer(Modifier.width(9.dp))
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif,
            color = T.ink, letterSpacing = 0.4.sp)
        Spacer(Modifier.weight(1f))
        if (right.isNotEmpty()) Text(right, fontSize = 11.5.sp, color = T.sub)
    }
}

/**
 * 一级卡：一行看完，点一下才展开。
 *
 * 一页里放四五个「标题 + 一整张卡」，页长由功能个数决定，主功能就被挤到第二屏去了。
 * 一级卡只留标题 + 一句摘要，高度固定在 70 上下；明细进二级页。
 * 整页功能少于 3 个的时候别用这个 —— 只有一件事还折一层，等于多点一次。
 */
@Composable
fun RowCard(title: String, summary: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().paperCard().pressClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif,
                color = T.ink, letterSpacing = 0.4.sp)
            if (summary.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(summary, fontSize = 11.5.sp, color = T.sub, lineHeight = 16.sp, maxLines = 1)
            }
        }
        Text("›", fontSize = 20.sp, color = T.sub.copy(0.65f), modifier = Modifier.padding(start = 10.dp))
    }
}

/**
 * 一张卡装几条一级入口。
 *
 * 三个功能各占一张卡、各带一道影，会像三件漂浮的物件，页尾还留一大块空。
 * 装进同一张卡、中间用发丝线断开，读起来才是「这一页还剩下这三件事」。
 */
@Composable
fun GroupCard(index: Int = 0, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fallingIn(index).fillMaxWidth().paperCard()) { content() }
}

/** GroupCard 里的一行：名字 + 一句摘要 + 箭头 */
@Composable
fun RowCardRow(title: String, summary: String, last: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressClickable(onClick = onClick)
            // 一行撑到 16dp：三行合进一张卡之后，行太薄，整张卡缩在页面上半截，底下空一大片
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif,
                color = T.ink, letterSpacing = 0.4.sp)
            if (summary.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(summary, fontSize = 12.sp, color = T.sub, lineHeight = 17.sp, maxLines = 1)
            }
        }
        Text("›", fontSize = 20.sp, color = T.sub.copy(0.65f), modifier = Modifier.padding(start = 10.dp))
    }
    if (!last) {
        Box(Modifier.fillMaxWidth().padding(start = 18.dp).height(1.dp).background(T.hair))
    }
}

/** 二级页外壳：一条返回 + 页标题，内容照常铺（一级卡点进来就落在这） */
@Composable
fun SubPage(title: String, sub: String = "", back: String = "返回", onBack: () -> Unit,
            content: @Composable ColumnScope.() -> Unit) {
    BackHandler { onBack() }
    DiaryScreen {
        Text(
            "‹ $back", fontSize = Type.body, color = T.brandTx,
            modifier = Modifier
                .clickable(interactionSource = null, indication = null) { onBack() }
                .padding(vertical = 6.dp, horizontal = 2.dp)
        )
        Spacer(Modifier.height(8.dp))
        PageHead(title, sub)
        content()
        Spacer(Modifier.height(112.dp))
    }
}

/** 原型主按钮：通栏 48dp、圆角 14、主色实心白字，每页至多一个 */
@Composable
fun PrimaryBtn(text: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(48.dp)
            .clip(RoundedCornerShape(14.dp)).background(T.brand)
            .pressClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = Color.White, letterSpacing = 0.6.sp)
    }
}

/**
 * 读一篇旧文 —— 也是改一篇旧文。
 *
 * 「往回翻」「回望 · 往年今日」「年谱 · 重读」三个入口都走这一个，以前是两套几乎一样的实现，
 * 一套能改一套看着像只读，用户分不出来，改出来的行为还不一致。
 *
 * 字直接写在正文位置，点哪改哪，不用先进编辑态：这是自己的日记，不是文档审阅。
 * 停手一秒多存一次；点返回、按系统返回键都先存再走。
 */
@Composable
fun EntryEditor(entry: DiaryEntry, repo: Repo, onBack: () -> Unit) {
    var title by remember(entry.id) { mutableStateOf(TextFieldValue(entry.title)) }
    var body by remember(entry.id) { mutableStateOf(TextFieldValue(entry.body)) }
    var written by remember(entry.id) { mutableStateOf(entry.updatedAt) }
    var baseline by remember(entry.id) { mutableStateOf(entry.title to entry.body) }
    var status by remember(entry.id) { mutableStateOf("点字就能改") }
    val haptic = rememberTapFeedback()

    fun persist() {
        val t = title.text
        val b = body.text
        if (t == baseline.first && b == baseline.second) return
        repo.saveEntryById(entry.id, t, b)
        written = System.currentTimeMillis()
        baseline = t to b
        status = "已存"
        haptic()
    }

    fun leave() {
        persist()
        onBack()
    }

    var dirty by remember(entry.id) { mutableStateOf(false) }
    dirty = title.text != baseline.first || body.text != baseline.second

    LaunchedEffect(title.text, body.text, Toggles.autoSave) {
        if (!dirty) return@LaunchedEffect
        if (!Toggles.autoSave) {
            // 开关关了就别偷偷存：只说一声「还没存」，存档的主动权交回去
            status = "未存，点这行就存"
            return@LaunchedEffect
        }
        status = "存中…"
        delay(1100)
        if (title.text != baseline.first || body.text != baseline.second) persist()
    }

    // 切页、退到后台都可能直接销毁这棵树，走 onDispose 兜一次，别丢字
    DisposableEffect(Unit) { onDispose { persist() } }

    BackHandler { leave() }

    DiaryScreen {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "‹ 返回", fontSize = Type.body, color = T.brandTx,
                modifier = Modifier.clickable(
                    interactionSource = null, indication = null
                ) { leave() }.padding(vertical = 4.dp, horizontal = 2.dp)
            )
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(dateLabel(entry.dateKey), fontSize = Type.tiny, color = T.sub)
                Spacer(Modifier.height(2.dp))
                Text("最后书写 ${writtenLabel(written)}", fontSize = Type.tiny, color = T.sub.copy(0.75f))
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            if (!Toggles.autoSave && dirty) "未存，点这行就存" else status,
            fontSize = Type.tiny, color = T.brandTx.copy(0.8f),
            modifier = Modifier.clickable(interactionSource = null, indication = null) { persist() }
                .padding(vertical = 2.dp)
        )
        Spacer(Modifier.height(10.dp))
        BasicTextField(
            value = title,
            onValueChange = { if ('\n' !in it.text) title = it },
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(
                fontSize = 22.sp, fontWeight = FontWeight.Bold,
                fontFamily = T.serif, color = T.ink, lineHeight = 30.sp
            ),
            cursorBrush = SolidColor(T.brand),
            decorationBox = { inner ->
                if (title.text.isEmpty()) Text("这一篇没写标题", fontSize = 22.sp,
                    fontFamily = T.serif, color = T.sub.copy(0.45f))
                inner()
            }
        )
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
        Spacer(Modifier.height(14.dp))
        BasicTextField(
            value = body,
            onValueChange = { body = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = 420.dp),
            textStyle = TextStyle(fontSize = Type.bodyS, color = T.ink2, lineHeight = Toggles.bodyText * 1.62f),
            cursorBrush = SolidColor(T.brand),
            decorationBox = { inner ->
                if (body.text.isEmpty()) Text("这一篇没有正文", fontSize = Type.bodyS, color = T.sub.copy(0.45f))
                inner()
            }
        )
        Spacer(Modifier.height(20.dp))
        Text("改完自己就存了，不用按保存。", fontSize = Type.tiny, color = T.sub.copy(0.6f))
    }
}
