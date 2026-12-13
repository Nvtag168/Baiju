package com.ren.baiju

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import androidx.compose.ui.unit.dp
import kotlin.math.min

/**
 * 通用动效工具（学自豆包 HTML 评审稿，翻译成 Compose）
 */

/** 数字从 0 滚动到 target（target 变化时重新从 0 滚，而不是瞬间跳到终值） */
@Composable
fun countUpNumber(target: Int, start: Boolean = true): Int {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(target, start) {
        if (!start) return@LaunchedEffect
        // 目标为 0 时直接定位，避免 0 -> 0 的空动画
        if (target == 0) {
            anim.snapTo(0f)
            return@LaunchedEffect
        }
        anim.snapTo(0f)
        // 稍微等卡片先落下来一点再开始数，收尾时刻和 fallingIn 的 460ms 基本对齐，
        // 避免出现「卡片早就不动了、数字还在自己跳」的割裂感
        delay(60)
        anim.animateTo(
            target.toFloat(),
            tween(durationMillis = 480, easing = CubicBezierEasing(0.33f, 1f, 0.68f, 1f))
        )
    }
    return anim.value.toInt()
}

/**
 * 逐块错落浮起（豆包 HTML 的 .page.active > *:nth-child 效果）。
 * 每个元素按 index 延迟 18ms，从下方 13px 用 cubic 曲线浮起。
 * 用法：给页面里每个顶层可视元素加 .stagger(0/1/2...)
 */
fun Modifier.stagger(index: Int): Modifier = composed {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(index * 14L)
        started = true
    }
    val alpha by animateFloatAsState(if (started) 1f else 0f, tween(300), label = "stagA$index")
    val ty by animateFloatAsState(
        if (started) 0f else 10f,
        tween(360, easing = FastOutSlowInEasing),
        label = "stagY$index"
    )
    this.graphicsLayer(scaleX = 0.99f + alpha * 0.01f, scaleY = 0.99f + alpha * 0.01f)
}

private val DropEasing = CubicBezierEasing(0.22f, 0.9f, 0.28f, 1f)

fun Modifier.fallingIn(index: Int): Modifier = composed {
    // 关掉动效就是真的不动：连那 1% 的缩放都不做，页面直接在那儿
    if (!Toggles.motion) return@composed this
    val y = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        delay((min(index, 8) * 16).toLong())
        y.animateTo(0f, tween(durationMillis = 340, easing = DropEasing))
    }
    graphicsLayer {
        scaleX = 1f - y.value * 0.01f
        scaleY = 1f - y.value * 0.01f
    }
}

/**
 * 按压缩放反馈（豆包 HTML 的 :active 手感）。
 * 用法：把 .clickable{} 换成 .pressClickable(target){}
 */
fun Modifier.pressClickable(
    targetScale: Float = 0.955f,
    onClick: () -> Unit
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        // 动效关掉就不做按压缩放，只剩点得响
        if (pressed && Toggles.motion) targetScale else 1f,
        spring(stiffness = 500f, dampingRatio = 0.6f),
        label = "pressScale"
    )
    this.clickable(interactionSource = interaction, indication = null, onClick = onClick)
        .graphicsLayer(scaleX = scale, scaleY = scale)
}
