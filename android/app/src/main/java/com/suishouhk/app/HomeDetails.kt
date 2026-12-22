package com.suishouhk.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
internal fun WeatherDetailDialog(
    data: WeatherUi?,
    loading: Boolean,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            modifier = Modifier.fillMaxWidth().heightIn(max = 680.dp)
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "🌤️ 天气详情",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color(0xFF94A3B8))
                    }
                }
                if (data == null) {
                    if (loading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = BrandEmerald
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("正在加载天气…", fontSize = 13.sp, color = Muted)
                        }
                    } else {
                        Text("天气获取失败", fontSize = 13.sp, color = Muted)
                        TextButton(onClick = onRefresh) { Text("重试") }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(data.district, fontSize = 11.sp, color = Muted)
                            Text(
                                data.temp,
                                fontSize = 40.sp,
                                fontWeight = FontWeight.Bold,
                                color = Ink
                            )
                            Text(
                                "${data.cond} ${weatherEmoji(data.code)}",
                                fontSize = 13.sp,
                                color = Color(0xFF475569)
                            )
                        }
                        Text(weatherEmoji(data.code), fontSize = 46.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WeatherStat("湿度", "${data.humidity}%", Modifier.weight(1f))
                        WeatherStat("风速", data.wind, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WeatherStat("紫外线", "${data.uv}", Modifier.weight(1f))
                        WeatherStat("云量", "${data.cloud}%", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "未来 3 小时降雨",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF475569)
                    )
                    Spacer(Modifier.height(6.dp))
                    if (data.next3.isEmpty()) {
                        Text("暂无降雨预报", fontSize = 11.sp, color = Color(0xFF94A3B8))
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            data.next3.take(3).forEach { h ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFEFF6FF))
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(h.time, fontSize = 10.sp, color = Color(0xFF64748B))
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "${h.prob}%",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (h.prob > 50) Color(0xFFD97706) else Color(0xFF2563EB)
                                    )
                                }
                            }
                        }
                    }
                    if (data.hourly.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            "逐小时预报",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF475569)
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            data.hourly.forEach { h ->
                                Column(
                                    modifier = Modifier
                                        .width(54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFF8FAFC))
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(h.time, fontSize = 9.sp, color = Color(0xFF94A3B8))
                                    Text(
                                        "${h.temp}°",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Ink
                                    )
                                    Text("💧${h.rainProb}%", fontSize = 9.sp, color = Color(0xFF3B82F6))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "数据来源 ${data.source} · 更新 ${data.updateTime}",
                            fontSize = 9.sp,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "刷新",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandEmerald,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onRefresh)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFF8FAFC))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, fontSize = 10.sp, color = Color(0xFF94A3B8))
        Spacer(Modifier.height(2.dp))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Ink)
    }
}

private fun mtrLineColor(code: String): Color = when (code) {
    "TWL" -> Color(0xFFE2231A)
    "KTL" -> Color(0xFF00A040)
    "ISL" -> Color(0xFF0075C2)
    "TKL" -> Color(0xFF7D499D)
    "EAL" -> Color(0xFF53B7E8)
    "TCL" -> Color(0xFFF7943E)
    "AEL" -> Color(0xFF00888A)
    "DRL" -> Color(0xFFB5BD00)
    "TML" -> Color(0xFF9A3B26)
    "SIL" -> Color(0xFFCBD300)
    else -> Color(0xFF64748B)
}

