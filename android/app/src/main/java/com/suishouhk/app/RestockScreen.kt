package com.suishouhk.app

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val RestockDone = Color(0xFF10B981)
private val RestockDoneDark = Color(0xFF047857)
private val RestockCross = Color(0xFFEF4444)
private val RestockPending = Color(0xFF94A3B8)

@Composable
internal fun RestockScreen(isActive: Boolean = true) {
    val context = LocalContext.current
    var lists by remember { mutableStateOf(loadRestockLists(context)) }
    var activeId by remember { mutableStateOf<Long?>(null) }
    var showImport by remember { mutableStateOf(false) }
    var listToDelete by remember { mutableStateOf<RestockList?>(null) }
    val activeList = lists.firstOrNull { it.id == activeId }

    fun persist(newLists: List<RestockList>) {
        lists = newLists
        saveRestockLists(context, newLists)
    }

    fun updateList(updated: RestockList) {
        persist(lists.map { if (it.id == updated.id) updated else it })
    }

    fun createList(parsed: ParsedRestock) {
        val created = RestockList(
            id = nextRestockId(),
            title = parsed.title.ifBlank { "补货清单" },
            createdAt = System.currentTimeMillis(),
            items = parsed.items.map { RestockItem(nextRestockId(), it) }
        )
        persist(listOf(created) + lists)
        showImport = false
        activeId = created.id
    }

    BackHandler(enabled = isActive && (activeId != null || showImport)) {
        if (showImport) showImport = false else activeId = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmPage)
    ) {
        when {
            activeList != null -> RestockDetail(
                list = activeList,
                onBack = { activeId = null },
                onUpdate = { updateList(it) }
            )

            showImport -> RestockImport(
                onBack = { showImport = false },
                onCreate = { createList(it) }
            )

            else -> RestockOverview(
                lists = lists,
                onImport = { showImport = true },
                onOpen = { activeId = it.id },
                onDelete = { listToDelete = it }
            )
        }
    }

    listToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { listToDelete = null },
            title = { Text("删除补货清单") },
            text = { Text("确定删除「${target.title}」吗？") },
            confirmButton = {
                TextButton(onClick = {
                    persist(lists.filterNot { it.id == target.id })
                    listToDelete = null
                }) {
                    Text("删除", color = RestockCross)
                }
            },
            dismissButton = {
                TextButton(onClick = { listToDelete = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun RestockOverview(
    lists: List<RestockList>,
    onImport: () -> Unit,
    onOpen: (RestockList) -> Unit,
    onDelete: (RestockList) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "补货清单",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    color = WarmInk
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "粘贴文本，自动拆成可勾选清单",
                    fontSize = 11.sp,
                    color = WarmInk3
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .pressClickable(onClick = onImport)
                    .background(Brush.linearGradient(listOf(BrandEmerald, BrandEmeraldDark)))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "导入文本",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        if (lists.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("📦", fontSize = 54.sp)
                Spacer(Modifier.height(12.dp))
                Text(
                    "还没有补货清单",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = WarmInk
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "把 WhatsApp 里的补货文字贴进来，自动拆成一条条物品",
                    fontSize = 12.sp,
                    color = WarmInk3,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .pressClickable(onClick = onImport)
                        .background(Brush.linearGradient(listOf(BrandEmerald, BrandEmeraldDark)))
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "粘贴补货文本",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(lists, key = { it.id }) { list ->
                    RestockListCard(
                        list = list,
                        onClick = { onOpen(list) },
                        onDelete = { onDelete(list) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RestockListCard(
    list: RestockList,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val done = list.items.count { it.status == RESTOCK_DONE }
    val crossed = list.items.count { it.status == RESTOCK_CROSSED }
    val pending = list.items.size - done - crossed

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = WarmSurface,
        border = BorderStroke(1.dp, WarmLine),
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        list.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmInk,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            restockDateText(list.createdAt),
                            fontSize = 10.sp,
                            color = WarmInk3
                        )
                        Text(
                            " · ${list.items.size} 项",
                            fontSize = 10.sp,
                            color = WarmInk3
                        )
                        if (list.items.isNotEmpty() && done == list.items.size) {
                            Text(
                                " · 全部备好",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = RestockDoneDark
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "删除清单",
                        tint = Color(0xFFB8B2BD),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            RestockProgressBar(done = done, crossed = crossed, pending = pending)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RestockCountLabel("已备", done, RestockDone)
                RestockCountLabel("待备", pending, RestockPending)
                RestockCountLabel("打叉", crossed, RestockCross)
            }
        }
    }
}

@Composable
private fun RestockDetail(
    list: RestockList,
    onBack: () -> Unit,
    onUpdate: (RestockList) -> Unit
) {
    var showTitleEdit by remember { mutableStateOf(false) }
    var showAddItem by remember { mutableStateOf(false) }
    var itemToDelete by remember { mutableStateOf<RestockItem?>(null) }
    var itemToEdit by remember { mutableStateOf<RestockItem?>(null) }
    var grouped by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var largeFont by remember { mutableStateOf(loadRestockLargeFont(context)) }

    val done = list.items.count { it.status == RESTOCK_DONE }
    val crossed = list.items.count { it.status == RESTOCK_CROSSED }
    val pending = list.items.size - done - crossed
    val total = list.items.size
    val columns = list.columns.coerceIn(1, 2)

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = WarmInk
                )
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        list.title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable { showTitleEdit = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Edit,
                            contentDescription = "修改清单标题",
                            tint = WarmInk3,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    "$total 项",
                    fontSize = 10.sp,
                    color = WarmInk3
                )
            }
            Spacer(Modifier.width(4.dp))
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "已备 $done",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = RestockDoneDark
                    )
                    Text(
                        " / $total",
                        fontSize = 10.sp,
                        color = WarmInk3
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.width(92.dp)) {
                    RestockProgressBar(done = done, crossed = crossed, pending = pending)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    when {
                        total == 0 -> "暂无物品"
                        done == total -> "全部备好 🎉"
                        else -> "待 $pending · 叉 $crossed"
                    },
                    fontSize = 9.sp,
                    color = WarmInk3
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "点行打勾 · ✕ 打叉 · ✎ 改字",
                fontSize = 10.sp,
                color = WarmInk3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            RestockFontToggle(largeFont = largeFont) {
                val next = !largeFont
                largeFont = next
                saveRestockLargeFont(context, next)
            }
            RestockColumnToggle(columns = columns) { next ->
                onUpdate(list.copy(columns = next))
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .pressClickable { grouped = !grouped }
                    .background(if (grouped) WarmInk else WarmSurface)
                    .border(
                        1.dp,
                        if (grouped) WarmInk else WarmLine,
                        RoundedCornerShape(99.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (grouped) "取消分区" else "一键分区",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (grouped) Color.White else WarmInk2
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (grouped) {
                val doneItems = list.items.filter { it.status == RESTOCK_DONE }
                val pendingItems = list.items.filter { it.status == RESTOCK_PENDING }
                val crossedItems = list.items.filter { it.status == RESTOCK_CROSSED }
                if (doneItems.isNotEmpty()) {
                    item(key = "group_done") {
                        RestockGroupHeader("已备", doneItems.size, RestockDone)
                    }
                    restockItemRows(
                        sourceItems = doneItems,
                        columns = columns,
                        largeFont = largeFont,
                        list = list,
                        keyPrefix = "done_",
                        onUpdate = onUpdate,
                        onEdit = { itemToEdit = it },
                        onDelete = { itemToDelete = it }
                    )
                }
                if (pendingItems.isNotEmpty()) {
                    item(key = "group_pending") {
                        RestockGroupHeader("待备", pendingItems.size, RestockPending)
                    }
                    restockItemRows(
                        sourceItems = pendingItems,
                        columns = columns,
                        largeFont = largeFont,
                        list = list,
                        keyPrefix = "pending_",
                        onUpdate = onUpdate,
                        onEdit = { itemToEdit = it },
                        onDelete = { itemToDelete = it }
                    )
                }
                if (crossedItems.isNotEmpty()) {
                    item(key = "group_crossed") {
                        RestockGroupHeader("打叉", crossedItems.size, RestockCross)
                    }
                    restockItemRows(
                        sourceItems = crossedItems,
                        columns = columns,
                        largeFont = largeFont,
                        list = list,
                        keyPrefix = "crossed_",
                        onUpdate = onUpdate,
                        onEdit = { itemToEdit = it },
                        onDelete = { itemToDelete = it }
                    )
                }
            } else {
                restockItemRows(
                    sourceItems = list.items,
                    columns = columns,
                    largeFont = largeFont,
                    list = list,
                    keyPrefix = "all_",
                    onUpdate = onUpdate,
                    onEdit = { itemToEdit = it },
                    onDelete = { itemToDelete = it }
                )
            }
            item(key = "add") {
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .pressClickable { showAddItem = true }
                        .background(WarmSurface)
                        .border(1.dp, WarmLine, RoundedCornerShape(14.dp))
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = null,
                        tint = BrandEmeraldDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "添加物品",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = BrandEmeraldDark
                    )
                }
            }
        }
    }

    if (showTitleEdit) {
        RestockTextEditDialog(
            title = "修改清单标题",
            label = "清单标题",
            initial = list.title,
            confirmLabel = "保存",
            onDismiss = { showTitleEdit = false },
            onConfirm = { value ->
                onUpdate(list.copy(title = value))
                showTitleEdit = false
            }
        )
    }

    if (showAddItem) {
        RestockTextEditDialog(
            title = "添加物品",
            label = "物品名称",
            initial = "",
            confirmLabel = "添加",
            onDismiss = { showAddItem = false },
            onConfirm = { value ->
                onUpdate(list.copy(items = list.items + RestockItem(nextRestockId(), value)))
                showAddItem = false
            }
        )
    }

    itemToEdit?.let { editing ->
        RestockTextEditDialog(
            title = "修改物品名称",
            label = "物品名称",
            initial = editing.name,
            confirmLabel = "保存",
            onDismiss = { itemToEdit = null },
            onConfirm = { value ->
                onUpdate(
                    list.copy(
                        items = list.items.map {
                            if (it.id == editing.id) it.copy(name = value) else it
                        }
                    )
                )
                itemToEdit = null
            }
        )
    }

    itemToDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text("删除物品") },
            text = { Text("确定删除「${item.name}」吗？") },
            confirmButton = {
                TextButton(onClick = {
                    onUpdate(list.copy(items = list.items.filterNot { it.id == item.id }))
                    itemToDelete = null
                }) {
                    Text("删除", color = RestockCross)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun RestockFontToggle(
    largeFont: Boolean,
    onToggle: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(if (largeFont) WarmInk else WarmSurface)
            .border(
                1.dp,
                if (largeFont) WarmInk else WarmLine,
                RoundedCornerShape(99.dp)
            )
            .pressClickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (largeFont) "A-" else "A+",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (largeFont) Color.White else WarmInk2
        )
    }
}

@Composable
private fun RestockColumnToggle(
    columns: Int,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(WarmSurface)
            .border(1.dp, WarmLine, RoundedCornerShape(99.dp))
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(1 to "1列", 2 to "2列").forEach { (count, label) ->
            val active = columns == count
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(if (active) WarmInk else Color.Transparent)
                    .pressClickable { if (!active) onChange(count) }
                    .padding(horizontal = 7.dp, vertical = 4.dp)
            ) {
                Text(
                    label,
                    fontSize = 10.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    color = if (active) Color.White else WarmInk2
                )
            }
        }
    }
}

private fun LazyListScope.restockItemRows(
    sourceItems: List<RestockItem>,
    columns: Int,
    largeFont: Boolean,
    list: RestockList,
    keyPrefix: String,
    onUpdate: (RestockList) -> Unit,
    onEdit: (RestockItem) -> Unit,
    onDelete: (RestockItem) -> Unit
) {
    if (columns <= 1) {
        items(sourceItems, key = { "$keyPrefix${it.id}" }) { item ->
            RestockDetailItem(
                list = list,
                item = item,
                onUpdate = onUpdate,
                onEdit = onEdit,
                onDelete = onDelete,
                largeFont = largeFont
            )
        }
    } else {
        items(
            items = sourceItems.chunked(2),
            key = { row -> "$keyPrefix" + row.joinToString("_") { it.id.toString() } }
        ) { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { item ->
                    RestockDetailItem(
                        list = list,
                        item = item,
                        onUpdate = onUpdate,
                        onEdit = onEdit,
                        onDelete = onDelete,
                        compact = true,
                        largeFont = largeFont,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                if (row.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun RestockDetailItem(
    list: RestockList,
    item: RestockItem,
    onUpdate: (RestockList) -> Unit,
    onEdit: (RestockItem) -> Unit,
    onDelete: (RestockItem) -> Unit,
    compact: Boolean = false,
    largeFont: Boolean = false,
    modifier: Modifier = Modifier
) {
    val toggleCheck: () -> Unit = {
        val newStatus =
            if (item.status == RESTOCK_DONE) RESTOCK_PENDING else RESTOCK_DONE
        onUpdate(
            list.copy(
                items = list.items.map {
                    if (it.id == item.id) it.copy(status = newStatus) else it
                }
            )
        )
    }
    val toggleCross: () -> Unit = {
        val newStatus =
            if (item.status == RESTOCK_CROSSED) RESTOCK_PENDING else RESTOCK_CROSSED
        onUpdate(
            list.copy(
                items = list.items.map {
                    if (it.id == item.id) it.copy(status = newStatus) else it
                }
            )
        )
    }

    if (compact) {
        RestockItemCompactRow(
            item = item,
            onToggleCheck = toggleCheck,
            onToggleCross = toggleCross,
            onEdit = { onEdit(item) },
            onDelete = { onDelete(item) },
            largeFont = largeFont,
            modifier = modifier
        )
    } else {
        RestockItemRow(
            item = item,
            onToggleCheck = toggleCheck,
            onToggleCross = toggleCross,
            onEdit = { onEdit(item) },
            onDelete = { onDelete(item) },
            largeFont = largeFont
        )
    }
}

@Composable
private fun RestockItemCompactRow(
    item: RestockItem,
    onToggleCheck: () -> Unit,
    onToggleCross: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    largeFont: Boolean = false,
    modifier: Modifier = Modifier
) {
    val done = item.status == RESTOCK_DONE
    val crossed = item.status == RESTOCK_CROSSED
    val shape = RoundedCornerShape(14.dp)
    val background = when {
        done -> Color(0xFFF0FDF4)
        crossed -> Color(0xFFFEF2F2)
        else -> WarmSurface
    }
    val borderColor = when {
        done -> Color(0xFFBBF7D0)
        crossed -> Color(0xFFFECACA)
        else -> WarmLine
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onToggleCheck)
            .padding(horizontal = 9.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            done -> RestockDone
                            crossed -> Color(0xFFFEE2E2)
                            else -> Color.White
                        }
                    )
                    .border(
                        width = 1.5.dp,
                        color = when {
                            done -> RestockDone
                            crossed -> RestockCross
                            else -> Color(0xFFCBD5E1)
                        },
                        shape = RoundedCornerShape(8.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (done || crossed) {
                    Icon(
                        imageVector = if (done) Icons.Filled.Check else Icons.Filled.Close,
                        contentDescription = null,
                        tint = if (done) Color.White else RestockCross,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = item.name,
                fontSize = if (largeFont) 15.sp else 12.sp,
                lineHeight = if (largeFont) 21.sp else 17.sp,
                color = when {
                    done -> Color(0xFF065F46)
                    crossed -> Color(0xFF9CA3AF)
                    else -> WarmInk
                },
                textDecoration = if (crossed) TextDecoration.LineThrough else null,
                maxLines = if (largeFont) 5 else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (crossed) Color(0xFFFEE2E2) else Color.Transparent)
                    .clickable(onClick = onToggleCross),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = if (crossed) "取消打叉" else "打叉",
                    tint = if (crossed) RestockCross else Color(0xFFC4BEC8),
                    modifier = Modifier.size(15.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onEdit),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "修改物品名称",
                    tint = Color(0xFFC4BEC8),
                    modifier = Modifier.size(15.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "删除物品",
                    tint = Color(0xFFC4BEC8),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun RestockGroupHeader(label: String, count: Int, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Spacer(Modifier.width(5.dp))
        Text(
            "$count",
            fontSize = 11.sp,
            color = WarmInk3
        )
    }
}

@Composable
private fun RestockItemRow(
    item: RestockItem,
    onToggleCheck: () -> Unit,
    onToggleCross: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    largeFont: Boolean = false
) {
    val done = item.status == RESTOCK_DONE
    val crossed = item.status == RESTOCK_CROSSED
    val shape = RoundedCornerShape(14.dp)
    val background = when {
        done -> Color(0xFFF0FDF4)
        crossed -> Color(0xFFFEF2F2)
        else -> WarmSurface
    }
    val borderColor = when {
        done -> Color(0xFFBBF7D0)
        crossed -> Color(0xFFFECACA)
        else -> WarmLine
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onToggleCheck)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    when {
                        done -> RestockDone
                        crossed -> Color(0xFFFEE2E2)
                        else -> Color.White
                    }
                )
                .border(
                    width = 1.5.dp,
                    color = when {
                        done -> RestockDone
                        crossed -> RestockCross
                        else -> Color(0xFFCBD5E1)
                    },
                    shape = RoundedCornerShape(8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (done || crossed) {
                Icon(
                    imageVector = if (done) Icons.Filled.Check else Icons.Filled.Close,
                    contentDescription = null,
                    tint = if (done) Color.White else RestockCross,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = item.name,
            fontSize = if (largeFont) 17.sp else 13.sp,
            lineHeight = if (largeFont) 23.sp else 18.sp,
            color = when {
                done -> Color(0xFF065F46)
                crossed -> Color(0xFF9CA3AF)
                else -> WarmInk
            },
            textDecoration = if (crossed) TextDecoration.LineThrough else null,
            maxLines = if (largeFont) 6 else 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (crossed) Color(0xFFFEE2E2) else Color.Transparent)
                .clickable(onClick = onToggleCross),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = if (crossed) "取消打叉" else "打叉",
                tint = if (crossed) RestockCross else Color(0xFFC4BEC8),
                modifier = Modifier.size(17.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onEdit),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Edit,
                contentDescription = "修改物品名称",
                tint = Color(0xFFC4BEC8),
                modifier = Modifier.size(16.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = "删除物品",
                tint = Color(0xFFC4BEC8),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun RestockImport(
    onBack: () -> Unit,
    onCreate: (ParsedRestock) -> Unit
) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val preview = remember(input) { parseRestockText(input) }
    val focusRequester = remember { FocusRequester() }
    val clipboard = remember {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = WarmInk
                )
            }
            Text(
                "导入补货文本",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = WarmInk
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "每行一个物品，序号会自动去掉",
                    fontSize = 11.sp,
                    color = WarmInk3,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = {
                    val pasted = clipboard?.primaryClip
                        ?.let { clip ->
                            if (clip.itemCount > 0) clip.getItemAt(0).coerceToText(context).toString() else ""
                        }
                        .orEmpty()
                    if (pasted.isBlank()) {
                        error = "剪贴板里没有文字"
                    } else {
                        input = pasted
                        error = null
                    }
                }) {
                    Text("粘贴", color = BrandEmeraldDark)
                }
            }
            Spacer(Modifier.height(4.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(WarmSurface)
                    .border(1.dp, WarmLine, RoundedCornerShape(18.dp))
                    .padding(12.dp)
            ) {
                if (input.isEmpty()) {
                    Text(
                        "例如：\n逸瓏園 T1-7J 補貨清單:\n1.電線\n2.水總\n3.三叉",
                        fontSize = 12.sp,
                        color = WarmInk3,
                        lineHeight = 19.sp
                    )
                }
                BasicTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        error = null
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(focusRequester),
                    textStyle = TextStyle(
                        fontSize = 13.sp,
                        color = WarmInk,
                        lineHeight = 20.sp
                    ),
                    cursorBrush = SolidColor(BrandEmeraldDark)
                )
            }

            if (input.isNotBlank() && preview.items.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "识别到 ${preview.items.size} 项 · ${preview.title}",
                    fontSize = 10.sp,
                    color = WarmInk2
                )
            }
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, fontSize = 11.sp, color = RestockCross)
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .pressClickable {
                        if (preview.items.isEmpty()) {
                            error = "没有识别到物品，请每行写一个物品"
                        } else {
                            onCreate(preview)
                        }
                    }
                    .background(Brush.linearGradient(listOf(BrandEmerald, BrandEmeraldDark))),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "拆解成清单",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun RestockTextEditDialog(
    title: String,
    label: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(value.trim()) },
                enabled = value.isNotBlank()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun RestockProgressBar(done: Int, crossed: Int, pending: Int) {
    val total = done + crossed + pending
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFFF1F5F9))
    ) {
        if (total > 0) {
            Row(Modifier.fillMaxSize()) {
                if (done > 0) {
                    Box(
                        Modifier
                            .weight(done.toFloat())
                            .fillMaxHeight()
                            .background(RestockDone)
                    )
                }
                if (crossed > 0) {
                    Box(
                        Modifier
                            .weight(crossed.toFloat())
                            .fillMaxHeight()
                            .background(RestockCross)
                    )
                }
                if (pending > 0) {
                    Box(
                        Modifier
                            .weight(pending.toFloat())
                            .fillMaxHeight()
                            .background(Color(0xFFE2E8F0))
                    )
                }
            }
        }
    }
}

@Composable
private fun RestockCountLabel(label: String, count: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            "$label $count",
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = color
        )
    }
}

private fun restockDateText(createdAt: Long): String {
    if (createdAt <= 0L) return "--"
    return SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(createdAt))
}
