package com.ren.baiju

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 记忆浮现：在同一个地方隔一段时间再拍一张，把两次摆在一起看。
 *
 * 一件事要说明白：判定「同一个地方」不看名字看坐标 —— 经纬度取三位小数（约 110 米一格），
 * 同一个校门口、同一栋楼下会落进同一格。名字（安徽大学 · 图书馆）只是给人看的标签，
 * 起名字的时候就算打错字、改过名，也不影响归组。
 */

private fun hasPerm(ctx: Context, p: String): Boolean =
    ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

private fun stampLabel(ms: Long): String = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.US).format(Date(ms))
private fun monthLabel(ms: Long): String = SimpleDateFormat("M月", Locale.US).format(Date(ms))
private fun placeKeyOf(lat: Double, lng: Double, takenAt: Long): String =
    if (lat == 0.0 && lng == 0.0) "t:$takenAt"
    else String.format(Locale.US, "%.3f,%.3f", lat, lng)

// ───────────────────────── 拍照 / 定位 ─────────────────────────

@Suppress("DEPRECATION", "MissingPermission")
private suspend fun locateOnce(ctx: Context): Location? = withContext(Dispatchers.IO) {
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@withContext null
    val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
    if (providers.isEmpty()) return@withContext null

    // 两分钟内的旧坐标先顶上：拍完立刻写地点的场景，人几乎没动过，够准
    var cached: Location? = null
    for (p in providers) {
        val l = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
        if (cached == null || l.time > cached!!.time) cached = l
    }
    if (cached != null && System.currentTimeMillis() - cached!!.time < 120_000L) return@withContext cached

    suspendCancellableCoroutine<Location?> { cont ->
        val main = Handler(Looper.getMainLooper())
        val finished = java.util.concurrent.atomic.AtomicBoolean(false)
        lateinit var listener: LocationListener

        fun finish(l: Location?) {
            if (!finished.compareAndSet(false, true)) return
            main.removeCallbacksAndMessages(null)
            runCatching { lm.removeUpdates(listener) }
            if (cont.isActive) cont.resume(l ?: cached, onCancellation = null)
        }

        listener = object : LocationListener {
            override fun onLocationChanged(location: Location) = finish(location)
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
        runCatching { lm.requestSingleUpdate(providers.first(), listener, Looper.getMainLooper()) }
        main.postDelayed({ finish(null) }, 4500)
        cont.invokeOnCancellation { runCatching { lm.removeUpdates(listener) } }
    }
}

/** 坐标反查地名。用系统自带的地理编码服务，不用申请 key；查不到就返回空，界面自己兜底 */
private suspend fun reversePlace(ctx: Context, lat: Double, lng: Double): String = withContext(Dispatchers.IO) {
    runCatching {
        if (!Geocoder.isPresent()) return@runCatching ""
        val list = Geocoder(ctx, Locale.CHINA).getFromLocation(lat, lng, 1)
        val a = list?.firstOrNull() ?: return@runCatching ""
        listOfNotNull(a.locality ?: a.subAdminArea, a.subLocality, a.thoroughfare ?: a.featureName)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" · ")
    }.getOrDefault("")
}

// ───────────────────────── 本地图片 ─────────────────────────

/** 按需降采样解码，顺手按 EXIF 把躺着的照片掰正 */
private fun decodeSampled(path: String, maxDim: Int): Bitmap? {
    val f = File(path)
    if (!f.exists() || f.length() == 0L) return null
    val probe = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, probe)
    if (probe.outWidth <= 0 || probe.outHeight <= 0) return null

    var sample = 1
    while (probe.outWidth / (sample * 2) >= maxDim || probe.outHeight / (sample * 2) >= maxDim) sample *= 2
    val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null

    val degree = runCatching {
        when (android.media.ExifInterface(path).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }.getOrDefault(0f)
    if (degree == 0f) return bmp

    val rotated = runCatching {
        Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(degree) }, true)
    }.getOrNull() ?: return bmp
    if (rotated != bmp) bmp.recycle()
    return rotated
}

@Composable
fun LocalPhoto(path: String, modifier: Modifier, maxDim: Int = 1200) {
    val bmp = remember(path, maxDim) { runCatching { decodeSampled(path, maxDim) }.getOrNull() }
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else {
        Box(modifier.background(T.tint))
    }
}

