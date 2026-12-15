package com.ren.baiju

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * 数据层：为三端局域网同步留路。
 * - 所有记录 UUID 主键，不用自增号（三端各自写不撞号）
 * - created_at / updated_at / deleted 软删除
 * - change_log 变更日志，同步只推增量
 * - 界面只认 Repository，将来接同步只换实现不动界面
 */

data class DiaryEntry(
    val id: String, val dateKey: String, val title: String, val body: String,
    val createdAt: Long, val updatedAt: Long, val deleted: Int = 0
)

data class OneChar(val dateKey: String, val ch: String, val reason: String, val updatedAt: Long)

data class Letter(
    val id: String, val title: String, val body: String,
    val unlockAt: Long, val createdAt: Long, val updatedAt: Long, val deleted: Int = 0
)

data class BurnNote(
    val id: String, val body: String, val unlockAt: Long,
    val createdAt: Long, val deleted: Int = 0,
    /** 1 = 到期后选择留下，不再参与焚烧 */
    val kept: Int = 0
)

/**
 * 记忆浮现：某个地点某一天的一张照片。
 * placeKey 是「同一个地方」的判定依据 —— 经纬度取三位小数，约 110 米一格，
 * 同一栋楼、同一条街口会落进同一格，算作同一处。
 */
data class Memory(
    val id: String, val path: String,
    val lat: Double, val lng: Double,
    val place: String, val placeKey: String,
    val takenAt: Long, val note: String,
    val deleted: Int = 0
)

data class Flag(
    val id: String, val title: String, val dueDate: String,
    val done: Int, val createdAt: Long, val deleted: Int = 0
)

data class ChangeRecord(val entityId: String, val op: String, val at: Long)

/**
 * 一条记录归哪一天，只由这个函数说了算。
 *
 * 原来直接用系统日期，凌晨 1 点写就成了新的一天。现在先减掉设置里的偏移：
 * dayStart = 4，凌晨 4 点之前都还属于前一天 —— 「过了零点还在写，算昨天的」
 * 不是特例，就是这个减法。
 *
 * 已经写进库的 date_key 不会因此变动，日界线只影响之后新写的。
 */
private val DAY_FMT = SimpleDateFormat("yyyy-MM-dd", Locale.US)

fun dayKeyOf(ms: Long): String =
    DAY_FMT.format(Date(ms - Toggles.dayStart * 3600_000L))

/**
 * 今天到底是哪一天，做成一个可观察的值。
 *
 * 页面里读 [Day.key] 就会跟着跨点自己重组；不读的地方仍用 repo.todayKey()。
 * [roll] 在前台每分钟对一次表，跨点了就返回刚过去的那一天，好把它并成一则。
 */
object Day {
    var key by mutableStateOf(dayKeyOf(System.currentTimeMillis()))
        private set

    fun roll(): String? {
        val k = dayKeyOf(System.currentTimeMillis())
        if (k == key) return null
        val old = key
        key = k
        return old
    }

    /** 改了「一天从几点算起」之后立刻对表 */
    fun refresh() {
        key = dayKeyOf(System.currentTimeMillis())
    }
}

interface Repo {
    // 日记正文
    fun todayKey(): String
    fun entry(dateKey: String): DiaryEntry?
    /** 某一天写的全部日记，一天可以有多篇，按最后书写时间倒序 */
    fun entriesOfDay(dateKey: String): List<DiaryEntry>
    fun entryById(id: String): DiaryEntry?
    fun entries(limit: Int): List<DiaryEntry>
    /** 按日期写：当天已有第一篇就更新它（兼容老调用），没有就新建 */
    fun saveEntry(dateKey: String, title: String, body: String): String
    /** 按 id 写：改了哪篇就存哪篇，一天多篇也不会互相盖掉 */
    fun saveEntryById(id: String, title: String, body: String)
    /** 新开一条：同一天可以有多篇，每篇各有自己的 id */
    fun newEntry(dateKey: String, title: String, body: String): String
    /**
     * 把某一天的多篇并成一则：按 createdAt 升序拼正文，第一条为主，
     * 其余软删（deleted=1，不真删）。不足两篇返回 false。
     */
    fun mergeDay(dateKey: String): Boolean
    /** 启动时补一次：把过去所有「同一天多篇」都并掉，返回并了几组 */
    fun mergePastDays(): Int
    fun entryCount(): Int

    // 今日一字
    fun char(dateKey: String): OneChar?
    // 一年三百六十五次单查太碎，字墙一次把整张表取走
    fun charMap(): Map<String, String>
    fun saveChar(dateKey: String, ch: String, reason: String)
    /**
     * 抹掉某一天定下的字。
     * 老版本默认每日一字会往里塞「熬」这类字，那不是自己选的，得能清理；
     * 只动 one_char 这一行，当天的日记不碰。
     */
    fun deleteChar(dateKey: String)

    // 时光信件
    fun letters(): List<Letter>
    fun addLetter(title: String, body: String, unlockAt: Long): String
    // 烦恼焚化炉
    fun burns(): List<BurnNote>
    fun addBurn(body: String, unlockAt: Long): String
    /** 烧掉：软删除，界面按焚化动效演完再刷新 */
    fun deleteBurn(id: String)
    /** 到期后选择留下 */
    fun keepBurn(id: String)

    // 记忆浮现
    fun memories(): List<Memory>
    fun addMemory(path: String, lat: Double, lng: Double, place: String, placeKey: String, takenAt: Long, note: String): String
    fun updateMemoryNote(id: String, place: String, note: String)
    fun deleteMemory(id: String)
    // 打脸日历
    fun flags(): List<Flag>
    fun addFlag(title: String, dueDate: String): String
    fun toggleFlag(id: String, done: Int)

    // 同步相关
    fun pendingChanges(): List<ChangeRecord>

    // 示例数据：首次灌入生活化内容让界面饱满，可一键清空
    fun seedDemoIfEmpty(force: Boolean = false)
    /** 老版本的示例是随机 id，认不出来，这里给它们补上 demo- 前缀 */
    fun migrateDemoIds()
    /** 只清示例，自己写的一条不动 */
    fun clearDemo(): Int
    /** 现在还剩几条示例（给设置页显示，好对数目） */
    fun demoCount(): Int
    fun clearAll()

    // 同步：导出全部（含软删除），导入时按"谁新听谁"合并
    fun snapshotAll(): Map<String, Any>
    fun applySync(data: Map<*, *>)
}

