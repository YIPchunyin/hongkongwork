package com.suishouhk.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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

private data class HalfBucket(val income: Double, val shifts: Double, val days: Int)

private fun buildHalf(items: List<IncomeItem>, first: Boolean, monthDays: Int): HalfBucket {
    var income = 0.0
    var shifts = 0.0
    val days = HashSet<String>()
    for (i in items) {
        if (i.company != "国益") continue
        if (i.day.length < 10) continue
        val d = i.day.substring(8, 10).toIntOrNull() ?: continue
        val inFirst = d <= 15
        if (inFirst != first) continue
        income += i.amount
        shifts += workUnits(i.shift)
        days.add(i.day)
    }
    return HalfBucket(income, shifts, days.size)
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
private fun ChartCard(title: String, trailing: String? = null, content: @Composable ColumnScope.() -> Unit) {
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
                if (trailing != null) {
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
            HalfRow("时段", "收入", "工数", "天数", header = true)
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
                    modifier = Modifier.weight(0.7f)
                )
                Text(
                    "$totalDays 天",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF475569),
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.7f)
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
private fun HalfRow(time: String, income: String, shifts: String, days: String, header: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(top = if (header) 0.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(time, fontSize = 10.sp, color = Color(0xFF94A3B8), modifier = Modifier.weight(1.5f))
        Text(income, fontSize = 10.sp, color = Color(0xFF94A3B8), textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        Text(shifts, fontSize = 10.sp, color = Color(0xFF94A3B8), textAlign = TextAlign.End, modifier = Modifier.weight(0.7f))
        Text(days, fontSize = 10.sp, color = Color(0xFF94A3B8), textAlign = TextAlign.End, modifier = Modifier.weight(0.7f))
    }
}

@Composable
private fun HalfDataRow(bucket: HalfBucket, label: String, range: String, dotColor: Color) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1.5f), verticalAlignment = Alignment.CenterVertically) {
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
            modifier = Modifier.weight(0.7f)
        )
        Text(
            "${bucket.days} 天",
            fontSize = 11.sp,
            color = Color(0xFF64748B),
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.7f)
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
        MiniBars(
            values = totals.map { it.toFloat() },
            labels = listOf("周日", "周一", "周二", "周三", "周四", "周五", "周六"),
            colors = listOf(
                Color(0xFFEF4444), Color(0xFFF59E0B), Color(0xFF10B981), Color(0xFF3B82F6),
                Color(0xFF8B5CF6), Color(0xFFEC4899), Color(0xFFEF4444)
            ),
            height = 110.dp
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

@Composable
internal fun IncomeAnnualSection(items: List<IncomeItem>, stats: IncomeStats?, year: Int) {
    val today = LocalDate.now()
    val isCurrentYear = year == today.year
    val totalDays = if (isCurrentYear) today.dayOfYear else LocalDate.of(year, 12, 31).dayOfYear
    val daySet = items.map { it.day }.filter { it.length >= 10 && it.startsWith("$year-") }.toSet()
    val workDays = daySet.size
    val restDays = (totalDays - workDays).coerceAtLeast(0)
    val attendance = if (totalDays > 0) workDays * 100.0 / totalDays else 0.0
    val totalIncome = stats?.totalIncome ?: 0.0
    val totalHours = stats?.totalHours ?: 0.0
    val avgMonthly = totalIncome / 12.0
    val avgDaily = if (workDays > 0) totalIncome / workDays else 0.0

    var bestMonth = 0
    var bestMonthIncome = 0.0
    for (m in 1..12) {
        val v = stats?.monthlyTotals?.get(String.format(Locale.US, "%d-%02d", year, m)) ?: 0.0
        if (v > bestMonthIncome) {
            bestMonthIncome = v
            bestMonth = m
        }
    }
    val monthLabels = (1..12).map { "${it}月" }
    val monthlyValues = (1..12).map { m ->
        (stats?.monthlyTotals?.get(String.format(Locale.US, "%d-%02d", year, m)) ?: 0.0).toFloat()
    }
    val monthlyMonthDays = remember(items) {
        val map = linkedMapOf<Int, MutableSet<String>>()
        for (i in items) {
            if (i.day.length < 10) continue
            val m = i.day.substring(5, 7).toIntOrNull() ?: continue
            map.getOrPut(m) { mutableSetOf() }.add(i.day)
        }
        (1..12).map { (map[it]?.size ?: 0).toFloat() }
    }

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
                    AnnualHeroBox("$workDays", "工作天数", Modifier.weight(1f))
                    AnnualHeroBox("$restDays", "休息天数", Modifier.weight(1f))
                    AnnualHeroBox(
                        String.format(Locale.US, "%.0f%%", attendance),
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
                if (bestMonth > 0) "${bestMonth}月" else "—",
                if (bestMonth > 0) "HK$ ${moneyText(bestMonthIncome)}" else null,
                Modifier.weight(1f)
            )
        }

        ChartCard(title = "📈 月度收入趋势") {
            MiniBars(
                values = monthlyValues,
                labels = monthLabels,
                colors = monthlyValues.mapIndexed { i, v ->
                    if (i + 1 == bestMonth && v > 0f) Color(0xFFF59E0B) else Color(0xFF10B981)
                },
                height = 130.dp
            )
        }
        ChartCard(title = "📅 每月工作天数") {
            MiniBars(
                values = monthlyMonthDays,
                labels = monthLabels,
                colors = monthlyMonthDays.map { Color(0xFF3B82F6) },
                height = 120.dp
            )
        }

        IndustryCard(stats)
        CompanyCard(stats)
        WeekdayCard(items)
        TopDaysCard(items)
        CompanyHourlyCard(items)
        ShiftCard(items, stats)
        StabilityCard(items)
        HourlyTrendCard(items)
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