@Composable
internal fun MtrDetailDialog(
    data: MtrUi?,
    loading: Boolean,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            modifier = Modifier.fillMaxWidth().heightIn(max = 700.dp)
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "🚇 地铁详情",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color(0xFF94A3B8))
                    }
                }
                if (data == null) {
                    if (loading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = BrandEmerald
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("正在加载地铁…", fontSize = 13.sp, color = Muted)
                        }
                    } else {
                        Text("地铁获取失败", fontSize = 13.sp, color = Muted)
                        TextButton(onClick = onRefresh) { Text("重试") }
                    }
                } else {
                    Text(data.station, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Text(
                        "${data.distance} · 每 30 秒自动刷新" +
                                if (data.updateTime.isNotEmpty()) " · 更新 ${data.updateTime}" else "",
                        fontSize = 10.sp,
                        color = Color(0xFF94A3B8)
                    )
                    Spacer(Modifier.height(8.dp))
                    if (data.stationLines.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            data.stationLines.forEach { name ->
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFF1F5F9)
                                ) {
                                    Text(
                                        name,
                                        fontSize = 10.sp,
                                        color = Color(0xFF475569),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (data.lineInfos.isEmpty()) {
                        Text("暂不到站信息", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    } else {
                        data.lineInfos.forEach { line ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE7ECF3)),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = mtrLineColor(line.code)
                                        ) {
                                            Text(
                                                line.code,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(Modifier.width(6.dp))
                                        Text(line.name, fontSize = 11.sp, color = Color(0xFF475569))
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Column(Modifier.weight(1f)) {
                                            Text("↑ 上行", fontSize = 9.sp, color = Color(0xFF94A3B8))
                                            if (line.up.isEmpty()) {
                                                Text("暂无", fontSize = 10.sp, color = Color(0xFFCBD5E1))
                                            } else {
                                                line.up.take(5).forEach { t ->
                                                    TrainRow(t)
                                                }
                                            }
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text("↓ 下行", fontSize = 9.sp, color = Color(0xFF94A3B8))
                                            if (line.down.isEmpty()) {
                                                Text("暂无", fontSize = 10.sp, color = Color(0xFFCBD5E1))
                                            } else {
                                                line.down.take(5).forEach { t ->
                                                    TrainRow(t)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "下一班：${data.next}",
                            fontSize = 10.sp,
                            color = Color(0xFF64748B),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "刷新",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandEmerald,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onRefresh)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainRow(train: MtrTrain) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            mtrStationDisplayName(train.destCode, train.dest),
            fontSize = 10.sp,
            color = Color(0xFF334155),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            train.etaText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (train.etaText == "即将") Color(0xFFD97706) else Color(0xFF0F172A)
        )
    }
}

@Composable
internal fun ExchangeDetailDialog(
    current: ExchangeUi?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var period by remember { mutableStateOf("1m") }
    var history by remember { mutableStateOf<ExchangeHistory?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableStateOf(0) }

    LaunchedEffect(period, retry) {
        loading = true
        failed = false
        val d = fetchExchangeHistory(context, period)
        if (d != null) {
            history = d
        } else {
            failed = true
        }
        loading = false
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            modifier = Modifier.fillMaxWidth().heightIn(max = 700.dp)
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "💱 港币兑人民币",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "关闭", tint = Color(0xFF94A3B8))
                    }
                }
                val rate = current?.rate?.takeIf { it > 0.0 } ?: history?.current ?: 0.0
                Text("当前汇率", fontSize = 11.sp, color = Color(0xFF94A3B8))
                Text(
                    String.format(Locale.US, "%.4f", rate),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink
                )
                Text(
                    "1 HKD = ${String.format(Locale.US, "%.4f", rate)} CNY · HK$100 = ¥${String.format(Locale.US, "%.2f", rate * 100)}",
                    fontSize = 11.sp,
                    color = Color(0xFF64748B)
                )
                if (current?.updateTime?.isNotEmpty() == true) {
                    Text(
                        "更新于 ${current.updateTime} · ${current.source}",
                        fontSize = 9.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("1m" to "1个月", "6m" to "半年", "1y" to "一年").forEach { (key, label) ->
                        val active = period == key
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (active) Color(0xFF059669) else Color(0xFFF1F5F9),
                            modifier = Modifier.clickable { period = key }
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

                val h = history
                if (h != null && h.points.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HistoryStat("最低", String.format(Locale.US, "%.4f", h.stats.min), Color(0xFF059669), Modifier.weight(1f))
                        HistoryStat("最高", String.format(Locale.US, "%.4f", h.stats.max), Color(0xFFDC2626), Modifier.weight(1f))
                        HistoryStat("平均", String.format(Locale.US, "%.4f", h.stats.avg), Color(0xFF2563EB), Modifier.weight(1f))
                        HistoryStat(
                            "变动",
                            (if (h.stats.changePercent >= 0) "+" else "") + String.format(Locale.US, "%.2f%%", h.stats.changePercent),
                            if (h.stats.changePercent >= 0) Color(0xFF059669) else Color(0xFFDC2626),
                            Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (loading) {
                    Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = BrandEmerald)
                    }
                } else if (failed || h == null || h.points.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("暂无足够的历史数据", fontSize = 12.sp, color = Color(0xFF94A3B8))
                            TextButton(onClick = { retry++ }) { Text("重试") }
                        }
                    }
                } else {
                    ExchangeLineChart(h.points)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(h.points.first().date, fontSize = 9.sp, color = Color(0xFF94A3B8))
                        Spacer(Modifier.weight(1f))
                        Text(h.points.last().date, fontSize = 9.sp, color = Color(0xFF94A3B8))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "数据来源 Frankfurter / exchangerate-api，仅供参考。",
                    fontSize = 9.sp,
                    color = Color(0xFF94A3B8)
                )
            }
        }
    }
}

@Composable
private fun ExchangeLineChart(points: List<ExchangePoint>) {
    val rates = remember(points) { points.map { it.rate.toFloat() } }
    val minRate = rates.minOrNull() ?: 0f
    val maxRate = rates.maxOrNull() ?: 1f
    val span = (maxRate - minRate).takeIf { it > 0.00001f } ?: 0.01f
    val color = if (rates.last() >= rates.first()) Color(0xFF059669) else Color(0xFFDC2626)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF8FAFC))
            .padding(8.dp)
    ) {
        val w = size.width
        val h = size.height
        for (i in 0..3) {
            val y = h * i / 3f
            drawLine(Color(0xFFE2E8F0), Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }
        if (rates.size < 2) return@Canvas
        val step = w / (rates.size - 1)
        val pts = rates.mapIndexed { i, v ->
            Offset(i * step, h * (1f - (v - minRate) / span))
        }
        val area = Path().apply {
            moveTo(pts.first().x, h)
            pts.forEach { lineTo(it.x, it.y) }
            lineTo(pts.last().x, h)
            close()
        }
        drawPath(
            area,
            Brush.verticalGradient(listOf(color.copy(alpha = 0.25f), color.copy(alpha = 0f)))
        )
        val line = Path().apply {
            moveTo(pts.first().x, pts.first().y)
            pts.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(
            line,
            color,
            style = Stroke(
                width = 2.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
        drawCircle(color, radius = 4.dp.toPx(), center = pts.last())
    }
}

@Composable
private fun HistoryStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFF8FAFC))
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontSize = 9.sp, color = Color(0xFF94A3B8))
        Spacer(Modifier.height(2.dp))
        Text(value, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
    }
}

