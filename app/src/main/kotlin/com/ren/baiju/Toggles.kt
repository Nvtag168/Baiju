package com.ren.baiju

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * 功能开关。
 *
 * 全部落在 diary_prefs 里，一个 key 一个 bool；改一下当场写回，
 * 杀进程重进还是那个状态。Compose 里读 [Toggles.oneChar] 这类属性会订阅快照，
 * 拨了开关，页面上那些 if 自己就跟着成立 / 不成立，不需要谁去通知谁。
 *
 * 只放「影响行为」的开关。颜色、圆角这些归 T 管，不进这里。
 */
object Toggles {
    private var p: SharedPreferences? = null

    // 用 map 存，省掉十一个字段的样板；没读到的 key 用调用处给的默认值
    private val f = mutableStateMapOf<String, Boolean>()
    private var size by mutableStateOf(1)

    private val KEYS = listOf(
        "one_char", "char_pool", "auto_save", "one_a_day",
        "dark", "follow_system",
        "fold_history", "burn", "ink_trace", "ink_edit",
        "haptic", "motion"
    )

    fun load(ctx: Context) {
        val sp = ctx.applicationContext.getSharedPreferences("diary_prefs", Context.MODE_PRIVATE)
        p = sp
        KEYS.forEach { k -> f[k] = sp.getBoolean("tg_$k", k != "dark") }
        size = sp.getInt("tg_body_size", 1)
        startHour = sp.getInt("tg_day_start", 0)
    }

    private fun b(k: String, def: Boolean = true): Boolean = f[k] ?: def

    private fun put(k: String, v: Boolean) {
        f[k] = v
        p?.edit()?.putBoolean("tg_$k", v)?.apply()
    }

    /** 写日记页顶上那张「今日一字」墨卡 */
    var oneChar: Boolean
        get() = b("one_char")
        set(v) = put("one_char", v)

    /** 「随一个」要不要从字池里给字 */
    var charPool: Boolean
        get() = b("char_pool")
        set(v) = put("char_pool", v)

    /** 停手 1.1 秒自己存；关掉就得自己点存档 */
    var autoSave: Boolean
        get() = b("auto_save")
        set(v) = put("auto_save", v)

    /** 黑夜模式：暖墨底、米白字 */
    var dark: Boolean
        get() = b("dark", false)
        set(v) = put("dark", v)

    /** 跟着系统的深色走。手动拨过黑夜模式，这项自动关 */
    var followSystem: Boolean
        get() = b("follow_system")
        set(v) = put("follow_system", v)

    /** 写日记页底部的「往回翻」默认折成一行 */
    var foldHistory: Boolean
        get() = b("fold_history")
        set(v) = put("fold_history", v)

    /** 回望页的焚化炉 */
    var burn: Boolean
        get() = b("burn")
        set(v) = put("burn", v)

    /** 「我的」页的墨痕卡 */
    var inkTrace: Boolean
        get() = b("ink_trace")
        set(v) = put("ink_trace", v)

    /**
     * 墨痕卡上的「编辑」入口。
     * 老版本默认塞进来的那个字（比如「熬」）不是自己选的，
     * 得有个地方把这一痕擦掉。
     */
    var inkEdit: Boolean
        get() = b("ink_edit")
        set(v) = put("ink_edit", v)

    /** 落字、盖章时轻震 */
    var haptic: Boolean
        get() = b("haptic")
        set(v) = put("haptic", v)

    /** 全站动效：落下、翻砖、呼吸 */
    var motion: Boolean
        get() = b("motion")
        set(v) = put("motion", v)

    /** 正文字号：0 小 / 1 中 / 2 大 */
    var bodySize: Int
        get() = size
        set(v) {
            size = v
            p?.edit()?.putInt("tg_body_size", v)?.apply()
        }

    /**
     * 一天一篇：过点把当天写的几段并成一则。
     * 关掉就永远一天多篇，各存各的。
     */
    var oneADay: Boolean
        get() = b("one_a_day")
        set(v) = put("one_a_day", v)

    /**
     * 一天从几点算起：0 = 零点，4 = 凌晨四点前都算前一天。
     * 「过了零点还在写，算昨天的」不是特例，就是这个偏移。
     */
    private var startHour by mutableStateOf(0)
    var dayStart: Int
        get() = startHour
        set(v) {
            startHour = v.coerceIn(0, 5)
            p?.edit()?.putInt("tg_day_start", startHour)?.apply()
        }

    val bodyText: TextUnit
        get() = when (bodySize) {
            0 -> 15.sp
            2 -> 18.sp
            else -> 16.sp
        }
}