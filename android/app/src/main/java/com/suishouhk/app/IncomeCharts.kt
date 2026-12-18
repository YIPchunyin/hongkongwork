// Lucian UX/UI Prompt #095 (Bar chart that changes shape) and #039 (Sliding pill tabs) · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#095 · https://lucianlabs.dev/uxui-prompt/#039
// Monthly rest-days chart and old/new style switch adapted for Jetpack Compose.

package com.suishouhk.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

internal val incomeColors = listOf(
    Color(0xFF10B981), Color(0xFF3B82F6), Color(0xFFF59E0B), Color(0xFFEF4444),
    Color(0xFF8B5CF6), Color(0xFFEC4899), Color(0xFF14B8A6), Color(0xFFF97316),
    Color(0xFF6366F1), Color(0xFF84CC16)
)

internal fun incomeCompanyColor(company: String): Color = when (company) {
    "国益" -> Color(0xFFD4536A)
    "煌府" -> Color(0xFF3B7DD8)
    "益哥" -> Color(0xFF44A64D)
    "司" -> Color(0xFFD97A2E)
    else -> Color(0xFF8B5CF6)
}

internal fun incomeCompanyDark(company: String): Color = when (company) {
    "国益" -> Color(0xFFE8839A)
    "煌府" -> Color(0xFF6BA3E8)
    "益哥" -> Color(0xFF7ACC82)
    "司" -> Color(0xFFE8A86A)
    else -> Color(0xFFB794F4)
}

private data class HalfBucket(val income: Double, val shifts: Double, val hours: Double, val days: Int)

private fun buildHalf(items: List<IncomeItem>, first: Boolean, monthDays: Int): HalfBucket {
    var income = 0.0
    var shifts = 0.0
    var hours = 0.0
    val days = HashSet<String>()
    for (i in items) {
        if (i.company != "国益") continue
        if (i.day.length < 10) continue
        val d = i.day.substring(8, 10).toIntOrNull() ?: continue
        val inFirst = d <= 15
        if (inFirst != first) continue
        income += i.amount
        shifts += workUnits(i.shift)
        hours += i.hours
        days.add(i.day)
    }
    return HalfBucket(income, shifts, hours, days.size)
}

@Composable
internal fun IncomeChartsSection(
    items: List<IncomeItem>,
    stats: IncomeStats?,
    year: Int,
    month: Int,
    industryFilter: String?
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 半月结算
        if (industryFilter == null || industryFilter == "地盘") {
            HalfMonthCard(items, year, month)
        }
        // 行业分布
        IndustryCard(stats)
        // 公司收入
        CompanyCard(stats)
        // 时薪走势
        HourlyTrendCard(items)
        // 星期分布
        WeekdayCard(items)
        // 最高收入日
        TopDaysCard(items)
        // 公司时薪对比
        CompanyHourlyCard(items)
        // 班次分布
        ShiftCard(items, stats)
        // 日薪稳定度
        StabilityCard(items)
        // 当月累计
        CumulativeCard(items, year, month)
    }
}

@Composable
private fun ChartCard(
    title: String,
    trailing: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE7ECF3)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(BrandEmerald)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF475569),
                    modifier = Modifier.weight(1f)
                )
                if (trailingContent != null) {
                    trailingContent()
                } else if (trailing != null) {
                    Text(trailing, fontSize = 10.sp, color = Color(0xFF94A3B8))
                }
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun HalfMonthCard(items: List<IncomeItem>, year: Int, month: Int) {
    val monthDays = YearMonth.of(year, month).lengthOfMonth()
    val first = remember(items, year, month) { buildHalf(items, true, monthDays) }
    val second = remember(items, year, month) { buildHalf(items, false, monthDays) }
    val totalIncome = first.income + second.income
    val totalShifts = first.shifts + second.shifts
    val totalHours = first.hours + second.hours
    val totalDays = first.days + second.days

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE7ECF3)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(BrandEmerald)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "🏗️ 国益 半月收入",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF475569)
                )
                Spacer(Modifier.width(6.dp))
                Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFFECFDF5)) {
                    Text(
                        "地盘 · 仅国益",
                        fontSize = 9.sp,
                        color = Color(0xFF059669),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Text("半个月一结", fontSize = 10.sp, color = Color(0xFF94A3B8))
            }
            Spacer(Modifier.height(10.dp))
            HalfRow("时段", "收入", "工数", "工时", "天数", header = true)
            HalfDataRow(first, "上半月", "1 – 15 号", Color(0xFF10B981))
            HalfDataRow(second, "下半月", "16 – $monthDays 号", Color(0xFF3B7DD8))
            Spacer(Modifier.height(2.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFFF1F5F9))
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1.5f), verticalAlignment = Alignment.CenterVertically) {
                    Text("合计", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                    Spacer(Modifier.width(4.dp))
                    Text("整月 $monthDays 天", fontSize = 9.sp, color = Color(0xFF94A3B8))
                }
                Text(
                    "$ ${moneyText(totalIncome)}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1F2937),
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${decimalText(totalShifts)} 工",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF475569),
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.6f)
                )
                Text(
                    String.format(Locale.US, "%.0fh", totalHours),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF475569),
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.6f)
                )
                Text(
                    "$totalDays 天",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF475569),
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.6f)
                )
            }
            Spacer(Modifier.height(8.dp))
            if (totalIncome > 0) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFFF1F5F9))
                ) {
                    val f1 = (first.income / totalIncome).toFloat()
                    val f2 = (second.income / totalIncome).toFloat()
                    if (f1 > 0f) {
                        Box(
                            Modifier
                                .weight(f1)
                                .fillMaxHeight()
                                .background(Color(0xFF10B981))
                        )
                    }
                    if (f2 > 0f) {
                        Box(
                            Modifier
                                .weight(f2)
                                .fillMaxHeight()
                                .background(Color(0xFF3B7DD8))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HalfRow(time: String, income: String, shifts: String, hours: String, days: String, header: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(top = if (header) 0.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(time, fontSize = 10.sp, color = Color(0xFF94A3B8), modifier = Modifier.weight(1.4f))
        Text(income, fontSize = 10.sp, color = Color(0xFF94A3B8), textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
        Text(shifts, fontSize = 10.sp, color = Color(0xFF94A3B8), textAlign = TextAlign.End, modifier = Modifier.weight(0.6f))
        Text(hours, fontSize = 10.sp, color = Color(0xFF94A3B8), textAlign = TextAlign.End, modifier = Modifier.weight(0.6f))
        Text(days, fontSize = 10.sp, color = Color(0xFF94A3B8), textAlign = TextAlign.End, modifier = Modifier.weight(0.6f))
    }
}

@Composable
private fun HalfDataRow(bucket: HalfBucket, label: String, range: String, dotColor: Color) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1.4f), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
            Spacer(Modifier.width(5.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color(0xFF475569))
            Spacer(Modifier.width(4.dp))
            Text("$range", fontSize = 9.sp, color = Color(0xFF94A3B8))
        }
        Text(
            "$ ${moneyText(bucket.income)}",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF059669),
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
        Text(
            "${decimalText(bucket.shifts)} 工",
            fontSize = 11.sp,
            color = Color(0xFF64748B),
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.6f)
        )
        Text(
            String.format(Locale.US, "%.0fh", bucket.hours),
            fontSize = 11.sp,
            color = Color(0xFF64748B),
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.6f)
        )
        Text(
            "${bucket.days} 天",
            fontSize = 11.sp,
            color = Color(0xFF64748B),
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.6f)
        )
    }
}

