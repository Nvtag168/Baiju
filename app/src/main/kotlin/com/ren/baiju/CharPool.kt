package com.ren.baiju

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 今日一字的字池。
 *
 * 存法很土：diary_prefs 里一串逗号分隔的字。字号池最多五百个，撑死几 KB，
 * 不值得为它开一张表。
 *
 * 池子里的东西就是「字」，不是词：`春天` 导进来会拆成 `春`、`天` 两颗粒字。
 * 一日一字，本来就该是一颗一颗的。
 */
object CharPool {
    private const val KEY = "char_pool"
    const val LIMIT = 500

    /** 五组现成的，先给人一个能直接用的池子 */
    val PRESETS: List<Pair<String, String>> = listOf(
        "常用十字" to "雪窗灯风雨慢静云光茶",
        "四时" to "春夏秋冬晨暮昼夜寒暖霜露",
        "山水" to "山河江湖海峰谷岸洲渡舟桥",
        "书斋" to "书墨笔纸砚诗词章句卷灯影",
        "心绪" to "静慢空淡远闲孤暖倦醒念忘"
    )

    private var cached: List<String>? by mutableStateOf(null)

    private fun prefs(ctx: Context) =
        ctx.applicationContext.getSharedPreferences("diary_prefs", Context.MODE_PRIVATE)

    fun list(ctx: Context): List<String> {
        val c = cached
        if (c != null) return c
        val raw = prefs(ctx).getString(KEY, null)
        val out = if (raw.isNullOrBlank()) PRESETS[0].second.map { it.toString() }
        else raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        cached = out
        return out
    }

    fun set(ctx: Context, chars: List<String>) {
        val clean = chars.map { it.take(1) }.filter { it.isNotBlank() }.distinct().take(LIMIT)
        cached = clean
        prefs(ctx).edit().putString(KEY, clean.joinToString(",")).apply()
    }

    fun add(ctx: Context, ch: String): Boolean {
        val c = ch.trim().take(1)
        if (c.isBlank()) return false
        val cur = list(ctx)
        if (c in cur) return false
        if (cur.size >= LIMIT) return false
        set(ctx, cur + c)
        return true
    }

    fun remove(ctx: Context, ch: String) = set(ctx, list(ctx) - ch)

    fun restoreDefault(ctx: Context) = set(ctx, PRESETS[0].second.map { it.toString() })

    /**
     * 从 txt 里取字。
     *
     * 只留汉字（4E00–9FFF）：标点、英文、数字、换行全丢 —— 池子要的是字，
     * 混进逗号只会让「随一个」有一天吐出个标点。
     * 顺序保留，重复的跳过，到 [LIMIT] 就停。
     */
    data class Imported(
        val chars: List<String>,
        val dup: Int,
        val nonHan: Int,
        val cut: Boolean,
        val garbled: Boolean
    )

    fun parse(raw: String): Imported {
        val out = LinkedHashSet<String>()
        var dup = 0
        var nonHan = 0
        var cut = false
        // U+FFFD 是解码失败留下的替换符 —— 见到它基本就是 GBK 文件
        val garbled = raw.contains('\uFFFD')
        for (ch in raw) {
            if (ch.code in 0x4E00..0x9FFF) {
                if (out.size >= LIMIT) { cut = true; break }
                if (!out.add(ch.toString())) dup++
            } else {
                nonHan++
            }
        }
        return Imported(out.toList(), dup, nonHan, cut, garbled)
    }
}