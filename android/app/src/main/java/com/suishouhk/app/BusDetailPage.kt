package com.suishouhk.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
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
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val BusBlue = Color(0xFF2563EB)
private val BusBlueDark = Color(0xFF1D4ED8)
private val BusGold = Color(0xFFF59E0B)
private val BusHeroStart = Color(0xFF3B82F6)
private val BusHeroEnd = Color(0xFF4F46E5)

@Composable
internal fun BusDetailPage(
    favorites: List<BusFavorite>,
    onFavoritesChange: (List<BusFavorite>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<BusRoute>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<BusRoute?>(null) }
    var stops by remember { mutableStateOf<List<BusStop>>(emptyList()) }
    var etaMap by remember { mutableStateOf<Map<String, List<BusEta>>>(emptyMap()) }
    var loadingStops by remember { mutableStateOf(false) }
    var etaLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var updatedAt by remember { mutableStateOf<String?>(null) }
    var favoriteEtas by remember { mutableStateOf<Map<String, List<BusEta>>>(emptyMap()) }
    var favoriteLoading by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }

    fun favoriteKey(f: BusFavorite): String = "${f.route}|${f.bound}|${f.stopId}"

    fun loadRoute(route: BusRoute) {
        focusManager.clearFocus()
        selected = route
        stops = emptyList()
        etaMap = emptyMap()
        error = null
        updatedAt = null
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
            var accumulated = emptyMap<String, List<BusEta>>()
            for (chunk in list.chunked(5)) {
                val part = coroutineScope {
                    chunk.map { stop ->
                        async {
                            stop.stop to fetchBusEta(context, route.route, route.bound, stop.stop)
                        }
                    }.awaitAll().toMap()
                }
                if (selected != route) return@launch
                accumulated = accumulated + part
                etaMap = accumulated
            }
            etaLoading = false
            updatedAt = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        }
    }

    fun goBack() {
        focusManager.clearFocus()
        if (selected != null) {
            selected = null
            stops = emptyList()
            etaMap = emptyMap()
            error = null
            loadingStops = false
            etaLoading = false
        } else {
            onDismiss()
        }
    }

    LaunchedEffect(query, refreshTick) {
        val q = query.trim()
        if (q.isEmpty()) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(300)
        results = searchBusRoutes(context, q)
        searching = false
    }

    LaunchedEffect(favorites, refreshTick) {
        if (favorites.isEmpty()) {
            favoriteEtas = emptyMap()
            favoriteLoading = false
            return@LaunchedEffect
        }
        favoriteLoading = true
        favoriteEtas = coroutineScope {
            favorites.map { fav ->
                async {
                    favoriteKey(fav) to fetchBusEta(context, fav.route, fav.bound, fav.stopId)
                }
            }.awaitAll().toMap()
        }
        favoriteLoading = false
    }

    Dialog(
        onDismissRequest = { goBack() },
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
                    IconButton(onClick = { goBack() }) {
                        Icon(
                            Icons.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = WarmInk
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = selected?.route ?: "巴士到站",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = WarmInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selected?.let { "${it.orig} → ${it.dest}" }
                                ?: "九巴 KMB · 实时到站",
                            fontSize = 10.sp,
                            color = WarmInk3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val showTopRefresh =
                        selected != null || favorites.isNotEmpty() || query.isNotBlank()
                    if (showTopRefresh) {
                        val busy = if (selected != null) {
                            loadingStops || etaLoading
                        } else {
                            searching || favoriteLoading
                        }
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(horizontal = 14.dp)
                                    .size(18.dp),
                                strokeWidth = 2.dp,
                                color = BusBlue
                            )
                        } else {
                            IconButton(onClick = {
                                if (selected != null) loadRoute(selected!!) else refreshTick++
                            }) {
                                Icon(
                                    Icons.Filled.Refresh,
                                    contentDescription = "刷新",
                                    tint = WarmInk2
                                )
                            }
                        }
                    }
                }

                if (selected == null) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            results = emptyList()
                        },
                        placeholder = {
                            Text(
                                "输入路线号或目的地…",
                                fontSize = 13.sp,
                                color = WarmInk3
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = null,
                                tint = WarmInk3
                            )
                        },
                        trailingIcon = {
                            if (searching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = BusBlue
                                )
                            } else if (query.isNotEmpty()) {
                                IconButton(onClick = {
                                    query = ""
                                    results = emptyList()
                                }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "清除",
                                        tint = WarmInk3
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BusBlue,
                            unfocusedBorderColor = WarmLine,
                            focusedContainerColor = WarmSurface,
                            unfocusedContainerColor = WarmSurface,
                            cursorColor = BusBlue
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )

                    if (query.isBlank() && favorites.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("🚌", fontSize = 54.sp)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "搜索九巴路线",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WarmInk
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "输入路线号、起点或终点，查看到站时间和全部站点",
                                    fontSize = 12.sp,
                                    color = WarmInk3
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = 24.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (query.isNotBlank()) {
                                item(key = "search_header") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (searching) "正在搜索…" else "搜索结果",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WarmInk
                                        )
                                        Spacer(Modifier.weight(1f))
                                        if (!searching) {
                                            Text(
                                                "${results.size} 条",
                                                fontSize = 10.sp,
                                                color = WarmInk3
                                            )
                                        }
                                    }
                                }
                                if (!searching && results.isEmpty()) {
                                    item(key = "no_results") {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 32.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text("🔍", fontSize = 36.sp)
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                "未找到相关巴士路线",
                                                fontSize = 12.sp,
                                                color = WarmInk3
                                            )
                                        }
                                    }
                                }
                                items(results, key = { it.route + "|" + it.bound }) { route ->
                                    BusSearchResultRow(route = route) { loadRoute(route) }
                                }
                            } else {
                                item(key = "fav_header") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "⭐ 收藏站点",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WarmInk
                                        )
                                        Spacer(Modifier.weight(1f))
                                        if (favoriteLoading) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(13.dp),
                                                strokeWidth = 2.dp,
                                                color = BusBlue
                                            )
                                        } else {
                                            Text(
                                                "${favorites.size} 个站点",
                                                fontSize = 10.sp,
                                                color = WarmInk3
                                            )
                                        }
                                    }
                                }
                                items(favorites, key = { favoriteKey(it) }) { fav ->
                                    BusFavoriteCard(
                                        favorite = fav,
                                        etas = favoriteEtas[favoriteKey(fav)],
                                        loading = favoriteLoading,
                                        onClick = {
                                            loadRoute(
                                                BusRoute(
                                                    fav.route,
                                                    fav.bound,
                                                    fav.origTc,
                                                    fav.destTc
                                                )
                                            )
                                        },
                                        onRemove = {
                                            onFavoritesChange(
                                                favorites.filterNot {
                                                    it.route == fav.route && it.stopId == fav.stopId
                                                }
                                            )
                                        }
                                    )
                                }
                                item(key = "fav_hint") {
                                    Text(
                                        "点卡片查看全部站点和到站时间 · 点星标可取消收藏",
                                        fontSize = 10.sp,
                                        color = WarmInk3,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    BusRouteContent(
                        route = selected!!,
                        stops = stops,
                        etaMap = etaMap,
                        loadingStops = loadingStops,
                        etaLoading = etaLoading,
                        error = error,
                        updatedAt = updatedAt,
                        favorites = favorites,
                        onToggleFavorite = { route, stop ->
                            val existing = favorites.any {
                                it.route == route.route && it.stopId == stop.stop
                            }
                            val updated = if (existing) {
                                favorites.filterNot {
                                    it.route == route.route && it.stopId == stop.stop
                                }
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
                        },
                        onRetry = { loadRoute(selected!!) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun BusSearchResultRow(route: BusRoute, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = WarmSurface,
        border = BorderStroke(1.dp, WarmLine),
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                route.route,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                color = BusBlue,
                modifier = Modifier.width(62.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Column(Modifier.weight(1f)) {
                Text(
                    "${route.orig} → ${route.dest}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = WarmInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    busBoundLabel(route.bound),
                    fontSize = 10.sp,
                    color = WarmInk3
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

@Composable
private fun BusFavoriteCard(
    favorite: BusFavorite,
    etas: List<BusEta>?,
    loading: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFF8FBFF),
        border = BorderStroke(1.dp, Color(0xFFE0ECFB)),
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 2.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFDBEAFE))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    favorite.route,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = BusBlue,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "往 ${favorite.destTc}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WarmInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    favorite.stopName,
                    fontSize = 10.sp,
                    color = WarmInk2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    "${favorite.origTc} → ${favorite.destTc}",
                    fontSize = 9.sp,
                    color = WarmInk3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                val first = etas?.firstOrNull()
                Text(
                    if (first != null) busEtaLabel(first) else if (loading) "…" else "—",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = BusBlue,
                    maxLines = 1
                )
                etas?.getOrNull(1)?.let { second ->
                    Text(
                        busEtaLabel(second),
                        fontSize = 9.sp,
                        color = WarmInk3
                    )
                }
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = "取消收藏",
                    tint = BusGold
                )
            }
        }
    }
}

@Composable
private fun BusRouteContent(
    route: BusRoute,
    stops: List<BusStop>,
    etaMap: Map<String, List<BusEta>>,
    loadingStops: Boolean,
    etaLoading: Boolean,
    error: String?,
    updatedAt: String?,
    favorites: List<BusFavorite>,
    onToggleFavorite: (BusRoute, BusStop) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "hero") {
            BusRouteHero(
                route = route,
                stopCount = stops.size,
                loading = loadingStops,
                updatedAt = updatedAt
            )
        }
        item(key = "stops_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "站点与实时到站",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = WarmInk
                )
                Spacer(Modifier.weight(1f))
                if (stops.isNotEmpty()) {
                    Text(
                        "${stops.size} 站",
                        fontSize = 10.sp,
                        color = WarmInk3
                    )
                }
            }
        }
        if (loadingStops) {
            item(key = "loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = BusBlue)
                }
            }
        } else if (error != null) {
            item(key = "error") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        error,
                        fontSize = 13.sp,
                        color = WarmInk2
                    )
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = onRetry) { Text("重试") }
                }
            }
        } else {
            if (etaLoading) {
                item(key = "eta_loading") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 2.dp,
                            color = BusBlue
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "正在更新到站时间…",
                            fontSize = 10.sp,
                            color = WarmInk3
                        )
                    }
                }
            }
            items(stops, key = { it.stop }) { stop ->
                val starred = favorites.any {
                    it.route == route.route && it.stopId == stop.stop
                }
                BusStopCard(
                    stop = stop,
                    etas = etaMap[stop.stop],
                    etaLoading = etaLoading,
                    starred = starred,
                    onToggleFavorite = { onToggleFavorite(route, stop) }
                )
            }
            item(key = "footer") {
                Text(
                    "数据来源：九巴 KMB 实时到站 · 点右上角刷新",
                    fontSize = 10.sp,
                    color = WarmInk3,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun BusRouteHero(
    route: BusRoute,
    stopCount: Int,
    loading: Boolean,
    updatedAt: String?
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(BusHeroStart, BusHeroEnd)))
            .padding(18.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    route.route,
                    color = Color.White,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "往 ${route.dest}",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "${route.orig} → ${route.dest}",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BusHeroChip(
                    if (loading) "站点加载中" else "$stopCount 站"
                )
                BusHeroChip("九巴 KMB")
                BusHeroChip(updatedAt?.let { "更新 $it" } ?: "实时到站")
            }
        }
    }
}

