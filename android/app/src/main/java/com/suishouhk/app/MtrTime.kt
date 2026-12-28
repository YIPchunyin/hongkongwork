package com.suishouhk.app

import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val mtrTimeZone = ZoneId.of("Asia/Hong_Kong")
private val mtrTimeSecondFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
private val mtrTimeMinuteFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

/** 解析港铁 API 的 "yyyy-MM-dd HH:mm:ss" 时间（香港时间）。 */
internal fun parseMtrTimeMillis(raw: String): Long? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    // Date.toISOString() 或带时区的 ISO 时间，先按偏移解析
    try {
        return OffsetDateTime.parse(text).toInstant().toEpochMilli()
    } catch (_: Exception) {
    }
    val normalized = text.replace('T', ' ').substringBefore('.').substringBefore('Z')
    return try {
        LocalDateTime.parse(normalized, mtrTimeSecondFormat)
            .atZone(mtrTimeZone)
            .toInstant()
            .toEpochMilli()
    } catch (_: Exception) {
        try {
            LocalDateTime.parse(normalized, mtrTimeMinuteFormat)
                .atZone(mtrTimeZone)
                .toInstant()
                .toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }
}

/** 过滤已经离站的班次，返回 null 表示这班车应被忽略。 */
internal fun mtrEtaText(timeRaw: String, nowMillis: Long, fallbackTtnt: Int): String? {
    val arrival = parseMtrTimeMillis(timeRaw)
    if (arrival != null) {
        val diff = arrival - nowMillis
        // 收车后港铁接口会返回次日的尾班车（超过 20 小时）；这种不是眼前班次，不显示。
        if (diff < -60_000L || diff > 12L * 60 * 60 * 1000) return null
        if (diff <= 0L) return "即将"
        val minutes = (diff + 59_999L) / 60_000L
        return if (minutes > 60L) {
            val local = Instant.ofEpochMilli(arrival).atZone(mtrTimeZone).toLocalTime()
            String.format(Locale.US, "%02d:%02d", local.hour, local.minute)
        } else {
            "${minutes}分"
        }
    }
    // 兼容旧接口：time 不可用时才退回 ttnt
    return when {
        fallbackTtnt <= 0 -> "即将"
        fallbackTtnt > 60 -> if (timeRaw.length >= 16) timeRaw.substring(11, 16) else timeRaw
        else -> "${fallbackTtnt}分"
    }
}

/** 用服务端时间和手机时间中较晚的一个作为参考，避免缓存旧数据仍显示已开出的车。 */
internal fun mtrReferenceNow(serverTimeRaw: String): Long =
    maxOf(parseMtrTimeMillis(serverTimeRaw) ?: 0L, System.currentTimeMillis())