// ───────────────────────── 回看页里的那一节 ─────────────────────────

@Composable
fun MemorySection(repo: Repo, refreshKey: Int, onChanged: () -> Unit, onOpenGroup: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var local by remember { mutableIntStateOf(0) }
    val all = remember(refreshKey, local) { repo.memories() }

    // 拍完立刻入库，只有「这张还没写完」时才在列表上方压一张编辑卡。
    // 待编辑的 id 落在 prefs 里：切到别的页、甚至 App 被系统回收，回来还能接着写。
    val prefs = remember { ctx.getSharedPreferences("diary_prefs", Context.MODE_PRIVATE) }
    var editingId by remember { mutableStateOf(prefs.getString("editing_memory", null)) }
    fun setEditing(id: String?) {
        editingId = id
        prefs.edit().putString("editing_memory", id).apply()
    }

    val editing = all.firstOrNull { it.id == editingId }
    val settled = if (editingId == null) all else all.filter { it.id != editingId }

    val groups = remember(settled) {
        settled.groupBy { it.placeKey }
            .map { (key, list) -> key to list.sortedByDescending { it.takenAt } }
            .sortedByDescending { it.second.first().takenAt }
    }

    var hint by remember { mutableStateOf("") }
    var shooting by remember { mutableStateOf(false) }
    var waitingFile by remember { mutableStateOf<File?>(null) }

    // 拍照那一刻可能在没信号的地方，地名没反查出来。之后只要进到这一节，就再补查一次。
    LaunchedEffect(all.map { it.id + it.place }.joinToString()) {
        val blank = all.filter { it.place.isBlank() && (it.lat != 0.0 || it.lng != 0.0) }
        if (blank.isEmpty()) return@LaunchedEffect
        var fixed = false
        for (m in blank) {
            val p = runCatching { reversePlace(ctx, m.lat, m.lng) }.getOrDefault("")
            if (p.isNotBlank()) {
                repo.updateMemoryNote(m.id, p, m.note)
                fixed = true
            }
        }
        if (fixed) {
            local++
            onChanged()
        }
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val f = waitingFile
        waitingFile = null
        shooting = false
        if (result.resultCode == Activity.RESULT_OK && f != null && f.length() > 0) {
            scope.launch {
                val loc = runCatching { locateOnce(ctx) }.getOrNull()
                val place = if (loc != null) runCatching { reversePlace(ctx, loc.latitude, loc.longitude) }.getOrDefault("") else ""
                val takenAt = System.currentTimeMillis()
                val lat = loc?.latitude ?: 0.0
                val lng = loc?.longitude ?: 0.0
                val key = placeKeyOf(lat, lng, takenAt)
                // 这地方以前拍过、名字也填过，就直接沿用，不用再等反查，也不用你再写一遍
                val known = if (place.isBlank()) {
                    repo.memories().firstOrNull { it.placeKey == key && it.place.isNotBlank() }?.place ?: ""
                } else place
                val id = repo.addMemory(f.absolutePath, lat, lng, known, key, takenAt, "")
                setEditing(id)
                local++
                onChanged()
                if (loc == null) hint = "没拿到位置，地点可以自己填。"
            }
        } else {
            f?.delete()
            hint = "这次没拍成。"
        }
    }

    fun fireCamera() {
        val dir = File(ctx.filesDir, "memories").apply { mkdirs() }
        val f = File(dir, "m_${System.currentTimeMillis()}.jpg")
        waitingFile = f
        shooting = true
        runCatching {
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, uri)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            camera.launch(intent)
        }.onFailure {
            f.delete()
            waitingFile = null
            shooting = false
            hint = "这台设备找不到相机。"
        }
    }

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasPerm(ctx, Manifest.permission.CAMERA)) fireCamera()
        else {
            shooting = false
            hint = "没给相机权限，拍不了。"
        }
    }

    fun startCapture() {
        hint = ""
        val need = buildList {
            if (!hasPerm(ctx, Manifest.permission.CAMERA)) add(Manifest.permission.CAMERA)
            if (!hasPerm(ctx, Manifest.permission.ACCESS_FINE_LOCATION)) add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (need.isEmpty()) fireCamera() else permissions.launch(need.toTypedArray())
    }

    Text("记忆浮现", fontSize = 19.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink)
    Spacer(Modifier.height(10.dp))

    // 刚拍的那张压在最上面：地点能改、留言能写，写完才算落定
    if (editing != null) {
        var place by remember(editing.id) { mutableStateOf(editing.place) }
        var note by remember(editing.id) { mutableStateOf(editing.note) }
        Column(
            Modifier.fillMaxWidth().paperCard()
                .padding(14.dp)
        ) {
            LocalPhoto(editing.path, Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(T.rIn)))
            Spacer(Modifier.height(12.dp))
            Text(stampLabel(editing.takenAt), fontSize = Type.tiny, color = T.sub)
            Spacer(Modifier.height(10.dp))
            Field("这是在哪儿") {
                BasicTextField(
                    value = place, onValueChange = { place = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(fontSize = Type.body, color = T.ink),
                    cursorBrush = SolidColor(T.brand),
                    decorationBox = { inner ->
                        if (place.isEmpty()) Text("比如：安徽大学 · 图书馆西门", fontSize = Type.body, color = T.sub.copy(0.55f))
                        inner()
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            Field("留一句") {
                BasicTextField(
                    value = note, onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(fontSize = Type.body, color = T.ink2),
                    cursorBrush = SolidColor(T.brand),
                    decorationBox = { inner ->
                        if (note.isEmpty()) Text("今天这儿是什么样子", fontSize = Type.body, color = T.sub.copy(0.55f))
                        inner()
                    }
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GhostBtn("丢掉") {
                    repo.deleteMemory(editing.id)
                    setEditing(null)
                    local++
                    onChanged()
                }
                SolidBtn("存下") {
                    repo.updateMemoryNote(editing.id, place.trim(), note.trim())
                    setEditing(null)
                    local++
                    onChanged()
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        return
    }

    if (groups.isEmpty()) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(T.rCard)).background(T.paperA)
                .padding(18.dp)
        ) {
            Text("在同一个地方，隔几个月再拍一次。", fontSize = Type.bodyS, fontWeight = FontWeight.Bold, color = T.ink)
            Spacer(Modifier.height(6.dp))
            Text(
                "现在看没什么。等你在这个校门口拍到第三次，两张摆在一起，才看得见时间过去的样子。",
                fontSize = Type.bodyS, color = T.ink2, lineHeight = 21.sp
            )
            Spacer(Modifier.height(14.dp))
            SolidBtn(if (shooting) "相机开着…" else "拍第一张") { if (!shooting) startCapture() }
        }
        Spacer(Modifier.height(12.dp))
        if (hint.isNotEmpty()) {
            Text(hint, fontSize = Type.tiny, color = T.brandTx)
            Spacer(Modifier.height(10.dp))
        }
        return
    }

    // 每个地点一张卡：最近那张大图 + 时间/地点/留言 + 横向小图带
    groups.take(3).forEach { (key, photos) ->
        val head = photos.first()
        Column(
            Modifier.fillMaxWidth().paperCard()
                .pressClickable { onOpenGroup(key) }
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
                LocalPhoto(head.path, Modifier.fillMaxSize())
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stampLabel(head.takenAt), fontSize = Type.tiny, color = T.sub)
                    Spacer(Modifier.weight(1f))
                    if (photos.size > 1) {
                        Text("拍过 ${photos.size} 次 · 看对比 ›", fontSize = Type.tiny, color = T.brandTx)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    head.place.ifEmpty { "未命名地点" },
                    fontSize = 12.5.sp, color = T.ink2
                )
                if (head.note.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "「${head.note}」", fontSize = 15.sp, fontFamily = T.serif,
                        color = T.ink, lineHeight = 23.sp
                    )
                }
                if (photos.size > 1) {
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(T.hair))
                    Spacer(Modifier.height(11.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            photos.take(4).forEach { m ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    LocalPhoto(
                                        m.path,
                                        Modifier.size(60.dp).clip(RoundedCornerShape(7.dp)),
                                        maxDim = 300
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(monthLabel(m.takenAt), fontSize = 10.sp, color = T.sub.copy(0.85f))
                                }
                            }
                        }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (groups.size > 3) {
        Text("还有 ${groups.size - 3} 个地方", fontSize = Type.tiny, color = T.sub)
        Spacer(Modifier.height(10.dp))
    }
    if (hint.isNotEmpty()) {
        Text(hint, fontSize = Type.tiny, color = T.brandTx)
        Spacer(Modifier.height(10.dp))
    }
    SolidBtn(if (shooting) "相机开着…" else "再拍一张") { if (!shooting) startCapture() }
    Spacer(Modifier.height(20.dp))
}

// ───────────────────────── 同一个地方的时间轴 ─────────────────────────

@Composable
fun MemoryPage(repo: Repo, placeKey: String, onBack: () -> Unit) {
    var version by remember { mutableIntStateOf(0) }
    val photos = remember(version, placeKey) {
        repo.memories().filter { it.placeKey == placeKey }.sortedByDescending { it.takenAt }
    }
    var confirmId by remember { mutableStateOf<String?>(null) }

    if (photos.isEmpty()) {
        onBack()
        return
    }

    val title = photos.firstOrNull { it.place.isNotEmpty() }?.place ?: "未命名地点"
    val newest = photos.first().takenAt
    val oldest = photos.last().takenAt
    val spanDays = Math.max(0, (newest - oldest) / 86400000L)

    DiaryScreen {
        Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("‹ 返回", fontSize = Type.body, color = T.brandTx, modifier = Modifier.pressClickable { onBack() })
            Spacer(Modifier.weight(1f))
            Text("${photos.size} 次", fontSize = Type.tiny, color = T.sub)
        }

        Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = T.serif, color = T.ink, lineHeight = 34.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                photos.size == 1 -> "这里只拍过一次，下次再来就是对照"
                spanDays >= 1 -> "从 ${fmtBrief(oldest)} 到 ${fmtBrief(newest)}，相隔 $spanDays 天"
                else -> "同一天拍的 ${photos.size} 张"
            },
            fontSize = Type.tiny, color = T.sub
        )
        Spacer(Modifier.height(20.dp))

        photos.forEachIndexed { i, m ->
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(T.rIn)).aspectRatio(1.35f)) {
                    LocalPhoto(m.path, Modifier.fillMaxSize())
                }
                Spacer(Modifier.height(12.dp))
                Text(stampLabel(m.takenAt), fontSize = Type.tiny, color = T.sub)
                Spacer(Modifier.height(5.dp))
                Text(m.place.ifEmpty { "未命名地点" }, fontSize = 12.5.sp, color = T.ink2)
                if (m.note.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("「${m.note}」", fontSize = 15.sp, fontFamily = T.serif, color = T.ink, lineHeight = 23.sp)
                }
                Spacer(Modifier.height(10.dp))

                if (confirmId == m.id) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("删掉这张？", fontSize = Type.bodyS, color = T.sub)
                        Spacer(Modifier.width(14.dp))
                        Text("删掉", fontSize = Type.bodyS, color = T.danger, modifier = Modifier.pressClickable {
                            repo.deleteMemory(m.id)
                            confirmId = null
                            version++
                        })
                        Spacer(Modifier.width(14.dp))
                        Text("算了", fontSize = Type.bodyS, color = T.sub, modifier = Modifier.pressClickable { confirmId = null })
                    }
                } else {
                    Text("删掉这张", fontSize = Type.bodyS, color = T.sub.copy(0.7f), modifier = Modifier.pressClickable { confirmId = m.id })
                }
            }

            // 两张之间插一道「相隔 N 天」，这是整页的重点
            val next = photos.getOrNull(i + 1)
            if (next != null) {
                val gap = Math.max(0, (m.takenAt - next.takenAt) / 86400000L)
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f).height(1.dp).background(T.hair))
                    Text(
                        if (gap >= 1) "  相隔 $gap 天  " else "  同一天  ",
                        fontSize = 11.5.sp, color = T.brandTx
                    )
                    Box(Modifier.weight(1f).height(1.dp).background(T.hair))
                }
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}

private fun fmtBrief(ms: Long): String = SimpleDateFormat("yyyy年M月", Locale.US).format(Date(ms))
