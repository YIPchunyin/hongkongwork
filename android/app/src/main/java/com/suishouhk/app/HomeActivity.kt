// Lucian UX/UI Prompt #039 (sliding pill tabs), #041 (notched bottom tab bar) and #420 (feature tiles) · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#039 · https://lucianlabs.dev/uxui-prompt/#041 · https://lucianlabs.dev/uxui-prompt/#420
// Bottom navigation and home feature tiles adapted for Jetpack Compose.

package com.suishouhk.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import java.util.Calendar
import java.util.Locale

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
        if (Api.token(this).isNotEmpty() && AuthSession.isTokenExpired(this)) {
            AuthSession.expire(this)
        }
        UpdateChecker.check(this, false)
    }
}

@Composable
private fun HomeRoot() {
    val activity = LocalContext.current as ComponentActivity
    val focusManager = LocalFocusManager.current
    var tab by rememberSaveable { mutableStateOf(0) }
    val visitedPages = remember { mutableStateListOf(tab) }
    val sessionExpired by AuthSession.expired.collectAsState()

    LaunchedEffect(sessionExpired) {
        if (!sessionExpired) return@LaunchedEffect
        AuthSession.reset()
        if (!activity.isFinishing) {
            Toast.makeText(activity, "登录已过期，请重新登录", Toast.LENGTH_SHORT).show()
            val intent = Intent(activity, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            activity.startActivity(intent)
            activity.finish()
        }
    }

    fun selectTab(index: Int) {
        if (index !in visitedPages) visitedPages.add(index)
        if (tab != index) {
            tab = index
            focusManager.clearFocus()
        }
    }

    // 后台把今年的收入数据缓存到本地，打开收入页时可秒开
    LaunchedEffect(Unit) {
        val ctx = activity.applicationContext
        if (Api.token(ctx).isNotEmpty()) {
            val year = java.time.LocalDate.now().year
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                if (!isIncomeYearCached(ctx, year)) {
                    syncIncomeYear(ctx, year)
                }
            }
        }
    }

    // 服务端也可能提前让 token 失效；进入首页时做一次静默校验，收到 401 就自动回登录页
    LaunchedEffect(Unit) {
        val ctx = activity.applicationContext
        if (Api.token(ctx).isNotEmpty()) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    Api.request(ctx, "GET", "/api/auth/me", null)
                } catch (_: Exception) {
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmPage)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) {
                // 已打开过的页签保持组合，切回来时保留状态和后台任务，不重新加载
                for (page in visitedPages) {
                    key(page) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .offset(x = if (page == tab) 0.dp else 10000.dp)
                        ) {
                            when (page) {
                                0 -> HomeScreen(activity, onOpenAccount = { selectTab(4) })
                                1 -> NotesScreen(activity)
                                2 -> RestockScreen(isActive = tab == 2)
                                3 -> IncomeTab(activity)
                                else -> AccountScreen(activity)
                            }
                        }
                    }
                }
            }
        }
        HomeBottomBar(tab) { selectTab(it) }
    }
}