@Composable
internal fun BusDialog(
    favorites: List<BusFavorite>,
    onFavoritesChange: (List<BusFavorite>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<BusRoute>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<BusRoute?>(null) }
    var stops by remember { mutableStateOf<List<BusStop>>(emptyList()) }
    var etaMap by remember { mutableStateOf<Map<String, List<BusEta>>>(emptyMap()) }
    var loadingStops by remember { mutableStateOf(false) }
    var etaLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showFavorites by remember { mutableStateOf(true) }

    fun isFavorite(route: String, stopId: String): Boolean =
        favorites.any { it.route == route && it.stopId == stopId }

    fun toggleFavorite(route: BusRoute, stop: BusStop) {
        val existing = favorites.any { it.route == route.route && it.stopId == stop.stop }
        val updated = if (existing) {
            favorites.filterNot { it.route == route.route && it.stopId == stop.stop }
        } else {
            favorites + BusFavorite(
                route = route.route,
                bound = route.bound,
                stopId = stop.stop,
                stopName = stop.nameTc,
                destTc = route.dest,
                origTc = route.orig
            )
        }
        onFavoritesChange(updated)
    }

    fun loadRoute(route: BusRoute) {
        selected = route
        query = ""
        results = emptyList()
        stops = emptyList()
        etaMap = emptyMap()
        error = null
        loadingStops = true
        etaLoading = false
        scope.launch {
            val list = fetchBusStops(context, route.route, route.bound)
            if (selected != route) return@launch
            stops = list
            loadingStops = false
            if (list.isEmpty()) {
                error = "没有找到站点"
                return@launch
            }
            etaLoading = true
            var acc = emptyMap<String, List<BusEta>>()
            for (chunk in list.chunked(5)) {
                val part = coroutineScope {
                    chunk.map { stop ->
                        async { stop.stop to fetchBusEta(context, route.route, route.bound, stop.stop) }
                    }.awaitAll().toMap()
                }
                if (selected != route) return@launch
                acc = acc + part
                etaMap = acc
            }
            etaLoading = false
        }
    }

    LaunchedEffect(query) {
        val q = query.trim()
        if (q.isEmpty()) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        delay(300)
        searching = true
        results = searchBusRoutes(context, q)
        searching = false
    }

    Dialog(
        onDismissRequest = { if (selected != null) selected = null else onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFFF5F7FB)
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (selected != null) selected = null else onDismiss()
                    }) {
                        Icon(
                            if (selected != null) Icons.Filled.ArrowBack else Icons.Filled.Close,
                            contentDescription = "返回",
                            tint = Color(0xFF475569)
                        )
                    }
                    Text(
                        if (selected != null) {
                            "${selected!!.route} · ${selected!!.orig} → ${selected!!.dest}"
                        } else {
                            "🚌 巴士到站"
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Ink,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (selected != null) {
                        IconButton(onClick = { loadRoute(selected!!) }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "刷新", tint = Color(0xFF475569))
                        }
                    }
                }

                val route = selected
                if (route == null) {
                    if (favorites.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "⭐ 收藏线路",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF475569)
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (showFavorites) "收起 ▲" else "展开 ▼",
                                fontSize = 10.sp,
                                color = Color(0xFF94A3B8),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { showFavorites = !showFavorites }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        if (showFavorites) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                favorites.forEach { fav ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFFFFBEB),
                                        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(
                                                horizontal = 10.dp, vertical = 8.dp
                                            ),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        fav.route,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color(0xFFB45309)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(
                                                        fav.destTc,
                                                        fontSize = 11.sp,
                                                        color = Color(0xFF475569),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    fav.stopName,
                                                    fontSize = 9.sp,
                                                    color = Color(0xFF94A3B8),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                "查看",
                                                fontSize = 11.sp,
                                                color = Color(0xFF2563EB),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        loadRoute(
                                                            BusRoute(
                                                                fav.route, fav.bound, fav.origTc, fav.destTc
                                                            )
                                                        )
                                                    }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                            )
                                            Text(
                                                "删除",
                                                fontSize = 11.sp,
                                                color = Color(0xFFF87171),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        onFavoritesChange(
                                                            favorites.filterNot {
                                                                it.route == fav.route && it.stopId == fav.stopId
                                                            }
                                                        )
                                                    }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = {
                            Text("输入巴士线路号或站点名称…", fontSize = 13.sp, color = Color(0xFF94A3B8))
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = Color(0xFF94A3B8))
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    if (searching) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = BrandEmerald
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("搜索中…", fontSize = 11.sp, color = Color(0xFF94A3B8))
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                    if (!searching && query.isNotBlank() && results.isEmpty()) {
                        Text(
                            "未找到相关巴士线路",
                            fontSize = 12.sp,
                            color = Color(0xFF94A3B8),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(results, key = { it.route + it.bound }) { r ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, Color(0xFFE7ECF3)),
                                modifier = Modifier.fillMaxWidth().clickable { loadRoute(r) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        r.route,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF2563EB),
                                        modifier = Modifier.width(64.dp)
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "${r.orig} → ${r.dest}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color(0xFF1F2937),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        Icons.Filled.ChevronRight,
                                        contentDescription = null,
                                        tint = Color(0xFFCBD5E1)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        "${route.orig} → ${route.dest}",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    if (loadingStops) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = BrandEmerald)
                        }
                    } else if (error != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(error ?: "", fontSize = 13.sp, color = Muted)
                            TextButton(onClick = { loadRoute(route) }) { Text("重试") }
                        }
                    } else {
                        if (etaLoading) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = BrandEmerald
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("正在获取到站时间…", fontSize = 10.sp, color = Color(0xFF94A3B8))
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(stops, key = { it.stop }) { stop ->
                                val etas = etaMap[stop.stop]
                                val starred = isFavorite(route.route, stop.stop)
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFE7ECF3)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(
                                            start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp
                                        ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${stop.seq}",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF94A3B8),
                                            modifier = Modifier.width(22.dp)
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                stop.nameTc,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = Color(0xFF1F2937),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                stop.nameEn,
                                                fontSize = 9.sp,
                                                color = Color(0xFF94A3B8),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            val first = etas?.firstOrNull()
                                            val second = etas?.getOrNull(1)
                                            Text(
                                                if (first == null) "—" else busEtaDisplay(first),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF2563EB)
                                            )
                                            if (second != null) {
                                                Text(
                                                    busEtaDisplay(second),
                                                    fontSize = 9.sp,
                                                    color = Color(0xFF94A3B8)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { toggleFavorite(route, stop) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                if (starred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                contentDescription = if (starred) "取消收藏" else "收藏",
                                                tint = if (starred) Color(0xFFF59E0B) else Color(0xFFCBD5E1)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun busEtaDisplay(eta: BusEta): String {
    return if (eta.eta.isEmpty()) eta.remark.ifEmpty { "—" } else busEtaText(eta.eta)
}

// Dialog 内容小工具（保留给后续扩展）
@Suppress("unused")
@Composable
private fun DialogColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp), content = content)
}
