package com.suishouhk.app

import android.content.Intent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

private val DayCellHeight = 62.dp
private val CalendarGap = 3.dp
private val HolidayDateRed = Color(0xFFE53935)

private data class DayBar(val company: String, val amount: Double)

private fun shiftGroup(shift: String): Int = when (shift) {
    "早班", "日班" -> 0
    "晚班" -> 1
    else -> 2
}

private fun buildDayBars(recs: List<IncomeItem>): List<DayBar> {
    val out = mutableListOf<DayBar>()
    for (group in 0..2) {
        val sums = linkedMapOf<String, Double>()
        for (r in recs) {
            if (shiftGroup(r.shift) != group) continue
            val company = r.company.ifEmpty { "其他" }
            sums[company] = (sums[company] ?: 0.0) + r.amount
        }
        sums.entries.sortedByDescending { it.value }.forEach { out.add(DayBar(it.key, it.value)) }
    }
    return out
}

private fun filterEmoji(filter: String?): String = when (filter) {
    "地盘" -> "🏗️"
    "酒楼" -> "🍽️"
    "补贴" -> "💰"
    else -> "🏭"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IncomeScreen(activity: ComponentActivity) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = remember { LocalDate.now() }
    var year by rememberSaveable { mutableIntStateOf(now.year) }
    var month by rememberSaveable { mutableIntStateOf(now.monthValue) }
    var industryFilter by remember { mutableStateOf<String?>(null) }
    var showAmount by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<IncomeItem>>(emptyList()) }
    var stats by remember { mutableStateOf<IncomeStats?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var selectedDay by remember { mutableStateOf<Int?>(null) }
    var pendingDelete by remember { mutableStateOf<IncomeItem?>(null) }
    var sheetOpen by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<IncomeItem?>(null) }
    var yearMode by remember { mutableStateOf(false) }
    var showCharts by remember { mutableStateOf(false) }
    var dataVersion by remember { mutableIntStateOf(0) }
    var syncFailed by remember { mutableStateOf(false) }
    val hasToken = remember { Api.token(context).isNotEmpty() }

    fun toast(msg: String) {
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    fun moveMonth(delta: Int) {
        val ym = YearMonth.of(year, month).plusMonths(delta.toLong())
        year = ym.year
        month = ym.monthValue
        selectedDay = null
    }

    if (!hasToken) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("请先登录", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        activity.startActivity(Intent(activity, MainActivity::class.java))
                        activity.finish()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandEmerald)
                ) {
                    Text("去登录")
                }
            }
        }
        return
    }

    // 先读本地缓存：秒开；没有缓存才显示加载中
    LaunchedEffect(year, month, industryFilter, yearMode, refreshKey, dataVersion) {
        val local = withContext(Dispatchers.IO) {
            loadLocalIncome(context, year, if (yearMode) null else month, industryFilter)
        }
        if (local != null) {
            items = local.items
            stats = local.stats
            loading = false
            failed = false
        } else {
            items = emptyList()
            stats = null
        }
    }

    // 后台同步整年数据；成功后本地缓存刷新界面
    LaunchedEffect(year, refreshKey) {
        val cached = withContext(Dispatchers.IO) { isIncomeYearCached(context, year) }
        if (!cached) loading = true
        failed = false
        syncFailed = false
        val ok = withContext(Dispatchers.IO) { syncIncomeYear(context, year) }
        if (ok) {
            dataVersion++
        } else {
            if (!cached) {
                items = emptyList()
                stats = null
                loading = false
                failed = true
            } else {
                loading = false
                syncFailed = true
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
                .padding(top = 10.dp, bottom = 90.dp)
        ) {
            IncomeMonthBar(
                title = if (yearMode) "${year}年" else String.format(Locale.US, "%d年%02d月", year, month),
                toggleLabel = if (yearMode) "月度" else "全年",
                onPrev = {
                    if (yearMode) year-- else moveMonth(-1)
                    selectedDay = null
                },
                onNext = {
                    if (yearMode) year++ else moveMonth(1)
                    selectedDay = null
                },
                onToggle = {
                    yearMode = !yearMode
                    selectedDay = null
                    if (yearMode) {
                        loading = true
                        failed = false
                    }
                }
            )
            if (loading) {
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = BrandEmerald,
                    trackColor = Color(0xFFE2E8F0)
                )
            }
            if (syncFailed) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFFBEB),
                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "⚠️ 刷新失败，正在显示本地缓存",
                            fontSize = 11.sp,
                            color = Color(0xFFB45309),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "重试",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF059669),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { refreshKey++ }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            if (yearMode) {
                // 年度报告以全屏年度报告弹层展示
            } else {
                Spacer(Modifier.height(8.dp))
                StatsGrid(
                    items = items,
                    stats = stats,
                    year = year,
                    month = month,
                    today = now,
                    showAmount = showAmount
                )
                Spacer(Modifier.height(12.dp))
                CalendarCard(
                    year = year,
                    month = month,
                    items = items,
                    showAmount = showAmount,
                    industryFilter = industryFilter,
                    onFilterChange = { industryFilter = it },
                    onToggleAmount = { showAmount = !showAmount },
                    onDayClick = { selectedDay = it }
                )
                Spacer(Modifier.height(12.dp))
                when {
                    loading && items.isEmpty() && !failed -> IncomeLoadingBlock()
                    failed -> IncomeLoadError { refreshKey++ }
                    !showCharts -> IncomeChartsToggle { showCharts = true }
                    else -> IncomeChartsSection(items, stats, year, month, industryFilter)
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingItem = null
                sheetOpen = true
            },
            containerColor = BrandEmerald,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(Icons.Filled.Add, contentDescription = "新增收入")
        }
    }

    if (yearMode) {
        IncomeAnnualBiliReport(
            year = year,
            items = items,
            stats = stats,
            loading = loading,
            failed = failed,
            onClose = { yearMode = false },
            onPrevYear = {
                if (!loading) {
                    loading = true
                    failed = false
                    year -= 1
                    selectedDay = null
                }
            },
            onNextYear = {
                if (!loading) {
                    loading = true
                    failed = false
                    year += 1
                    selectedDay = null
                }
            },
            onRetry = {
                loading = true
                failed = false
                refreshKey++
            }
        )
    }

    if (sheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false },
            sheetState = sheetState,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            IncomeSheetContent(
                edit = editingItem,
                items = items,
                onDismiss = { sheetOpen = false },
                onSaved = { msg ->
                    sheetOpen = false
                    toast(msg)
                    refreshKey++
                }
            )
        }
    }

    val day = selectedDay
    if (day != null) {
        val recs = items.filter { it.day == dateString(year, month, day) }
        DayDetailDialog(
            year = year,
            month = month,
            day = day,
            records = recs,
            onDismiss = { selectedDay = null },
            onEdit = { item ->
                selectedDay = null
                editingItem = item
                sheetOpen = true
            },
            onDelete = { item ->
                selectedDay = null
                pendingDelete = item
            }
        )
    }

    val deleting = pendingDelete
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除记录") },
            text = { Text("确定删除这条收入记录？") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    scope.launch {
                        val err = withContext(Dispatchers.IO) {
                            deleteIncomeRecord(context, deleting.id)
                        }
                        if (err == null) {
                            toast("已删除")
                            refreshKey++
                        } else {
                            toast(err)
                        }
                    }
                }) { Text("删除", color = Color(0xFFEF4444)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun IncomeLoadingBlock() {
    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = BrandEmerald)
    }
}