@Composable
private fun IndustryCard(stats: IncomeStats?) {
    val entries = (stats?.industryTotals ?: emptyMap()).toList().sortedByDescending { it.second }
    ChartCard(title = "🏭 行业分布") {
        if (entries.isEmpty()) {
            Text("暂无数据", fontSize = 12.sp, color = Color(0xFF94A3B8))
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(116.dp)
                        .padding(8.dp)
                ) {
                    Doughnut(entries, Modifier.fillMaxFull())
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    entries.forEachIndexed { idx, e ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(incomeColors[idx % incomeColors.size])
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                e.first,
                                fontSize = 12.sp,
                                color = Color(0xFF64748B),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "HK$ ${String.format(Locale.US, "%.2f", e.second)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF1F2937)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Doughnut(entries: List<Pair<String, Double>>, modifier: Modifier) {
    Canvas(modifier) {
        val total = entries.sumOf { it.second }.toFloat()
        if (total <= 0f) return@Canvas
        val strokeWidth = 22.dp.toPx()
        val diameter = minOf(size.width, size.height) - strokeWidth
        val topLeft = Offset(
            (size.width - diameter) / 2f,
            (size.height - diameter) / 2f
        )
        var start = -90f
        entries.forEachIndexed { i, e ->
            val sweep = (e.second / total * 360f).toFloat()
            drawArc(
                color = incomeColors[i % incomeColors.size],
                startAngle = start,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = Stroke(width = strokeWidth)
            )
            start += sweep
        }
    }
}

private fun Modifier.fillMaxFull(): Modifier = this.fillMaxWidth().fillMaxHeight()

@Composable
private fun CompanyCard(stats: IncomeStats?) {
    val entries = (stats?.companyTotals ?: emptyMap()).toList().sortedByDescending { it.second }
    val total = stats?.totalIncome ?: 0.0
    ChartCard(title = "🏢 公司收入") {
        if (entries.isEmpty()) {
            Text("暂无数据", fontSize = 12.sp, color = Color(0xFF94A3B8))
        } else {
            entries.forEachIndexed { i, e ->
                val pct = if (total > 0) e.second / total else 0.0
                HBarRow(
                    name = e.first,
                    value = "HK$ ${String.format(Locale.US, "%.2f", e.second)} (${String.format(Locale.US, "%.1f", pct * 100)}%)",
                    fraction = pct.toFloat(),
                    color = incomeColors[i % incomeColors.size]
                )
            }
        }
    }
}

@Composable
private fun HBarRow(name: String, value: String, fraction: Float, color: Color) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, fontSize = 12.sp, color = Color(0xFF64748B), modifier = Modifier.weight(1f))
            Text(value, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Color(0xFF1F2937))
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFFF1F5F9))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0.0f, 1.0f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun MiniBars(values: List<Float>, labels: List<String>, colors: List<Color>, height: Dp = 120.dp) {
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val max = values.maxOrNull()?.takeIf { it > 0f } ?: 1f
            if (values.isEmpty()) return@Canvas
            val slot = size.width / values.size
            val barW = slot * 0.62f
            values.forEachIndexed { i, v ->
                val h = (v / max) * size.height
                drawRoundRect(
                    color = colors.getOrElse(i) { incomeColors[0] },
                    topLeft = Offset(i * slot + (slot - barW) / 2f, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { l ->
                Text(
                    l,
                    fontSize = 7.sp,
                    color = Color(0xFF94A3B8),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HourlyTrendCard(items: List<IncomeItem>) {
    val data = remember(items) {
        val map = sortedMapOf<String, Pair<Double, Double>>()
        for (i in items) {
            if (i.hours <= 0) continue
            val old = map[i.day]
            map[i.day] = Pair((old?.first ?: 0.0) + i.amount, (old?.second ?: 0.0) + i.hours)
        }
        val entries = map.entries.toList()
        val rates = entries.map { if (it.value.second > 0) it.value.first / it.value.second else 0.0 }
        val avg = if (rates.isEmpty()) 0.0 else rates.average()
        Pair(entries.map { it.key }, Pair(rates, avg))
    }
    val days = data.first
    val rates = data.second.first
    val avg = data.second.second
    ChartCard(title = "💵 时薪走势") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("平均时薪: ", fontSize = 11.sp, color = Color(0xFF64748B))
            Text(
                "HK$ ${String.format(Locale.US, "%.2f", avg)}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF2563EB)
            )
            Spacer(Modifier.width(10.dp))
            Text("共 ${days.size} 个工作日", fontSize = 11.sp, color = Color(0xFF94A3B8))
        }
        Spacer(Modifier.height(8.dp))
        if (rates.isEmpty()) {
            Text("暂无工时数据", fontSize = 12.sp, color = Color(0xFF94A3B8))
        } else {
            MiniBars(
                values = rates.map { it.toFloat() },
                labels = days.map { if (it.length >= 10) it.substring(8, 10) else it },
                colors = rates.map { if (it >= avg) Color(0xFF60A5FA) else Color(0xFFF87171) },
                height = 110.dp
            )
        }
    }
}

@Composable
private fun WeekdayCard(items: List<IncomeItem>) {
    val totals = remember(items) {
        val t = DoubleArray(7)
        for (i in items) {
            val d = try {
                LocalDate.parse(i.day)
            } catch (_: Exception) {
                continue
            }
            t[d.dayOfWeek.value % 7] += i.amount
        }
        t.toList()
    }
    ChartCard(title = "📅 星期分布") {
        VicoColumnChart(
            values = totals.map { it.toFloat() },
            labels = listOf("周日", "周一", "周二", "周三", "周四", "周五", "周六"),
            height = 130.dp
        )
    }
}

@Composable
private fun TopDaysCard(items: List<IncomeItem>) {
    data class DayInfo(val amount: Double, val count: Int, val companies: List<String>)
    val top = remember(items) {
        val map = linkedMapOf<String, DayInfo>()
        for (i in items) {
            val old = map[i.day]
            if (old == null) {
                map[i.day] = DayInfo(i.amount, 1, if (i.company.isEmpty()) emptyList() else listOf(i.company))
            } else {
                val companies = if (i.company.isNotEmpty() && !old.companies.contains(i.company))
                    old.companies + i.company else old.companies
                map[i.day] = DayInfo(old.amount + i.amount, old.count + 1, companies)
            }
        }
        map.entries.sortedByDescending { it.value.amount }.take(5)
    }
    ChartCard(title = "最高收入日") {
        if (top.isEmpty()) {
            Text("暂无数据", fontSize = 12.sp, color = Color(0xFF94A3B8))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                top.forEachIndexed { idx, e ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "#${idx + 1}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFD97706),
                                modifier = Modifier.width(22.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(e.key, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Color(0xFF1F2937))
                                Text(
                                    "${e.value.count} 笔 · ${e.value.companies.joinToString(" ")}",
                                    fontSize = 10.sp,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            Text(
                                "HK$ ${moneyText(e.value.amount)}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFB45309)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompanyHourlyCard(items: List<IncomeItem>) {
    data class Agg(val income: Double, val hours: Double, val days: Set<String>, val count: Int)
    val rows = remember(items) {
        val work = linkedMapOf<String, Agg>()
        for (i in items) {
            val name = i.company.ifEmpty { "未填公司" }
            val old = work[name] ?: Agg(0.0, 0.0, emptySet(), 0)
            work[name] = Agg(
                old.income + i.amount,
                old.hours + i.hours,
                old.days + i.day,
                old.count + 1
            )
        }
        work.entries.sortedByDescending { it.value.income }
    }
    ChartCard(title = "💼 公司时薪对比") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TableHeader("公司", 1.4f, TextAlign.Start)
            TableHeader("工时", 0.8f)
            TableHeader("收入", 0.8f)
            TableHeader("时薪", 0.8f)
            TableHeader("日均", 0.8f)
        }
        if (rows.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("暂无数据", fontSize = 12.sp, color = Color(0xFF94A3B8))
        } else {
            rows.forEachIndexed { idx, e ->
                val v = e.value
                val days = v.days.size
                val hourly = if (v.hours > 0) v.income / v.hours else 0.0
                val daily = if (days > 0) v.income / days else 0.0
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(Modifier.weight(1.4f), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(incomeColors[idx % incomeColors.size]))
                        Spacer(Modifier.width(4.dp))
                        Text(e.key, fontSize = 11.sp, color = Color(0xFF475569))
                    }
                    Text(
                        "${decimalText(v.hours)}h",
                        fontSize = 10.sp, color = Color(0xFF64748B), textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.8f)
                    )
                    Text(
                        moneyText(v.income),
                        fontSize = 10.sp, color = Color(0xFF475569), textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.8f)
                    )
                    Text(
                        if (hourly > 0) "HK$${moneyText(hourly)}" else "—",
                        fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF059669),
                        textAlign = TextAlign.End, modifier = Modifier.weight(0.8f)
                    )
                    Text(
                        if (daily > 0) "HK$${moneyText(daily)}" else "—",
                        fontSize = 10.sp, color = Color(0xFF64748B), textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.8f)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("时薪 = 收入 ÷ 工时；日均 = 收入 ÷ 出勤天数", fontSize = 9.sp, color = Color(0xFF94A3B8))
        }
    }
}

@Composable
private fun RowScope.TableHeader(text: String, weight: Float, align: TextAlign = TextAlign.End) {
    Text(
        text,
        fontSize = 10.sp,
        color = Color(0xFF94A3B8),
        textAlign = align,
        modifier = Modifier.weight(weight)
    )
}

@Composable
private fun ShiftCard(items: List<IncomeItem>, stats: IncomeStats?) {
    val totals = stats?.shiftTotals ?: emptyMap()
    val entries = totals.toList().sortedByDescending { it.second }
    val total = entries.sumOf { it.second }
    ChartCard(title = "🕐 班次分布") {
        if (entries.isEmpty()) {
            Text("暂无数据", fontSize = 12.sp, color = Color(0xFF94A3B8))
        } else {
            entries.forEachIndexed { idx, e ->
                val pct = if (total > 0) e.second / total else 0.0
                val count = items.count { it.shift.ifEmpty { "未填班次" } == e.first }
                val hours = items.filter { it.shift.ifEmpty { "未填班次" } == e.first }.sumOf { it.hours }
                Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(incomeColors[idx % incomeColors.size]))
                        Spacer(Modifier.width(5.dp))
                        Text(e.first, fontSize = 12.sp, color = Color(0xFF64748B))
                        Spacer(Modifier.width(4.dp))
                        Text("$count 次", fontSize = 9.sp, color = Color(0xFF94A3B8))
                        Spacer(Modifier.weight(1f))
                        Text(
                            "HK$ ${moneyText(e.second)} (${String.format(Locale.US, "%.1f", pct * 100)}%)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF1F2937)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFF1F5F9))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(pct.toFloat().coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(4.dp))
                                .background(incomeColors[idx % incomeColors.size])
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Row {
                        Text(
                            "平均每次 HK$ ${moneyText(if (count > 0) e.second / count else 0.0)}",
                            fontSize = 9.sp,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${String.format(Locale.US, "%.0f", hours)}h",
                            fontSize = 9.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StabilityCard(items: List<IncomeItem>) {
    val data = remember(items) {
        val dayTotals = linkedMapOf<String, Double>()
        for (i in items) dayTotals[i.day] = (dayTotals[i.day] ?: 0.0) + i.amount
        val values = dayTotals.values.toList()
        val avg = if (values.isEmpty()) 0.0 else values.average()
        val max = values.maxOrNull() ?: 0.0
        val sorted = values.sorted()
        val median = when {
            sorted.isEmpty() -> 0.0
            sorted.size % 2 == 1 -> sorted[sorted.size / 2]
            else -> (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2
        }
        val buckets = listOf(
            "< 600" to values.count { it < 600 },
            "600–800" to values.count { it >= 600 && it < 800 },
            "800–1000" to values.count { it >= 800 && it < 1000 },
            "1000–1200" to values.count { it >= 1000 && it < 1200 },
            "≥ 1200" to values.count { it >= 1200 }
        )
        Pair(Pair(avg, median), Pair(max, Pair(buckets, values.size)))
    }
    val avg = data.first.first
    val median = data.first.second
    val max = data.second.first
    val buckets = data.second.second.first
    val dayCount = data.second.second.second
    ChartCard(title = "💰 日薪稳定度") {
        if (dayCount == 0) {
            Text("暂无数据", fontSize = 12.sp, color = Color(0xFF94A3B8))
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StabilityStat("平均日薪", moneyText(avg), Color(0xFFECFDF5), Color(0xFF059669))
                StabilityStat("中位数", moneyText(median), Color(0xFFEFF6FF), Color(0xFF2563EB))
                StabilityStat("最高单日", moneyText(max), Color(0xFFFFFBEB), Color(0xFFD97706))
            }
            Spacer(Modifier.height(10.dp))
            val maxBucket = buckets.maxOfOrNull { it.second } ?: 0
            buckets.forEach { (label, count) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, fontSize = 9.sp, color = Color(0xFF94A3B8), textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFFF1F5F9))
                    ) {
                        if (maxBucket > 0 && count > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth(count.toFloat() / maxBucket)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0xFF10B981))
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("${count}天", fontSize = 9.sp, color = Color(0xFF64748B), modifier = Modifier.width(24.dp))
                }
            }
            Spacer(Modifier.height(5.dp))
            Text("共 $dayCount 个出勤日，按每日总收入区间统计", fontSize = 9.sp, color = Color(0xFF94A3B8))
        }
    }
}

@Composable
private fun RowScope.StabilityStat(label: String, value: String, bg: Color, textColor: Color) {
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontSize = 9.sp, color = textColor)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = textColor)
    }
}

@Composable
private fun CumulativeCard(items: List<IncomeItem>, year: Int, month: Int) {
    val values = remember(items, year, month) {
        val days = YearMonth.of(year, month).lengthOfMonth()
        val perDay = DoubleArray(days)
        for (i in items) {
            if (i.day.length < 10) continue
            val d = i.day.substring(8, 10).toIntOrNull() ?: continue
            if (d in 1..days) perDay[d - 1] += i.amount
        }
        var acc = 0.0
        perDay.map { acc += it; acc.toFloat() }
    }
    val total = values.lastOrNull() ?: 0f
    ChartCard(title = "📈 当月累计收入走势", trailing = "累计 HK$ ${moneyText(total.toDouble())}") {
        if (values.isEmpty()) {
            Text("暂无数据", fontSize = 12.sp, color = Color(0xFF94A3B8))
        } else {
            Canvas(Modifier.fillMaxWidth().height(130.dp)) {
                if (values.size < 2 || values.maxOrNull()?.takeIf { it > 0f } == null) return@Canvas
                val max = values.maxOrNull() ?: 1f
                val step = size.width / (values.size - 1)
                val path = Path()
                values.forEachIndexed { i, v ->
                    val x = i * step
                    val y = size.height - 6.dp.toPx() - (v / max) * (size.height - 12.dp.toPx())
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                val fill = Path().apply {
                    addPath(path)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(
                    fill,
                    brush = Brush.verticalGradient(
                        listOf(Color(0x336366F1), Color(0x006366F1))
                    )
                )
                drawPath(path, color = Color(0xFF6366F1), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}


private data class AnnualSummary(
    val totalDays: Int,
    val workDays: Int,
    val restDays: Int,
    val attendance: Double,
    val singleDays: Int,
    val doubleDays: Int,
    val singleIncome: Double,
    val doubleIncome: Double,
    val h1Income: Double,
    val h2Income: Double,
    val h1Days: Int,
    val h2Days: Int,
    val weekendIncome: Double,
    val weekendDays: Int,
    val weekdayIncome: Double,
    val weekdayDays: Int,
    val maxWorkStreak: Int,
    val maxWorkStreakRange: String,
    val maxRestStreak: Int,
    val maxRestStreakRange: String,
    val top20Share: Double,
    val top20Days: Int,
    val quarterlyIncome: List<Double>,
    val quarterlyWorkDays: List<Int>,
    val monthlyIncome: List<Float>,
    val monthlyWorkDays: List<Float>,
    val monthlyRestDays: List<Float>,
    val monthlySingleDays: List<Int>,
    val monthlyDoubleDays: List<Int>,
    val weekdayTotals: List<Float>,
    val bestMonth: Int,
    val bestMonthIncome: Double
)

private fun annualMonthDay(d: LocalDate): String =
    String.format(Locale.US, "%02d-%02d", d.monthValue, d.dayOfMonth)

private fun computeAnnual(items: List<IncomeItem>, year: Int): AnnualSummary {
    val today = LocalDate.now()
    val yearStart = LocalDate.of(year, 1, 1)
    val yearEnd = if (year == today.year) today else LocalDate.of(year, 12, 31)
    val totalDays = java.time.temporal.ChronoUnit.DAYS.between(yearStart, yearEnd).toInt() + 1

    val dayMap = linkedMapOf<String, MutableList<IncomeItem>>()
    val monthDays = Array(12) { mutableSetOf<String>() }
    val monthIncome = DoubleArray(12)
    val quarterIncome = DoubleArray(4)
    val quarterDays = Array(4) { mutableSetOf<String>() }
    val singleIncome = doubleArrayOf(0.0, 0.0)
    val singleDays = intArrayOf(0, 0)
    val monthlySingle = IntArray(12)
    val monthlyDouble = IntArray(12)
    var h1Income = 0.0
    var h2Income = 0.0
    val h1Days = mutableSetOf<String>()
    val h2Days = mutableSetOf<String>()
    var weekendIncome = 0.0
    val weekendDays = mutableSetOf<String>()
    var weekdayIncome = 0.0
    val weekdayDays = mutableSetOf<String>()
    val weekdayTotals = DoubleArray(7)

    for (i in items) {
        val d = try {
            LocalDate.parse(i.day)
        } catch (_: Exception) {
            continue
        }
        if (d.year != year) continue
        val key = d.toString()
        dayMap.getOrPut(key) { mutableListOf() }.add(i)
        monthIncome[d.monthValue - 1] += i.amount
        val q = (d.monthValue - 1) / 3
        quarterIncome[q] += i.amount
        quarterDays[q].add(key)
        monthDays[d.monthValue - 1].add(key)
        if (d.dayOfWeek.value >= 6) {
            weekendIncome += i.amount
            weekendDays.add(key)
        } else {
            weekdayIncome += i.amount
            weekdayDays.add(key)
        }
        if (d.monthValue <= 6) h1Income += i.amount else h2Income += i.amount
        weekdayTotals[d.dayOfWeek.value % 7] += i.amount
    }

    for ((key, recs) in dayMap) {
        val d = LocalDate.parse(key)
        if (recs.size >= 2) {
            singleDays[1]++
            singleIncome[1] += recs.sumOf { it.amount }
            monthlyDouble[d.monthValue - 1]++
        } else {
            singleDays[0]++
            singleIncome[0] += recs.sumOf { it.amount }
            monthlySingle[d.monthValue - 1]++
        }
        if (d.monthValue <= 6) h1Days.add(key) else h2Days.add(key)
    }

    val workDays = dayMap.size
    val restDays = (totalDays - workDays).coerceAtLeast(0)
    val attendance = if (totalDays > 0) workDays * 100.0 / totalDays else 0.0

    var maxWork = 0
    var maxWorkStart: LocalDate? = null
    var maxWorkEnd: LocalDate? = null
    var curWork = 0
    var curWorkStart: LocalDate? = null
    var maxRest = 0
    var maxRestStart: LocalDate? = null
    var maxRestEnd: LocalDate? = null
    var curRest = 0
    var curRestStart: LocalDate? = null
    var cursor = yearStart
    while (!cursor.isAfter(yearEnd)) {
        val worked = dayMap.containsKey(cursor.toString())
        if (worked) {
            if (curWork == 0) curWorkStart = cursor
            curWork++
            if (curWork > maxWork) {
                maxWork = curWork
                maxWorkStart = curWorkStart
                maxWorkEnd = cursor
            }
            curRest = 0
        } else {
            if (curRest == 0) curRestStart = cursor
            curRest++
            if (curRest > maxRest) {
                maxRest = curRest
                maxRestStart = curRestStart
                maxRestEnd = cursor
            }
            curWork = 0
        }
        cursor = cursor.plusDays(1)
    }

    val dayIncomes = dayMap.values.map { it.sumOf { i -> i.amount } }.sortedDescending()
    val top20Days = maxOf(1, kotlin.math.ceil(dayIncomes.size * 0.2).toInt())
    val top20Sum = dayIncomes.take(top20Days).sum()
    val totalIncome = dayIncomes.sum()
    val top20Share = if (totalIncome > 0) top20Sum / totalIncome * 100 else 0.0

    val bestMonth = (1..12).maxByOrNull { monthIncome[it - 1] } ?: 0
    val bestMonthIncome = if (bestMonth > 0) monthIncome[bestMonth - 1] else 0.0
    val monthlyRest = (1..12).map { m ->
        val dim = YearMonth.of(year, m).lengthOfMonth()
        val actual = if (year == today.year && m == today.monthValue) today.dayOfMonth else dim
        (actual - monthDays[m - 1].size).coerceAtLeast(0).toFloat()
    }

    return AnnualSummary(
        totalDays = totalDays,
        workDays = workDays,
        restDays = restDays,
        attendance = attendance,
        singleDays = singleDays[0],
        doubleDays = singleDays[1],
        singleIncome = singleIncome[0],
        doubleIncome = singleIncome[1],
        h1Income = h1Income,
        h2Income = h2Income,
        h1Days = h1Days.size,
        h2Days = h2Days.size,
        weekendIncome = weekendIncome,
        weekendDays = weekendDays.size,
        weekdayIncome = weekdayIncome,
        weekdayDays = weekdayDays.size,
        maxWorkStreak = maxWork,
        maxWorkStreakRange = rangeText(maxWorkStart, maxWorkEnd),
        maxRestStreak = maxRest,
        maxRestStreakRange = rangeText(maxRestStart, maxRestEnd),
        top20Share = top20Share,
        top20Days = top20Days,
        quarterlyIncome = quarterIncome.toList(),
        quarterlyWorkDays = quarterDays.map { it.size },
        monthlyIncome = monthIncome.map { it.toFloat() },
        monthlyWorkDays = monthDays.map { it.size.toFloat() },
        monthlyRestDays = monthlyRest,
        monthlySingleDays = monthlySingle.toList(),
        monthlyDoubleDays = monthlyDouble.toList(),
        weekdayTotals = weekdayTotals.map { it.toFloat() },
        bestMonth = bestMonth,
        bestMonthIncome = bestMonthIncome
    )
}

private fun rangeText(start: LocalDate?, end: LocalDate?): String =
    if (start != null && end != null) "${annualMonthDay(start)}–${annualMonthDay(end)}" else ""

@Composable
internal fun IncomeAnnualSection(items: List<IncomeItem>, stats: IncomeStats?, year: Int) {
    val annual = remember(items, year) { computeAnnual(items, year) }
    val monthLabels = (1..12).map { "${it}月" }
    var chartTab by remember { mutableStateOf(0) }
    val totalIncome = stats?.totalIncome ?: 0.0
    val totalHours = stats?.totalHours ?: 0.0
    val avgMonthly = totalIncome / 12.0
    val avgDaily = if (annual.workDays > 0) totalIncome / annual.workDays else 0.0
    val avgHoursPerDay = if (annual.workDays > 0) totalHours / annual.workDays else 0.0

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Hero
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF059669), Color(0xFF10B981), Color(0xFF0D9488))
                    )
                )
                .padding(18.dp)
        ) {
            Column {
                Text(
                    "$year 年度报告",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "HK$ ${String.format(Locale.US, "%,.2f", totalIncome)}",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black
                )
                Spacer(Modifier.height(2.dp))
                Text("本年总收入", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnnualHeroBox("${annual.workDays}", "工作天数", Modifier.weight(1f))
                    AnnualHeroBox("${annual.restDays}", "休息天数", Modifier.weight(1f))
                    AnnualHeroBox(
                        String.format(Locale.US, "%.0f%%", annual.attendance),
                        "出勤率",
                        Modifier.weight(1f)
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AnnualMetricCard(
                "⏱️ 总工时",
                String.format(Locale.US, "%.1f h", totalHours),
                null,
                Modifier.weight(1f)
            )
            AnnualMetricCard(
                "📊 月均收入",
                "HK$ ${moneyText(avgMonthly)}",
                null,
                Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AnnualMetricCard(
                "💰 日均收入",
                "HK$ ${moneyText(avgDaily)}",
                null,
                Modifier.weight(1f)
            )
            AnnualMetricCard(
                "🏆 最佳月",
                if (annual.bestMonth > 0) "${annual.bestMonth}月" else "—",
                if (annual.bestMonth > 0) "HK$ ${moneyText(annual.bestMonthIncome)}" else null,
                Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AnnualMetricCard(
                "🧾 收入记录",
                "${stats?.totalRecords ?: 0} 笔",
                null,
                Modifier.weight(1f)
            )
            AnnualMetricCard(
                "🕒 日均工时",
                String.format(Locale.US, "%.1f h", avgHoursPerDay),
                null,
                Modifier.weight(1f)
            )
        }

        // Chart with tabs: monthly / weekday / quarterly
        ChartCard(title = "📈 年度收入走势") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("月度", "星期", "季度").forEachIndexed { i, label ->
                    val active = chartTab == i
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (active) Color(0xFF059669) else Color(0xFFF1F5F9),
                        modifier = Modifier.clickable { chartTab = i }
                    ) {
                        Text(
                            label,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = if (active) Color.White else Color(0xFF64748B),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            when (chartTab) {
                0 -> VicoColumnChart(
                    values = annual.monthlyIncome,
                    labels = monthLabels,
                    height = 150.dp
                )
                1 -> VicoColumnChart(
                    values = annual.weekdayTotals,
                    labels = listOf("周日", "周一", "周二", "周三", "周四", "周五", "周六"),
                    color = Color(0xFF3B82F6),
                    height = 150.dp
                )
                else -> VicoColumnChart(
                    values = annual.quarterlyIncome.map { it.toFloat() },
                    labels = listOf("Q1", "Q2", "Q3", "Q4"),
                    color = Color(0xFFF59E0B),
                    height = 150.dp
                )
            }
        }

        ChartCard(title = "📅 每月工作 vs 休息") {
            Text("工作天数", fontSize = 10.sp, color = Color(0xFF64748B))
            VicoColumnChart(
                values = annual.monthlyWorkDays,
                labels = monthLabels,
                height = 130.dp
            )
            Spacer(Modifier.height(6.dp))
            Text("休息天数", fontSize = 10.sp, color = Color(0xFF64748B))
            VicoColumnChart(
                values = annual.monthlyRestDays,
                labels = monthLabels,
                color = Color(0xFF94A3B8),
                height = 120.dp
            )
        }

        MonthlyRestCard(year, annual)

        // Single vs double
        ChartCard(title = "⚖️ 单工 vs 双工") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PairStatCard(
                    "单工",
                    annual.singleDays,
                    annual.singleIncome,
                    Color(0xFFECFDF5),
                    Color(0xFF059669),
                    Modifier.weight(1f)
                )
                PairStatCard(
                    "双工",
                    annual.doubleDays,
                    annual.doubleIncome,
                    Color(0xFFF3E8FF),
                    Color(0xFF7C3AED),
                    Modifier.weight(1f)
                )
            }
            if (annual.singleDays > 0 && annual.doubleDays > 0) {
                Spacer(Modifier.height(8.dp))
                val singleAvg = annual.singleIncome / annual.singleDays
                val doubleAvg = annual.doubleIncome / annual.doubleDays
                val diff = doubleAvg - singleAvg
                Text(
                    if (diff >= 0)
                        "双工日日均比单工高 HK$ ${moneyText(diff)}"
                    else
                        "单工日日均比双工高 HK$ ${moneyText(-diff)}",
                    fontSize = 10.sp,
                    color = Color(0xFF64748B)
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                "单工 = 当天只上 1 个班次；双工 = 当天上 2 个或以上班次",
                fontSize = 9.sp,
                color = Color(0xFF94A3B8)
            )
        }

        // Streak & concentration
        ChartCard(title = "🏆 连续与集中度") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallStatCard(
                    "最长连续开工",
                    "${annual.maxWorkStreak} 天",
                    annual.maxWorkStreakRange,
                    Color(0xFFECFDF5),
                    Color(0xFF059669),
                    Modifier.weight(1f)
                )
                SmallStatCard(
                    "最长连续休息",
                    "${annual.maxRestStreak} 天",
                    annual.maxRestStreakRange,
                    Color(0xFFEFF6FF),
                    Color(0xFF2563EB),
                    Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF5F3FF),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp)) {
                    Text(
                        "🎯 收入集中度",
                        fontSize = 10.sp,
                        color = Color(0xFF7C3AED)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "前 ${annual.top20Days} 个高收入日贡献 ${String.format(Locale.US, "%.1f", annual.top20Share)}% 的收入",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF6D28D9)
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                "「连续」按自然日计算；当天有任意收入记录即算开工",
                fontSize = 9.sp,
                color = Color(0xFF94A3B8)
            )
        }

        // Half-year & weekday/weekend
        ChartCard(title = "🗓️ 半年与工作日/周末") {
            Text("上下半年", fontSize = 10.sp, color = Color(0xFF64748B))
            ShareRow("上半年", annual.h1Days, annual.h1Income, totalIncome, Color(0xFF3B82F6))
            ShareRow("下半年", annual.h2Days, annual.h2Income, totalIncome, Color(0xFFF59E0B))
            Spacer(Modifier.height(8.dp))
            Text("工作日 vs 周末", fontSize = 10.sp, color = Color(0xFF64748B))
            ShareRow("平日", annual.weekdayDays, annual.weekdayIncome, totalIncome, Color(0xFF10B981))
            ShareRow("周末", annual.weekendDays, annual.weekendIncome, totalIncome, Color(0xFFEC4899))
        }

        // Quarterly summary
        ChartCard(title = "📊 季度总结") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (q in 0..3) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF8FAFC))
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Q${q + 1}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = incomeColors[q % incomeColors.size]
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "HK$ ${moneyText(annual.quarterlyIncome[q])}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF1F2937)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${annual.quarterlyWorkDays[q]} 天",
                            fontSize = 9.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }
        }

        IndustryCard(stats)
        CompanyCard(stats)
        TopDaysCard(items)
        CompanyHourlyCard(items)
        ShiftCard(items, stats)
        StabilityCard(items)
        HourlyTrendCard(items)
    }
}

@Composable
private fun PairStatCard(
    label: String,
    days: Int,
    income: Double,
    bg: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(10.dp)
    ) {
        Text(label, fontSize = 10.sp, color = textColor)
        Spacer(Modifier.height(3.dp))
        Text("$days 天", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = textColor)
        Spacer(Modifier.height(2.dp))
        Text("HK$ ${moneyText(income)}", fontSize = 11.sp, color = textColor)
    }
}

@Composable
private fun SmallStatCard(
    label: String,
    value: String,
    sub: String,
    bg: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(10.dp)
    ) {
        Text(label, fontSize = 10.sp, color = textColor)
        Spacer(Modifier.height(3.dp))
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = textColor)
        if (sub.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(sub, fontSize = 9.sp, color = textColor.copy(alpha = 0.7f))
        }
    }
}

