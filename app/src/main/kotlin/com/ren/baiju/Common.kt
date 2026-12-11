package com.ren.baiju

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 今天的中文日期：M月d日 周X */
fun todayLabel(): String {
    val now = Calendar.getInstance()
    val md = SimpleDateFormat("M月d日", Locale.CHINA).format(Date())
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
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(44.dp))
            content()
            Spacer(Modifier.height(110.dp))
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
