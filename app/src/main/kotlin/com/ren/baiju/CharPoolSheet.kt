package com.ren.baiju

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 轻震一下。用 Compose 的 LocalHapticFeedback，不走 Vibrator —— 那个要权限，这几毫秒不值 */
@Composable
fun rememberTapFeedback(): () -> Unit {
    val h = androidx.compose.ui.platform.LocalHapticFeedback.current
    return remember {
        {
            if (Toggles.haptic) h.performHapticFeedback(
                androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress
            )
        }
    }
}

/** 一枚拨杆。34×20，开是朱色，关是一道纸边。不用 Material 的 Switch —— 它带投影和 28dp 高，跟纸面不搭 */
@Composable
fun MiniSwitch(on: Boolean, onChange: (Boolean) -> Unit) {
    Box(
        Modifier.size(width = 36.dp, height = 21.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (on) T.brand else T.hair)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onChange(!on) },
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(
            Modifier.padding(horizontal = 3.dp).size(15.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(if (on) Color(0xFFFCF6E8) else T.surface2)
        )
    }
}

/**
 * 字池管理。半屏纸面，三块：先用现成的、看现在的、自己加。
 * 点字即删 —— 池子本来就是随手攒的，删一颗还要确认一次太笨。
 */
@Composable
fun CharPoolSheet(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var chars by remember { mutableStateOf(CharPool.list(ctx)) }
    var msg by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var pendingPreset by remember { mutableStateOf<Pair<String, String>?>(null) }

    fun apply(newList: List<String>) {
        CharPool.set(ctx, newList)
        chars = CharPool.list(ctx)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            ctx.contentResolver.openInputStream(uri)!!
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.onSuccess { raw ->
            val r = CharPool.parse(raw)
            if (r.garbled || (r.chars.isEmpty() && r.nonHan > 0)) {
                msg = "这个文件不是 UTF-8，用记事本另存为 UTF-8 再来"
            } else if (r.chars.isEmpty()) {
                msg = "这个文件里没有汉字"
            } else {
                val next = (chars + r.chars).distinct().take(CharPool.LIMIT)
                apply(next)
                msg = buildString {
                    append("收进 ${r.chars.size} 个")
                    if (r.dup > 0) append("，文件里重复的 ${r.dup} 个跳过了")
                    if (r.nonHan > 0) append("，不是汉字的 ${r.nonHan} 个略过了")
                    if (r.cut) append("；只收了前 ${CharPool.LIMIT} 个")
                    append("。池子里现在 ${next.size} 个")
                }
            }
        }.onFailure { msg = "这个文件读不出来，换一个 txt 试试" }
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().background(Color(0x66000000)).clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null
            ) { onClose() }
        )
        Column(
            // 高度跟着内容走，最多到 640dp：固定八成高的话，字池里只有十个字时下半屏全是空的
            Modifier.fillMaxWidth().heightIn(max = 640.dp)
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(T.paperA).paperTexture()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(horizontal = 22.dp)
                .padding(top = 18.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("字池", fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink)
                Spacer(Modifier.width(10.dp))
                Text("${chars.size} 个字", fontSize = Type.tiny, color = T.sub)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(T.surface)
                        .border(1.dp, T.hair, RoundedCornerShape(10.dp))
                        .clickable(interactionSource = null, indication = null) { onClose() },
                    contentAlignment = Alignment.Center
                ) { Text("×", fontSize = 20.sp, color = T.sub) }
            }
            Text("「随一个」从这里挑。只收单个汉字，词会被拆成一颗颗字。",
                fontSize = Type.tiny, color = T.sub, lineHeight = 18.sp)
            Spacer(Modifier.height(16.dp))

            // ① 现成的五组
            Text("先用现成的", fontSize = Type.bodyS, fontWeight = FontWeight.Bold, color = T.ink)
            Spacer(Modifier.height(8.dp))
            CharPool.PRESETS.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    row.forEach { (name, s) ->
                        val sel = pendingPreset?.first == name
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(T.rChip))
                                .background(if (sel) T.brand else T.surface)
                                .border(1.dp, if (sel) T.brand else T.hair, RoundedCornerShape(T.rChip))
                                .clickable(
                                    interactionSource = null, indication = null
                                ) {
                                    // 池子里有自己攒的字时，先问一句再顶掉
                                    val own = chars.filter { it !in s.map { c -> c.toString() } }
                                    if (own.isEmpty()) { apply(s.map { it.toString() }); msg = "换成「$name」了" }
                                    else pendingPreset = name to s
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(name, fontSize = Type.sub, fontWeight = FontWeight.Medium,
                                color = if (sel) Color.White else T.ink2)
                        }
                    }
                    if (row.size < 3) Spacer(Modifier.weight(1f))
                }
            }
            pendingPreset?.let { (name, s) ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(T.rChip))
                        .background(T.soft).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("换成「$name」会顶掉自己加的字", fontSize = Type.tiny, color = T.brandTx,
                        modifier = Modifier.weight(1f))
                    Text("换", fontSize = Type.sub, color = T.brand, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            apply(s.map { it.toString() }); pendingPreset = null; msg = "换成「$name」了"
                        }.padding(horizontal = 8.dp))
                    Text("算了", fontSize = Type.sub, color = T.sub,
                        modifier = Modifier.clickable { pendingPreset = null }.padding(horizontal = 8.dp))
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("池子里现在有", fontSize = Type.bodyS, fontWeight = FontWeight.Bold, color = T.ink)
                Spacer(Modifier.weight(1f))
                Text("点一下就去掉", fontSize = Type.tiny, color = T.sub.copy(0.8f))
            }
            Spacer(Modifier.height(10.dp))
            if (chars.isEmpty()) {
                Text("池子空了。加几个字，或者挑一组现成的。", fontSize = Type.tiny, color = T.sub)
            } else {
                chars.chunked(8).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { c ->
                            Box(
                                Modifier.weight(1f).aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(T.surface)
                                    .border(1.dp, T.hair, RoundedCornerShape(8.dp))
                                    .clickable(interactionSource = null, indication = null) { apply(chars - c) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(c, fontSize = 21.sp, fontFamily = T.serif, color = T.ink)
                            }
                        }
                        repeat(8 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PoolBtn("加一个字", filled = true) { draft = ""; adding = true }
                PoolBtn("从文件导入") { picker.launch(arrayOf("text/plain")) }
                PoolBtn("恢复默认") { apply(CharPool.PRESETS[0].second.map { it.toString() }); msg = "换回常用十字了" }
            }
            if (msg.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(msg, fontSize = Type.tiny, color = T.brandTx, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(14.dp))
            Text("导入只要 txt，UTF-8 编码；标点、数字、英文会被丢掉，重复的只留一个，最多 ${CharPool.LIMIT} 个字。",
                fontSize = Type.tiny, color = T.sub.copy(0.75f), lineHeight = 18.sp)
            // 给底下那个胶囊让位：弹层是贴底的，留 40dp 的话最后一行会被导航压住
            Spacer(Modifier.height(96.dp))
        }
    }

    if (adding) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { adding = false },
            shape = RoundedCornerShape(T.rCard),
            containerColor = T.paperA,
            titleContentColor = T.ink,
            textContentColor = T.ink,
            title = { Text("加一个字", fontSize = 15.sp, fontFamily = T.serif, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    BasicTextField(
                        value = draft, onValueChange = { draft = it.take(1) },
                        textStyle = TextStyle(fontSize = 40.sp, fontFamily = T.calli, color = T.ink),
                        cursorBrush = SolidColor(T.brand),
                        modifier = Modifier.fillMaxWidth().height(58.dp),
                        decorationBox = { inner ->
                            if (draft.isEmpty()) Text("字", fontSize = 40.sp, fontFamily = T.calli, color = T.sub.copy(0.45f))
                            inner()
                        }
                    )
                    Text("已有的字会被挡回来", fontSize = 12.sp, color = T.sub)
                }
            },
            confirmButton = {
                Text("加进去", Modifier.clickable {
                    val ok = CharPool.add(ctx, draft)
                    chars = CharPool.list(ctx)
                    msg = if (ok) "加了「${draft.take(1)}」" else "这个字已经在池里了"
                    adding = false
                }, fontSize = 14.sp, color = T.brand, fontWeight = FontWeight.Bold)
            },
            dismissButton = {
                Text("算了", Modifier.clickable { adding = false }, fontSize = 14.sp, color = T.sub)
            }
        )
    }
}

@Composable
private fun PoolBtn(text: String, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(T.rChip))
            .background(if (filled) T.brand else T.surface)
            .border(1.dp, if (filled) T.brand else T.hair, RoundedCornerShape(T.rChip))
            .clickable(interactionSource = null, indication = null) { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(text, fontSize = Type.sub, fontWeight = FontWeight.Medium,
            color = if (filled) Color.White else T.ink2)
    }
}