@Composable
private fun ShareRow(label: String, days: Int, income: Double, total: Double, color: Color) {
    val pct = if (total > 0) (income / total).toFloat() else 0f
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 11.sp, color = Color(0xFF64748B))
            Spacer(Modifier.width(4.dp))
            Text("$days 天", fontSize = 9.sp, color = Color(0xFF94A3B8))
            Spacer(Modifier.weight(1f))
            Text("HK$ ${moneyText(income)}", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Color(0xFF1F2937))
        }
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFFF1F5F9))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(pct.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun MonthRestCell(
    year: Int,
    month: Int,
    rest: Int,
    single: Int,
    double: Int,
    modifier: Modifier = Modifier
) {
    val total = YearMonth.of(year, month).lengthOfMonth()
    val pct = if (total > 0) rest * 100f / total else 0f
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFFF8FAFC))
            .border(1.dp, Color(0xFFE7ECF3), shape)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "${month}月",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF334155)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "$rest",
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            color = Color(0xFFD97706)
        )
        Text("/${total}天", fontSize = 8.sp, color = Color(0xFF94A3B8))
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color(0xFFE2E8F0))
        ) {
            if (pct > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                        .height(4.dp)
                        .background(Color(0xFFFBBF24))
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            String.format(Locale.US, "%.0f%%", pct),
            fontSize = 8.sp,
            color = Color(0xFFF59E0B)
        )
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFECFDF5))
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            ) {
                Text(
                    "单$single",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF059669)
                )
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFFF5F3FF))
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            ) {
                Text(
                    "双$double",
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF7C3AED)
                )
            }
        }
    }
}