@Composable
private fun BusHeroChip(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(
            text,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun BusStopCard(
    stop: BusStop,
    etas: List<BusEta>?,
    etaLoading: Boolean,
    starred: Boolean,
    onToggleFavorite: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = WarmSurface,
        border = BorderStroke(
            1.dp,
            if (starred) Color(0xFFFDE68A) else WarmLine
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFEFF6FF)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "${stop.seq}",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = BusBlue
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stop.nameTc,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = WarmInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    stop.nameEn,
                    fontSize = 9.sp,
                    color = WarmInk3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                val first = etas?.firstOrNull()
                val second = etas?.getOrNull(1)
                Text(
                    if (first != null) busEtaLabel(first) else if (etaLoading) "…" else "—",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = BusBlue,
                    maxLines = 1
                )
                if (second != null) {
                    Text(
                        busEtaLabel(second),
                        fontSize = 9.sp,
                        color = WarmInk3,
                        maxLines = 1
                    )
                }
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    if (starred) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (starred) "取消收藏" else "收藏",
                    tint = if (starred) BusGold else Color(0xFFCBD5E1)
                )
            }
        }
    }
}

private fun busEtaLabel(eta: BusEta): String {
    return if (eta.eta.isEmpty()) eta.remark.ifEmpty { "—" } else busEtaText(eta.eta)
}

private fun busBoundLabel(bound: String): String = when (bound.uppercase()) {
    "O", "1" -> "去程"
    "I", "2" -> "回程"
    else -> "双向"
}
