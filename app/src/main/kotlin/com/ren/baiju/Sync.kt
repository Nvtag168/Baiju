package com.ren.baiju

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.URL
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * 手机端同步：连电脑数据中心（同一 WiFi）。
 * - 上传：把本机全量数据发给电脑，按"谁新听谁"合并
 * - 下载：从电脑拉全量数据，按"谁新听谁"合并进本机
 */
object Sync {
    // 上传公开仓库前把口令和内网 IP 换成占位符；你本机的真实值存在手机 SharedPreferences 里，不受影响
    const val DEFAULT_TOKEN = "CHANGEME_TOKEN"

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("sync_prefs", Context.MODE_PRIVATE)

    fun getHost(ctx: Context): String = prefs(ctx).getString("host", "0.0.0.0") ?: "0.0.0.0"
    fun setHost(ctx: Context, host: String) { prefs(ctx).edit().putString("host", host.trim()).apply() }
    fun getToken(ctx: Context): String = prefs(ctx).getString("token", DEFAULT_TOKEN) ?: DEFAULT_TOKEN
    fun setToken(ctx: Context, token: String) { prefs(ctx).edit().putString("token", token.trim()).apply() }

    /** 把用户输入（IP 或完整地址）规整成 base URL */
    fun normalizeHost(input: String): String {
        var h = input.trim()
        if (h.isEmpty()) return ""
        if (!h.startsWith("http://") && !h.startsWith("https://")) h = "http://$h"
        h = h.trimEnd('/')
        // 用户可能只填 IP，也可能带了 :8731
        if (!h.contains(":8731")) {
            // http://xxx -> http://xxx:8731
            val idx = h.indexOf("//")
            h = if (idx >= 0) h.substring(0, idx + 2) + h.substring(idx + 2) + ":8731"
                else h + ":8731"
        }
        return h
    }

    sealed class Result {
        data class Ok(val msg: String) : Result()
        data class Fail(val msg: String) : Result()
    }

    private fun base(ctx: Context): String = normalizeHost(getHost(ctx))

    /** 取手机当前所有 IPv4 的网段前缀（WiFi/热点/移动数据都算） */
    private fun myIpPrefixes(): List<String> {
        val out = mutableListOf<String>()
        try {
            val enums = NetworkInterface.getNetworkInterfaces() ?: return out
            while (enums.hasMoreElements()) {
                val ni = enums.nextElement()
                if (!ni.isUp || ni.isLoopback) continue
                val addrs = ni.inetAddresses ?: continue
                while (addrs.hasMoreElements()) {
                    val a = addrs.nextElement()
                    if (a is Inet4Address && !a.isLoopbackAddress) {
                        val ip = a.hostAddress ?: continue
                        val parts = ip.split(".")
                        if (parts.size == 4) {
                            val prefix = parts.take(3).joinToString(".") + "."
                            if (!out.contains(prefix)) out.add(prefix)
                        }
                    }
                }
            }
        } catch (e: Exception) {}
        return out
    }

    /** 自动发现局域网里的电脑数据中心：扫本机所有网段 1..254，找到就填好地址 */
    suspend fun discover(ctx: Context): Result = withContext(Dispatchers.IO) {
        val prefixes = myIpPrefixes()
        if (prefixes.isEmpty()) return@withContext Result.Fail("没读到手机 IP，先连上 WiFi 或热点")
        val found = coroutineScope {
            prefixes.flatMap { prefix ->
                (1..254).map { i ->
                    async(Dispatchers.IO) {
                        val ip = "$prefix$i"
                        try {
                            val conn = URL("http://$ip:8731/api/ping").openConnection() as HttpURLConnection
                            conn.connectTimeout = 500; conn.readTimeout = 500
                            val ok = conn.responseCode == 200
                            conn.disconnect()
                            if (ok) ip else null
                        } catch (e: Exception) { null }
                    }
                }
            }.awaitAll().firstOrNull { it != null }
        }
        if (found != null) {
            setHost(ctx, found)
            Result.Ok("找到电脑：$found")
        } else {
            Result.Fail("没找到电脑，确认电脑端已启动且连同一热点")
        }
    }

    /** 测试连接：ping */
    suspend fun ping(ctx: Context): Result = withContext(Dispatchers.IO) {
        try {
            val b = base(ctx)
            if (b.isEmpty()) return@withContext Result.Fail("还没填电脑地址")
            val conn = URL("$b/api/ping").openConnection() as HttpURLConnection
            conn.connectTimeout = 5000; conn.readTimeout = 5000
            val code = conn.responseCode
            conn.disconnect()
            if (code == 200) Result.Ok("连上了") else Result.Fail("连接失败($code)")
        } catch (e: Exception) {
            Result.Fail("连不上：${e.message ?: "未知错误"}")
        }
    }