@Composable
private fun AnnualHeroBox(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp)
    }
}

@Composable
private fun AnnualMetricCard(
    title: String,
    value: String,
    sub: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE7ECF3)),
        modifier = modifier
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(title, fontSize = 10.sp, color = Color(0xFF94A3B8))
            Spacer(Modifier.height(4.dp))
            Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
            if (sub != null) {
                Spacer(Modifier.height(2.dp))
                Text(sub, fontSize = 9.sp, color = Color(0xFF94A3B8))
            }
        }
    }
}


private val RestChartHeight = 136.dp
private val RestMaxBarHeight = 104.dp

@Composable
private fun MonthlyRestCard(year: Int, annual: AnnualSummary) {
    // 默认先显示每月休息天数表（旧版），右上角可切到新版图表
    var style by rememberSaveable(year) { mutableStateOf(1) }
    val defaultMonth = if (year == LocalDate.now().year) LocalDate.now().monthValue else 1
    var selectedMonth by rememberSaveable(year) { mutableStateOf(defaultMonth) }

    ChartCard(
        title = "🌙 每月休息天数",
        trailingContent = {
            RestStyleToggle(style = style, onChange = { style = it })
        }
    ) {
        AnimatedContent(
            targetState = style,
            transitionSpec = {
                (fadeIn(tween(220)) + slideInVertically(
                    animationSpec = tween(260),
                    initialOffsetY = { it / 12 }
                )) togetherWith (fadeOut(tween(140)) + slideOutVertically(
                    animationSpec = tween(200),
                    targetOffsetY = { -it / 12 }
                ))
            },
            label = "monthlyRestStyle"
        ) { currentStyle ->
            if (currentStyle == 0) {
                NewMonthlyRestStyle(year, annual, selectedMonth) { selectedMonth = it }
            } else {
                OldMonthlyRestStyle(year, annual)
            }
        }
    }
}