@Composable
private fun IncomeLoadError(onRetry: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE7ECF3)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("加载失败", fontSize = 13.sp, color = Muted)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onRetry) { Text("重试") }
        }
    }
}

@Composable
private fun IncomeChartsToggle(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .drawBehind {
                drawRoundRect(
                    color = Color(0xFFE2E8F0),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(6.dp.toPx(), 4.dp.toPx())
                        )
                    ),
                    cornerRadius = CornerRadius(18.dp.toPx())
                )
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "📊 显示数据分析图表",
            fontSize = 13.sp,
            color = Color(0xFF9CA3AF)
        )
    }
}

@Composable
private fun IncomeMonthBar(
    title: String,
    toggleLabel: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(BrandEmerald, BrandEmeraldDark)))
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev) {
            Icon(Icons.Filled.ChevronLeft, contentDescription = "上个月", tint = Color.White)
        }
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = Color.White.copy(alpha = 0.2f),
                modifier = Modifier.clickable(onClick = onToggle)
            ) {
                Text(
                    toggleLabel,
                    color = Color.White,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        IconButton(onClick = onNext) {
            Icon(Icons.Filled.ChevronRight, contentDescription = "下个月", tint = Color.White)
        }
    }
}

@Composable
private fun StatCard(icon: String, label: String, value: String, brush: Brush, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(brush)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(36.dp)) {
            Text(icon, fontSize = 16.sp)
            Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 9.sp)
        }
        Text(
            value,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun StatsGrid(
    items: List<IncomeItem>,
    stats: IncomeStats?,
    year: Int,
    month: Int,
    today: LocalDate,
    showAmount: Boolean
) {
    val isCurrentMonth = year == today.year && month == today.monthValue
    val totalDays = if (isCurrentMonth) today.dayOfMonth else YearMonth.of(year, month).lengthOfMonth()
    val workDays = items.map { it.day }.filter { d ->
        if (d.length < 10) return@filter false
        val dayNum = d.substring(8, 10).toIntOrNull() ?: return@filter false
        dayNum in 1..totalDays
    }.toSet().size
    val income = stats?.totalIncome ?: 0.0
    val hours = stats?.totalHours ?: 0.0
    val records = stats?.totalRecords ?: 0
    val incomeText = if (showAmount) "$ ${moneyText(income)}" else "做牛做马"

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(
                icon = if (showAmount) "💰" else "💪",
                label = "收入",
                value = incomeText,
                brush = Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF059669))),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                icon = "💼",
                label = "天数",
                value = "$workDays / $totalDays 天",
                brush = Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF7C3AED))),
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(
                icon = "⏱️",
                label = "工时",
                value = String.format(Locale.US, "%.1f h", hours),
                brush = Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF0891B2))),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                icon = "📋",
                label = "笔数",
                value = "$records 笔",
                brush = Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFFDB2777))),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CalendarCard(
    year: Int,
    month: Int,
    items: List<IncomeItem>,
    showAmount: Boolean,
    industryFilter: String?,
    onFilterChange: (String?) -> Unit,
    onToggleAmount: () -> Unit,
    onDayClick: (Int) -> Unit
) {
    val ym = remember(year, month) { YearMonth.of(year, month) }
    val daysInMonth = ym.lengthOfMonth()
    val leading = ym.atDay(1).dayOfWeek.value % 7
    val today = remember { LocalDate.now() }
    var menuOpen by remember { mutableStateOf(false) }

    val byDay = remember(items) {
        val map = HashMap<Int, MutableList<IncomeItem>>()
        for (i in items) {
            if (i.day.length < 10) continue
            val d = i.day.substring(8, 10).toIntOrNull() ?: continue
            map.getOrPut(d) { mutableListOf() }.add(i)
        }
        map
    }
    val dayTotals = remember(items) {
        byDay.mapValues { e -> e.value.sumOf { it.amount } }
    }
    val maxTotal = remember(dayTotals) {
        dayTotals.values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE7ECF3)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { menuOpen = true }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(filterEmoji(industryFilter), fontSize = 15.sp)
                        Icon(
                            Icons.Filled.ArrowDropDown,
                            contentDescription = "筛选行业",
                            tint = Color(0xFF94A3B8)
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        listOf(null to "全部", "地盘" to "🏗️ 地盘", "酒楼" to "🍽️ 酒楼", "补贴" to "💰 补贴")
                            .forEach { (value, label) ->
                                DropdownMenuItem(
                                    text = { Text(label, fontSize = 13.sp) },
                                    onClick = {
                                        menuOpen = false
                                        onFilterChange(value)
                                    }
                                )
                            }
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleAmount)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🏷️", fontSize = 12.sp)
                    Spacer(Modifier.width(3.dp))
                    Text(if (showAmount) "💰" else "🏷️", fontSize = 12.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CalendarGap)
            ) {
                listOf("日", "一", "二", "三", "四", "五", "六").forEach {
                    Text(
                        it,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF9CA3AF),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).padding(vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(3.dp))

            val totalCells = ((leading + daysInMonth + 6) / 7) * 7
            for (rowStart in 0 until totalCells step 7) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(CalendarGap)
                ) {
                    for (c in 0 until 7) {
                        val idx = rowStart + c
                        val dayNum = idx - leading + 1
                        if (dayNum < 1 || dayNum > daysInMonth) {
                            Spacer(Modifier.weight(1f).height(DayCellHeight))
                        } else {
                            val recs = byDay[dayNum] ?: emptyList()
                            val date = LocalDate.of(year, month, dayNum)
                            val isPast = date.isBefore(today)
                            val isHoliday = HkPublicHolidays.isPublicHoliday(date)
                            Box(Modifier.weight(1f)) {
                                CalendarDayCell(
                                    day = dayNum,
                                    recs = recs,
                                    maxTotal = maxTotal,
                                    showAmount = showAmount,
                                    isPast = isPast,
                                    isHoliday = isHoliday,
                                    onClick = { if (dayTotals.containsKey(dayNum)) onDayClick(dayNum) }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(CalendarGap))
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    day: Int,
    recs: List<IncomeItem>,
    maxTotal: Double,
    showAmount: Boolean,
    isPast: Boolean,
    isHoliday: Boolean,
    onClick: () -> Unit
) {
    val hasData = recs.isNotEmpty()
    val bars = remember(recs) { buildDayBars(recs) }
    val shape = RoundedCornerShape(8.dp)
    val bg = if (hasData) Color.White else Color(0xFFF8FAFC)
    var modifier = Modifier
        .fillMaxWidth()
        .height(DayCellHeight)
        .clip(shape)
        .background(bg)
    if (hasData) modifier = modifier.clickable(onClick = onClick)

    Box(modifier) {
        if (hasData) {
            Column(Modifier.fillMaxSize()) {
                bars.forEach { bar ->
                    val height = (DayCellHeight.value * (bar.amount / maxTotal).toFloat()).dp
                        .coerceAtLeast(3.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(height)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        incomeCompanyColor(bar.company),
                                        incomeCompanyDark(bar.company)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (height >= 9.dp) {
                            val fontSize = (height.value * 0.5f).coerceIn(6.5f, 10.5f).sp
                            Text(
                                text = if (showAmount) "+${moneyText(bar.amount)}" else bar.company,
                                color = Color.White,
                                fontSize = fontSize,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                                style = TextStyle(
                                    shadow = Shadow(
                                        color = Color(0x99000000),
                                        blurRadius = 3f,
                                        offset = Offset(0f, 1f)
                                    )
                                )
                            )
                        }
                    }
                }
            }
        } else if (isPast) {
            Text(
                "🌙",
                fontSize = 22.sp,
                modifier = Modifier.align(Alignment.Center).offset(y = 5.dp)
            )
        }
        val dateText = day.toString()
        val dateStyle = TextStyle(
            fontSize = if (hasData) 14.sp else 13.sp,
            fontWeight = FontWeight.Bold,
            shadow = if (hasData && !isHoliday) Shadow(
                color = Color.White.copy(alpha = 0.9f),
                blurRadius = 4f,
                offset = Offset.Zero
            ) else null
        )
        if (isHoliday) {
            val strokeWidth = with(LocalDensity.current) { 1.4.dp.toPx() }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 4.dp, top = 2.dp)
            ) {
                // 白色描边在下，红色字面在上
                Text(
                    text = dateText,
                    color = Color.White,
                    style = dateStyle.copy(
                        drawStyle = Stroke(width = strokeWidth, join = StrokeJoin.Round)
                    )
                )
                Text(
                    text = dateText,
                    color = HolidayDateRed,
                    style = dateStyle
                )
            }
        } else {
            Text(
                text = dateText,
                color = if (hasData) Color(0xFF0F172A) else Color(0xFF94A3B8),
                style = dateStyle,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 4.dp, top = 2.dp)
            )
        }
    }
}