    /** 上传：把本机快照发给电脑，再把记忆浮现的照片一张张传上去 */
    suspend fun upload(ctx: Context, repo: Repo): Result = withContext(Dispatchers.IO) {
        try {
            val b = base(ctx)
            if (b.isEmpty()) return@withContext Result.Fail("还没填电脑地址")
            val payload = JSONObject().apply {
                put("action", "upload")
                put("data", JSONObject(repo.snapshotAll()))
            }
            val json = payload.toString()
            val conn = URL("$b/api/upload").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 8000; conn.readTimeout = 8000
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("X-Token", getToken(ctx))
            conn.doOutput = true
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(json); it.flush() }
            val code = conn.responseCode
            val respText = if (code == 200) conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() } else ""
            conn.disconnect()
            if (code != 200) return@withContext Result.Fail("上传失败($code)，检查口令")

            // 电脑回执：它到底收到几条——出了问题不用猜
            val got = try { JSONObject(respText).optJSONObject("got") } catch (e: Exception) { null }
            val entGot = got?.optInt("entries", -1) ?: -1
            val memGot = got?.optInt("memories", -1) ?: -1

            val mems = repo.memories()
            val shots = pushPhotos(ctx, repo, b)
            when {
                memGot == 0 && mems.isEmpty() ->
                    Result.Ok("已上传到电脑：日记 ${if (entGot >= 0) entGot else "?"} 篇。这台手机里还没有拍过记忆浮现的照片")
                memGot == 0 ->
                    Result.Ok("已上传到电脑：日记 ${if (entGot >= 0) entGot else "?"} 篇。可手机上有 ${mems.size} 条记忆，电脑一条也没收到")
                memGot > 0 ->
                    Result.Ok("已上传到电脑：日记 ${if (entGot >= 0) entGot else "?"} 篇、记忆 $memGot 条，照片 $shots 张")
                else ->
                    Result.Ok("已上传到电脑，记忆 $memGot 条，照片 $shots 张")
            }
        } catch (e: Exception) {
            Result.Fail("上传失败：${e.message ?: "未知错误"}")
        }
    }

    /** 记忆浮现的照片：压到最长边 1600 再传，几十张也不会卡很久 */
    private fun pushPhotos(ctx: Context, repo: Repo, base: String): Int {
        var n = 0
        for (m in repo.memories()) {
            val f = File(m.path)
            if (!f.exists() || f.length() == 0L) continue
            try {
                val b64 = Base64.encodeToString(shrink(f), Base64.NO_WRAP)
                val payload = JSONObject().apply {
                    put("action", "photo")
                    put("name", f.name)
                    put("data", b64)
                }
                val conn = URL("$base/api/photo").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 8000; conn.readTimeout = 20000
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.setRequestProperty("X-Token", getToken(ctx))
                conn.doOutput = true
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()); it.flush() }
                val code = conn.responseCode
                conn.disconnect()
                if (code == 200) n++
            } catch (e: Exception) {
                // 一张传失败不影响别的
            }
        }
        return n
    }

    /**
     * 下载时把电脑上有、本机缺的照片拉回来。
     * applySync 只写了记录（files/memories/<file> 路径），文件本身不会自己出现。
     * 对每个记忆条目：本机文件在就跳过；缺的按文件名 GET /photos/<name> 取回写盘。
     */
    private fun pullPhotos(ctx: Context, repo: Repo, base: String): Int {
        var n = 0
        val dir = File(ctx.filesDir, "memories")
        for (m in repo.memories()) {
            if (m.path.isEmpty()) continue
            val f = File(m.path)
            if (f.exists() && f.length() > 0L) continue
            val name = f.name
            if (name.isBlank()) continue
            try {
                val conn = URL("$base/photos/$name").openConnection() as HttpURLConnection
                conn.connectTimeout = 8000; conn.readTimeout = 20000
                conn.setRequestProperty("X-Token", getToken(ctx))
                val code = conn.responseCode
                if (code == 200) {
                    val bytes = conn.inputStream.use { it.readBytes() }
                    conn.disconnect()
                    if (bytes.isNotEmpty()) {
                        dir.mkdirs()
                        File(dir, name).writeBytes(bytes)
                        n++
                    }
                } else {
                    conn.disconnect()
                }
            } catch (e: Exception) {
                // 一张失败不影响别的，下次同步再试
            }
        }
        return n
    }

    private fun shrink(f: File): ByteArray {
        val probe = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, probe)
        var scale = 1
        while (maxOf(probe.outWidth, probe.outHeight) / scale > 1600) scale *= 2
        val bmp = BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = scale })
            ?: return f.readBytes()
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 78, out)
        bmp.recycle()
        return out.toByteArray()
    }

    /** 下载：从电脑拉全量并覆盖进本机（覆盖前备份，写库整笔生效） */
    suspend fun download(ctx: Context, repo: Repo): Result = withContext(Dispatchers.IO) {
        try {
            val b = base(ctx)
            if (b.isEmpty()) return@withContext Result.Fail("还没填电脑地址")
            val conn = URL("$b/api/download").openConnection() as HttpURLConnection
            conn.connectTimeout = 8000; conn.readTimeout = 8000
            conn.setRequestProperty("X-Token", getToken(ctx))
            val code = conn.responseCode
            if (code != 200) { conn.disconnect(); return@withContext Result.Fail("下载失败($code)，检查口令") }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val obj = JSONObject(text)
            val dataObj = obj.getJSONObject("data")
            val map = jsonToMap(dataObj)

            // 回包自检：下载是整份覆盖，缺数据就一条都不写
            checkPayload(map)?.let { why ->
                return@withContext Result.Fail("$why，会覆盖本机，已取消")
            }

            // 先把本机存一份：备份没写成，这次就不下载
            backupBeforeDownload(ctx, repo)
                ?: return@withContext Result.Fail("本机备份没写成（存储空间不足？），已取消下载，本机数据没动")

            // 写库在 IO 线程，不占主线程；applySync 内部是一笔事务，出错整批回滚
            try {
                repo.applySync(map)
            } catch (e: Exception) {
                return@withContext Result.Fail("写库失败，已整批回滚，本机数据没动：${e.message ?: "未知错误"}")
            }

            // 把电脑上有的照片、本机缺的拉回来：记录里只有文件名，图本体存在电脑 photos/ 里
            val pulled = pullPhotos(ctx, repo, b)
            if (pulled > 0)
                Result.Ok("已从电脑同步下来，照片补回 $pulled 张")
            else
                Result.Ok("已从电脑同步下来")
        } catch (e: Exception) {
            Result.Fail("下载失败：${e.message ?: "未知错误"}")
        }
    }

    /** 备份保留几份：够回溯到「误点之前」，又不至于把手机塞满 */
    private const val BACKUP_KEEP = 5

    /**
     * 下载前的自动备份：本机全部数据写成一份 JSON，放在应用私有目录 files/sync_backup/。
     * 文件名带时间戳，按名字排序就是按时间排序，只留最近 [BACKUP_KEEP] 份。
     * 返回写好的文件；写不成返回 null —— 调用方据此拒绝下载。
     */
    private fun backupBeforeDownload(ctx: Context, repo: Repo): File? {
        return try {
            val dir = File(ctx.filesDir, "sync_backup")
            if (!dir.exists() && !dir.mkdirs()) return null
            val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US)
                .format(java.util.Date())
            val f = File(dir, "local-$stamp.json")
            f.writeText(JSONObject(repo.snapshotAll()).toString(), Charsets.UTF_8)
            if (!f.exists() || f.length() == 0L) return null
            dir.listFiles { x -> x.isFile && x.name.endsWith(".json") }
                ?.sortedByDescending { it.name }
                ?.drop(BACKUP_KEEP)
                ?.forEach { it.delete() }
            f
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 回包自检：下载会先清空本机这几张表，所以缺哪一类都必须拦下来，不能「照删」。
     * entries 一条都没有、或者某一行连 id 都没有，都算结构不对。
     * 返回 null 表示可以往下写；否则返回给用户看的原因。
     */
    private fun checkPayload(data: Map<*, *>): String? {
        fun rows(key: String, allowEmpty: Boolean): String? {
            val v = data[key] ?: return "电脑回包里没有「$key」"
            val l = v as? List<*> ?: return "电脑回包里「$key」的结构不对"
            if (!allowEmpty && l.isEmpty()) return "电脑回包里日记是空的"
            val bad = l.any { row ->
                val m = row as? Map<*, *> ?: return@any true
                m["id"]?.toString().isNullOrBlank()
            }
            if (bad) return "电脑回包里「$key」的结构不对"
            return null
        }
        rows("entries", allowEmpty = false)?.let { return it }
        rows("letters", allowEmpty = true)?.let { return it }
        rows("burns", allowEmpty = true)?.let { return it }
        rows("flags", allowEmpty = true)?.let { return it }
        val chars = data["chars"] ?: return "电脑回包里没有「chars」"
        val charsMap = chars as? Map<*, *> ?: return "电脑回包里「chars」的结构不对"
        if (charsMap.values.any { it !is Map<*, *> }) return "电脑回包里「chars」的结构不对"
        return null
    }

    private fun jsonToMap(o: JSONObject): Map<String, Any> {
        val m = mutableMapOf<String, Any>()
        val it = o.keys()
        while (it.hasNext()) {
            val k = it.next()
            m[k] = when (val v = o.get(k)) {
                is JSONObject -> jsonToMap(v)
                is org.json.JSONArray -> (0 until v.length()).map { i ->
                    val x = v.get(i)
                    if (x is JSONObject) jsonToMap(x) else x
                }
                JSONObject.NULL -> ""
                else -> v
            }
        }
        return m
    }
}