private class Db(ctx: Context) : SQLiteOpenHelper(ctx.applicationContext, "diary.db", null, 4) {
    override fun onCreate(db: SQLiteDatabase) {
        // date_key 不再 UNIQUE：一天可以写多篇，靠 id 区分
        db.execSQL("CREATE TABLE entry (id TEXT PRIMARY KEY, date_key TEXT, title TEXT, body TEXT, created_at INTEGER, updated_at INTEGER, deleted INTEGER DEFAULT 0)")
        db.execSQL("CREATE INDEX idx_entry_date ON entry(date_key)")
        db.execSQL("CREATE TABLE one_char (date_key TEXT PRIMARY KEY, ch TEXT, reason TEXT, updated_at INTEGER)")
        db.execSQL("CREATE TABLE letter (id TEXT PRIMARY KEY, title TEXT, body TEXT, unlock_at INTEGER, created_at INTEGER, updated_at INTEGER, deleted INTEGER DEFAULT 0)")
        db.execSQL("CREATE TABLE burn (id TEXT PRIMARY KEY, body TEXT, unlock_at INTEGER, created_at INTEGER, deleted INTEGER DEFAULT 0, kept INTEGER DEFAULT 0)")
        db.execSQL("CREATE TABLE flag (id TEXT PRIMARY KEY, title TEXT, due_date TEXT, done INTEGER DEFAULT 0, created_at INTEGER, deleted INTEGER DEFAULT 0)")
        db.execSQL("CREATE TABLE memory (id TEXT PRIMARY KEY, path TEXT, lat REAL, lng REAL, place TEXT, place_key TEXT, taken_at INTEGER, note TEXT, deleted INTEGER DEFAULT 0, demo INTEGER DEFAULT 0)")
        db.execSQL("CREATE TABLE change_log (seq INTEGER PRIMARY KEY AUTOINCREMENT, entity_id TEXT, op TEXT, changed_at INTEGER, synced INTEGER DEFAULT 0)")
    }
    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {
        if (old < 2) {
            // 1 -> 2：entry 表去掉 date_key 的 UNIQUE，好让一天写多篇。数据先搬出来再搬回去。
            db.execSQL("ALTER TABLE entry RENAME TO entry_old")
            db.execSQL("CREATE TABLE entry (id TEXT PRIMARY KEY, date_key TEXT, title TEXT, body TEXT, created_at INTEGER, updated_at INTEGER, deleted INTEGER DEFAULT 0)")
            db.execSQL("INSERT INTO entry (id, date_key, title, body, created_at, updated_at, deleted) " +
                "SELECT id, date_key, title, body, created_at, updated_at, deleted FROM entry_old")
            db.execSQL("DROP TABLE entry_old")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_entry_date ON entry(date_key)")
        }
        if (old < 3) {
            // 2 -> 3：焚化炉加 kept（到期后选择留下），新增记忆浮现表
            db.execSQL("ALTER TABLE burn ADD COLUMN kept INTEGER DEFAULT 0")
            db.execSQL("CREATE TABLE IF NOT EXISTS memory (id TEXT PRIMARY KEY, path TEXT, lat REAL, lng REAL, place TEXT, place_key TEXT, taken_at INTEGER, note TEXT, deleted INTEGER DEFAULT 0)")
        }
        if (old < 4) {
            // 3 -> 4：记忆浮现加 demo 标记，跟「示例」那套两道锁对齐
            runCatching { db.execSQL("ALTER TABLE memory ADD COLUMN demo INTEGER DEFAULT 0") }
        }
    }
}

class SqlRepo(ctx: Context) : Repo {
    private val appCtx = ctx.applicationContext
    private val db = Db(ctx).writableDatabase
    private val prefs = appCtx.getSharedPreferences("diary_prefs", Context.MODE_PRIVATE)
    private val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    override fun todayKey(): String = dayKeyOf(System.currentTimeMillis())

    override fun entry(dateKey: String): DiaryEntry? {
        // 兼容老调用：返回当天最后写的那一篇
        return entriesOfDay(dateKey).firstOrNull()
    }
    override fun entriesOfDay(dateKey: String): List<DiaryEntry> {
        val c = db.query("entry", null, "date_key=? AND deleted=0", arrayOf(dateKey), null, null, "updated_at DESC")
        return c.use { val l = mutableListOf<DiaryEntry>(); while (it.moveToNext()) l.add(eRow(it)); l }
    }
    override fun entryById(id: String): DiaryEntry? {
        val c = db.query("entry", null, "id=? AND deleted=0", arrayOf(id), null, null, null)
        return c.use { if (it.moveToFirst()) eRow(it) else null }
    }
    override fun entries(limit: Int): List<DiaryEntry> {
        val c = db.query("entry", null, "deleted=0 AND (length(body)>0 OR length(title)>0)", null, null, null, "updated_at DESC", limit.toString())
        return c.use { val l = mutableListOf<DiaryEntry>(); while (it.moveToNext()) l.add(eRow(it)); l }
    }
    override fun saveEntry(dateKey: String, title: String, body: String): String {
        val now = System.currentTimeMillis()
        val exist = entriesOfDay(dateKey).firstOrNull()
        val cv = ContentValues().apply { put("title", title); put("body", body); put("updated_at", now) }
        val id: String
        if (exist == null) {
            id = UUID.randomUUID().toString()
            cv.put("id", id); cv.put("date_key", dateKey); cv.put("created_at", now); cv.put("deleted", 0)
            db.insert("entry", null, cv); log(id, "insert", now)
        } else {
            id = exist.id
            db.update("entry", cv, "id=?", arrayOf(id)); log(id, "update", now)
        }
        return id
    }
    override fun saveEntryById(id: String, title: String, body: String) {
        val now = System.currentTimeMillis()
        val cv = ContentValues().apply { put("title", title); put("body", body); put("updated_at", now) }
        db.update("entry", cv, "id=?", arrayOf(id))
        log(id, "update", now)
    }
    override fun newEntry(dateKey: String, title: String, body: String): String {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val cv = ContentValues().apply {
            put("id", id); put("date_key", dateKey); put("title", title); put("body", body)
            put("created_at", now); put("updated_at", now); put("deleted", 0)
        }
        db.insert("entry", null, cv); log(id, "insert", now)
        return id
    }
    override fun entryCount(): Int {
        val c = db.rawQuery("SELECT count(*) FROM entry WHERE deleted=0 AND (length(body)>0 OR length(title)>0)", null)
        return c.use { if (it.moveToFirst()) it.getInt(0) else 0 }
    }