@Composable
private fun HomeBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        Triple(Icons.Filled.Home, "首页", 0),
        Triple(Icons.Filled.Description, "记事本", 1),
        Triple(Icons.Filled.ShoppingCart, "补货", 2),
        Triple(Icons.Filled.AccountBalanceWallet, "收入", 3),
        Triple(Icons.Filled.Person, "我的", 4)
    )
    val selectedPosition = items.indexOfFirst { it.third == selected }.coerceAtLeast(0)
    val position by animateFloatAsState(
        targetValue = selectedPosition.toFloat(),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "tabPosition"
    )
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp + bottomInset)
    ) {
        val horizontalPadding = 10.dp
        val tabWidth = (maxWidth - horizontalPadding * 2) / items.size
        val pillWidth = tabWidth - 8.dp
        val pillCenter = horizontalPadding + tabWidth * (position + 0.5f)
        val pillShape = RoundedCornerShape(18.dp)

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
        ) {
            drawRoundRect(
                color = Color.White,
                topLeft = Offset.Zero,
                size = Size(size.width, size.height),
                cornerRadius = CornerRadius(24.dp.toPx())
            )
            // 方角底部，只保留顶部圆角
            drawRect(
                color = Color.White,
                topLeft = Offset(0f, 24.dp.toPx()),
                size = Size(size.width, size.height - 24.dp.toPx())
            )
        }

        // #039 滑动胶囊：选中项的蓝色胶囊在标签之间滑动
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = pillCenter - pillWidth / 2, y = 8.dp)
                .width(pillWidth)
                .height(48.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = pillShape,
                    clip = false,
                    ambientColor = Color(0xFF5B48FF).copy(alpha = 0.35f),
                    spotColor = Color(0xFF5B48FF).copy(alpha = 0.45f)
                )
                .clip(pillShape)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF7B61FF), Color(0xFF3D8BFF), Color(0xFF1FB89A))
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = horizontalPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, (icon, label, tabIndex) ->
                val selectedTab = selected == tabIndex
                val contentColor by animateColorAsState(
                    targetValue = if (selectedTab) Color.White else WarmInk3,
                    animationSpec = tween(200),
                    label = "tabContentColor$index"
                )
                val labelSize by animateFloatAsState(
                    targetValue = if (selectedTab) 11f else 10f,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 520f),
                    label = "tabLabelSize$index"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (selected != tabIndex) onSelect(tabIndex)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = contentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Box(
                            modifier = Modifier.height(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = labelSize.sp,
                                fontWeight = if (selectedTab) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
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
    IncomeScreen(activity)
}

@Composable
private fun HomeScreen(activity: ComponentActivity, onOpenAccount: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(Api.PREFS, Context.MODE_PRIVATE) }

    var lat by remember { mutableStateOf(22.3193) }
    var lng by remember { mutableStateOf(114.1694) }
    var locationReady by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableStateOf(0) }
    var weather by remember { mutableStateOf<WeatherUi?>(null) }
    var mtr by remember { mutableStateOf<MtrUi?>(null) }
    var selectedMtrCode by remember {
        mutableStateOf(
            prefs.getString("mtr_selected_station", "").orEmpty()
                .takeIf { mtrStationOptionsByCode.containsKey(it) } ?: ""
        )
    }
    var exchange by remember { mutableStateOf<ExchangeUi?>(null) }
    var loading by remember { mutableStateOf(true) }
    var showWeather by remember { mutableStateOf(false) }
    var showMtr by remember { mutableStateOf(false) }
    var showExchange by remember { mutableStateOf(false) }
    var showBus by remember { mutableStateOf(false) }
    var showHolidays by remember { mutableStateOf(false) }
    var busFavorites by remember { mutableStateOf(loadBusFavorites(context)) }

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

    suspend fun loadMtrNow(): MtrUi? {
        val station = selectedMtrCode
            .takeIf { it.isNotEmpty() }
            ?.let { mtrStationOptionsByCode[it] }
        return if (station != null) {
            fetchMtrStation(context, station)
        } else {
            fetchMtr(context, lat, lng)
        }
    }

    // 首次加载 / 手动刷新：三张数据卡片并行请求（网络在 IO 线程）
    LaunchedEffect(locationReady, refreshKey, selectedMtrCode) {
        if (!locationReady) return@LaunchedEffect
        loading = true
        weather = null
        mtr = null
        exchange = null
        coroutineScope {
            val w = async { fetchWeather(context, lat, lng) }
            val m = async { loadMtrNow() }
            val e = async { fetchExchange(context) }
            weather = w.await()
            mtr = m.await()
            exchange = e.await()
        }
        loading = false
    }

    // 地铁到站每 30 秒自动刷新
    LaunchedEffect(locationReady, lat, lng, selectedMtrCode) {
        if (!locationReady) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(30_000)
            loadMtrNow()?.let { mtr = it }
        }
    }

    // 汇率每 5 分钟自动刷新
    LaunchedEffect(locationReady) {
        if (!locationReady) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(300_000)
            fetchExchange(context)?.let { exchange = it }
        }
    }

    val date = remember {
        val c = Calendar.getInstance()
        val week = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")
        "${c.get(Calendar.MONTH) + 1}月${c.get(Calendar.DAY_OF_MONTH)}日 ${week[c.get(Calendar.DAY_OF_WEEK) - 1]}"
    }
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 5 -> "夜深了"
            hour < 12 -> "早上好"
            hour < 18 -> "下午好"
            else -> "晚上好"
        }
    }
    val displayName = remember {
        prefs.getString("last_username", "").orEmpty().ifBlank { "访客" }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmPage)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BrandIndigo.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(size.width * 1.02f, -size.height * 0.03f),
                    radius = size.width * 1.0f
                ),
                radius = size.width * 1.0f,
                center = Offset(size.width * 1.02f, -size.height * 0.03f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BrandEmerald.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(-size.width * 0.05f, size.height * 0.95f),
                    radius = size.width * 0.95f
                ),
                radius = size.width * 0.95f,
                center = Offset(-size.width * 0.05f, size.height * 0.95f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 28.dp)
        ) {
            RevealOnEnter(index = 0, modifier = Modifier.fillMaxWidth()) {
                HomeHeader(
                    date = date,
                    greeting = greeting,
                    username = displayName,
                    loading = loading,
                    onRefresh = { refreshKey++ },
                    onAccount = onOpenAccount
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RevealOnEnter(index = 1, modifier = Modifier.weight(1f)) {
                    WeatherCard(weather, loading) { showWeather = true }
                }
                RevealOnEnter(index = 2, modifier = Modifier.weight(1f)) {
                    ExchangeCard(exchange, loading) { showExchange = true }
                }
            }
            Spacer(Modifier.height(12.dp))
            RevealOnEnter(index = 3, modifier = Modifier.fillMaxWidth()) {
                MtrCard(mtr, loading) { showMtr = true }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RevealOnEnter(index = 4, modifier = Modifier.weight(1f)) {
                    HolidayCard { showHolidays = true }
                }
                RevealOnEnter(index = 5, modifier = Modifier.weight(1f)) {
                    BusCard(busFavorites) { showBus = true }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RevealOnEnter(index = 6, modifier = Modifier.weight(1f)) {
                    HoloCard {
                        if (!openUrl(context, Api.BASE + "/holo")) {
                            Toast.makeText(context, "无法打开页面", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                RevealOnEnter(index = 7, modifier = Modifier.weight(1f)) {
                    WuyueCard {
                        if (!openUrl(context, Api.BASE + "/wuyue.html")) {
                            Toast.makeText(context, "无法打开页面", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            RevealOnEnter(index = 8, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "v${UpdateChecker.versionName(activity)} · 检查更新",
                        fontSize = 11.sp,
                        color = WarmInk3,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .pressClickable { UpdateChecker.check(activity, true) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }

    if (showWeather) {
        WeatherDetailPage(
            data = weather,
            loading = loading,
            onDismiss = { showWeather = false },
            onRefresh = { refreshKey++ }
        )
    }
    if (showExchange) {
        ExchangeDetailPage(
            current = exchange,
            onRefresh = { refreshKey++ },
            onDismiss = { showExchange = false }
        )
    }
    if (showMtr) {
        MtrDetailPage(
            data = mtr,
            loading = loading,
            selectedStationCode = selectedMtrCode,
            onSelectStation = { code ->
                val next = code ?: ""
                if (next != selectedMtrCode) {
                    selectedMtrCode = next
                    prefs.edit().putString("mtr_selected_station", next).apply()
                    loading = true
                    mtr = null
                }
            },
            onDismiss = { showMtr = false },
            onRefresh = { refreshKey++ }
        )
    }
    if (showBus) {
        BusDetailPage(
            favorites = busFavorites,
            onFavoritesChange = { list ->
                busFavorites = list
                saveBusFavorites(context, list)
            },
            onDismiss = { showBus = false }
        )
    }
    if (showHolidays) {
        PublicHolidayDetailPage(onDismiss = { showHolidays = false })
    }
}

@Composable
private fun HomeHeader(
    date: String,
    greeting: String,
    username: String,
    loading: Boolean,
    onRefresh: () -> Unit,
    onAccount: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = WarmSurface,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, WarmLine),
            modifier = Modifier.size(44.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.ic_logo),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "随手HK",
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                color = WarmInk
            )
            Text(
                "$greeting，$username · $date",
                fontSize = 11.sp,
                color = WarmInk3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .pressClickable(enabled = !loading, onClick = onRefresh)
                .background(WarmSurface)
                .border(1.dp, WarmLine, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = BrandEmerald
                )
            } else {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = "刷新",
                    tint = WarmInk2,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .pressClickable(onClick = onAccount)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF7B61FF), Color(0xFF3D8BFF), Color(0xFF1FB89A))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                username.trim().take(1).uppercase().ifEmpty { "访" },
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

private fun loadingText(loading: Boolean): String = if (loading) "加载中…" else "获取失败"

@Composable
private fun HomeCardContainer(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundBrush: Brush? = null,
    borderColor: Color = WarmLine,
    height: Dp? = 160.dp,
    minHeight: Dp = 0.dp,
    backgroundContent: @Composable BoxScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val base = modifier
        .fillMaxWidth()
        .then(if (height != null) Modifier.height(height) else Modifier.heightIn(min = minHeight))
        .shadow(
            elevation = 6.dp,
            shape = shape,
            clip = false,
            ambientColor = Color(0x16000000),
            spotColor = Color(0x16000000)
        )
        .clip(shape)
        .pressClickable(onClick = onClick)
    val background = if (backgroundBrush != null) base.background(backgroundBrush) else base.background(WarmSurface)
    Box(
        modifier = background
            .border(1.dp, borderColor, shape)
    ) {
        backgroundContent()
        Box(
            modifier = if (height != null) {
                Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            } else {
                Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            },
            content = content
        )
    }
}

@Composable
private fun FeatureTile(icon: ImageVector, background: Color, tint: Color) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun MtrLogo() {
    // 港铁官方标志直接放在瓦墙底色上
    Image(
        painter = painterResource(R.drawable.mtr_logo),
        contentDescription = "港铁",
        modifier = Modifier
            .width(36.dp)
            .height(29.dp)
    )
}

@Composable
private fun WeatherCard(data: WeatherUi?, loading: Boolean, onClick: () -> Unit) {
    HomeCardContainer(
        onClick = onClick,
        backgroundBrush = Brush.linearGradient(listOf(Color(0xFFF0F8FF), Color.White))
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FeatureTile(Icons.Filled.WbCloudy, Color(0xFFE3F1FF), Color(0xFF2F7FD8))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("天气", fontSize = 11.sp, color = WarmInk3, fontWeight = FontWeight.Medium)
                    Text(
                        data?.district ?: "香港",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    data?.temp ?: "--°",
                    color = WarmInk,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    weatherEmoji(data?.code ?: -1),
                    fontSize = 34.sp
                )
            }
            Spacer(Modifier.height(1.dp))
            Text(
                data?.cond ?: loadingText(loading),
                color = WarmInk2,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    data?.rain ?: if (loading) "正在加载…" else "点击查看详情",
                    color = WarmInk3,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = WarmInk3,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun ExchangeCard(data: ExchangeUi?, loading: Boolean, onClick: () -> Unit) {
    var hkdToCny by rememberSaveable { mutableStateOf(true) }
    val rate = data?.rate?.takeIf { it > 0.0 } ?: 0.0
    val reverseRate = data?.reverse?.takeIf { it > 0.0 }
        ?: if (rate > 0.0) 1.0 / rate else 0.0
    val quoteLabel = if (hkdToCny) "HK$100 兑换" else "¥100 兑换"
    val convertedValue = when {
        hkdToCny && rate > 0.0 -> String.format(Locale.US, "¥%.2f", 100.0 * rate)
        !hkdToCny && reverseRate > 0.0 -> String.format(Locale.US, "HK$%.2f", 100.0 * reverseRate)
        else -> if (hkdToCny) "¥--" else "HK$--"
    }
    val rateLine = when {
        data == null -> loadingText(loading)
        rate <= 0.0 -> "暂无汇率"
        hkdToCny -> String.format(Locale.US, "1 CNY = %.4f HKD", reverseRate)
        else -> String.format(Locale.US, "1 HKD = %.4f CNY", rate)
    }
    HomeCardContainer(
        onClick = onClick,
        backgroundBrush = Brush.linearGradient(
            listOf(Color(0xFF064E3B), Color(0xFF0B7F63))
        ),
        borderColor = Color.White.copy(alpha = 0.14f),
        backgroundContent = {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.10f),
                    radius = size.width * 0.55f,
                    center = Offset(size.width * 0.94f, size.height * 0.02f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = size.width * 0.40f,
                    center = Offset(size.width * 0.02f, size.height * 1.0f)
                )
            }
        }
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FeatureTile(
                    Icons.Filled.CurrencyExchange,
                    Color.White.copy(alpha = 0.16f),
                    Color.White
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "汇率换算",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.9f),
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "港币 ⇄ 人民币",
                        fontSize = 9.sp,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                quoteLabel,
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.82f)
            )
            Text(
                convertedValue,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    rateLine,
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color.White.copy(alpha = 0.92f))
                        .pressClickable { hkdToCny = !hkdToCny }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        "切换",
                        color = Color(0xFF047857),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun MtrCard(data: MtrUi?, loading: Boolean, onClick: () -> Unit) {
    val fallbackColor = data?.stationLineCodes?.firstOrNull()
        ?.let { mtrLineColorOf(it) }
        ?: Color(0xFFBE2700)
    val style = mtrStationWallStyle(
        code = data?.stationCode.orEmpty(),
        name = data?.station.orEmpty(),
        fallbackColor = fallbackColor
    )
    val onColor = style.onWall
    val lineInfos = data?.lineInfos.orEmpty()
    HomeCardContainer(
        onClick = onClick,
        backgroundBrush = Brush.linearGradient(listOf(style.wall, style.wall)),
        borderColor = onColor.copy(alpha = 0.14f),
        height = null,
        minHeight = 160.dp,
        backgroundContent = {
            Canvas(Modifier.matchParentSize()) {
                drawMtrTileWall(style.wall, onColor)
            }
        }
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MtrLogo()
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "地铁",
                        fontSize = 12.sp,
                        color = onColor.copy(alpha = 0.78f),
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        data?.station ?: "最近车站",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = onColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (data?.distance?.isNotEmpty() == true) {
                    Text(
                        data.distance,
                        fontSize = 11.sp,
                        color = onColor.copy(alpha = 0.76f)
                    )
                }
            }
            if (lineInfos.isEmpty()) {
                Text(
                    when {
                        data == null && loading -> "加载中…"
                        data == null -> "获取失败"
                        else -> "暂无班次"
                    },
                    color = onColor.copy(alpha = 0.72f),
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
                )
            } else {
                Spacer(Modifier.height(6.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    lineInfos.forEach { line ->
                        MtrHomeLineRow(line, onColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun MtrHomeLineRow(line: MtrLineUi, onColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MtrLineBadge(line.code, 10.sp)
        Spacer(Modifier.width(6.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            MtrHomeDirectionRow(
                up = true,
                trains = line.up.take(2),
                onColor = onColor
            )
            MtrHomeDirectionRow(
                up = false,
                trains = line.down.take(2),
                onColor = onColor
            )
        }
    }
}

@Composable
private fun MtrHomeDirectionRow(up: Boolean, trains: List<MtrTrain>, onColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (up) "↑ 上行" else "↓ 下行",
            color = onColor.copy(alpha = 0.72f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.width(4.dp))
        if (trains.isEmpty()) {
            Text(
                "暂无班次",
                color = onColor.copy(alpha = 0.62f),
                fontSize = 14.sp,
                modifier = Modifier.weight(1f)
            )
        } else {
            MtrHomeTrainCell(
                train = trains[0],
                onColor = onColor,
                modifier = Modifier.weight(1f)
            )
            if (trains.size > 1) {
                Spacer(Modifier.width(4.dp))
                MtrHomeTrainCell(
                    train = trains[1],
                    onColor = onColor,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MtrHomeTrainCell(
    train: MtrTrain?,
    onColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (train == null) {
            Text(
                "—",
                color = onColor.copy(alpha = 0.5f),
                fontSize = 15.sp
            )
        } else {
            Text(
                mtrStationDisplayName(train.destCode, train.dest),
                color = onColor,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(3.dp))
            Text(
                train.etaText,
                color = onColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun HolidayCard(onClick: () -> Unit) {
    val today = remember { LocalDate.now() }
    val year = today.year
    val upcomingHolidays = remember(year, today) {
        HkPublicHolidays.holidaysForYear(year).filter { !it.date.isBefore(today) }
    }
    val nextHoliday = upcomingHolidays.firstOrNull()
    HomeCardContainer(
        onClick = onClick,
        backgroundBrush = Brush.linearGradient(listOf(Color(0xFFFFF1F2), Color.White))
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FeatureTile(
                    Icons.Filled.Celebration,
                    Color(0xFFFFE4E6),
                    Color(0xFFE11D48)
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("$year 年", fontSize = 11.sp, color = WarmInk3, fontWeight = FontWeight.Medium)
                    Text(
                        "公众假期",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    "剩余",
                    color = WarmInk3,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    upcomingHolidays.size.toString(),
                    color = WarmInk,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "个红日",
                    color = WarmInk2,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Spacer(Modifier.height(1.dp))
            Text(
                if (nextHoliday != null) {
                    "下一个：${nextHoliday.name} ${nextHoliday.date.monthValue}月${nextHoliday.date.dayOfMonth}日"
                } else {
                    "今年红日已过完"
                },
                color = WarmInk3,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                Text("查看今明两年", fontSize = 9.sp, color = WarmInk3)
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = WarmInk3,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun BusCard(favorites: List<BusFavorite>, onClick: () -> Unit) {
    HomeCardContainer(
        onClick = onClick,
        backgroundBrush = Brush.linearGradient(listOf(Color(0xFFF0F8FF), Color.White))
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FeatureTile(Icons.Filled.DirectionsBus, Color(0xFFE0F2FE), Color(0xFF0284C7))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("巴士", fontSize = 11.sp, color = WarmInk3, fontWeight = FontWeight.Medium)
                    Text(
                        if (favorites.isEmpty()) "到站时间" else "${favorites.size} 个收藏",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmInk
                    )
                }
            }
            if (favorites.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("点击搜索路线", fontSize = 11.sp, color = WarmInk2)
                    Spacer(Modifier.height(2.dp))
                    Text("查看实时到站", fontSize = 10.sp, color = WarmInk3)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    favorites.take(2).forEach { fav ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                fav.route,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = BrandIndigo,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(Color(0xFFF1EDFF))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    fav.destTc,
                                    fontSize = 10.sp,
                                    color = WarmInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    fav.stopName,
                                    fontSize = 8.sp,
                                    color = WarmInk3,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (favorites.size > 2) {
                        Text(
                            "+${favorites.size - 2} 更多",
                            fontSize = 8.sp,
                            color = WarmInk3
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                Text("查看详情", fontSize = 9.sp, color = WarmInk3)
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = WarmInk3,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun HoloCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .shadow(
                elevation = 6.dp,
                shape = shape,
                clip = false,
                ambientColor = Color(0x16000000),
                spotColor = Color(0x16000000)
            )
            .clip(shape)
            .pressClickable(onClick = onClick)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF6366F1), Color(0xFFA855F7), Color(0xFFD946EF))
                )
            )
            .padding(14.dp)
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.15f),
                radius = size.width * 0.42f,
                center = Offset(size.width * 1.0f, -size.height * 0.1f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.width * 0.35f,
                center = Offset(0f, size.height * 1.1f)
            )
        }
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
private fun WuyueCard(onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp)
            .shadow(
                elevation = 6.dp,
                shape = shape,
                clip = false,
                ambientColor = Color(0x16000000),
                spotColor = Color(0x16000000)
            )
            .clip(shape)
            .pressClickable(onClick = onClick)
            .background(Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF064E3B))))
            .padding(14.dp)
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.width * 0.38f,
                center = Offset(size.width * 0.95f, size.height * 0.1f)
            )
        }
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

private fun openUrl(context: Context, url: String): Boolean {
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        true
    } catch (_: Exception) {
        false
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

