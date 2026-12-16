package com.suishouhk.app

import android.content.Context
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

fun incomeStatsFromItems(items: List<IncomeItem>): IncomeStats {
    var totalIncome = 0.0
    var totalHours = 0.0
    val industryTotals = linkedMapOf<String, Double>()
    val companyTotals = linkedMapOf<String, Double>()
    val shiftTotals = linkedMapOf<String, Double>()
    val monthlyTotals = linkedMapOf<String, Double>()
    for (i in items) {
        totalIncome += i.amount
        totalHours += i.hours
        val industry = i.industry.ifEmpty { "其他" }
        val company = i.company.ifEmpty { "其他" }
        val shift = i.shift.ifEmpty { "其他" }
        industryTotals[industry] = (industryTotals[industry] ?: 0.0) + i.amount
        companyTotals[company] = (companyTotals[company] ?: 0.0) + i.amount
        shiftTotals[shift] = (shiftTotals[shift] ?: 0.0) + i.amount
        val month = if (i.date.length >= 7) i.date.substring(0, 7) else ""
        monthlyTotals[month] = (monthlyTotals[month] ?: 0.0) + i.amount
    }
    return IncomeStats(
        totalIncome = totalIncome,
        totalHours = totalHours,
        totalRecords = items.size,
        industryTotals = industryTotals,
        companyTotals = companyTotals,
        shiftTotals = shiftTotals,
        monthlyTotals = monthlyTotals
    )
}

suspend fun saveIncomeRecord(context: Context, item: IncomeItem, editId: String?): String? {
    return try {
        if (editId != null) {
            val json = Api.request(context, "PUT", "/api/income/$editId", item.toJson())
            if (json.optBoolean("success")) {
                cacheIncomeItem(context, item.copy(id = editId))
                null
            } else {
                json.optString("error", "保存失败")
            }
        } else {
            val json = Api.request(context, "POST", "/api/income", item.toJson())
            if (json.optBoolean("success")) {
                val data = json.optJSONObject("data")
                if (data != null) {
                    val saved = IncomeItem.fromJson(data)
                    if (saved.id.isNotEmpty()) cacheIncomeItem(context, saved)
                }
                null
            } else {
                json.optString("error", "保存失败")
            }
        }
    } catch (e: Api.AuthException) {
        e.message ?: "登录已过期"
    } catch (_: Exception) {
        "网络错误，请稍后重试"
    }
}

suspend fun deleteIncomeRecord(context: Context, id: String): String? {
    return try {
        val json = Api.request(context, "DELETE", "/api/income/$id", null)
        if (json.optBoolean("success")) {
            removeCachedIncome(context, id)
            null
        } else {
            json.optString("error", "删除失败")
        }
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