    /**
     * 并一组。
     *
     * 第一条（写得最早的那篇）当主记录，正文按时间顺序拼，段间空一行；
     * 后面几篇如果有标题，标题也原样留成一段，不丢字、不加「11:20」这种前缀。
     * 被并掉的只置 deleted=1 —— 软删，合错了还能从库里捞回来。
     */
    override fun mergeDay(dateKey: String): Boolean {
        val list = entriesOfDay(dateKey).sortedBy { it.createdAt }
        if (list.size < 2) return false
        val main = list.first()
        val rest = list.drop(1)

        // 标题取最早的一个非空标题。如果它来自后面某一篇，那篇就不再把这个标题当正文重复一遍
        val titleOwner = if (main.title.isNotBlank()) main else rest.firstOrNull { it.title.isNotBlank() }
        val newTitle = titleOwner?.title ?: ""

        val sb = StringBuilder(main.body)
        rest.forEach { e ->
            if (sb.isNotEmpty()) sb.append("\n\n")
            if (e.title.isNotBlank() && e.id != titleOwner?.id) {
                sb.append(e.title).append("\n\n")
            }
            sb.append(e.body)
        }

        val now = System.currentTimeMillis()
        val latest = maxOf(main.updatedAt, rest.maxOf { it.updatedAt }, now)
        val cv = ContentValues().apply {
            put("title", newTitle)
            put("body", sb.toString())
            put("updated_at", latest)
        }
        db.update("entry", cv, "id=?", arrayOf(main.id))
        log(main.id, "update", now)
        rest.forEach { e ->
            db.execSQL("UPDATE entry SET deleted=1 WHERE id=?", arrayOf(e.id))
            log(e.id, "delete", now)
        }
        return true
    }

    override fun mergePastDays(): Int {
        val today = todayKey()
        val keys = mutableListOf<String>()
        db.rawQuery(
            "SELECT date_key FROM entry WHERE deleted=0 AND date_key < ? " +
                "AND (length(body)>0 OR length(title)>0) GROUP BY date_key HAVING COUNT(*)>1",
            arrayOf(today)
        ).use { c -> while (c.moveToNext()) keys.add(c.getString(0)) }
        var n = 0
        keys.forEach { if (mergeDay(it)) n++ }
        return n
    }

    override fun char(dateKey: String): OneChar? {
        val c = db.query("one_char", null, "date_key=?", arrayOf(dateKey), null, null, null)
        return c.use {
            if (it.moveToFirst()) OneChar(
                it.getString(it.getColumnIndexOrThrow("date_key")),
                it.getString(it.getColumnIndexOrThrow("ch")),
                it.getString(it.getColumnIndexOrThrow("reason")),
                it.getLong(it.getColumnIndexOrThrow("updated_at"))) else null
        }
    }
    override fun charMap(): Map<String, String> {
        val m = HashMap<String, String>()
        db.query("one_char", null, null, null, null, null, "date_key ASC").use { c ->
            while (c.moveToNext()) {
                val k = c.getString(c.getColumnIndexOrThrow("date_key"))
                val ch = c.getString(c.getColumnIndexOrThrow("ch"))
                if (!k.isNullOrBlank() && !ch.isNullOrBlank()) m[k] = ch.take(1)
            }
        }
        return m
    }

    override fun saveChar(dateKey: String, ch: String, reason: String) {
        val now = System.currentTimeMillis()
        val cv = ContentValues().apply { put("ch", ch); put("reason", reason); put("updated_at", now) }
        if (char(dateKey) == null) { cv.put("date_key", dateKey); db.insert("one_char", null, cv) }
        else db.update("one_char", cv, "date_key=?", arrayOf(dateKey))
        log("char:$dateKey", "upsert", now)
    }

    override fun deleteChar(dateKey: String) {
        val now = System.currentTimeMillis()
        db.delete("one_char", "date_key=?", arrayOf(dateKey))
        log("char:$dateKey", "delete", now)
    }

    override fun letters(): List<Letter> {
        val c = db.query("letter", null, "deleted=0", null, null, null, "unlock_at ASC")
        return c.use {
            val l = mutableListOf<Letter>()
            while (it.moveToNext()) l.add(Letter(
                it.getString(it.getColumnIndexOrThrow("id")),
                it.getString(it.getColumnIndexOrThrow("title")),
                it.getString(it.getColumnIndexOrThrow("body")),
                it.getLong(it.getColumnIndexOrThrow("unlock_at")),
                it.getLong(it.getColumnIndexOrThrow("created_at")),
                it.getLong(it.getColumnIndexOrThrow("updated_at"))))
            l
        }
    }
    override fun addLetter(title: String, body: String, unlockAt: Long): String {
        val now = System.currentTimeMillis(); val id = UUID.randomUUID().toString()
        val cv = ContentValues().apply {
            put("id", id); put("title", title); put("body", body); put("unlock_at", unlockAt)
            put("created_at", now); put("updated_at", now); put("deleted", 0)
        }
        db.insert("letter", null, cv); log(id, "insert", now); return id
    }

    override fun burns(): List<BurnNote> {
        val c = db.query("burn", null, "deleted=0", null, null, null, "created_at DESC")
        return c.use {
            val l = mutableListOf<BurnNote>()
            while (it.moveToNext()) l.add(BurnNote(
                it.getString(it.getColumnIndexOrThrow("id")),
                it.getString(it.getColumnIndexOrThrow("body")),
                it.getLong(it.getColumnIndexOrThrow("unlock_at")),
                it.getLong(it.getColumnIndexOrThrow("created_at")),
                0,
                it.getInt(it.getColumnIndexOrThrow("kept"))))
            l
        }
    }
    override fun addBurn(body: String, unlockAt: Long): String {
        val now = System.currentTimeMillis(); val id = UUID.randomUUID().toString()
        val cv = ContentValues().apply {
            put("id", id); put("body", body); put("unlock_at", unlockAt)
            put("created_at", now); put("deleted", 0); put("kept", 0)
        }
        db.insert("burn", null, cv); log(id, "insert", now); return id
    }
    override fun deleteBurn(id: String) {
        val now = System.currentTimeMillis()
        db.execSQL("UPDATE burn SET deleted=1 WHERE id=?", arrayOf(id))
        log(id, "delete", now)
    }
    override fun keepBurn(id: String) {
        val now = System.currentTimeMillis()
        db.execSQL("UPDATE burn SET kept=1 WHERE id=?", arrayOf(id))
        log(id, "update", now)
    }

