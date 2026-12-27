package com.suishouhk.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class NoteImage(
    val url: String,
    val key: String,
    val thumbUrl: String,
    val thumbKey: String
) {
    val displayUrl: String get() = thumbUrl.ifEmpty { url }
}

data class NoteItem(
    val id: String,
    val title: String,
    val content: String,
    val images: List<NoteImage>,
    val createdAt: String,
    val updatedAt: String
)

data class NotesPage(
    val items: List<NoteItem>,
    val total: Int,
    val page: Int,
    val totalPages: Int
)

data class NoteUploadResult(val image: NoteImage?, val error: String?)

private fun parseNoteImage(o: JSONObject): NoteImage = NoteImage(
    url = o.optString("url", ""),
    key = o.optString("key", ""),
    thumbUrl = o.optString("thumbUrl", ""),
    thumbKey = o.optString("thumbKey", "")
)

private fun parseNote(o: JSONObject): NoteItem {
    val imgs = mutableListOf<NoteImage>()
    val arr = o.optJSONArray("images")
    if (arr != null) {
        for (i in 0 until arr.length()) {
            val img = arr.optJSONObject(i) ?: continue
            imgs.add(parseNoteImage(img))
        }
    }
    return NoteItem(
        id = o.optString("_id", o.optString("id", "")),
        title = o.optString("title", ""),
        content = o.optString("content", ""),
        images = imgs,
        createdAt = o.optString("createdAt", ""),
        updatedAt = o.optString("updatedAt", "")
    )
}

suspend fun fetchNotesPage(
    context: Context,
    page: Int = 1,
    limit: Int = 100,
    search: String = ""
): NotesPage? = withContext(Dispatchers.IO) {
    try {
        val query = if (search.isBlank()) "" else "&search=" + Uri.encode(search)
        val json = Api.request(
            context, "GET",
            "/api/notes?page=$page&limit=$limit$query", null
        )
        if (!json.optBoolean("success")) return@withContext null
        val data = json.optJSONObject("data") ?: return@withContext null
        val items = mutableListOf<NoteItem>()
        val arr = data.optJSONArray("items")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                items.add(parseNote(o))
            }
        }
        NotesPage(
            items = items,
            total = data.optInt("total", items.size),
            page = data.optInt("page", page),
            totalPages = data.optInt("totalPages", 1)
        )
    } catch (_: Exception) {
        null
    }
}

suspend fun fetchNotesCount(context: Context): Int? =
    fetchNotesPage(context, page = 1, limit = 1, search = "")?.total

private fun imagesJson(images: List<NoteImage>): JSONArray {
    val arr = JSONArray()
    for (img in images) {
        arr.put(
            JSONObject()
                .put("url", img.url)
                .put("key", img.key)
                .put("thumbUrl", img.thumbUrl)
                .put("thumbKey", img.thumbKey)
        )
    }
    return arr
}

suspend fun saveNote(
    context: Context,
    editId: String?,
    title: String,
    content: String,
    images: List<NoteImage>
): String? = withContext(Dispatchers.IO) {
    try {
        val body = JSONObject()
            .put("title", title)
            .put("content", content)
            .put("images", imagesJson(images))
        val json = if (editId != null) {
            Api.request(context, "PUT", "/api/notes/$editId", body)
        } else {
            Api.request(context, "POST", "/api/notes", body)
        }
        if (json.optBoolean("success")) null else json.optString("error", "保存失败")
    } catch (e: Api.AuthException) {
        e.message ?: "登录已过期"
    } catch (_: Exception) {
        "网络错误，请稍后重试"
    }
}

suspend fun deleteNote(context: Context, id: String): String? = withContext(Dispatchers.IO) {
    try {
        val json = Api.request(context, "DELETE", "/api/notes/$id", null)
        if (json.optBoolean("success")) null else json.optString("error", "删除失败")
    } catch (e: Api.AuthException) {
        e.message ?: "登录已过期"
    } catch (_: Exception) {
        "网络错误，请稍后重试"
    }
}

