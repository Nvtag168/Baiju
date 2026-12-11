package com.ren.baiju

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * 定制底部图标：照样张 v7 的线性风格手绘 path。
 * 24x24 viewBox，1.6 描边，圆头圆角，不用 Material 现成图标。
 */
@Composable
fun DiaryIcon(kind: Int, color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sx = w / 24f
        val sy = h / 24f
        val stroke = Stroke(
            width = 1.7f * sx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        fun path(vararg pts: Float): Path = Path().apply {
            moveTo(pts[0] * sx, pts[1] * sy)
            var i = 2
            while (i < pts.size) { lineTo(pts[i] * sx, pts[i + 1] * sy); i += 2 }
        }

        when (kind) {
            0 -> { // 写：钢笔
                drawPath(path(4.2f, 19.6f, 8.8f, 19.6f, 18.7f, 9.7f), color, style = stroke)
                drawPath(path(16.9f, 5.8f, 18.7f, 7.6f, 16.3f, 10f, 14.5f, 8.2f), color, style = stroke)
                drawPath(path(13.4f, 6.5f, 17.5f, 10.6f), color, style = stroke)
                drawPath(path(4.2f, 19.6f, 6.6f, 15.4f, 10.3f, 19.1f), color, style = stroke)
            }
            1 -> { // 回看：翻开的书
                drawPath(path(12f, 6.6f, 9.2f, 5.3f, 5.4f, 5.4f, 5.4f, 18.2f, 9.2f, 18.1f, 12f, 19.4f), color, style = stroke)
                drawPath(path(12f, 6.6f, 14.8f, 5.3f, 18.6f, 5.4f, 18.6f, 18.2f, 14.8f, 18.1f, 12f, 19.4f), color, style = stroke)
                drawPath(path(12f, 6.6f, 12f, 19.4f), color, style = stroke)
            }
            2 -> { // 时间囊：沙漏
                drawPath(path(6.5f, 4f, 17.5f, 4f), color, style = stroke)
                drawPath(path(6.5f, 20f, 17.5f, 20f), color, style = stroke)
                drawPath(path(8f, 4f, 8f, 8.4f, 12f, 12f, 8f, 15.6f, 8f, 20f), color, style = stroke)
                drawPath(path(16f, 4f, 16f, 8.4f, 12f, 12f, 16f, 15.6f, 16f, 20f), color, style = stroke)
            }
            else -> { // 我的：人像
                drawCircle(
                    color = color,
                    radius = 3.3f * sx,
                    center = androidx.compose.ui.geometry.Offset(12f * sx, 8f * sy),
                    style = stroke
                )
                drawPath(path(5.4f, 19.8f, 6.4f, 16.3f, 9f, 14.5f, 15f, 14.5f, 17.6f, 16.3f, 18.6f, 19.8f), color, style = stroke)
            }
        }
    }
}
