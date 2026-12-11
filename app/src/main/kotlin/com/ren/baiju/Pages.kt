package com.ren.baiju

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random
import kotlinx.coroutines.launch

/** 回看：一屏铺满（盲盒 + 温度计 + 历史），全部真数据 */
@Composable
fun ReviewPage() {
    val ctx = LocalContext.current
    val repo = remember { Store.get(ctx) }
    var version by remember { mutableIntStateOf(0) }
    val entries = remember(version) { repo.entries(100) }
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
        Row(Modifier.fallingIn(0).fillMaxWidth().padding(bottom = 22.dp), verticalAlignment = Alignment.Bottom) {
            Text("回看", fontSize = 40.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink)
            Spacer(Modifier.weight(1f))
            Text("${entries.size} 篇", fontSize = Type.tiny, color = T.sub, modifier = Modifier.padding(bottom = 8.dp))
        }

        // 盲盒：深卡原地变成抽到的那一条（对齐 HTML 的 .blind / showp）
        var pick by remember { mutableStateOf<DiaryEntry?>(null) }
        val pickAnim = remember { Animatable(1f) }
        val pickScope = rememberCoroutineScope()
        val pickEase = CubicBezierEasing(0.2f, 0.8f, 0.25f, 1f)
        Box(
            Modifier.fallingIn(1).fillMaxWidth().clip(RoundedCornerShape(T.rCard))
                .background(T.deep)
                .animateContentSize(tween(durationMillis = 340, easing = pickEase))
                .clickable {
                    if (entries.isNotEmpty()) {
                        pickScope.launch {
                            pickAnim.snapTo(0f)
                            pick = entries[Random.nextInt(entries.size)]
                            pickAnim.animateTo(1f, tween(durationMillis = 440, easing = pickEase))
                        }
                    }
                }
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            if (pick == null) {
                Column(Modifier.fillMaxWidth().height(150.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    Text("?", fontSize = 48.sp, color = T.onDeep.copy(0.35f), fontWeight = FontWeight.Bold, lineHeight = 48.sp)
                    Spacer(Modifier.height(10.dp))
                    Text(if (entries.isEmpty()) "还没有日记可抽" else "点一下，抽一条过去", fontSize = 11.sp, color = T.onDeep.copy(0.6f))
                }
            } else {
                Column(
                    Modifier.fillMaxWidth().heightIn(min = 150.dp)
                        .graphicsLayer {
                            alpha = pickAnim.value
                            translationY = (1f - pickAnim.value) * 9.dp.toPx()
                        }
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("抽到 · ${dateLabel(pick!!.dateKey)}", fontSize = 11.sp, color = T.onDeep.copy(0.55f))
                        Text("记忆盲盒", fontSize = 11.sp, color = T.brand)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(pick!!.title.ifEmpty { firstLine(pick!!.body) }, fontSize = 21.sp,
                        fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.onDeep, lineHeight = 28.sp)
                    Spacer(Modifier.height(9.dp))
                    Text(pick!!.body, fontSize = 14.sp, color = T.onDeep.copy(0.8f), lineHeight = 23.sp, maxLines = 6)
                    Spacer(Modifier.height(12.dp))
                    Text("再点一下，换一条", fontSize = 11.sp, color = T.onDeep.copy(0.45f))
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        // 回忆温度计（往年今日）
        val today = java.text.SimpleDateFormat("MM-dd", java.util.Locale.US).format(java.util.Date())
        val sameDay = entries.filter { it.dateKey.substring(5) == today && it.dateKey != repo.todayKey() }
        Column(
            Modifier.fallingIn(2).fillMaxWidth().clip(RoundedCornerShape(T.rCard)).background(T.paperA)
                .border(1.dp, T.hair, RoundedCornerShape(T.rCard)).padding(18.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("回忆温度计", fontSize = Type.bodyS, fontWeight = FontWeight.Bold, color = T.ink)
                Text("往年今日", fontSize = Type.tiny, color = T.sub)
            }
            Spacer(Modifier.height(10.dp))
            if (sameDay.isEmpty()) {
                Text("往年今天还没有记录。攒着，明年今日再来看。", fontSize = Type.bodyS, color = T.sub, lineHeight = 20.sp)
            } else {
                sameDay.forEach { e ->
                    Text("${dateLabel(e.dateKey)} · ${e.title.ifEmpty { firstLine(e.body) }}",
                        fontSize = Type.bodyS, color = T.ink2, lineHeight = 22.sp,
                        modifier = Modifier.clickable { opened = e })
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        // 记忆浮现：同一个地方，隔一段时间再拍一次，攒下来才看得见时间
        Column(Modifier.fallingIn(3).fillMaxWidth()) {
            MemorySection(
                repo = repo,
                refreshKey = version,
                onChanged = { version++ },
                onOpenGroup = { memoryPlace = it }
            )
        }

        // 历史列表：整块当成第 5 个节拍一起落下，不要再把每一行单独排期
        // （行数一多，index 被 min(index,11) 卡住，后面的行会挤在同一毫秒出现，看着反而像没动）
        Column(Modifier.fallingIn(4).fillMaxWidth()) {
            Text("全部日记", fontSize = 19.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink)
            Spacer(Modifier.height(4.dp))
            if (entries.isEmpty()) {
                Text("还没有写过日记。去「今天」页记下第一篇。", fontSize = Type.bodyS, color = T.sub,
                    modifier = Modifier.padding(vertical = 12.dp))
            } else {
                entries.forEach { e ->
                    Column {
                        Row(Modifier.fillMaxWidth().clickable { opened = e }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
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
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}

@Composable
private fun DiaryDetailView(entry: DiaryEntry, repo: Repo, onBack: () -> Unit) {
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
        androidx.compose.foundation.text.BasicTextField(
            value = title, onValueChange = { if ('\n' !in it) title = it }, modifier = Modifier.fillMaxWidth(),
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(T.brand)
        )
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
        Spacer(Modifier.height(14.dp))
        androidx.compose.foundation.text.BasicTextField(
            value = body, onValueChange = { body = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 400.dp),
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = Type.body, color = T.ink2, lineHeight = 26.sp),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(T.brand)
        )
    }
}
