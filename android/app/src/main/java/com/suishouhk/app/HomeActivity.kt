package com.suishouhk.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsSubway
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject
import java.util.Calendar

private data class WeatherUi(
    val district: String,
    val temp: String,
    val cond: String,
    val rain: String
)

private data class MtrUi(
    val station: String,
    val distance: String,
    val lines: String,
    val next: String
)

private data class ExchangeUi(
    val value: String,
    val sub: String
)

class HomeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        setContent {
            SuishouHKTheme {
                HomeRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        UpdateChecker.check(this, false)
    }
}

@Composable
private fun HomeRoot() {
    val activity = LocalContext.current as ComponentActivity
    var tab by rememberSaveable { mutableStateOf(0) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF5F7FB))
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            when (tab) {
                0 -> HomeScreen(activity)
                1 -> PlaceholderScreen("📝", "记事本")
                2 -> PlaceholderScreen("💸", "杂费")
                else -> IncomeTab(activity)
            }
        }
        HomeBottomBar(tab) { tab = it }
    }
}

@Composable
private fun HomeBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val items: List<Triple<ImageVector, String, Int>> = listOf(
        Triple(Icons.Filled.Home, "首页", 0),
        Triple(Icons.Filled.Description, "记事本", 1),
        Triple(Icons.Filled.ReceiptLong, "杂费", 2),
        Triple(Icons.Filled.AccountBalanceWallet, "收入", 3)
    )
    NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
        items.forEach { (icon, label, index) ->
            NavigationBarItem(
                selected = selected == index,
                onClick = { onSelect(index) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, fontSize = 11.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = BrandEmerald,
                    selectedTextColor = BrandEmerald,
                    indicatorColor = Color(0xFFECFDF5),
                    unselectedIconColor = Color(0xFF94A3B8),
                    unselectedTextColor = Color(0xFF94A3B8)
                )
            )
        }
    }
}

@Composable
private fun PlaceholderScreen(emoji: String, title: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(emoji, fontSize = 52.sp)
        Spacer(Modifier.height(10.dp))
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(6.dp))
        Text("这个页面下一步再做", fontSize = 12.sp, color = Color(0xFF94A3B8))
    }
}

@Composable
private fun IncomeTab(activity: ComponentActivity) {
    val holder = remember { mutableStateOf<IncomeController?>(null) }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            LayoutInflater.from(ctx).inflate(R.layout.page_income, null).also { view ->
                view.visibility = View.VISIBLE
                val controller = IncomeController(activity, view)
                holder.value = controller
                controller.onShow()
            }
        }
    )
    DisposableEffect(Unit) {
        onDispose { holder.value?.dispose() }
    }
}

