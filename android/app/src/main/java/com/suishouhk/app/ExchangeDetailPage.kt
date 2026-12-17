package com.suishouhk.app

import android.content.Context
import android.graphics.Color as AndroidColor
import android.widget.TextView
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.components.LimitLine
import com.github.mikephil.charting.components.MarkerView
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet
import com.github.mikephil.charting.highlight.Highlight
import com.github.mikephil.charting.utils.MPPointF
import java.util.Locale
import kotlin.math.roundToInt

private val ExchangePrimary = Color(0xFF0F9D78)
private val ExchangePrimaryDark = Color(0xFF047857)
private val ExchangeUp = Color(0xFF059669)
private val ExchangeDown = Color(0xFFDC2626)

@Composable
internal fun ExchangeDetailPage(
    current: ExchangeUi?,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var period by remember { mutableStateOf("1m") }
    var history by remember { mutableStateOf<ExchangeHistory?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var retryTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(period, retryTick) {
        loading = true
        failed = false
        history = null
        val d = fetchExchangeHistory(context, period)
        if (d != null) {
            history = d
        } else {
            failed = true
        }
        loading = false
    }

    val historyRate = history?.current?.takeIf { it > 0.0 }
    val rate = current?.rate?.takeIf { it > 0.0 } ?: historyRate ?: 0.0
    val reverse = current?.reverse?.takeIf { it > 0.0 }
        ?: if (rate > 0.0) 1.0 / rate else 0.0

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = WarmPage
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = WarmInk
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            "港币汇率",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = WarmInk
                        )
                        Text(
                            "HKD → CNY · 参考汇率",
                            fontSize = 10.sp,
                            color = WarmInk3
                        )
                    }
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(horizontal = 14.dp)
                                .size(18.dp),
                            strokeWidth = 2.dp,
                            color = ExchangePrimary
                        )
                    } else {
                        IconButton(onClick = {
                            onRefresh()
                            retryTick++
                        }) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "刷新",
                                tint = WarmInk2
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp)
                ) {
                    ExchangeHero(
                        rate = rate,
                        reverse = reverse,
                        current = current
                    )
                    Spacer(Modifier.height(12.dp))
                    ExchangePeriodTabs(
                        period = period,
                        onSelect = { period = it }
                    )
                    Spacer(Modifier.height(12.dp))

                    val h = history
                    if (h != null && h.points.isNotEmpty()) {
                        ExchangeStatsGrid(h)
                        Spacer(Modifier.height(12.dp))
                    }

                    ExchangeChartCard(
                        points = h?.points.orEmpty(),
                        stats = h?.stats,
                        loading = loading,
                        failed = failed,
                        onRetry = {
                            retryTick++
                            onRefresh()
                        }
                    )
                    Spacer(Modifier.height(12.dp))

                    if (h != null && h.points.isNotEmpty()) {
                        ExchangeRecentCard(h.points)
                        Spacer(Modifier.height(12.dp))
                    }

                    ExchangeConverter(rate = rate)
                    Spacer(Modifier.height(12.dp))

                    Text(
                        "数据来源 Frankfurter / exchangerate-api，仅供参考。",
                        fontSize = 9.sp,
                        color = WarmInk3
                    )
                }
            }
        }
    }
}

