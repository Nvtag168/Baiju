package com.ren.baiju

import java.time.LocalDate

internal fun checkPayload(data: Map<*, *>): String? {
    fun date(v: Any?) = v is String && runCatching { LocalDate.parse(v) }.isSuccess
    fun timestamp(v: Any?) = v?.toString()?.toLongOrNull() != null
    for (key in listOf("entries", "letters", "burns", "flags")) {
        val rows = data[key] as? List<*> ?: return "缺少有效的「$key」列表"
        if (key == "entries" && rows.isEmpty()) return "电脑回包里日记是空的"
        val ids = mutableSetOf<String>()
        for (row in rows) {
            val m = row as? Map<*, *> ?: return "「$key」记录格式错误"
            val id = m["id"] as? String
            if (id.isNullOrBlank() || !ids.add(id)) return "「$key」记录编号缺失或重复"
            val valid = when (key) {
                "entries" -> date(m["dateKey"]) && m["title"] is String &&
                    m["body"] is String && timestamp(m["updatedAt"])
                "letters" -> m["title"] is String && m["body"] is String && timestamp(m["unlockAt"])
                "burns" -> m["body"] is String && timestamp(m["unlockAt"])
                else -> m["title"] is String && date(m["dueDate"])
            }
            if (!valid || !timestamp(m["createdAt"])) return "「$key」记录内容不完整或日期无效"
        }
    }
    val chars = data["chars"] as? Map<*, *> ?: return "缺少有效的每日一字"
    for ((day, value) in chars) {
        if (!date(day) || value !is Map<*, *> || (value["ch"] as? String).isNullOrBlank() ||
            value["reason"] !is String || !timestamp(value["updatedAt"])) return "每日一字记录不完整"
    }
    return null
}
