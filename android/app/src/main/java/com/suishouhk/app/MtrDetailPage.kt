package com.suishouhk.app

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun MtrDetailPage(
    data: MtrUi?,
    loading: Boolean,
    selectedStationCode: String,
    onSelectStation: (String?) -> Unit,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit
) {
    var showStationPicker by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = {
            if (showStationPicker) showStationPicker = false else onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = WarmPage
        ) {
            if (showStationPicker) {
                MtrStationPickerContent(
                    currentCode = selectedStationCode.takeIf { it.isNotEmpty() },
                    usingNearest = selectedStationCode.isEmpty(),
                    onSelect = { code ->
                        showStationPicker = false
                        onSelectStation(code)
                    },
                    onDismiss = { showStationPicker = false }
                )
            } else {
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
                        Column(Modifier.weight(1f)) {
                            Text(
                                "港铁到站",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = WarmInk
                            )
                            Text(
                                "MTR · 实时班次",
                                fontSize = 10.sp,
                                color = WarmInk3
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(WarmSurface)
                                .border(1.dp, WarmLine, RoundedCornerShape(99.dp))
                                .pressClickable { showStationPicker = true }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                "选站",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = WarmInk
                            )
                        }
                        Spacer(Modifier.width(2.dp))
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(horizontal = 14.dp)
                                    .size(18.dp),
                                strokeWidth = 2.dp,
                                color = BrandEmerald
                            )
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
                                    Text("正在加载地铁…", fontSize = 12.sp, color = WarmInk3)
                                }
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("地铁获取失败", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WarmInk)
                                    Spacer(Modifier.height(4.dp))
                                    Text("检查网络后再试一次", fontSize = 12.sp, color = WarmInk3)
                                    Spacer(Modifier.height(10.dp))
                                    TextButton(onClick = onRefresh) { Text("重试") }
                                }
                            }
                        }
                    } else {
                        MtrContent(
                            data = data,
                            usingNearest = selectedStationCode.isEmpty(),
                            onChooseStation = { showStationPicker = true }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MtrContent(
    data: MtrUi,
    usingNearest: Boolean,
    onChooseStation: () -> Unit
) {
    var showMap by remember { mutableStateOf(false) }
    val transition = rememberInfiniteTransition(label = "mtrLive")
    val liveAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mtrLiveAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp)
    ) {
        MtrHero(
            data = data,
            liveAlpha = liveAlpha,
            stationLabel = if (usingNearest) "最近车站" else "已选车站",
            onChooseStation = onChooseStation
        )
        Spacer(Modifier.height(12.dp))
        MtrMapEntry { showMap = true }
        Spacer(Modifier.height(16.dp))
        if (data.lineInfos.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = WarmSurface,
                border = BorderStroke(1.dp, WarmLine),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("暂无到站信息", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = WarmInk)
                    Spacer(Modifier.height(4.dp))
                    Text("稍后刷新试试", fontSize = 11.sp, color = WarmInk3)
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "实时到站",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = WarmInk,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${data.lineInfos.size} 条线路",
                    fontSize = 10.sp,
                    color = WarmInk3
                )
            }
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                data.lineInfos.forEach { line ->
                    MtrLineCard(line, liveAlpha)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(
            "数据来源：港铁实时到站 · 每 30 秒自动更新",
            fontSize = 10.sp,
            color = WarmInk3
        )
    }

    if (showMap) {
        ZoomableMediaViewer(
            models = listOf<Any>(R.drawable.mtr_map),
            initialIndex = 0,
            title = "港铁线路图",
            onDismiss = { showMap = false }
        )
    }
}

