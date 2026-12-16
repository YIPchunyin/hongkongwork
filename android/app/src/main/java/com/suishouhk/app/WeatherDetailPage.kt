package com.suishouhk.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun WeatherDetailPage(
    data: WeatherUi?,
    loading: Boolean,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit
) {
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
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = WarmInk
                        )
                    }
                    Text(
                        "天气详情",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmInk,
                        modifier = Modifier.weight(1f)
                    )
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = BrandEmerald
                        )
                        Spacer(Modifier.width(14.dp))
                    } else {
                        IconButton(onClick = onRefresh) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "刷新",
                                tint = WarmInk2
                            )
                        }
                    }
                }

                if (data == null) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        if (loading) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = BrandEmerald)
                                Spacer(Modifier.height(10.dp))
                                Text("正在加载天气…", fontSize = 12.sp, color = WarmInk3)
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("天气获取失败", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WarmInk)
                                Spacer(Modifier.height(4.dp))
                                Text("检查网络后再试一次", fontSize = 12.sp, color = WarmInk3)
                                Spacer(Modifier.height(10.dp))
                                TextButton(onClick = onRefresh) { Text("重试") }
                            }
                        }
                    }
                } else {
                    WeatherContent(data)
                }
            }
        }
    }
}

@Composable
private fun WeatherContent(data: WeatherUi) {
    val todayHourly = remember(data.hourly, data.daily) {
        val todayDate = data.daily.firstOrNull()?.date
        val filtered = if (todayDate.isNullOrEmpty()) data.hourly
        else data.hourly.filter { it.date == todayDate }.ifEmpty { data.hourly }
        filtered
    }
    var activeDay by remember(data.daily) { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp)
    ) {
        // 当前天气 Hero
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF3B82F6), Color(0xFF4F46E5))
                    )
                )
                .padding(20.dp)
        ) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.10f),
                    radius = size.width * 0.35f,
                    center = Offset(size.width * 1.02f, -size.height * 0.15f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.07f),
                    radius = size.width * 0.3f,
                    center = Offset(-size.width * 0.05f, size.height * 1.08f)
                )
            }
            Column {
                Text(
                    data.district,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            data.temp,
                            color = Color.White,
                            fontSize = 56.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            data.cond,
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 13.sp
                        )
                    }
                    Text(weatherEmoji(data.code), fontSize = 58.sp)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    weatherHeroStat("湿度", "${data.humidity}%", Modifier.weight(1f))
                    weatherHeroStat("风速", data.wind, Modifier.weight(1f))
                    weatherHeroStat(
                        "紫外线",
                        "${data.uv} · ${uvLevel(data.uv.toDouble())}",
                        Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "📡 ${data.source} · 更新 ${data.updateTime.ifEmpty { "--" }}",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 10.sp
                )
            }
        }

        // 近 3 小时降雨
        if (data.next3.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            WeatherSection(title = "🌧 近 3 小时降雨概率") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    data.next3.take(3).forEach { hour ->
                        val color = when {
                            hour.prob > 70 -> Color(0xFFEF4444)
                            hour.prob > 50 -> Color(0xFFF59E0B)
                            hour.prob > 30 -> Color(0xFF3B82F6)
                            else -> Color(0xFF9CA3AF)
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFFF8FAFC))
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(hour.time, fontSize = 10.sp, color = WarmInk3)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${hour.prob}%",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = color
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(Color(0xFFE7ECF3))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((hour.prob / 100f).coerceIn(0f, 1f))
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(color)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 多日预报
        if (data.daily.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            WeatherSection(title = "📅 未来 ${data.daily.size} 天预报") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    data.daily.forEachIndexed { index, day ->
                        val selected = index == activeDay
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) Color(0xFFEFF6FF) else Color.Transparent)
                                .clickable { activeDay = index }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                dayLabel(day.date),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) Color(0xFF2563EB) else WarmInk2,
                                modifier = Modifier.width(38.dp)
                            )
                            Text(
                                weatherEmoji(day.weatherCode),
                                fontSize = 20.sp,
                                modifier = Modifier.width(30.dp)
                            )
                            Text(
                                day.weatherDesc.ifEmpty { day.weatherText },
                                fontSize = 11.sp,
                                color = WarmInk2,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "${Math.round(day.tempMax)}°/${Math.round(day.tempMin)}°",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = WarmInk
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${day.rainProb}%",
                                fontSize = 10.sp,
                                color = Color(0xFF3B82F6)
                            )
                        }
                    }
                }
                val selectedDay = data.daily.getOrNull(activeDay)
                if (selectedDay != null) {
                    Spacer(Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFEFF6FF))
                            .padding(12.dp)
                    ) {
                        Text(
                            "${dayLabel(selectedDay.date)} · ${selectedDay.weatherDesc}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D4ED8)
                        )
                        if (selectedDay.weatherText.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                selectedDay.weatherText,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = Color(0xFF334155)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            forecastStat(
                                "温度",
                                "${Math.round(selectedDay.tempMin)}° ~ ${Math.round(selectedDay.tempMax)}°",
                                Modifier.weight(1f)
                            )
                            forecastStat(
                                "湿度",
                                "${selectedDay.humidityMin}% ~ ${selectedDay.humidityMax}%",
                                Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            forecastStat(
                                "降雨",
                                "${selectedDay.rainProb}% ${selectedDay.psrRating}",
                                Modifier.weight(1f)
                            )
                            forecastStat(
                                "风力",
                                selectedDay.wind.ifEmpty { "--" },
                                Modifier.weight(1.35f)
                            )
                        }
                    }
                }
            }
        }

        // 今日逐时
        if (todayHourly.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            WeatherSection(title = "🕐 今日逐时预报") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    todayHourly.forEach { hour ->
                        Column(
                            modifier = Modifier
                                .width(58.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF8FAFC))
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(hour.time, fontSize = 9.sp, color = WarmInk3)
                            Spacer(Modifier.height(2.dp))
                            Text(weatherEmoji(hour.code), fontSize = 18.sp)
                            Text(
                                "${hour.temp}°",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = WarmInk
                            )
                            Text(
                                "💧${hour.rainProb}%",
                                fontSize = 9.sp,
                                color = Color(0xFF3B82F6)
                            )
                        }
                    }
                }
            }
        }

        // 详细天气数据
        Spacer(Modifier.height(14.dp))
        WeatherSection(title = "📊 详细天气数据") {
            val metrics = listOf(
                "温度" to "${Math.round(data.tempValue)}°C",
                "体感温度" to data.feelsLike,
                "湿度" to "${data.humidity}%",
                "风速" to data.wind,
                "风向" to "${data.windDirectionText} (${data.windDirection}°)",
                "云量" to "${data.cloud}%",
                "紫外线" to "${data.uv} (${uvLevel(data.uv.toDouble())})",
                "气压" to "${data.pressure} hPa",
                "数据来源" to data.source
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                metrics.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pair.forEach { (label, value) ->
                            weatherMetric(label, value, Modifier.weight(1f))
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 天文台文字预报
        val forecast = data.forecast
        if (forecast.generalSituation.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            WeatherSection(title = "🌏 天气概况") {
                Text(
                    forecast.generalSituation,
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = WarmInk2
                )
            }
        }
        if (forecast.forecastDesc.isNotEmpty() || forecast.forecastPeriod.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            WeatherSection(title = "📢 ${forecast.forecastPeriod.ifEmpty { "天气预报" }}") {
                Text(
                    forecast.forecastDesc,
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = WarmInk2
                )
            }
        }
        if (forecast.outlook.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            WeatherSection(title = "👀 展望") {
                Text(
                    forecast.outlook,
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = WarmInk2
                )
            }
        }
        if (forecast.tcInfo.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFFFFFBEB),
                border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "🌀 热带气旋信息",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF92400E)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        forecast.tcInfo,
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        color = Color(0xFF78350F)
                    )
                }
            }
        }

        if (data.lightning.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            WeatherSection(title = "⚡ 闪电监测") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    data.lightning.forEach { lightning ->
                        val color = try {
                            Color(android.graphics.Color.parseColor(lightning.color))
                        } catch (_: Exception) {
                            Color(0xFFF59E0B)
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFF8FAFC))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(color)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "${lightning.date} ${lightning.time}",
                                fontSize = 10.sp,
                                color = WarmInk2
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = WarmSurface,
        border = BorderStroke(1.dp, WarmLine),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = WarmInk
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun weatherHeroStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Text(label, fontSize = 9.sp, color = Color.White.copy(alpha = 0.75f))
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun forecastStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.55f))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(label, fontSize = 9.sp, color = Color(0xFF64748B))
        Spacer(Modifier.height(1.dp))
        Text(
            value,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF1E293B),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun weatherMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF8FAFC))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, fontSize = 9.sp, color = WarmInk3)
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = WarmInk,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun dayLabel(date: String): String {
    if (date.length != 8) return date
    return try {
        val d = LocalDate.parse(date, DateTimeFormatter.BASIC_ISO_DATE)
        val today = LocalDate.now()
        val names = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        when (d) {
            today -> "今天"
            today.plusDays(1) -> "明天"
            else -> names[d.dayOfWeek.value - 1]
        }
    } catch (_: Exception) {
        date
    }
}
