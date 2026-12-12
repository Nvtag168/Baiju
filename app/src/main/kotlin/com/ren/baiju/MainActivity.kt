package com.ren.baiju

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Density
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 屏蔽系统状态栏，内容从屏幕顶端铺开，不再重叠
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView)?.apply {
            hide(WindowInsetsCompat.Type.statusBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        setContent { DiaryApp() }
    }
}

private val TAB_LABELS = listOf("日记", "信件", "回望", "年谱", "我的")

@Composable
fun DiaryApp() {
    // 用 saveable：拍完照从相机回来，系统要是回收重建了这个 Activity，得还停在原来那一页
    var tab by rememberSaveable { mutableIntStateOf(0) }

    // 纸底 + 信笺材质：横纹、帘纹、竖向柔光、上下受光、四周暗角（见 Texture.kt）
    Box(Modifier.fillMaxSize().background(T.bg).paperTexture()) {
        // 页面切换：不做任何整页过场，直接换页，交给自己页头那块 fallingIn 落地。
        // 之前的 fadeIn(110)+fadeOut(70) 会让两页短暂叠成半透明、白底透出来，就是「闪一下」；
        // AnimatedContent 默认的 sizeTransform 还会在页面高度不同时给内容做缩放+裁剪，
        // 切进内容最长的「时间囊」时标题像被压了一下再弹回，和其他页手感对不上。
        // 所以这里干脆不用 AnimatedContent，高度不同的页面各占各的，互不影响。
        Box(Modifier.fillMaxSize()) {
            // 关键：每个页面必须有自己的 key。
            // 四个页面都是同一套 DiaryScreen（同位置、同函数），Compose 会跨 tab 复用其中的
            // rememberScrollState() 和 fallingIn 里的 Animatable —— 结果是从「回看」滚到底再切
            // 「时间囊」，新页会继承旧页的滚动偏移再被内容高度 clamp 回去，看着就是标题被弹了一下；
            // 同时上页已经播完的落下动画也被继承下来，新页有些块干脆不落。
            when (tab) {
                0 -> key("diary") { WritePage() }
                1 -> key("letters") { LettersPage() }
                2 -> key("review") { ReviewPage() }
                3 -> key("year") { YearPage() }
                else -> key("mine") { MinePage() }
            }
        }

        FloatingCapsuleBar(tab, Modifier.align(Alignment.BottomCenter)) { tab = it }
    }
}

@Composable
private fun FloatingCapsuleBar(current: Int, barModifier: Modifier, onPick: (Int) -> Unit) {
    // 原型图标胶囊导航：左右留 18、底留 16、高 60、全圆角，同纸提亮实色底；
    // 每页 22dp 线图标 + 11.5sp 页名，当前页主色实心胶囊白字、宽一档（flex 1.45）
    Row(
        barModifier
            .padding(horizontal = 18.dp)
            .padding(bottom = 16.dp)
            .navigationBarsPadding()
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(999.dp), ambientColor = T.deep.copy(0.22f))
            .clip(RoundedCornerShape(999.dp))
            .background(T.navBg)
            .height(60.dp)
            .padding(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TAB_LABELS.forEachIndexed { i, label ->
            val on = i == current
            val weight by animateFloatAsState(
                targetValue = if (on) 1.45f else 1f,
                animationSpec = spring(stiffness = 320f, dampingRatio = 0.85f),
                label = "tabWeight$i"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(weight)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (on) T.brand else Color.Transparent)
                    .clickable(interactionSource = null, indication = null) { onPick(i) }
            ) {
                DiaryIcon(i, if (on) Color.White else T.sub, Modifier.size(22.dp))
                Spacer(Modifier.height(2.dp))
                Text(
                    label, fontSize = 11.5.sp,
                    color = if (on) Color.White else T.sub,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}