private fun compressForUpload(context: Context, uri: Uri): ByteArray? {
    val bytes = try {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    } catch (_: Exception) {
        null
    } ?: return null

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (bounds.outWidth / sample > 1920 || bounds.outHeight / sample > 1920) {
        sample *= 2
    }
    val decoded = try {
        BitmapFactory.decodeByteArray(
            bytes, 0, bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    } catch (_: Exception) {
        null
    } ?: return null

    val maxSide = maxOf(decoded.width, decoded.height)
    val scaled = if (maxSide > 1920) {
        val ratio = 1920f / maxSide
        Bitmap.createScaledBitmap(
            decoded,
            maxOf(1, (decoded.width * ratio).toInt()),
            maxOf(1, (decoded.height * ratio).toInt()),
            true
        )
    } else {
        decoded
    }
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
    if (scaled !== decoded) scaled.recycle()
    decoded.recycle()
    return out.toByteArray()
}

suspend fun uploadNoteImage(context: Context, uri: Uri): NoteUploadResult =
    withContext(Dispatchers.IO) {
        val token = Api.token(context)
        if (token.isEmpty()) return@withContext NoteUploadResult(null, "请先登录")
        val bytes = compressForUpload(context, uri)
            ?: return@withContext NoteUploadResult(null, "无法读取图片")
        val boundary = "----SuishouHKNote" + System.currentTimeMillis()
        val filename = "note_" + System.currentTimeMillis() + ".jpg"
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(Api.BASE + "/api/notes/upload").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 60000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }
            conn.outputStream.use { out ->
                val head = "--$boundary\r\n" +
                        "Content-Disposition: form-data; name=\"file\"; filename=\"$filename\"\r\n" +
                        "Content-Type: image/jpeg\r\n\r\n"
                out.write(head.toByteArray(Charsets.UTF_8))
                out.write(bytes)
                out.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val code = conn.responseCode
            if (code == 401) {
                AuthSession.expire(context, token)
            }
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            val json = try {
                JSONObject(text)
            } catch (_: Exception) {
                return@withContext NoteUploadResult(null, "上传失败（$code）")
            }
            if (!json.optBoolean("success")) {
                val error = json.optString("error", "上传失败")
                return@withContext NoteUploadResult(null, error)
            }
            val data = json.optJSONObject("data")
            if (data == null) return@withContext NoteUploadResult(null, "上传失败")
            val img = parseNoteImage(data).let {
                if (it.thumbUrl.isEmpty()) it.copy(thumbUrl = it.url) else it
            }
            NoteUploadResult(img, null)
        } catch (_: Exception) {
            NoteUploadResult(null, "图片上传失败，请稍后重试")
        } finally {
            conn?.disconnect()
        }
    }

fun noteDate(iso: String): LocalDate? {
    if (iso.isBlank()) return null
    return try {
        OffsetDateTime.parse(iso).toLocalDate()
    } catch (_: Exception) {
        try {
            Instant.parse(iso).atZone(ZoneId.systemDefault()).toLocalDate()
        } catch (_: Exception) {
            try {
                LocalDate.parse(iso.take(10))
            } catch (_: Exception) {
                null
            }
        }
    }
}

fun relativeNoteDate(iso: String): String {
    if (iso.isBlank()) return ""
    val zoned = try {
        OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
    } catch (_: Exception) {
        try {
            Instant.parse(iso).atZone(ZoneId.systemDefault())
        } catch (_: Exception) {
            null
        }
    }
    if (zoned == null) return iso.take(10)
    val day = zoned.toLocalDate()
    val today = LocalDate.now()
    val diff = ChronoUnit.DAYS.between(day, today)
    val hm = zoned.format(DateTimeFormatter.ofPattern("HH:mm"))
    return when {
        diff == 0L -> "今天 $hm"
        diff == 1L -> "昨天 $hm"
        diff in 2..6 -> "$diff 天前"
        else -> zoned.format(DateTimeFormatter.ofPattern("M月d日", Locale.CHINA))
    }
}

fun fullNoteDate(iso: String): String {
    if (iso.isBlank()) return ""
    return try {
        OffsetDateTime.parse(iso)
            .atZoneSameInstant(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", Locale.CHINA))
    } catch (_: Exception) {
        try {
            Instant.parse(iso)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", Locale.CHINA))
        } catch (_: Exception) {
            iso.take(10)
        }
    }
}