@Composable
private fun HomeScreen(activity: ComponentActivity) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(Api.PREFS, Context.MODE_PRIVATE) }

    var lat by remember { mutableStateOf(22.3193) }
    var lng by remember { mutableStateOf(114.1694) }
    var locationReady by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableStateOf(0) }
    var weather by remember { mutableStateOf<WeatherUi?>(null) }
    var mtr by remember { mutableStateOf<MtrUi?>(null) }
    var exchange by remember { mutableStateOf<ExchangeUi?>(null) }
    var loading by remember { mutableStateOf(false) }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        lastKnownLocation(context)?.let {
            lat = it.first
            lng = it.second
        }
        locationReady = true
    }

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            lastKnownLocation(context)?.let {
                lat = it.first
                lng = it.second
            }
            locationReady = true
        } else if (!prefs.getBoolean("asked_location", false)) {
            prefs.edit().putBoolean("asked_location", true).apply()
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            locationReady = true
        }
    }

    LaunchedEffect(locationReady, refreshKey) {
        if (!locationReady) return@LaunchedEffect
        loading = true
        weather = null
        mtr = null
        exchange = null
        coroutineScope {
            val w = async { fetchWeather(context, lat, lng) }
            val m = async { fetchMtr(context, lat, lng) }
            val e = async { fetchExchange(context) }
            weather = w.await()
            mtr = m.await()
            exchange = e.await()
        }
        loading = false
    }

    val date = remember {
        val c = Calendar.getInstance()
        val week = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")
        "${c.get(Calendar.MONTH) + 1}月${c.get(Calendar.DAY_OF_MONTH)}日 ${week[c.get(Calendar.DAY_OF_WEEK) - 1]}"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 6.dp, bottom = 18.dp)
    ) {
        HomeHeader(date) { refreshKey++ }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WeatherCard(weather, loading, Modifier.weight(1f))
            ExchangeCard(exchange, loading, Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MtrCard(mtr, loading, Modifier.weight(1f))
            BusCard(Modifier.weight(1f)) { Toast.makeText(context, "巴士收藏下一步再做", Toast.LENGTH_SHORT).show() }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HoloCard(Modifier.weight(1f)) { openUrl(context, Api.BASE + "/holo") }
            WuyueCard(Modifier.weight(1f)) { openUrl(context, Api.BASE + "/wuyue.html") }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "v${UpdateChecker.versionName(activity)} · 检查更新",
                fontSize = 11.sp,
                color = Color(0xFF94A3B8),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { UpdateChecker.check(activity, true) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun HomeHeader(date: String, onRefresh: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            shadowElevation = 4.dp,
            modifier = Modifier.size(40.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_logo),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("随手HK", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text("香港 · $date", fontSize = 11.sp, color = Muted)
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.dp, Color(0xFFE7ECF3), CircleShape)
                .clickable(onClick = onRefresh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Refresh,
                contentDescription = "刷新",
                tint = Color(0xFF475569),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun loadingText(loading: Boolean): String = if (loading) "加载中…" else "获取失败"

@Composable
private fun WeatherCard(data: WeatherUi?, loading: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(156.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF3B82F6), Color(0xFF4338CA))))
            .padding(14.dp)
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.WbCloudy,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    "天气",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    data?.district ?: "香港",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                data?.temp ?: "--°",
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                data?.cond ?: loadingText(loading),
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            if (data != null) {
                Text(
                    data.rain,
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ExchangeCard(data: ExchangeUi?, loading: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(156.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF0F766E))))
            .padding(14.dp)
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.CurrencyExchange,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    "HK$100 兑换",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                data?.value ?: "¥--",
                color = Color.White,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
            Text(
                data?.sub ?: loadingText(loading),
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MtrCard(data: MtrUi?, loading: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(156.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFF97316), Color(0xFFDC2626))))
            .padding(14.dp)
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.DirectionsSubway,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    "地铁",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                if (data != null) {
                    Text(
                        data.distance,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 10.sp
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                data?.station ?: "--",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                data?.lines ?: loadingText(loading),
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            Text(
                data?.next ?: "下一班 --",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BusCard(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(156.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF2563EB))))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.DirectionsBus,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    "巴士",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 11.sp
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Filled.DirectionsBus,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "还没有收藏路线",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "收藏后显示到站时间",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 9.sp
                )
            }
        }
    }
}

@Composable
private fun HoloCard(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(126.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF6366F1), Color(0xFFA855F7), Color(0xFFD946EF))
                )
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "HOLO CARD",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 9.sp,
                    letterSpacing = 1.5.sp
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "3D 全息闪卡",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun WuyueCard(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(126.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF064E3B))))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "HIKING GUIDE",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 9.sp,
                    letterSpacing = 1.5.sp
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "五岳登山图鉴",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Icon(
                Icons.Filled.Terrain,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

// ================= 数据 =================

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
    }
}

private fun lastKnownLocation(context: Context): Pair<Double, Double>? {
    return try {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        var best: Location? = null
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )
        for (provider in providers) {
            try {
                val l = lm.getLastKnownLocation(provider)
                if (l != null && (best == null || l.time > best.time)) best = l
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }
        best?.let { Pair(it.latitude, it.longitude) }
    } catch (_: Exception) {
        null
    }
}

