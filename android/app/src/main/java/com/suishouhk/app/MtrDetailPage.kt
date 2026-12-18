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
import androidx.compose.material.icons.filled.ChevronRight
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
                        "地铁到站",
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
                    MtrContent(data)
                }
            }
        }
    }
}

@Composable
private fun MtrContent(data: MtrUi) {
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFFF97316), Color(0xFFDC2626))
                    )
                )
                .padding(20.dp)
        ) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.10f),
                    radius = size.width * 0.34f,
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
                    "最近车站",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        data.station,
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f)
                    )
                    if (data.distance.isNotEmpty()) {
                        Text(
                            data.distance,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (data.stationEn.isNotEmpty()) {
                    Text(
                        data.stationEn,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp
                    )
                }
                if (data.stationLineCodes.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        data.stationLineCodes.take(5).forEach { code ->
                            MtrLineBadge(code)
                        }
                    }
                }
                if (data.lines.isNotEmpty() && data.lines != "—") {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        data.lines,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF86EFAC).copy(alpha = liveAlpha))
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "每 30 秒自动刷新 · 更新 ${data.updateTime.ifEmpty { "--" }}",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 10.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .pressClickable { showMap = true }
                .background(WarmSurface)
                .border(1.dp, WarmLine, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🗺️", fontSize = 20.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "显示全部线路图",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = WarmInk
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    "港铁全线高清大图 · 支持缩放拖动",
                    fontSize = 10.sp,
                    color = WarmInk3
                )
            }
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = WarmInk3,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        if (data.lineInfos.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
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
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                data.lineInfos.forEach { line ->
                    MtrLineCard(line)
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
private fun MtrLineCard(line: MtrLineUi) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = WarmSurface,
        border = BorderStroke(1.dp, WarmLine),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MtrLineBadge(line.code)
                Spacer(Modifier.width(8.dp))
                Text(
                    line.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = WarmInk,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "▶ 实时",
                    fontSize = 9.sp,
                    color = BrandEmeraldDark
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "↑ 上行",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmInk3
                    )
                    Spacer(Modifier.height(2.dp))
                    if (line.up.isEmpty()) {
                        Text("暂无班次", fontSize = 10.sp, color = WarmInk3)
                    } else {
                        line.up.forEach { train -> MtrTrainRow(train) }
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        "↓ 下行",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmInk3
                    )
                    Spacer(Modifier.height(2.dp))
                    if (line.down.isEmpty()) {
                        Text("暂无班次", fontSize = 10.sp, color = WarmInk3)
                    } else {
                        line.down.forEach { train -> MtrTrainRow(train) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MtrTrainRow(train: MtrTrain) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                train.dest,
                fontSize = 11.sp,
                color = WarmInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (train.platform.isNotEmpty()) {
                Text(
                    "站台 ${train.platform}",
                    fontSize = 9.sp,
                    color = WarmInk3
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        Text(
            train.etaText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (train.etaText == "即将") Color(0xFFD97706) else WarmInk
        )
    }
}

@Composable
private fun MtrLineBadge(code: String) {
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
