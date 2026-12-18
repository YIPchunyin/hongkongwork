package com.suishouhk.app

// UI style: ScreenBench — Waylight Mist (MIT) · https://screenbench.dev · https://github.com/xintu1314/screenbench
// Mist-blue background, frosted glass cards and circular glass icons adapted for MTR.

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
        WaylightBackground(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WaylightIconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = WaylightInk,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "地铁到站",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WaylightInk,
                            letterSpacing = (-0.4).sp
                        )
                        Text(
                            "港铁 · 实时到站",
                            fontSize = 11.sp,
                            color = WaylightInk2
                        )
                    }
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = WaylightAccent
                        )
                        Spacer(Modifier.width(14.dp))
                    } else {
                        WaylightIconButton(onClick = onRefresh) {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "刷新",
                                tint = WaylightInk,
                                modifier = Modifier.size(18.dp)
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
                                CircularProgressIndicator(color = WaylightAccent)
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "正在加载地铁…",
                                    fontSize = 12.sp,
                                    color = WaylightInk2
                                )
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "地铁获取失败",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WaylightInk
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "检查网络后再试一次",
                                    fontSize = 12.sp,
                                    color = WaylightInk2
                                )
                                Spacer(Modifier.height(10.dp))
                                TextButton(onClick = onRefresh) {
                                    Text("重试", color = WaylightAccent)
                                }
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
        Spacer(Modifier.height(4.dp))

        WaylightGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(32.dp)
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(WaylightAccentSoft)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(WaylightAccent)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "最近车站",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WaylightAccent
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(WaylightAccent.copy(alpha = liveAlpha))
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "实时",
                            fontSize = 10.sp,
                            color = WaylightInk2,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        data.station,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WaylightInk,
                        letterSpacing = (-0.6).sp,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (data.distance.isNotEmpty()) {
                        Text(
                            data.distance,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WaylightAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(WaylightAccentSoft)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                if (data.stationEn.isNotEmpty()) {
                    Text(
                        data.stationEn,
                        fontSize = 13.sp,
                        color = WaylightInk2
                    )
                }
                if (data.stationLineCodes.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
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
                        color = WaylightInk2,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "每 30 秒自动刷新 · 更新 ${data.updateTime.ifEmpty { "--" }}",
                    color = WaylightMuted,
                    fontSize = 10.sp
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        WaylightGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .pressClickable { showMap = true },
            shape = RoundedCornerShape(25.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(WaylightAccentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Map,
                        contentDescription = null,
                        tint = WaylightAccent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "显示全部线路图",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WaylightInk
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        "港铁全线高清大图 · 支持缩放拖动",
                        fontSize = 10.sp,
                        color = WaylightInk2
                    )
                }
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = WaylightAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "实时班次",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = WaylightInk
            )
            Spacer(Modifier.weight(1f))
            Text(
                "每 30 秒自动更新",
                fontSize = 10.sp,
                color = WaylightMuted
            )
        }
        Spacer(Modifier.height(8.dp))

        if (data.lineInfos.isEmpty()) {
            WaylightGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(25.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "暂无到站信息",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WaylightInk
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "稍后刷新试试",
                        fontSize = 11.sp,
                        color = WaylightInk2
                    )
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
            color = WaylightMuted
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
    WaylightGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MtrLineBadge(line.code)
                Spacer(Modifier.width(8.dp))
                Text(
                    line.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WaylightInk,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(WaylightAccentSoft)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(WaylightAccent)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "实时",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WaylightAccent
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MtrDirection(
                    label = "↑ 上行",
                    trains = line.up,
                    modifier = Modifier.weight(1f)
                )
                MtrDirection(
                    label = "↓ 下行",
                    trains = line.down,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MtrDirection(
    label: String,
    trains: List<MtrTrain>,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(WaylightAccentSoft)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                label,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = WaylightAccent
            )
        }
        if (trains.isEmpty()) {
            Text(
                "暂无班次",
                fontSize = 10.sp,
                color = WaylightMuted,
                modifier = Modifier.padding(top = 6.dp)
            )
        } else {
            trains.forEach { train -> MtrTrainRow(train) }
        }
    }
}

@Composable
private fun MtrTrainRow(train: MtrTrain) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                train.dest,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = WaylightInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (train.platform.isNotEmpty()) {
                Text(
                    "站台 ${train.platform}",
                    fontSize = 9.sp,
                    color = WaylightMuted
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        Text(
            train.etaText,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (train.etaText == "即将") WaylightAccent else WaylightInk,
            maxLines = 1
        )
    }
}

@Composable
private fun MtrLineBadge(code: String) {
    Surface(
        shape = RoundedCornerShape(7.dp),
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