    override fun memories(): List<Memory> {
        val c = db.query("memory", null, "deleted=0", null, null, null, "taken_at DESC")
        return c.use {
            val l = mutableListOf<Memory>()
            while (it.moveToNext()) l.add(Memory(
                it.getString(it.getColumnIndexOrThrow("id")),
                it.getString(it.getColumnIndexOrThrow("path")),
                it.getDouble(it.getColumnIndexOrThrow("lat")),
                it.getDouble(it.getColumnIndexOrThrow("lng")),
                it.getString(it.getColumnIndexOrThrow("place")),
                it.getString(it.getColumnIndexOrThrow("place_key")),
                it.getLong(it.getColumnIndexOrThrow("taken_at")),
                it.getString(it.getColumnIndexOrThrow("note"))))
            l
        }
    }
    override fun addMemory(path: String, lat: Double, lng: Double, place: String, placeKey: String, takenAt: Long, note: String): String {
        val now = System.currentTimeMillis(); val id = UUID.randomUUID().toString()
        val cv = ContentValues().apply {
            put("id", id); put("path", path); put("lat", lat); put("lng", lng)
            put("place", place); put("place_key", placeKey); put("taken_at", takenAt)
            put("note", note); put("deleted", 0); put("demo", 0)
        }
        db.insert("memory", null, cv); log(id, "insert", now); return id
    }
    override fun updateMemoryNote(id: String, place: String, note: String) {
        // 他改过地点或留言，这条就不再是示例（demo 置 0），清示例时不会把他改过的清掉
        db.execSQL("UPDATE memory SET place=?, note=?, demo=0 WHERE id=?", arrayOf(place, note, id))
        log(id, "update", System.currentTimeMillis())
    }
    override fun deleteMemory(id: String) {
        val now = System.currentTimeMillis()
        val c = db.query("memory", arrayOf("path"), "id=?", arrayOf(id), null, null, null)
        var path = ""
        c.use { if (it.moveToFirst()) path = it.getString(0) }
        db.execSQL("UPDATE memory SET deleted=1 WHERE id=?", arrayOf(id))
        log(id, "delete", now)
        if (path.isNotEmpty()) runCatching { java.io.File(path).delete() }
    }

    override fun flags(): List<Flag> {
        val c = db.query("flag", null, "deleted=0", null, null, null, "due_date ASC")
        return c.use {
            val l = mutableListOf<Flag>()
            while (it.moveToNext()) l.add(Flag(
                it.getString(it.getColumnIndexOrThrow("id")),
                it.getString(it.getColumnIndexOrThrow("title")),
                it.getString(it.getColumnIndexOrThrow("due_date")),
                it.getInt(it.getColumnIndexOrThrow("done")),
                it.getLong(it.getColumnIndexOrThrow("created_at"))))
            l
        }
    }
    override fun addFlag(title: String, dueDate: String): String {
        val now = System.currentTimeMillis(); val id = UUID.randomUUID().toString()
        val cv = ContentValues().apply {
            put("id", id); put("title", title); put("due_date", dueDate)
            put("done", 0); put("created_at", now); put("deleted", 0)
        }
        db.insert("flag", null, cv); log(id, "insert", now); return id
    }
    override fun toggleFlag(id: String, done: Int) {
        db.execSQL("UPDATE flag SET done=? WHERE id=?", arrayOf(done.toString(), id))
        log(id, "update", System.currentTimeMillis())
    }

    override fun pendingChanges(): List<ChangeRecord> {
        val c = db.query("change_log", null, "synced=0", null, null, null, "seq ASC")
        return c.use {
            val l = mutableListOf<ChangeRecord>()
            while (it.moveToNext()) l.add(ChangeRecord(
                it.getString(it.getColumnIndexOrThrow("entity_id")),
                it.getString(it.getColumnIndexOrThrow("op")),
                it.getLong(it.getColumnIndexOrThrow("changed_at"))))
            l
        }
    }

    private fun col(c: android.database.Cursor, name: String, default: Long = 0L): Long {
        val i = c.getColumnIndex(name)
        return if (i >= 0 && !c.isNull(i)) c.getLong(i) else default
    }
    private fun colStr(c: android.database.Cursor, name: String, default: String = ""): String {
        val i = c.getColumnIndex(name)
        return if (i >= 0 && !c.isNull(i)) c.getString(i) else default
    }
    private fun colInt(c: android.database.Cursor, name: String, default: Int = 0): Int {
        val i = c.getColumnIndex(name)
        return if (i >= 0 && !c.isNull(i)) c.getInt(i) else default
    }