private suspend fun fetchWeather(context: Context, lat: Double, lng: Double): WeatherUi? {
    return try {
        val json = Api.request(context, "GET", "/api/weather?lat=$lat&lng=$lng", null)
        if (!json.optBoolean("success")) return null
        val d = json.getJSONObject("data")
        val cur = d.getJSONObject("current")
        val loc = d.getJSONObject("location")
        val rain = d.optJSONArray("next3Hours")
        var prob = 0
        if (rain != null) {
            for (i in 0 until rain.length()) {
                val r = rain.optJSONObject(i) ?: continue
                prob = maxOf(prob, r.optInt("prob", 0))
            }
        }
        val code = cur.optInt("weatherCode", -1)
        WeatherUi(
            district = loc.optString("district", "香港"),
            temp = "${Math.round(cur.optDouble("temperature", 0.0))}°",
            cond = "${weatherName(code)} · 体感 ${Math.round(cur.optDouble("feelsLike", 0.0))}°",
            rain = "☔ 3 小时降雨 $prob%"
        )
    } catch (_: Exception) {
        null
    }
}

private suspend fun fetchMtr(context: Context, lat: Double, lng: Double): MtrUi? {
    return try {
        val json = Api.request(context, "GET", "/api/mtr?lat=$lat&lng=$lng", null)
        if (!json.optBoolean("success")) return null
        val d = json.getJSONObject("data")
        val station = d.getJSONObject("station")
        val distanceKm = d.optDouble("distanceKm", -1.0)
        val distance = when {
            distanceKm < 0 -> ""
            distanceKm < 1 -> "${Math.round(distanceKm * 1000)}m"
            else -> String.format("%.1fkm", distanceKm)
        }
        val stationLines = station.optJSONArray("lines")
        val names = mutableListOf<String>()
        if (stationLines != null) {
            for (i in 0 until stationLines.length()) {
                val l = stationLines.optJSONObject(i) ?: continue
                names.add(l.optString("name", ""))
            }
        }
        var nextText = "暂无班次"
        val lines = d.optJSONArray("lines")
        if (lines != null) {
            for (i in 0 until lines.length()) {
                val line = lines.optJSONObject(i) ?: continue
                val up = line.optJSONArray("up")
                val down = line.optJSONArray("down")
                val first = when {
                    up != null && up.length() > 0 -> up.optJSONObject(0)
                    down != null && down.length() > 0 -> down.optJSONObject(0)
                    else -> null
                }
                if (first != null) {
                    val ttnt = first.optInt("ttnt", 0)
                    val eta = if (ttnt <= 0) "即将" else "${ttnt}分"
                    nextText = "下一班 ${first.optString("dest", "")} $eta"
                    break
                }
            }
        }
        MtrUi(
            station = station.optString("nameTc", "—"),
            distance = distance,
            lines = if (names.isNotEmpty()) names.joinToString(" · ") else "—",
            next = nextText
        )
    } catch (_: Exception) {
        null
    }
}

private suspend fun fetchExchange(context: Context): ExchangeUi? {
    return try {
        val json = Api.request(context, "GET", "/api/exchange-rate", null)
        if (!json.optBoolean("success")) return null
        val d = json.getJSONObject("data")
        val rate = d.optDouble("hkdToCny", 0.0)
        val reverse = d.optDouble("cnyToHkd", 0.0)
        ExchangeUi(
            value = String.format("¥%.2f", 100 * rate),
            sub = String.format("1 CNY = %.4f HKD", reverse)
        )
    } catch (_: Exception) {
        null
    }
}

private fun weatherName(code: Int): String {
    return when (code) {
        0 -> "晴天"
        1 -> "大致晴朗"
        2 -> "多云"
        3 -> "阴天"
        45 -> "雾"
        48 -> "雾凇"
        51 -> "小毛毛雨"
        53 -> "毛毛雨"
        55 -> "大毛毛雨"
        61 -> "小雨"
        63 -> "中雨"
        65 -> "大雨"
        71 -> "小雪"
        73 -> "中雪"
        75 -> "大雪"
        77 -> "雪粒"
        80 -> "小阵雨"
        81 -> "中阵雨"
        82 -> "大阵雨"
        85 -> "小阵雪"
        86 -> "大阵雪"
        95 -> "雷暴"
        96 -> "雷暴伴冰雹"
        99 -> "雷暴伴大冰雹"
        else -> ""
    }
}
