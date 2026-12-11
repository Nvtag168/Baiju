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

private val TAB_LABELS = listOf("写", "回看", "时间囊", "我的")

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
                0 -> key("write") { WritePage() }
                1 -> key("review") { ReviewPage() }
                2 -> key("capsule") { TimeCapsulePage() }
                else -> key("mine") { MinePage() }
            }
        }

        FloatingCapsuleBar(tab, Modifier.align(Alignment.BottomCenter)) { tab = it }
    }
}

@Composable
private fun FloatingCapsuleBar(current: Int, barModifier: Modifier, onPick: (Int) -> Unit) {
    // 胶囊平滑滑动
    val offset by animateDpAsState(
        targetValue = (current * 74).dp,
        animationSpec = spring(stiffness = 300f, dampingRatio = 0.8f),
        label = "capsuleSlide"
    )
    Box(
        barModifier
            .padding(bottom = 22.dp)
            .shadow(10.dp, RoundedCornerShape(28.dp), ambientColor = T.deep.copy(0.25f))
            .clip(RoundedCornerShape(28.dp))
            .background(T.surface.copy(0.97f))
            .height(62.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Box(
            Modifier.offset(x = offset)
                .width(74.dp).height(46.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(T.brand)
                .zIndex(0f)
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.zIndex(1f)) {
            TAB_LABELS.forEachIndexed { i, label ->
                val on = i == current
                // 选中时弹一下：spring 轻微过冲再回落
                val iconScale by animateFloatAsState(
                    targetValue = if (on) 1f else 0.86f,
                    animationSpec = spring(stiffness = 420f, dampingRatio = 0.45f),
                    label = "capScale$i"
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(74.dp).height(46.dp)
                        .clickable(interactionSource = null, indication = null) { onPick(i) },
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(Modifier.graphicsLayer(scaleX = iconScale, scaleY = iconScale)) {
                        DiaryIcon(i, if (on) Color.White else T.sub, Modifier.size(21.dp))
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        label, fontSize = 10.sp,
                        color = if (on) Color.White else T.sub,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}