    override fun snapshotAll(): Map<String, Any> {
        val out = mutableMapOf<String, Any>()
        // 日记（含软删除）
        val entries = mutableListOf<Map<String, Any>>()
        db.query("entry", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) entries.add(mapOf(
                "id" to colStr(c, "id"),
                "dateKey" to colStr(c, "date_key"),
                "title" to colStr(c, "title"),
                "body" to colStr(c, "body"),
                "createdAt" to col(c, "created_at"),
                "updatedAt" to col(c, "updated_at"),
                "deleted" to colInt(c, "deleted")
            ))
        }
        out["entries"] = entries
        // 今日一字
        val chars = mutableMapOf<String, Any>()
        db.query("one_char", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) chars[colStr(c, "date_key")] = mapOf(
                "ch" to colStr(c, "ch"),
                "reason" to colStr(c, "reason"),
                "updatedAt" to col(c, "updated_at")
            )
        }
        out["chars"] = chars
        // 信件
        val letters = mutableListOf<Map<String, Any>>()
        db.query("letter", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) letters.add(mapOf(
                "id" to colStr(c, "id"),
                "title" to colStr(c, "title"),
                "body" to colStr(c, "body"),
                "unlockAt" to col(c, "unlock_at"),
                "createdAt" to col(c, "created_at"),
                "updatedAt" to col(c, "updated_at", col(c, "created_at")),
                "deleted" to colInt(c, "deleted")
            ))
        }
        out["letters"] = letters
        // 焚化炉（表无 updated_at，用 created_at）
        val burns = mutableListOf<Map<String, Any>>()
        db.query("burn", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) burns.add(mapOf(
                "id" to colStr(c, "id"),
                "body" to colStr(c, "body"),
                "unlockAt" to col(c, "unlock_at"),
                "createdAt" to col(c, "created_at"),
                "updatedAt" to col(c, "updated_at", col(c, "created_at")),
                "deleted" to colInt(c, "deleted")
            ))
        }
        out["burns"] = burns
        // flag（表无 updated_at，用 created_at）
        val flags = mutableListOf<Map<String, Any>>()
        db.query("flag", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) flags.add(mapOf(
                "id" to colStr(c, "id"),
                "title" to colStr(c, "title"),
                "dueDate" to colStr(c, "due_date"),
                "done" to colInt(c, "done"),
                "createdAt" to col(c, "created_at"),
                "updatedAt" to col(c, "updated_at", col(c, "created_at")),
                "deleted" to colInt(c, "deleted")
            ))
        }
        out["flags"] = flags
        // 记忆浮现：把文件名（不含目录）一起带上，电脑端按这个名字取图
        val mems = mutableListOf<Map<String, Any>>()
        db.query("memory", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) {
                val p = colStr(c, "path")
                mems.add(mapOf(
                    "id" to colStr(c, "id"),
                    "file" to p.substringAfterLast('/'),
                    "lat" to col(c, "lat").toDouble(),
                    "lng" to col(c, "lng").toDouble(),
                    "place" to colStr(c, "place"),
                    "placeKey" to colStr(c, "place_key"),
                    "takenAt" to col(c, "taken_at"),
                    "note" to colStr(c, "note"),
                    "updatedAt" to col(c, "taken_at"),
                    "deleted" to colInt(c, "deleted"),
                    // 两道锁：demo 字段，或者 id 以 demo- 开头
                    "demo" to if (colInt(c, "demo") == 1 || colStr(c, "id").startsWith("demo-")) 1 else 0
                ))
            }
        }
        out["memories"] = mems
        return out
    }

    /**
     * 下载方向：以电脑为准，全量替换本机数据。
     *
     * 一次下载就是一笔事务：要么整份写进去，要么一条都不动。
     * 中途断网、回包半截、某一列类型不对，都会整批退回，不会留下「日记没了、信件还在」这种半套。
     */
    override fun applySync(data: Map<*, *>) {
        db.beginTransaction()
        try {
            applySyncLocked(data)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun applySyncLocked(data: Map<*, *>) {
        fun num(x: Any?, def: Long = 0L): Long = when (x) {
            is Number -> x.toLong()
            is String -> x.toLongOrNull() ?: def
            else -> def
        }
        fun str(x: Any?): String = x?.toString() ?: ""
        fun integer(x: Any?): Int = when (x) { is Number -> x.toInt(); is String -> x.toIntOrNull() ?: 0; else -> 0 }

        // 全量替换本机数据（简单可靠，避免跨端 id 不一致的合并坑）
        db.execSQL("DELETE FROM entry")
        db.execSQL("DELETE FROM one_char")
        db.execSQL("DELETE FROM letter")
        db.execSQL("DELETE FROM burn")
        db.execSQL("DELETE FROM flag")

        (data["entries"] as? List<*>)?.forEach { o ->
            val m = o as? Map<*, *> ?: return@forEach
            val cv = ContentValues().apply {
                put("id", str(m["id"]).ifEmpty { java.util.UUID.randomUUID().toString() })
                put("date_key", str(m["dateKey"]))
                put("title", str(m["title"]))
                put("body", str(m["body"]))
                put("created_at", num(m["createdAt"]))
                put("updated_at", num(m["updatedAt"]))
                put("deleted", integer(m["deleted"]))
            }
            db.insertWithOnConflict("entry", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
        (data["chars"] as? Map<*, *>)?.forEach { (k, v) ->
            val m = v as? Map<*, *> ?: return@forEach
            val cv = ContentValues().apply {
                put("date_key", k.toString())
                put("ch", str(m["ch"]))
                put("reason", str(m["reason"]))
                put("updated_at", num(m["updatedAt"]))
            }
            db.insert("one_char", null, cv)
        }
        (data["letters"] as? List<*>)?.forEach { o ->
            val m = o as? Map<*, *> ?: return@forEach
            val cv = ContentValues().apply {
                put("id", str(m["id"]).ifEmpty { java.util.UUID.randomUUID().toString() })
                put("title", str(m["title"])); put("body", str(m["body"]))
                put("unlock_at", num(m["unlockAt"])); put("created_at", num(m["createdAt"]))
                put("updated_at", num(m["updatedAt"], num(m["createdAt"]))); put("deleted", integer(m["deleted"]))
            }
            db.insert("letter", null, cv)
        }
        (data["burns"] as? List<*>)?.forEach { o ->
            val m = o as? Map<*, *> ?: return@forEach
            val cv = ContentValues().apply {
                put("id", str(m["id"]).ifEmpty { java.util.UUID.randomUUID().toString() })
                put("body", str(m["body"])); put("unlock_at", num(m["unlockAt"]))
                put("created_at", num(m["createdAt"])); put("deleted", integer(m["deleted"]))
            }
            db.insert("burn", null, cv)
        }
        (data["flags"] as? List<*>)?.forEach { o ->
            val m = o as? Map<*, *> ?: return@forEach
            val cv = ContentValues().apply {
                put("id", str(m["id"]).ifEmpty { java.util.UUID.randomUUID().toString() })
                put("title", str(m["title"])); put("due_date", str(m["dueDate"]))
                put("done", integer(m["done"])); put("created_at", num(m["createdAt"])); put("deleted", integer(m["deleted"]))
            }
            db.insert("flag", null, cv)
        }
        // 记忆浮现：不清表，按 id 覆盖。照片本身在电脑上，本机没有文件的就只留记录
        (data["memories"] as? List<*>)?.forEach { o ->
            val m = o as? Map<*, *> ?: return@forEach
            val id = str(m["id"])
            if (id.isEmpty()) return@forEach
            val file = str(m["file"])
            val path = if (file.isEmpty()) "" else java.io.File(java.io.File(appCtx.filesDir, "memories"), file).absolutePath
            val cv = ContentValues().apply {
                put("id", id); put("path", path)
                put("lat", (m["lat"] as? Number)?.toDouble() ?: 0.0)
                put("lng", (m["lng"] as? Number)?.toDouble() ?: 0.0)
                put("place", str(m["place"])); put("place_key", str(m["placeKey"]))
                put("taken_at", num(m["takenAt"])); put("note", str(m["note"]))
                put("deleted", integer(m["deleted"])); put("demo", integer(m["demo"]))
            }
            db.insertWithOnConflict("memory", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    override fun migrateDemoIds() {
        if (prefs.getBoolean("demo_id_migrated", false)) return
        // 老版本示例是随机 UUID，但标题和正文是我们自己写的那 12 篇，认出来补上 demo- 前缀
        val sample = mapOf(
            "风把梧桐叶吹到窗台上" to "demo-en-1",
            "雪落在食堂的塑料棚上" to "demo-en-2",
            "一整天没有和人说话" to "demo-en-3",
            "月末，卡里还剩 214" to "demo-en-4",
            "四楼最里面那排" to "demo-en-5",
            "六级成绩出了" to "demo-en-6",
            "终于把被子晒了" to "demo-en-7",
            "和妈妈打电话" to "demo-en-8",
            "一个人吃了火锅" to "demo-en-9",
            "期中成绩出来了" to "demo-en-10",
            "图书馆闭馆的那天" to "demo-en-11",
            "开始写这个日记" to "demo-en-12"
        )
        sample.forEach { (title, demoId) ->
            val c = db.query("entry", arrayOf("id"), "title=? AND id NOT LIKE 'demo-%'", arrayOf(title), null, null, null)
            val ids = mutableListOf<String>()
            c.use { while (it.moveToNext()) ids.add(it.getString(0)) }
            if (ids.isNotEmpty()) {
                // 挪成 demo id（如果那个 id 已经被占了就先删掉新的这条占位）
                db.execSQL("DELETE FROM entry WHERE id=?", arrayOf(demoId))
                db.execSQL("UPDATE entry SET id=? WHERE id=?", arrayOf(demoId, ids.first()))
            }
        }
        // 信件、焚烧炉、flag 同理
        mapOf(
            "写给毕业那天的你" to "demo-lt-1",
            "如果这学期挂了科" to "demo-lt-2"
        ).forEach { (title, demoId) ->
            val c = db.query("letter", arrayOf("id"), "title=? AND id NOT LIKE 'demo-%'", arrayOf(title), null, null, null)
            val ids = mutableListOf<String>(); c.use { while (it.moveToNext()) ids.add(it.getString(0)) }
            if (ids.isNotEmpty()) {
                db.execSQL("DELETE FROM letter WHERE id=?", arrayOf(demoId))
                db.execSQL("UPDATE letter SET id=? WHERE id=?", arrayOf(demoId, ids.first()))
            }
        }
        mapOf(
            "怕这学期绩点掉下去，怕跟家里说。怕自己其实没有以为的那么能扛。" to "demo-bn-1",
            "跟室友那句没说出口的话，算了，烂在心里。" to "demo-bn-2"
        ).forEach { (body, demoId) ->
            val c = db.query("burn", arrayOf("id"), "body=? AND id NOT LIKE 'demo-%'", arrayOf(body), null, null, null)
            val ids = mutableListOf<String>(); c.use { while (it.moveToNext()) ids.add(it.getString(0)) }
            if (ids.isNotEmpty()) {
                db.execSQL("DELETE FROM burn WHERE id=?", arrayOf(demoId))
                db.execSQL("UPDATE burn SET id=? WHERE id=?", arrayOf(demoId, ids.first()))
            }
        }
        mapOf(
            "这周每天 12 点前睡" to "demo-fg-1",
            "每周去两次操场" to "demo-fg-2"
        ).forEach { (title, demoId) ->
            val c = db.query("flag", arrayOf("id"), "title=? AND id NOT LIKE 'demo-%'", arrayOf(title), null, null, null)
            val ids = mutableListOf<String>(); c.use { while (it.moveToNext()) ids.add(it.getString(0)) }
            if (ids.isNotEmpty()) {
                db.execSQL("DELETE FROM flag WHERE id=?", arrayOf(demoId))
                db.execSQL("UPDATE flag SET id=? WHERE id=?", arrayOf(demoId, ids.first()))
            }
        }
        prefs.edit().putBoolean("demo_id_migrated", true).apply()
    }

    override fun seedDemoIfEmpty(force: Boolean) {
        if (force) {
            // 重新载入示例：只把被清掉的示例补回来，自己写的一条不动
            seedDemoRows()
            prefs.edit().putBoolean("demo_seeded", true).apply()
            return
        }
        if (prefs.getBoolean("demo_seeded", false)) {
            // 老用户：记忆浮现是后加的，之前那批示例里没有它，这里单独补一次
            if (!prefs.getBoolean("demo_mem_seeded", false)) {
                seedDemoMemories(System.currentTimeMillis())
                prefs.edit().putBoolean("demo_mem_seeded", true).apply()
            }
            return
        }
        if (entryCount() > 0) { prefs.edit().putBoolean("demo_seeded", true).apply(); return }
        seedDemoRows()
        prefs.edit().putBoolean("demo_seeded", true).putBoolean("demo_mem_seeded", true).apply()
    }

    /** 示例数据带 demo- 前缀的固定 id，方便「只清示例」和「补回来」都认得出来 */
    private fun seedDemoRows() {
        val now = System.currentTimeMillis()
        fun keyDaysAgo(d: Int): String {
            val c = java.util.Calendar.getInstance()
            c.add(java.util.Calendar.DAY_OF_MONTH, -d)
            return fmt.format(Date(c.timeInMillis))
        }
        fun hasEntry(id: String): Boolean {
            val c = db.query("entry", arrayOf("id"), "id=?", arrayOf(id), null, null, null)
            return c.use { it.moveToFirst() }
        }
        fun hasLetter(id: String): Boolean {
            val c = db.query("letter", arrayOf("id"), "id=?", arrayOf(id), null, null, null)
            return c.use { it.moveToFirst() }
        }
        fun hasBurn(id: String): Boolean {
            val c = db.query("burn", arrayOf("id"), "id=?", arrayOf(id), null, null, null)
            return c.use { it.moveToFirst() }
        }
        fun hasFlag(id: String): Boolean {
            val c = db.query("flag", arrayOf("id"), "id=?", arrayOf(id), null, null, null)
            return c.use { it.moveToFirst() }
        }

        val demos = listOf(
            Triple(0, "风把梧桐叶吹到窗台上", "下午在图书馆坐了一整个下午，空调开得太足，手一直是凉的。那本《社会学的想象力》看到第三页，还是没懂。合上书的时候，窗外的天已经暗了。"),
            Triple(1, "雪落在食堂的塑料棚上", "下雪了。食堂门口那块塑料棚被压得往下坠，有人伸手去托。打了一份红烧肉，今天的米饭偏硬。晚上要和组里开会，不想去。"),
            Triple(2, "一整天没有和人说话", "除了买饭时说了句「要这个」，一整天没开口。也不是不开心，就是没什么想说的。看了两集剧，睡了个很长的午觉。"),
            Triple(3, "月末，卡里还剩 214", "这个月花得比上个月少一点。记账记了 28 天，最大一笔是买书，一百六。想吃顿好的，但看了看余额，算了。"),
            Triple(5, "四楼最里面那排", "还是坐在老位置。对面的人一直在写公式，写了撕，撕了写。我看了他半小时，自己的书一页没翻。"),
            Triple(6, "六级成绩出了", "没过，差 11 分。说不难受是假的。但也没到崩溃，就是坐在宿舍床上发了会儿呆。明天开始背单词吧，这次认真的。"),
            Triple(8, "终于把被子晒了", "太阳很好，把被子抱到天台晒了一下午。收回来的时候有股阳光的味道，晚上盖着特别踏实。这种小事居然让我高兴了很久。"),
            Triple(10, "和妈妈打电话", "聊了二十分钟，没什么大事，就是问吃了没、冷不冷。她说家里下雪了。挂了电话有点想家，又说不清想什么。"),
            Triple(12, "一个人吃了火锅", "鼓起勇气一个人去吃了火锅，服务员问几位的时候愣了一下。但吃到后来就无所谓了，还挺爽的。下次还来。"),
            Triple(15, "期中成绩出来了", "高数比我预想的好，专业课一般。总的来说还行。最近焦虑的那些，好像大半是白担心了。"),
            Triple(18, "图书馆闭馆的那天", "期末周最后一天，图书馆坐满了人。十点闭馆，大家一起往外走，走廊里全是脚步声。有种奇怪的仪式感。"),
            Triple(22, "开始写这个日记", "朋友说写日记好，我就试试。不知道能坚持几天。先记下今天：普通的一天，没什么特别的，但决定开始了。")
        )
        demos.forEachIndexed { i, (d, title, body) ->
            val id = "demo-en-${i + 1}"
            if (hasEntry(id)) return@forEachIndexed
            val cv = ContentValues().apply {
                put("id", id)
                put("date_key", keyDaysAgo(d))
                put("title", title); put("body", body)
                put("created_at", now - d * 86400000L)
                put("updated_at", now - d * 86400000L)
                put("deleted", 0)
            }
            db.insert("entry", null, cv)
        }
        // 今日一字：熬
        if (char(fmt.format(Date())) == null) {
            val cvChar = ContentValues().apply {
                put("date_key", fmt.format(Date())); put("ch", "熬"); put("reason", "期末周，大家都在熬。")
                put("updated_at", now)
            }
            db.insert("one_char", null, cvChar)
        }
        // 时光信件
        listOf(
            listOf("demo-lt-1", "写给毕业那天的你", "希望你没有变成自己讨厌的大人。希望你还记得今天为什么坐在这里。", "200"),
            listOf("demo-lt-2", "如果这学期挂了科", "那也没关系，重来一次就是。别把它当世界末日。", "37")
        ).forEach { row ->
            val id = row[0]; val title = row[1]; val body = row[2]; val days = row[3].toInt()
            if (hasLetter(id)) return@forEach
            val cv = ContentValues().apply {
                put("id", id); put("title", title); put("body", body)
                put("unlock_at", now + days * 86400000L); put("created_at", now)
                put("updated_at", now); put("deleted", 0)
            }
            db.insert("letter", null, cv)
        }
        // 焚化炉：一条已经到期（能演示「打开后决定烧还是留」），一条还锁着
        listOf(listOf("demo-bn-1", "怕这学期绩点掉下去，怕跟家里说。怕自己其实没有以为的那么能扛。", "0"),
               listOf("demo-bn-2", "跟室友那句没说出口的话，算了，烂在心里。", "5")).forEach { row ->
            val id = row[0]; val body = row[1]; val days = row[2].toInt()
            if (hasBurn(id)) return@forEach
            val cv = ContentValues().apply {
                put("id", id); put("body", body)
                put("unlock_at", now + days * 86400000L); put("created_at", now); put("deleted", 0)
            }
            db.insert("burn", null, cv)
        }
        // 打脸日历
        listOf(listOf("demo-fg-1", "这周每天 12 点前睡", keyDaysAgo(0)),
               listOf("demo-fg-2", "每周去两次操场", keyDaysAgo(20))).forEach { row ->
            val id = row[0]; val title = row[1]; val due = row[2]
            if (hasFlag(id)) return@forEach
            val cv = ContentValues().apply {
                put("id", id); put("title", title); put("due_date", due)
                put("done", 0); put("created_at", now); put("deleted", 0)
            }
            db.insert("flag", null, cv)
        }
        // 记忆浮现：两张示例照片
        seedDemoMemories(now)
    }

    /** 记忆浮现的示例：图片从 assets 复制到 files/memories，文件名跟电脑端一致，两台机器取同一张图。
     *  按 id 一条条判断，只补缺的，绝不重复。 */
    private fun seedDemoMemories(now: Long) {
        val memDir = java.io.File(appCtx.filesDir, "memories")
        if (!memDir.exists()) memDir.mkdirs()
        // 老版本留下的两条示例 id 没有 demo- 前缀，挪成新的，免得同一张照片出现两遍
        listOf("m-w1" to "demo-mw-1", "m-a1" to "demo-ma-1").forEach { (oldId, newId) ->
            val hasNew = db.query("memory", arrayOf("id"), "id=?", arrayOf(newId), null, null, null).use { it.moveToFirst() }
            val hasOld = db.query("memory", arrayOf("id"), "id=?", arrayOf(oldId), null, null, null).use { it.moveToFirst() }
            if (hasOld) {
                if (hasNew) db.execSQL("DELETE FROM memory WHERE id=?", arrayOf(oldId))
                else db.execSQL("UPDATE memory SET id=?, demo=1 WHERE id=?", arrayOf(newId, oldId))
            }
        }
        fun ensurePhoto(name: String): String {
            val out = java.io.File(memDir, name)
            if (!out.exists() || out.length() == 0L) {
                runCatching {
                    appCtx.assets.open("demo/$name").use { ins ->
                        out.outputStream().use { os -> ins.copyTo(os) }
                    }
                }
            }
            return out.absolutePath
        }
        listOf(
            listOf("demo-mw-1", "w1.jpg", "树全秃了，地上有点雪。", (30L * 86400000L).toString()),
            listOf("demo-ma-1", "a1.jpg", "第一次在这儿拍，路上全是落叶。", (180L * 86400000L).toString())
        ).forEach { row ->
            val id = row[0]; val file = row[1]; val note = row[2]; val ago = row[3].toLong()
            val c = db.query("memory", arrayOf("id"), "id=?", arrayOf(id), null, null, null)
            val exists = c.use { it.moveToFirst() }
            if (exists) return@forEach
            val cv = ContentValues().apply {
                put("id", id); put("path", ensurePhoto(file))
                put("lat", 31.8163); put("lng", 117.2741)
                put("place", "安徽大学 · 龙河校区西门"); put("place_key", "31.816,117.274")
                put("taken_at", now - ago); put("note", note); put("deleted", 0); put("demo", 1)
            }
            db.insert("memory", null, cv)
        }
    }

    override fun clearDemo(): Int {
        // 只删示例（id 是 demo- 开头的），自己写的一条不动。
        // 记忆浮现的示例也要清，不然照片留着看着像没清干净；图片文件不删，重载时直接复用。
        var n = 0
        listOf("entry", "letter", "burn", "flag", "memory").forEach { table ->
            // 两道锁：id 以 demo- 开头，或者 demo 字段等于 1。对上任意一道就算示例
            val demoCol = if (table == "memory") " OR demo=1" else ""
            val c = db.query(table, arrayOf("id"), "id LIKE 'demo-%'$demoCol", null, null, null, null)
            val ids = mutableListOf<String>()
            c.use { while (it.moveToNext()) ids.add(it.getString(0)) }
            n += ids.size
            db.execSQL("DELETE FROM $table WHERE id LIKE 'demo-%'$demoCol")
        }
        val before = char(fmt.format(Date()))
        if (before != null) {
            // 今日一字如果是示例那个「熬」，也一起清掉
            db.execSQL("DELETE FROM one_char WHERE ch='熬'")
            n += 1
        }
        prefs.edit().putBoolean("demo_seeded", true).putBoolean("demo_mem_seeded", true).apply()
        return n
    }

    override fun demoCount(): Int {
        var n = 0
        listOf("entry", "letter", "burn", "flag", "memory").forEach { table ->
            val demoCol = if (table == "memory") " OR demo=1" else ""
            db.rawQuery("SELECT COUNT(*) FROM $table WHERE id LIKE 'demo-%'$demoCol", null).use {
                if (it.moveToFirst()) n += it.getInt(0)
            }
        }
        // 今日一字的示例是那个「熬」，本机没有 demo 列，按字认
        db.rawQuery("SELECT COUNT(*) FROM one_char WHERE ch='熬'", null).use {
            if (it.moveToFirst()) n += it.getInt(0)
        }
        return n
    }

    override fun clearAll() {
        // 照片文件也一起删掉，免得剩下孤儿图占空间
        runCatching {
            val c = db.query("memory", arrayOf("path"), null, null, null, null, null)
            c.use { while (it.moveToNext()) runCatching { java.io.File(it.getString(0)).delete() } }
        }
        db.execSQL("DELETE FROM entry")
        db.execSQL("DELETE FROM one_char")
        db.execSQL("DELETE FROM letter")
        db.execSQL("DELETE FROM burn")
        db.execSQL("DELETE FROM flag")
        db.execSQL("DELETE FROM memory")
        db.execSQL("DELETE FROM change_log")
        prefs.edit().putBoolean("demo_seeded", true).apply()
    }

    private fun log(id: String, op: String, at: Long) {
        val cv = ContentValues().apply {
            put("entity_id", id); put("op", op); put("changed_at", at); put("synced", 0)
        }
        db.insert("change_log", null, cv)
    }

    private fun eRow(c: android.database.Cursor) = DiaryEntry(
        c.getString(c.getColumnIndexOrThrow("id")),
        c.getString(c.getColumnIndexOrThrow("date_key")),
        c.getString(c.getColumnIndexOrThrow("title")),
        c.getString(c.getColumnIndexOrThrow("body")),
        c.getLong(c.getColumnIndexOrThrow("created_at")),
        c.getLong(c.getColumnIndexOrThrow("updated_at")))
}

object Store {
    @Volatile private var instance: Repo? = null
    fun get(ctx: Context): Repo = instance ?: synchronized(this) {
        instance ?: SqlRepo(ctx).also { it.migrateDemoIds(); it.seedDemoIfEmpty(); instance = it }
    }
}

fun firstLine(text: String): String = text.lineSequence().firstOrNull { it.isNotBlank() }?.trim() ?: ""

fun dateLabel(dateKey: String): String {
    val p = dateKey.split("-")
    return if (p.size == 3) "${p[1].toIntOrNull() ?: ""}月${p[2].toIntOrNull() ?: ""}日" else dateKey
}

/** 最后书写时间的说法：今天/昨天只写几点，更早写日期 */
fun writtenLabel(ms: Long): String {
    if (ms <= 0) return ""
    val now = java.util.Calendar.getInstance()
    val t = java.util.Calendar.getInstance().apply { timeInMillis = ms }
    val hm = String.format("%02d:%02d", t.get(java.util.Calendar.HOUR_OF_DAY), t.get(java.util.Calendar.MINUTE))
    fun sameDay(a: java.util.Calendar, b: java.util.Calendar) =
        a.get(java.util.Calendar.YEAR) == b.get(java.util.Calendar.YEAR) &&
        a.get(java.util.Calendar.DAY_OF_YEAR) == b.get(java.util.Calendar.DAY_OF_YEAR)
    if (sameDay(now, t)) return "今天 $hm"
    val y = (now.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_MONTH, -1) }
    if (sameDay(y, t)) return "昨天 $hm"
    return String.format("%d.%02d.%02d %s",
        t.get(java.util.Calendar.YEAR), t.get(java.util.Calendar.MONTH) + 1,
        t.get(java.util.Calendar.DAY_OF_MONTH), hm)
}