@Composable
private fun MtrHero(
    data: MtrUi,
    liveAlpha: Float,
    stationLabel: String,
    onChooseStation: () -> Unit
) {
    val fallbackColor = data.stationLineCodes.firstOrNull()
        ?.let { mtrLineColorOf(it) }
        ?: Color(0xFFBE2700)
    val style = mtrStationWallStyle(
        code = data.stationCode,
        name = data.station,
        fallbackColor = fallbackColor
    )
    val onColor = style.onWall
    val shape = RoundedCornerShape(28.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(style.wall)
            .border(1.dp, onColor.copy(alpha = 0.14f), shape)
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawMtrTileWall(style.wall, onColor)
        }
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(onColor.copy(alpha = 0.16f))
                        .pressClickable(onClick = onChooseStation)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Place,
                        contentDescription = null,
                        tint = onColor.copy(alpha = 0.9f),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stationLabel,
                        color = onColor.copy(alpha = 0.94f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = onColor.copy(alpha = 0.9f),
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                if (data.distance.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(onColor.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            data.distance,
                            color = onColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                data.station,
                color = onColor,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black
            )
            if (data.stationEn.isNotEmpty()) {
                Text(
                    data.stationEn,
                    color = onColor.copy(alpha = 0.74f),
                    fontSize = 12.sp
                )
            }
            if (data.stationLineCodes.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(onColor.copy(alpha = 0.12f))
                        .padding(horizontal = 5.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    data.stationLineCodes.take(5).forEach { code ->
                        MtrLineBadge(code)
                    }
                }
            }
            if (data.lines.isNotEmpty() && data.lines != "—") {
                Spacer(Modifier.height(7.dp))
                Text(
                    data.lines,
                    color = onColor.copy(alpha = 0.82f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(onColor.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(onColor.copy(alpha = liveAlpha))
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "每 30 秒自动刷新 · 更新 ${data.updateTime.ifEmpty { "--" }}",
                    color = onColor.copy(alpha = 0.84f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun DrawScope.drawMtrTileWall(wall: Color, onWall: Color) {
    val tile = 15.dp.toPx()
    val grout = 1.1.dp.toPx()
    val columns = (size.width / tile).toInt() + 1
    val rows = (size.height / tile).toInt() + 1

    drawRect(color = wall)
    for (r in 0 until rows) {
        for (c in 0 until columns) {
            val variant = (r * 17 + c * 31) % 7
            val overlay = if ((r + c) % 2 == 0) {
                Color.White.copy(alpha = 0.035f + variant * 0.011f)
            } else {
                Color.Black.copy(alpha = 0.025f + variant * 0.009f)
            }
            drawRect(
                color = overlay,
                topLeft = Offset(c * tile + grout / 2f, r * tile + grout / 2f),
                size = Size(tile - grout, tile - grout)
            )
        }
    }
    for (c in 0..columns) {
        val x = c * tile
        drawLine(
            color = onWall.copy(alpha = 0.085f),
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = grout * 0.7f
        )
    }
    for (r in 0..rows) {
        val y = r * tile
        drawLine(
            color = onWall.copy(alpha = 0.085f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = grout * 0.7f
        )
    }
}

@Composable
private fun MtrMapEntry(onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .pressClickable(onClick = onClick)
            .background(WarmSurface)
            .border(1.dp, WarmLine, shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0EA5E9), Color(0xFF14B8A6))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Map,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(27.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "显示全部线路图",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = WarmInk
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "港铁全线高清大图 · 支持缩放拖动",
                fontSize = 10.sp,
                color = WarmInk3
            )
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(WarmPage),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = WarmInk3,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MtrLineCard(line: MtrLineUi, liveAlpha: Float) {
    val lineColor = mtrLineColorOf(line.code)
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(WarmSurface)
            .border(1.dp, WarmLine, shape)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(lineColor, lineColor.copy(alpha = 0.25f))
                        )
                    )
            )
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MtrLineBadge(line.code)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        line.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmInk,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(BrandEmerald.copy(alpha = 0.10f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(BrandEmerald.copy(alpha = liveAlpha))
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "实时",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = BrandEmeraldDark
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MtrDirectionColumn(
                        label = "↑ 上行",
                        trains = line.up,
                        lineColor = lineColor,
                        modifier = Modifier.weight(1f)
                    )
                    MtrDirectionColumn(
                        label = "↓ 下行",
                        trains = line.down,
                        lineColor = lineColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MtrDirectionColumn(
    label: String,
    trains: List<MtrTrain>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(lineColor.copy(alpha = 0.10f))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = WarmInk2
            )
        }
        Spacer(Modifier.height(4.dp))
        if (trains.isEmpty()) {
            Text(
                "暂无班次",
                fontSize = 10.sp,
                color = WarmInk3,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            trains.forEachIndexed { index, train ->
                MtrTrainRow(train, lineColor)
                if (index != trains.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(WarmLine.copy(alpha = 0.55f))
                    )
                }
            }
        }
    }
}

@Composable
private fun MtrTrainRow(train: MtrTrain, lineColor: Color) {
    val destName = mtrStationDisplayName(train.destCode, train.dest)
    val platformGlyph = mtrPlatformGlyph(train.platform)
    val upcoming = train.etaText == "即将"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            destName,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = WarmInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (platformGlyph.isNotEmpty()) {
            Spacer(Modifier.width(3.dp))
            Text(
                platformGlyph,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = WarmInk2
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            train.etaText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (upcoming) Color(0xFFB45309) else WarmInk,
            modifier = Modifier
                .clip(RoundedCornerShape(99.dp))
                .background(
                    if (upcoming) Color(0xFFFFF1D6) else lineColor.copy(alpha = 0.10f)
                )
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun MtrLineBadge(code: String) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = mtrLineColorOf(code)
    ) {
        Text(
            code,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}
