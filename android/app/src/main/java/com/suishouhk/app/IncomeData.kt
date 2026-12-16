package com.suishouhk.app

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

data class IncomeItem(
    val id: String,
    val date: String,
    val amount: Double,
    val note: String,
    val shift: String,
    val hours: Double,
    val industry: String,
    val company: String
) {
    val day: String get() = if (date.length >= 10) date.substring(0, 10) else date

    companion object {
        fun fromJson(o: JSONObject) = IncomeItem(
            id = o.optString("_id", o.optString("id", "")),
            date = o.optString("date", ""),
            amount = o.optDouble("amount", 0.0),
            note = o.optString("note", ""),
            shift = o.optString("shift", ""),
            hours = o.optDouble("hours", 0.0),
            industry = o.optString("industry", ""),
            company = o.optString("company", "")
        )
    }

    fun toJson(): JSONObject = JSONObject()
        .put("date", date)
        .put("amount", amount)
        .put("note", note)
        .put("shift", shift)
        .put("hours", hours)
        .put("industry", industry)
        .put("company", company)
}

data class IncomeStats(
    val totalIncome: Double,
    val totalHours: Double,
    val totalRecords: Int,
    val industryTotals: Map<String, Double>,
    val companyTotals: Map<String, Double>,
    val shiftTotals: Map<String, Double>,
    val monthlyTotals: Map<String, Double>
)

data class IncomeResult(val items: List<IncomeItem>, val stats: IncomeStats)

data class IncomePattern(
    val industry: String,
    val company: String,
    val shift: String,
    val hours: Double,
    val amount: Double,
    val count: Int,
    val latestDate: String
) {
    val key: String get() = "$industry::$company::$shift::$hours"
}

fun incomePatternKey(industry: String, company: String, shift: String, hours: Double): String =
    "$industry::$company::$shift::$hours"

fun incomeRecordKey(i: IncomeItem): String = incomePatternKey(i.industry, i.company, i.shift, i.hours)

fun todayString(): String = LocalDate.now().toString()

fun dateString(year: Int, month: Int, day: Int): String =
    String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

fun datePlusDays(days: Int): String = LocalDate.now().plusDays(days.toLong()).toString()

fun dateLabel(date: String): String {
    return try {
        val d = LocalDate.parse(date.take(10))
        val week = arrayOf("一", "二", "三", "四", "五", "六", "日")
        "${d.monthValue}月${d.dayOfMonth}日 周${week[d.dayOfWeek.value - 1]}"
    } catch (_: Exception) {
        date
    }
}

fun moneyText(value: Double): String = String.format(Locale.US, "%.0f", value)

fun decimalText(value: Double): String {
    return if (value == Math.rint(value)) value.toLong().toString()
    else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
}

fun workUnits(shift: String): Double = when (shift) {
    "半工" -> 0.5
    "补贴" -> 0.0
    else -> 1.0
}

private fun parseTotals(obj: JSONObject?): Map<String, Double> {
    val out = linkedMapOf<String, Double>()
    if (obj == null) return out
    val it = obj.keys()
    while (it.hasNext()) {
        val k = it.next()
        out[k] = obj.optDouble(k, 0.0)
    }
    return out
}

private fun parseStats(s: JSONObject?): IncomeStats {
    if (s == null) return IncomeStats(0.0, 0.0, 0, emptyMap(), emptyMap(), emptyMap(), emptyMap())
    return IncomeStats(
        totalIncome = s.optDouble("totalIncome", 0.0),
        totalHours = s.optDouble("totalHours", 0.0),
        totalRecords = s.optInt("totalRecords", 0),
        industryTotals = parseTotals(s.optJSONObject("industryTotals")),
        companyTotals = parseTotals(s.optJSONObject("companyTotals")),
        shiftTotals = parseTotals(s.optJSONObject("shiftTotals")),
        monthlyTotals = parseTotals(s.optJSONObject("monthlyTotals"))
    )
}

suspend fun loadIncome(
    context: Context,
    year: Int,
    month: Int?,
    industry: String?
): IncomeResult? {
    return try {
        val path = "/api/income?year=$year" +
                (month?.let { "&month=$it" } ?: "") +
                "&page=1&limit=2000" +
                (industry?.let { "&industry=" + Uri.encode(it) } ?: "")
        val json = Api.request(context, "GET", path, null)
        if (!json.optBoolean("success")) return null
        val data = json.optJSONObject("data") ?: return null
        val list = mutableListOf<IncomeItem>()
        val arr: JSONArray? = data.optJSONArray("items")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list.add(IncomeItem.fromJson(o))
            }
        }
        IncomeResult(list, parseStats(data.optJSONObject("stats")))
    } catch (_: Exception) {
        null
    }
}

suspend fun saveIncomeRecord(context: Context, item: IncomeItem, editId: String?): String? {
    return try {
        val json = if (editId != null) {
            Api.request(context, "PUT", "/api/income/$editId", item.toJson())
        } else {
            Api.request(context, "POST", "/api/income", item.toJson())
        }
        if (json.optBoolean("success")) null else json.optString("error", "保存失败")
    } catch (e: Api.AuthException) {
        e.message ?: "登录已过期"
    } catch (_: Exception) {
        "网络错误，请稍后重试"
    }
}

suspend fun deleteIncomeRecord(context: Context, id: String): String? {
    return try {
        val json = Api.request(context, "DELETE", "/api/income/$id", null)
        if (json.optBoolean("success")) null else json.optString("error", "删除失败")
    } catch (e: Api.AuthException) {
        e.message ?: "登录已过期"
    } catch (_: Exception) {
        "网络错误，请稍后重试"
    }
}

/** 最近两个月的工作模板，按出现次数排序，最多 6 个 */
fun buildIncomePatterns(items: List<IncomeItem>): List<IncomePattern> {
    val cutoff = LocalDate.now().minusMonths(2)
    val map = linkedMapOf<String, IncomePattern>()
    for (i in items) {
        val d = try {
            LocalDate.parse(i.day)
        } catch (_: Exception) {
            continue
        }
        if (d.isBefore(cutoff)) continue
        if (i.industry.isEmpty() && i.company.isEmpty()) continue
        val key = incomeRecordKey(i)
        val old = map[key]
        if (old == null) {
            map[key] = IncomePattern(i.industry, i.company, i.shift, i.hours, i.amount, 1, i.day)
        } else {
            val newer = if (i.day > old.latestDate) i else null
            map[key] = old.copy(
                count = old.count + 1,
                amount = newer?.amount ?: old.amount,
                latestDate = newer?.day ?: old.latestDate
            )
        }
    }
    return map.values.sortedByDescending { it.count }.take(6)
}