@Composable
private fun ExchangeHero(rate: Double, reverse: Double, current: ExchangeUi?) {
    val heroShape = RoundedCornerShape(26.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(heroShape)
            .background(
                Brush.linearGradient(
                    listOf(ExchangePrimaryDark, ExchangePrimary, Color(0xFF14B8A6))
                )
            )
            .padding(18.dp)
    ) {
        Column {
            Text(
                "1 港币兑换人民币",
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    if (rate > 0.0) String.format(Locale.US, "%.4f", rate) else "--",
                    color = Color.White,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f)
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "CNY",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (reverse > 0.0) String.format(Locale.US, "1 CNY = %.4f HKD", reverse) else "",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 10.sp
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExchangeHeroChip(
                    title = "HK$100",
                    value = if (rate > 0.0) "¥${String.format(Locale.US, "%.2f", rate * 100)}" else "¥--",
                    modifier = Modifier.weight(1f)
                )
                ExchangeHeroChip(
                    title = "¥100",
                    value = if (reverse > 0.0) "HK$${String.format(Locale.US, "%.2f", reverse * 100)}" else "HK$--",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            val info = current?.let {
                listOf(it.updateTime, it.source).filter { part -> part.isNotBlank() }.joinToString(" · ")
            }.orEmpty()
            Text(
                if (info.isNotEmpty()) "更新 ${info}" else "实时参考汇率",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExchangeHeroChip(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            title,
            color = Color.White.copy(alpha = 0.75f),
            fontSize = 9.sp
        )
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ExchangePeriodTabs(period: String, onSelect: (String) -> Unit) {
    val tabs = listOf("1m" to "1个月", "6m" to "半年", "1y" to "1年")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tabs.forEach { (key, label) ->
            val active = period == key
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (active) ExchangePrimary else WarmSurface,
                border = BorderStroke(1.dp, if (active) ExchangePrimary else WarmLine),
                modifier = Modifier
                    .weight(1f)
                    .pressClickable { if (!active) onSelect(key) }
            ) {
                Text(
                    label,
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) Color.White else WarmInk2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun ExchangeStatsGrid(history: ExchangeHistory) {
    val minPoint = history.points.minByOrNull { it.rate }
    val maxPoint = history.points.maxByOrNull { it.rate }
    val change = history.stats.changePercent
    val changeColor = if (change >= 0) ExchangeUp else ExchangeDown

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExchangeStatCard(
                label = "区间最低",
                value = String.format(Locale.US, "%.4f", history.stats.min),
                sub = minPoint?.date.orEmpty(),
                color = ExchangePrimaryDark,
                modifier = Modifier.weight(1f)
            )
            ExchangeStatCard(
                label = "区间最高",
                value = String.format(Locale.US, "%.4f", history.stats.max),
                sub = maxPoint?.date.orEmpty(),
                color = ExchangeDown,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExchangeStatCard(
                label = "区间均价",
                value = String.format(Locale.US, "%.4f", history.stats.avg),
                sub = "历史平均值",
                color = Color(0xFF2563EB),
                modifier = Modifier.weight(1f)
            )
            ExchangeStatCard(
                label = "区间变动",
                value = String.format(Locale.US, "%+.2f%%", change),
                sub = "较期初",
                color = changeColor,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ExchangeStatCard(
    label: String,
    value: String,
    sub: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(WarmSurface)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            label,
            fontSize = 9.sp,
            color = WarmInk3
        )
        Spacer(Modifier.height(3.dp))
        Text(
            value,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            sub,
            fontSize = 9.sp,
            color = WarmInk3,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ExchangeChartCard(
    points: List<ExchangePoint>,
    stats: ExchangeStats?,
    loading: Boolean,
    failed: Boolean,
    onRetry: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = WarmSurface,
        border = BorderStroke(1.dp, WarmLine),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "汇率走势",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = WarmInk,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "双指缩放",
                    fontSize = 9.sp,
                    color = WarmInk3
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "5日均线 · 均价线 · 点按数据查看日期和汇率",
                fontSize = 9.sp,
                color = WarmInk3
            )
            Spacer(Modifier.height(8.dp))
            when {
                loading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = ExchangePrimary)
                }

                failed || points.isEmpty() || stats == null -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        "暂无足够的历史数据",
                        fontSize = 12.sp,
                        color = WarmInk3
                    )
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = onRetry) { Text("重试") }
                }

                else -> {
                    ExchangeRateChart(
                        points = points,
                        stats = stats,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    val first = points.firstOrNull()
                    val last = points.lastOrNull()
                    val amplitude = if (stats.avg > 0.0) {
                        (stats.max - stats.min) / stats.avg * 100.0
                    } else {
                        0.0
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${first?.date.orEmpty()} ~ ${last?.date.orEmpty()}",
                            fontSize = 9.sp,
                            color = WarmInk3,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "振幅 ${String.format(Locale.US, "%.2f", amplitude)}%",
                            fontSize = 9.sp,
                            color = WarmInk3
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExchangeRecentCard(points: List<ExchangePoint>) {
    val start = (points.size - 6).coerceAtLeast(0)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = WarmSurface,
        border = BorderStroke(1.dp, WarmLine),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "最近记录",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = WarmInk,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "近 6 个交易日",
                    fontSize = 9.sp,
                    color = WarmInk3
                )
            }
            Spacer(Modifier.height(8.dp))
            for (index in points.indices.reversed()) {
                if (index < start) break
                val point = points[index]
                val previous = points.getOrNull(index - 1)
                val pct = if (previous != null && previous.rate > 0.0) {
                    (point.rate - previous.rate) / previous.rate * 100.0
                } else {
                    null
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        point.date,
                        fontSize = 10.sp,
                        color = WarmInk2,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        String.format(Locale.US, "%.4f", point.rate),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmInk,
                        modifier = Modifier.width(72.dp),
                        textAlign = TextAlign.End
                    )
                    Text(
                        pct?.let {
                            String.format(Locale.US, "%+.2f%%", it)
                        } ?: "--",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = if ((pct ?: 0.0) >= 0.0) ExchangeUp else ExchangeDown,
                        modifier = Modifier.width(72.dp),
                        textAlign = TextAlign.End
                    )
                }
                if (index > start) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(WarmDivider)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExchangeConverter(rate: Double) {
    var amountText by remember { mutableStateOf("100") }
    var hkdToCny by remember { mutableStateOf(true) }
    val amount = amountText.toDoubleOrNull()
    val converted = if (amount != null && rate > 0.0) {
        if (hkdToCny) amount * rate else amount / rate
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = WarmSurface,
        border = BorderStroke(1.dp, WarmLine),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                "快速换算",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = WarmInk
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF1F5F9))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CurrencyDirectionTab(
                    label = "HK$ → ¥",
                    active = hkdToCny,
                    modifier = Modifier.weight(1f)
                ) { hkdToCny = true }
                CurrencyDirectionTab(
                    label = "¥ → HK$",
                    active = !hkdToCny,
                    modifier = Modifier.weight(1f)
                ) { hkdToCny = false }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                placeholder = {
                    Text("输入金额", fontSize = 13.sp, color = WarmInk3)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ExchangePrimary,
                    unfocusedBorderColor = WarmLine,
                    focusedContainerColor = WarmSurface,
                    unfocusedContainerColor = WarmSurface,
                    cursorColor = ExchangePrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    if (hkdToCny) "¥" else "HK$",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = ExchangePrimaryDark,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    if (converted != null) String.format(Locale.US, "%.2f", converted) else "--",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    color = ExchangePrimaryDark,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                if (rate > 0.0) {
                    "按 1 HKD = ${String.format(Locale.US, "%.4f", rate)} CNY 计算"
                } else {
                    "等待汇率数据"
                },
                fontSize = 9.sp,
                color = WarmInk3
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("100", "500", "1000").forEach { preset ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF1F5F9))
                            .clickable { amountText = preset }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            preset,
                            fontSize = 10.sp,
                            color = WarmInk2
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencyDirectionTab(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(if (active) ExchangePrimary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) Color.White else WarmInk2
        )
    }
}

@Composable
private fun ExchangeRateChart(
    points: List<ExchangePoint>,
    stats: ExchangeStats,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            LineChart(ctx).apply {
                description.isEnabled = false
                setBackgroundColor(AndroidColor.TRANSPARENT)
                setNoDataText("暂无历史数据")
                setNoDataTextColor(AndroidColor.parseColor("#94A3B8"))
                setTouchEnabled(true)
                setDragEnabled(true)
                setDragXEnabled(true)
                setDragYEnabled(false)
                setScaleEnabled(true)
                setScaleXEnabled(true)
                setScaleYEnabled(false)
                setPinchZoom(true)
                isDoubleTapToZoomEnabled = true
                setHighlightPerDragEnabled(true)
                setDrawGridBackground(false)
                setDrawBorders(false)
                setExtraOffsets(6f, 6f, 6f, 6f)

                xAxis.position = XAxis.XAxisPosition.BOTTOM
                xAxis.setDrawGridLines(false)
                xAxis.setDrawAxisLine(false)
                xAxis.textColor = AndroidColor.parseColor("#94A3B8")
                xAxis.textSize = 10f
                xAxis.setAvoidFirstLastClipping(true)
                xAxis.setGranularity(1f)
                xAxis.isGranularityEnabled = true
                xAxis.setLabelCount(4, false)

                axisRight.isEnabled = false
                axisLeft.setDrawAxisLine(false)
                axisLeft.setDrawGridLines(true)
                axisLeft.gridColor = AndroidColor.parseColor("#EEF2F6")
                axisLeft.gridLineWidth = 1f
                axisLeft.textColor = AndroidColor.parseColor("#94A3B8")
                axisLeft.textSize = 10f
                axisLeft.setLabelCount(4, false)
                axisLeft.setDrawLabels(true)

                legend.isEnabled = true
                legend.textColor = AndroidColor.parseColor("#64748B")
                legend.textSize = 10f
                legend.form = Legend.LegendForm.LINE
                legend.formSize = 8f
                legend.horizontalAlignment = Legend.LegendHorizontalAlignment.RIGHT
                legend.verticalAlignment = Legend.LegendVerticalAlignment.TOP
                legend.orientation = Legend.LegendOrientation.HORIZONTAL
                legend.isWordWrapEnabled = true
            }
        },
        update = { chart ->
            val signature = points.hashCode()
            if (chart.tag != signature) {
                chart.tag = signature
                applyExchangeChartData(chart, points, stats)
            }
        }
    )
}

private fun applyExchangeChartData(
    chart: LineChart,
    points: List<ExchangePoint>,
    stats: ExchangeStats
) {
    val firstRate = points.firstOrNull()?.rate ?: 0.0
    val lastRate = points.lastOrNull()?.rate ?: 0.0
    val lineColor = AndroidColor.parseColor(
        if (lastRate >= firstRate) "#059669" else "#DC2626"
    )
    val entries = points.mapIndexed { index, point ->
        Entry(index.toFloat(), point.rate.toFloat())
    }
    val rateSet = LineDataSet(entries, "HKD→CNY").apply {
        color = lineColor
        lineWidth = 2.2f
        mode = LineDataSet.Mode.CUBIC_BEZIER
        cubicIntensity = 0.15f
        setDrawCircles(false)
        setDrawValues(false)
        setDrawFilled(true)
        fillColor = lineColor
        fillAlpha = 40
        setDrawHorizontalHighlightIndicator(false)
        setDrawVerticalHighlightIndicator(true)
        highlightLineWidth = 1f
        highLightColor = lineColor
    }
    val dataSets = mutableListOf<ILineDataSet>(rateSet)

    if (points.size >= 5) {
        val maEntries = mutableListOf<Entry>()
        for (index in 4 until points.size) {
            var sum = 0.0
            for (j in index - 4..index) {
                sum += points[j].rate
            }
            maEntries.add(Entry(index.toFloat(), (sum / 5.0).toFloat()))
        }
        val maSet = LineDataSet(maEntries, "5日均线").apply {
            color = AndroidColor.parseColor("#F59E0B")
            lineWidth = 1.4f
            mode = LineDataSet.Mode.LINEAR
            setDrawCircles(false)
            setDrawValues(false)
            setHighlightEnabled(false)
            enableDashedLine(8f, 4f, 0f)
        }
        dataSets.add(maSet)
    }

    chart.setData(LineData(dataSets))

    chart.axisLeft.removeAllLimitLines()
    if (stats.avg > 0.0) {
        val averageLine = LimitLine(
            stats.avg.toFloat(),
            String.format(Locale.US, "均价 %.4f", stats.avg)
        ).apply {
            lineWidth = 1f
            this.lineColor = AndroidColor.parseColor("#94A3B8")
            textColor = AndroidColor.parseColor("#64748B")
            textSize = 9f
            enableDashedLine(8f, 4f, 0f)
            labelPosition = LimitLine.LimitLabelPosition.RIGHT_TOP
        }
        chart.axisLeft.addLimitLine(averageLine)
    }

    val values = points.map { it.rate }
    val yMin = values.minOrNull() ?: 0.0
    val yMax = values.maxOrNull() ?: 1.0
    val spread = (yMax - yMin).coerceAtLeast(0.0008)
    val pad = maxOf(spread * 0.18, 0.0006)
    chart.axisLeft.axisMinimum = (yMin - pad).toFloat()
    chart.axisLeft.axisMaximum = (yMax + pad).toFloat()
    chart.axisLeft.valueFormatter = object : ValueFormatter() {
        override fun getFormattedValue(value: Float): String =
            String.format(Locale.US, "%.4f", value)
    }

    val dateLabels = points.map { it.date }
    chart.xAxis.valueFormatter = object : ValueFormatter() {
        override fun getFormattedValue(value: Float): String {
            val index = value.roundToInt()
            return if (index in dateLabels.indices) shortExchangeDate(dateLabels[index]) else ""
        }
    }
    chart.xAxis.axisMinimum = 0f
    chart.xAxis.axisMaximum = (points.size - 1).coerceAtLeast(1).toFloat()
    chart.xAxis.setLabelCount(minOf(4, maxOf(2, points.size)), false)

    chart.marker = ExchangeMarkerView(chart.context, dateLabels)
    chart.notifyDataSetChanged()
    chart.fitScreen()
    chart.animateX(320)
    chart.invalidate()
}

private class ExchangeMarkerView(
    context: Context,
    private val dates: List<String>
) : MarkerView(context, R.layout.chart_marker) {
    private val dateView: TextView = findViewById(R.id.markerDate)
    private val valueView: TextView = findViewById(R.id.markerValue)

    override fun refreshContent(e: Entry, highlight: Highlight) {
        val index = e.x.roundToInt()
        dateView.text = dates.getOrElse(index) { "" }
        valueView.text = if (highlight.dataSetIndex == 0) {
            String.format(Locale.US, "1 HKD = %.4f CNY", e.y)
        } else {
            String.format(Locale.US, "5日均线 %.4f", e.y)
        }
        super.refreshContent(e, highlight)
    }

    override fun getOffset(): MPPointF =
        MPPointF(-(width / 2f), -height.toFloat() - 12f)
}

private fun shortExchangeDate(date: String): String {
    if (date.length >= 10) return date.substring(5, 10)
    return date
}
