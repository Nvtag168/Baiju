package com.ren.baiju

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * 底部导航图标：照原型 v11.29 的 22px 线图标逐条描（24 viewBox、1.8 描边、圆头圆角）。
 * 0 日记（笔记本）/ 1 信件（信封）/ 2 回望（眼睛）/ 3 年谱（日历）/ 4 我的（人像）
 */
@Composable
fun DiaryIcon(kind: Int, color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(width = 1.8f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun path(vararg pts: Float): Path = Path().apply {
            moveTo(pts[0] * sx, pts[1] * sy)
            var i = 2
            while (i < pts.size) { lineTo(pts[i] * sx, pts[i + 1] * sy); i += 2 }
        }
        fun rect(x: Float, y: Float, w: Float, h: Float, r: Float) {
            drawRoundRect(color, Offset(x * sx, y * sy), Size(w * sx, h * sy),
                CornerRadius(r * sx, r * sy), style = stroke)
        }
        when (kind) {
            0 -> { // 日记：rect 5.5,3.5,13,17 rx2 + 书脊 + 两行字
                rect(5.5f, 3.5f, 13f, 17f, 2f)
                drawPath(path(9f, 3.5f, 9f, 20.5f), color, style = stroke)
                drawPath(path(12f, 8f, 15.5f, 8f), color, style = stroke)
                drawPath(path(12f, 11.5f, 15.5f, 11.5f), color, style = stroke)
            }
            1 -> { // 信件：rect 3.5,5.5,17,13 rx2 + 信封折线
                rect(3.5f, 5.5f, 17f, 13f, 2f)
                drawPath(path(4.2f, 7.2f, 12f, 13f, 19.8f, 7.2f), color, style = stroke)
            }
            2 -> { // 回望：眼睛 + 瞳孔
                val eye = Path().apply {
                    moveTo(2.5f * sx, 12f * sy)
                    cubicTo(6f * sx, 5.5f * sy, 18f * sx, 5.5f * sy, 21.5f * sx, 12f * sy)
                    cubicTo(18f * sx, 18.5f * sy, 6f * sx, 18.5f * sy, 2.5f * sx, 12f * sy)
                    close()
                }
                drawPath(eye, color, style = stroke)
                drawCircle(color, radius = 3f * sx, center = Offset(12f * sx, 12f * sy), style = stroke)
            }
            3 -> { // 年谱：日历
                rect(4f, 5f, 16f, 15.5f, 2f)
                drawPath(path(4f, 9.5f, 20f, 9.5f), color, style = stroke)
                drawPath(path(8.5f, 3f, 8.5f, 7f), color, style = stroke)
                drawPath(path(15.5f, 3f, 15.5f, 7f), color, style = stroke)
                listOf(8f to 13.5f, 12f to 13.5f, 16f to 13.5f, 8f to 17f, 12f to 17f).forEach { (x, y) ->
                    drawCircle(color, radius = 0.9f * sx, center = Offset(x * sx, y * sy))
                }
            }
            else -> { // 我的：人像
                drawCircle(color, radius = 3.6f * sx, center = Offset(12f * sx, 8f * sy), style = stroke)
                val body = Path().apply {
                    moveTo(5f * sx, 20f * sy)
                    cubicTo(6.2f * sx, 16.6f * sy, 8.8f * sx, 15f * sy, 12f * sx, 15f * sy)
                    cubicTo(15.2f * sx, 15f * sy, 17.8f * sx, 16.6f * sy, 19f * sx, 20f * sy)
                }
                drawPath(body, color, style = stroke)
            }
        }
    }
}