@Composable
private fun DayDetailDialog(
    year: Int,
    month: Int,
    day: Int,
    records: List<IncomeItem>,
    onDismiss: () -> Unit,
    onEdit: (IncomeItem) -> Unit,
    onDelete: (IncomeItem) -> Unit
) {
    val total = records.sumOf { it.amount }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = String.format(Locale.US, "%d年%02d月%02d日", year, month, day),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color(0xFF94A3B8))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = String.format(Locale.US, "HK$ %.2f", total),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("${records.size} 笔", fontSize = 12.sp, color = Color(0xFF94A3B8))
                }
                Spacer(Modifier.height(8.dp))
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    records.forEach { r ->
                        DayRecordRow(
                            record = r,
                            onEdit = { onEdit(r) },
                            onDelete = { onDelete(r) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayRecordRow(record: IncomeItem, onEdit: () -> Unit, onDelete: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(incomeCompanyColor(record.company))
            )
            Spacer(Modifier.width(6.dp))
            Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFFECFDF5)) {
                Text(
                    record.industry,
                    fontSize = 10.sp,
                    color = Color(0xFF047857),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            if (record.shift.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Text(record.shift, fontSize = 10.sp, color = Color(0xFF94A3B8))
            }
            if (record.company.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Text(record.company, fontSize = 10.sp, color = Color(0xFF94A3B8))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "HK$ ${String.format(Locale.US, "%.2f", record.amount)}",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F2937)
            )
            if (record.hours > 0) {
                Spacer(Modifier.width(6.dp))
                Text(
                    "${decimalText(record.hours)}h",
                    fontSize = 11.sp,
                    color = Color(0xFF94A3B8)
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                "编辑",
                fontSize = 12.sp,
                color = Color(0xFF60A5FA),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
            Text(
                "删除",
                fontSize = 12.sp,
                color = Color(0xFFF87171),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onDelete)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
        if (record.note.isNotEmpty()) {
            Text(
                record.note,
                fontSize = 11.sp,
                color = Color(0xFF94A3B8),
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
