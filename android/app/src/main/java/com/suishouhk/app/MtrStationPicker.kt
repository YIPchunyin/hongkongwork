package com.suishouhk.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.Collator
import java.util.Locale

@Composable
internal fun MtrStationPickerContent(
    currentCode: String?,
    usingNearest: Boolean,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var lineFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val lineNames = remember { mtrLineChoices.toMap() }
    val sortedStations = remember {
        val collator = Collator.getInstance(Locale.CHINA)
        mtrStationOptions.sortedWith { a, b -> collator.compare(a.name, b.name) }
    }
    val q = query.trim()
    val matched = remember(q, lineFilter) {
        sortedStations.filter { station ->
            val matchesLine = lineFilter == null || station.lineCodes.contains(lineFilter)
            val matchesQuery = q.isEmpty() ||
                station.name.contains(q, ignoreCase = true) ||
                station.nameEn.contains(q, ignoreCase = true) ||
                station.code.contains(q, ignoreCase = true) ||
                station.lineCodes.any { code ->
                    lineNames[code]?.contains(q, ignoreCase = true) == true
                }
            matchesLine && matchesQuery
        }
    }
    val showNearestOption = q.isEmpty() && lineFilter == null
    val headerTitle = when {
        q.isNotEmpty() -> "搜索结果"
        lineFilter != null -> lineNames[lineFilter] ?: "车站"
        else -> "全部车站"
    }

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
                    "选择车站",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = WarmInk
                )
                Text(
                    "按线路筛选，或搜索车站 / 英文名",
                    fontSize = 10.sp,
                    color = WarmInk3
                )
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(2.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = {
                    Text("搜索车站 / 英文名", fontSize = 13.sp, color = WarmInk3)
                },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = WarmInk3,
                        modifier = Modifier.size(19.dp)
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "清除",
                                tint = WarmInk3,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                } else {
                    null
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BrandEmeraldDark,
                    unfocusedBorderColor = WarmLine,
                    focusedContainerColor = WarmSurface,
                    unfocusedContainerColor = WarmSurface,
                    cursorColor = BrandEmeraldDark,
                    focusedTextColor = WarmInk,
                    unfocusedTextColor = WarmInk,
                    focusedPlaceholderColor = WarmInk3,
                    unfocusedPlaceholderColor = WarmInk3,
                    focusedLeadingIconColor = WarmInk3,
                    unfocusedLeadingIconColor = WarmInk3,
                    focusedTrailingIconColor = WarmInk3,
                    unfocusedTrailingIconColor = WarmInk3
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MtrLineFilterChip(
                    label = "全部",
                    lineColor = null,
                    active = lineFilter == null
                ) {
                    lineFilter = null
                }
                mtrLineChoices.forEach { (code, name) ->
                    MtrLineFilterChip(
                        label = name,
                        lineColor = mtrLineColorOf(code),
                        active = lineFilter == code
                    ) {
                        lineFilter = if (lineFilter == code) null else code
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (showNearestOption) {
                item(key = "nearest") {
                    MtrNearestPickerRow(
                        selected = usingNearest,
                        onClick = { onSelect(null) }
                    )
                }
            }
            item(key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        headerTitle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmInk,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${matched.size} 个车站",
                        fontSize = 10.sp,
                        color = WarmInk3
                    )
                }
            }
            if (matched.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("🔍", fontSize = 28.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("没有找到车站", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WarmInk)
                        Spacer(Modifier.height(2.dp))
                        Text("换个中文名或英文名试试", fontSize = 10.sp, color = WarmInk3)
                    }
                }
            } else {
                items(matched, key = { it.code }) { station ->
                    MtrStationPickerRow(
                        station = station,
                        selected = station.code == currentCode,
                        onClick = { onSelect(station.code) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MtrLineFilterChip(
    label: String,
    lineColor: Color?,
    active: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(99.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (active) WarmInk else WarmSurface)
            .border(1.dp, if (active) WarmInk else WarmLine, shape)
            .pressClickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (lineColor != null) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(lineColor)
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) Color.White else WarmInk2
        )
    }
}

@Composable
private fun MtrNearestPickerRow(
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        color = if (selected) Color(0xFFF0FBF5) else WarmSurface,
        border = BorderStroke(
            1.dp,
            if (selected) BrandEmerald.copy(alpha = 0.55f) else WarmLine
        ),
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BrandEmerald.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Place,
                    contentDescription = null,
                    tint = BrandEmeraldDark,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "附近车站",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = WarmInk
                )
                Text(
                    "按定位自动选择",
                    fontSize = 10.sp,
                    color = WarmInk3
                )
            }
            if (selected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "当前使用",
                    tint = BrandEmeraldDark,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MtrStationPickerRow(
    station: MtrStationOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        color = if (selected) Color(0xFFF0FBF5) else WarmSurface,
        border = BorderStroke(
            1.dp,
            if (selected) BrandEmerald.copy(alpha = 0.55f) else WarmLine
        ),
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    station.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = WarmInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    station.nameEn,
                    fontSize = 10.sp,
                    color = WarmInk3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    station.lineCodes.take(4).forEach { code ->
                        MtrLineBadge(code)
                    }
                }
            }
            if (selected) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "当前选择",
                    tint = BrandEmeraldDark,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
