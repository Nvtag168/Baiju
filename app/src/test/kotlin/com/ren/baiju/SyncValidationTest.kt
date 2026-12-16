package com.ren.baiju

import org.junit.Assert.*
import org.junit.Test

class SyncValidationTest {
    private val entry = mapOf("id" to "a", "dateKey" to "2026-12-16", "body" to "",
        "title" to "标题", "createdAt" to 1L, "updatedAt" to 2L)
    private fun validate(vararg entries: Map<String, Any>) = checkPayload(mapOf(
        "entries" to entries.toList(), "chars" to emptyMap<String, Any>(),
        "letters" to emptyList<Any>(), "burns" to emptyList<Any>(), "flags" to emptyList<Any>()))

    @Test fun validEmptyBody() = assertNull(validate(entry))
    @Test fun rejectsDuplicate() = assertNotNull(validate(entry, entry))
    @Test fun rejectsIncomplete() {
        for (key in entry.keys) assertNotNull(validate(entry - key))
        assertNotNull(validate(entry + ("dateKey" to "2026-02-30")))
    }
}