@Composable
private fun RestStyleToggle(style: Int, onChange: (Int) -> Unit) {
    val indicatorX by animateDpAsState(
        targetValue = if (style == 0) 0.dp else 46.dp,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 520f),
        label = "restStylePill"
    )
    Row(
        modifier = Modifier
            .width(96.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(Color(0xFFF1F5F9))
            .padding(2.dp)
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .offset(x = indicatorX)
                    .width(46.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Color(0xFF0F172A))
            )
            Row(Modifier.fillMaxSize()) {
                RestStyleLabel("新版", style == 0, Modifier.weight(1f)) {
                    if (style != 0) onChange(0)
                }
                RestStyleLabel("旧版", style == 1, Modifier.weight(1f)) {
                    if (style != 1) onChange(1)
                }
            }
        }
    }
}

@Composable
private fun RestStyleLabel(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val color by animateColorAsState(
        targetValue = if (selected) Color.White else Color(0xFF94A3B8),
        label = "restStyleLabelColor"
    )
    Box(
        modifier = modifier.fillMaxHeight().clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = color
        )
    }
}

@Composable
private fun NewMonthlyRestStyle(
    year: Int,
    annual: AnnualSummary,
    selectedMonth: Int,
    onSelectMonth: (Int) -> Unit
) {
    val monthValues = (0 until 12).map { annual.monthlyRestDays[it].toInt() }
    val restRate = if (annual.totalDays > 0) annual.restDays * 100.0 / annual.totalDays else 0.0
    val avgRest = annual.restDays / 12.0
    val maxRest = maxOf(monthValues.maxOrNull() ?: 0, 1)

    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RestMetricTile(
                title = "全年休息",
                value = "${annual.restDays}",
                unit = "天",
                background = Color(0xFFFFF7E6),
                color = Color(0xFFD97706),
                modifier = Modifier.weight(1f)
            )
            RestMetricTile(
                title = "休息率",
                value = String.format(Locale.US, "%.0f", restRate),
                unit = "%",
                background = Color(0xFFFFF1F2),
                color = Color(0xFFE11D48),
                modifier = Modifier.weight(1f)
            )
            RestMetricTile(
                title = "月均",
                value = String.format(Locale.US, "%.1f", avgRest),
                unit = "天",
                background = Color(0xFFEEF2FF),
                color = Color(0xFF4F46E5),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(12.dp))

        Box(Modifier.fillMaxWidth().height(RestChartHeight)) {
            Canvas(Modifier.matchParentSize()) {
                for (i in 1..3) {
                    val y = size.height - RestMaxBarHeight.toPx() * i / 3f
                    drawLine(
                        color = Color(0xFFF1F5F9),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
            Row(Modifier.fillMaxSize()) {
                monthValues.forEachIndexed { index, rest ->
                    RestChartBar(
                        month = index + 1,
                        rest = rest,
                        maxRest = maxRest,
                        selected = selectedMonth == index + 1,
                        onClick = { onSelectMonth(index + 1) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Canvas(Modifier.matchParentSize()) {
                val avgFraction = (avgRest / maxRest.toFloat()).toFloat().coerceIn(0f, 1f)
                val y = size.height - RestMaxBarHeight.toPx() * avgFraction
                drawLine(
                    color = Color(0xFF4F46E5).copy(alpha = 0.5f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        intervals = floatArrayOf(5.dp.toPx(), 4.dp.toPx())
                    )
                )
            }
        }

        Row(Modifier.fillMaxWidth()) {
            for (m in 1..12) {
                Box(
                    modifier = Modifier.weight(1f).clickable { onSelectMonth(m) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${m}月",
                        fontSize = 9.sp,
                        fontWeight = if (m == selectedMonth) FontWeight.Bold else FontWeight.Medium,
                        color = if (m == selectedMonth) Color(0xFFD97706) else Color(0xFF94A3B8)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        SelectedRestMonth(year, annual, selectedMonth)
        Spacer(Modifier.height(8.dp))
        Text(
            "全年 单工 ${annual.singleDays} 天 · 双工 ${annual.doubleDays} 天",
            fontSize = 9.sp,
            color = Color(0xFF94A3B8)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "单工 = 当天只上 1 个班次；双工 = 当天上 2 个或以上班次",
            fontSize = 9.sp,
            color = Color(0xFF94A3B8)
        )
    }
}

@Composable
private fun RestMetricTile(
    title: String,
    value: String,
    unit: String,
    background: Color,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            title,
            fontSize = 9.sp,
            color = color.copy(alpha = 0.8f),
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                color = color,
                maxLines = 1
            )
            Spacer(Modifier.width(2.dp))
            Text(
                unit,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                color = color.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun RestChartBar(
    month: Int,
    rest: Int,
    maxRest: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val barScale = remember(month) { Animatable(0f) }
    LaunchedEffect(rest, maxRest) {
        barScale.snapTo(0f)
        barScale.animateTo(
            targetValue = rest.toFloat(),
            animationSpec = tween(
                durationMillis = 650,
                delayMillis = month * 25,
                easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
            )
        )
    }
    val fraction = if (rest <= 0) 0f else (barScale.value / maxRest.toFloat()).coerceIn(0f, 1f)
    val barHeight = if (rest <= 0) 3.dp else (RestMaxBarHeight * fraction).coerceAtLeast(3.dp)
    val baseColor = when {
        rest <= 0 -> Color(0xFFE2E8F0)
        selected -> Color(0xFFF59E0B)
        else -> Color(0xFFFBBF24)
    }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(
                color = if (selected) Color(0xFFFFFBEB) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
    ) {
        if (rest > 0) {
            Text(
                "$rest",
                modifier = Modifier.align(Alignment.TopCenter),
                fontSize = 8.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color(0xFFD97706) else Color(0xFF94A3B8)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .width(if (selected) 14.dp else 11.dp)
                .height(barHeight)
                .clip(
                    RoundedCornerShape(
                        topStart = 6.dp,
                        topEnd = 6.dp,
                        bottomStart = 2.dp,
                        bottomEnd = 2.dp
                    )
                )
                .background(
                    Brush.verticalGradient(
                        listOf(baseColor, baseColor.copy(alpha = if (rest <= 0) 1f else 0.75f))
                    )
                )
        )
    }
}

@Composable
private fun SelectedRestMonth(year: Int, annual: AnnualSummary, month: Int) {
    val rest = annual.monthlyRestDays.getOrElse(month - 1) { 0f }.toInt()
    val total = YearMonth.of(year, month).lengthOfMonth()
    val pct = if (total > 0) rest * 100f / total else 0f
    val single = annual.monthlySingleDays.getOrElse(month - 1) { 0 }
    val double = annual.monthlyDoubleDays.getOrElse(month - 1) { 0 }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFFFFBEB),
        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "${month}月",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF334155)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "$rest",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFD97706)
                    )
                    Text(
                        " 天 / $total 天",
                        fontSize = 9.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "休息率 ${String.format(Locale.US, "%.0f", pct)}%",
                        fontSize = 10.sp,
                        color = Color(0xFF64748B)
                    )
                    RestMiniChip("单$single", Color(0xFFECFDF5), Color(0xFF059669))
                    RestMiniChip("双$double", Color(0xFFF5F3FF), Color(0xFF7C3AED))
                }
            }
            Box(
                modifier = Modifier.size(52.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawArc(
                        color = Color(0xFFFDE68A),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color(0xFFF59E0B),
                        startAngle = -90f,
                        sweepAngle = 360f * (pct.coerceIn(0f, 100f) / 100f),
                        useCenter = false,
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Text(
                    String.format(Locale.US, "%.0f%%", pct),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFD97706)
                )
            }
        }
    }
}

@Composable
private fun RestMiniChip(text: String, background: Color, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
private fun OldMonthlyRestStyle(year: Int, annual: AnnualSummary) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("全年 单工 ", fontSize = 9.sp, color = Color(0xFF94A3B8))
        Text(
            "${annual.singleDays}",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF059669)
        )
        Text(" 天 · 双工 ", fontSize = 9.sp, color = Color(0xFF94A3B8))
        Text(
            "${annual.doubleDays}",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF7C3AED)
        )
        Text(" 天", fontSize = 9.sp, color = Color(0xFF94A3B8))
    }
    Spacer(Modifier.height(8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (row in 0 until 3) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (col in 0 until 4) {
                    val month = row * 4 + col + 1
                    MonthRestCell(
                        year = year,
                        month = month,
                        rest = annual.monthlyRestDays[month - 1].toInt(),
                        single = annual.monthlySingleDays[month - 1],
                        double = annual.monthlyDoubleDays[month - 1],
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(
        "单工 = 当天只上 1 个班次；双工 = 当天上 2 个或以上班次",
        fontSize = 9.sp,
        color = Color(0xFF94A3B8)
    )
}
