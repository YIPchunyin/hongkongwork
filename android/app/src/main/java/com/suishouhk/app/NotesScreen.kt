// Lucian UX/UI Prompt #079 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#079
// Skeleton shimmer inspiration for the notes loading state.

package com.suishouhk.app

import android.content.Intent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val NOTE_ACCENTS = listOf(
    Color(0xFF10B981),
    Color(0xFF0EA5E9),
    Color(0xFF6366F1),
    Color(0xFF14B8A6),
    Color(0xFF8B5CF6),
    Color(0xFFF59E0B)
)

private fun noteAccent(index: Int): Color = NOTE_ACCENTS[index % NOTE_ACCENTS.size]

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NotesScreen(activity: ComponentActivity) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasToken = remember { Api.token(context).isNotEmpty() }

    if (!hasToken) {
        NotesLoginPrompt(activity)
        return
    }

    var notes by remember { mutableStateOf<List<NoteItem>>(emptyList()) }
    var total by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var searchInput by rememberSaveable { mutableStateOf("") }
    var searchTerm by rememberSaveable { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) } // 0 全部, 1 有图, 2 纯文字
    var sortNew by remember { mutableStateOf(true) }
    var showEditor by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteItem?>(null) }
    var detailNote by remember { mutableStateOf<NoteItem?>(null) }
    var deleteTarget by remember { mutableStateOf<NoteItem?>(null) }
    var viewerModels by remember { mutableStateOf<List<Any>>(emptyList()) }
    var viewerIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(searchInput) {
        delay(350)
        val term = searchInput.trim()
        if (term != searchTerm) {
            searchTerm = term
        }
    }

    LaunchedEffect(searchTerm, refreshKey) {
        loading = true
        failed = false
        val result = fetchNotesPage(context, page = 1, limit = 100, search = searchTerm)
        if (result != null) {
            notes = result.items
            total = result.total
            page = 1
            totalPages = result.totalPages.coerceAtLeast(1)
        } else {
            failed = true
        }
        loading = false
    }

    val today = LocalDate.now()
    val thisMonth = notes.count { noteDate(it.createdAt)?.let { d -> d.year == today.year && d.monthValue == today.monthValue } == true }
    val imageCount = notes.sumOf { it.images.size }
    val photoCount = notes.count { it.images.isNotEmpty() }
    val textCount = notes.size - photoCount
    val filtered = notes.filter {
        when (filter) {
            1 -> it.images.isNotEmpty()
            2 -> it.images.isEmpty()
            else -> true
        }
    }
    val shownNotes = if (sortNew) filtered.sortedByDescending { it.createdAt } else filtered.sortedBy { it.createdAt }

    fun refresh() {
        refreshKey++
    }

    fun openEditor(note: NoteItem?) {
        editingNote = note
        showEditor = true
    }

    fun openImageViewer(images: List<NoteImage>, startIndex: Int) {
        val models = images.map { image ->
            val raw = image.url.ifEmpty { image.thumbUrl }
            val url = if (raw.startsWith("http")) raw else Api.BASE + raw
            url as Any
        }
        if (models.isEmpty()) return
        viewerModels = models
        viewerIndex = startIndex.coerceIn(0, models.size - 1)
    }

    fun loadMore() {
        if (loadingMore || page >= totalPages) return
        loadingMore = true
        scope.launch {
            val next = page + 1
            val result = fetchNotesPage(context, page = next, limit = 100, search = searchTerm)
            if (result != null) {
                notes = notes + result.items
                total = result.total
                page = next
                totalPages = result.totalPages.coerceAtLeast(1)
            } else {
                Toast.makeText(context, "加载失败，请重试", Toast.LENGTH_SHORT).show()
            }
            loadingMore = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmPage)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BrandEmerald.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(size.width * 0.95f, 0f),
                    radius = size.width * 0.95f
                ),
                radius = size.width * 0.95f,
                center = Offset(size.width * 0.95f, 0f)
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                RevealOnEnter(index = 0, modifier = Modifier.fillMaxWidth()) {
                    NotesHero(
                        total = total,
                        thisMonth = thisMonth,
                        images = imageCount,
                        onCreate = { openEditor(null) }
                    )
                }
            }
            item {
                NotesSearchBar(
                    value = searchInput,
                    onChange = { searchInput = it },
                    onClear = {
                        searchInput = ""
                        searchTerm = ""
                    }
                )
            }
            item {
                NotesFilterRow(
                    filter = filter,
                    allCount = notes.size,
                    photoCount = photoCount,
                    textCount = textCount,
                    sortNew = sortNew,
                    onFilter = { filter = it },
                    onSort = { sortNew = it }
                )
            }
            if (loading) {
                items(3) { index ->
                    RevealOnEnter(index = index + 1) {
                        NotesSkeletonCard()
                    }
                }
            } else if (failed) {
                item {
                    NotesMessageCard(
                        title = "加载失败",
                        message = "检查网络后再试一次",
                        action = "重试",
                        onAction = { refresh() }
                    )
                }
            } else if (notes.isEmpty()) {
                item {
                    NotesMessageCard(
                        title = if (searchTerm.isNotBlank()) "没有找到匹配的记事" else "还没有记事",
                        message = if (searchTerm.isNotBlank()) "换个关键词试试" else "点击右下角，记下第一条想法",
                        action = if (searchTerm.isNotBlank()) "清除搜索" else "创建第一条记事",
                        onAction = {
                            if (searchTerm.isNotBlank()) {
                                searchInput = ""
                                searchTerm = ""
                            } else {
                                openEditor(null)
                            }
                        }
                    )
                }
            } else if (shownNotes.isEmpty()) {
                item {
                    NotesMessageCard(
                        title = "这个筛选下没有记事",
                        message = if (filter == 1) "还没有带图片的记事" else "还没有纯文字记事",
                        action = "查看全部",
                        onAction = { filter = 0 }
                    )
                }
            } else {
                itemsIndexed(shownNotes, key = { _, note -> note.id }) { index, note ->
                    RevealOnEnter(
                        index = index + 1,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        NoteCard(
                            note = note,
                            accent = noteAccent(index),
                            onClick = { detailNote = note },
                            onImageClick = { imageIndex ->
                                openImageViewer(note.images, imageIndex)
                            },
                            onEdit = { openEditor(note) },
                            onDelete = { deleteTarget = note }
                        )
                    }
                }
                if (page < totalPages) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(WarmSurface)
                                .border(1.dp, WarmLine, RoundedCornerShape(14.dp))
                                .pressClickable(enabled = !loadingMore, onClick = { loadMore() }),
                            contentAlignment = Alignment.Center
                        ) {
                            if (loadingMore) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = BrandEmerald
                                )
                            } else {
                                Text(
                                    "加载更多",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = BrandEmeraldDark
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .shadow(
                        elevation = 14.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = BrandEmerald.copy(alpha = 0.35f),
                        spotColor = BrandEmerald.copy(alpha = 0.45f)
                    )
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(BrandEmerald, BrandEmeraldDark)))
                    .pressClickable { openEditor(null) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "新建记事",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }

    val detail = detailNote
    if (detail != null) {
        NoteDetailDialog(
            note = detail,
            onDismiss = { detailNote = null },
            onImageClick = { imageIndex ->
                openImageViewer(detail.images, imageIndex)
            },
            onEdit = {
                detailNote = null
                openEditor(detail)
            },
            onDelete = {
                detailNote = null
                deleteTarget = detail
            }
        )
    }

    if (showEditor) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEditor = false },
            sheetState = sheetState,
            containerColor = WarmSurface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            contentWindowInsets = { WindowInsets(0.dp) }
        ) {
            NoteEditorSheetContent(
                note = editingNote,
                onDismiss = { showEditor = false },
                onSaved = { message ->
                    showEditor = false
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    refresh()
                }
            )
        }
    }

    val target = deleteTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除记事") },
            text = { Text("删除后就找不回来了哦") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    scope.launch {
                        val err = deleteNote(context, target.id)
                        if (err == null) {
                            Toast.makeText(context, "已删除", Toast.LENGTH_SHORT).show()
                            refresh()
                        } else {
                            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                        }
                    }
                }) {
                    Text("确定删除", color = Color(0xFFE25555))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            }
        )
    }

    if (viewerModels.isNotEmpty()) {
        ZoomableMediaViewer(
            models = viewerModels,
            initialIndex = viewerIndex,
            onDismiss = { viewerModels = emptyList() }
        )
    }
}

@Composable
private fun NotesLoginPrompt(activity: ComponentActivity) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmPage),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFFECFDF5)),
                contentAlignment = Alignment.Center
            ) {
                Text("📝", fontSize = 32.sp)
            }
            Spacer(Modifier.height(14.dp))
            Text("请先登录", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = WarmInk)
            Spacer(Modifier.height(4.dp))
            Text("登录后才能查看和同步记事", fontSize = 12.sp, color = WarmInk3)
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(BrandEmerald)
                    .pressClickable {
                        activity.startActivity(Intent(activity, MainActivity::class.java))
                        activity.finish()
                    }
                    .padding(horizontal = 22.dp, vertical = 11.dp)
            ) {
                Text("去登录", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

@Composable
private fun NotesHero(
    total: Int,
    thisMonth: Int,
    images: Int,
    onCreate: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF10B981), Color(0xFF14B8A6), Color(0xFF0891B2))
                )
            )
            .padding(20.dp)
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = size.width * 0.36f,
                center = Offset(size.width * 1.02f, -size.height * 0.18f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.width * 0.28f,
                center = Offset(-size.width * 0.05f, size.height * 1.10f)
            )
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "NOTES",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("📝", fontSize = 22.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "记事本",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                    }
                    Text(
                        "随手记下想法、照片和待办",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.95f))
                        .pressClickable(onClick = onCreate)
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = null,
                            tint = Color(0xFF047857),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "新建",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF047857)
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroStat(total, "全部记事", Modifier.weight(1f))
                HeroStat(thisMonth, "本月新增", Modifier.weight(1f))
                HeroStat(images, "图片", Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HeroStat(value: Int, label: String, modifier: Modifier = Modifier) {
    val animated by animateIntAsState(
        targetValue = value,
        animationSpec = tween(durationMillis = 600),
        label = "heroStat"
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(
            "$animated",
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            color = Color.White
        )
        Spacer(Modifier.height(1.dp))
        Text(label, fontSize = 10.sp, color = Color.White.copy(alpha = 0.75f))
    }
}

@Composable
private fun NotesSearchBar(value: String, onChange: (String) -> Unit, onClear: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = WarmSurface,
        border = BorderStroke(1.dp, WarmLine),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = WarmInk3,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 14.sp, color = WarmInk),
                cursorBrush = SolidColor(BrandEmeraldDark),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 14.dp),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) {
                            Text(
                                "搜索标题或内容…",
                                fontSize = 14.sp,
                                color = WarmInk3
                            )
                        }
                        inner()
                    }
                }
            )
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "清除搜索",
                        tint = WarmInk3,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesFilterRow(
    filter: Int,
    allCount: Int,
    photoCount: Int,
    textCount: Int,
    sortNew: Boolean,
    onFilter: (Int) -> Unit,
    onSort: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip("全部", allCount, filter == 0) { onFilter(0) }
            FilterChip("有图", photoCount, filter == 1) { onFilter(1) }
            FilterChip("纯文字", textCount, filter == 2) { onFilter(2) }
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(WarmSurface)
                .border(1.dp, WarmLine, RoundedCornerShape(20.dp))
                .padding(2.dp)
        ) {
            SortSegment("最新", sortNew) { onSort(true) }
            SortSegment("最早", !sortNew) { onSort(false) }
        }
    }
}

@Composable
private fun FilterChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) BrandEmerald else WarmSurface
    val fg = if (selected) Color.White else WarmInk2
    val borderColor = if (selected) BrandEmerald else WarmLine
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .pressClickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = fg)
        Spacer(Modifier.width(3.dp))
        Text(
            "$count",
            fontSize = 9.sp,
            color = if (selected) Color.White.copy(alpha = 0.75f) else WarmInk3
        )
    }
}

@Composable
private fun SortSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) WarmInk else Color.Transparent)
            .pressClickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(
            label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else WarmInk3
        )
    }
}

@Composable
private fun NotesSkeletonCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(WarmSurface)
            .border(1.dp, WarmLine, RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) {
        ShimmerBox(Modifier.fillMaxWidth().height(16.dp))
        Spacer(Modifier.height(10.dp))
        ShimmerBox(Modifier.fillMaxWidth().height(12.dp))
        Spacer(Modifier.height(6.dp))
        ShimmerBox(Modifier.fillMaxWidth(0.72f).height(12.dp))
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ShimmerBox(Modifier.width(78.dp).height(10.dp))
            Spacer(Modifier.weight(1f))
            ShimmerBox(Modifier.width(56.dp).height(10.dp))
        }
    }
}

@Composable
private fun NotesMessageCard(title: String, message: String, action: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(WarmSurface)
            .border(1.dp, WarmLine, RoundedCornerShape(22.dp))
            .padding(horizontal = 20.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFFECFDF5)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Description,
                contentDescription = null,
                tint = BrandEmerald,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WarmInk)
        Spacer(Modifier.height(4.dp))
        Text(message, fontSize = 12.sp, color = WarmInk3)
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(BrandEmerald)
                .pressClickable(onClick = onAction)
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text(action, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
private fun NoteCard(
    note: NoteItem,
    accent: Color,
    onClick: () -> Unit,
    onImageClick: (Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(20.dp),
                clip = false,
                ambientColor = Color(0x14000000),
                spotColor = Color(0x14000000)
            )
            .clip(RoundedCornerShape(20.dp))
            .pressClickable(onClick = onClick)
            .background(WarmSurface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(accent)
        )
        if (note.images.isNotEmpty()) {
            NoteImageStrip(note.images, onImageClick)
        }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            if (note.title.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        note.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (note.content.isNotEmpty()) {
                Text(
                    note.content,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = WarmInk2,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = if (note.title.isNotEmpty()) 4.dp else 0.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = WarmInk3,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    relativeNoteDate(note.createdAt),
                    fontSize = 11.sp,
                    color = WarmInk3,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "编辑",
                        tint = WarmInk3,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "删除",
                        tint = Color(0xFFE58A8A),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteImageStrip(images: List<NoteImage>, onImageClick: (Int) -> Unit) {
    val shown = images.take(3)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(150.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        shown.forEachIndexed { index, image ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(Color(0xFFF0ECE6))
                    .clickable { onImageClick(index) }
            ) {
                AsyncImage(
                    model = image.displayUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (index == shown.lastIndex && images.size > 3) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "+${images.size - 3}",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteDetailDialog(
    note: NoteItem,
    onDismiss: () -> Unit,
    onImageClick: (Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = WarmSurface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 700.dp)
        ) {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        fullNoteDate(note.createdAt),
                        fontSize = 10.sp,
                        color = WarmInk3,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "关闭",
                            tint = WarmInk3
                        )
                    }
                }
                if (note.title.isNotEmpty()) {
                    Text(
                        note.title,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = WarmInk
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (note.content.isNotEmpty()) {
                    Text(
                        note.content,
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        color = WarmInk2
                    )
                    Spacer(Modifier.height(12.dp))
                }
                note.images.forEachIndexed { imageIndex, image ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = 320.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFF0ECE6))
                            .clickable { onImageClick(imageIndex) }
                    ) {
                        AsyncImage(
                            model = image.displayUrl,
                            contentDescription = "查看图片，点击放大",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFF1ECE6))
                            .pressClickable(onClick = onEdit),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("编辑", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = WarmInk)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFFFF1F1))
                            .pressClickable(onClick = onDelete),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("删除", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Color(0xFFD64545))
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteEditorSheetContent(
    note: NoteItem?,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember(note) { mutableStateOf(note?.title ?: "") }
    var content by remember(note) { mutableStateOf(note?.content ?: "") }
    var images by remember(note) { mutableStateOf(note?.images ?: emptyList()) }
    var saving by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            uploading = true
            formError = null
            scope.launch {
                var error: String? = null
                val added = mutableListOf<NoteImage>()
                for (uri in uris) {
                    val result = uploadNoteImage(context, uri)
                    if (result.image != null) {
                        added += result.image
                    } else {
                        error = result.error
                    }
                }
                if (added.isNotEmpty()) images = images + added
                uploading = false
                if (error != null) formError = error
            }
        }
    }

    fun save() {
        if (saving || uploading) return
        if (content.trim().isEmpty() && images.isEmpty()) {
            formError = "写点内容或加张图片才能保存"
            return
        }
        saving = true
        formError = null
        scope.launch {
            val editId = note?.id
            val error = saveNote(context, editId, title.trim(), content.trim(), images)
            saving = false
            if (error == null) {
                onSaved(if (editId != null) "已保存修改" else "已创建记事")
            } else {
                formError = error
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.93f)
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (note != null) "✏️ 编辑记事" else "📝 新建记事",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = WarmInk,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "关闭",
                    tint = WarmInk3
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 80) title = it },
                label = { Text("标题（选填）") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = noteFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("内容") },
                placeholder = { Text("写点什么…", color = Color(0xFFB4AEA6)) },
                shape = RoundedCornerShape(14.dp),
                colors = noteFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 170.dp)
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "图片",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = WarmInk2,
                    modifier = Modifier.weight(1f)
                )
                if (uploading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 2.dp,
                            color = BrandEmerald
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("上传中…", fontSize = 10.sp, color = WarmInk3)
                    }
                } else if (images.isNotEmpty()) {
                    Text("${images.size} 张", fontSize = 10.sp, color = WarmInk3)
                }
            }
            Spacer(Modifier.height(8.dp))
            val cellCount = images.size + 1
            val rowCount = (cellCount + 3) / 4
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in 0 until rowCount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (col in 0 until 4) {
                            val idx = row * 4 + col
                            if (idx < images.size) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFF0ECE6))
                                ) {
                                    AsyncImage(
                                        model = images[idx].displayUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.5f))
                                            .pressClickable {
                                                images = images.filterIndexed { i, _ -> i != idx }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "移除图片",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            } else if (idx == images.size) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .drawBehind {
                                            drawRoundRect(
                                                color = WarmLine,
                                                style = Stroke(
                                                    width = 1.5.dp.toPx(),
                                                    pathEffect = PathEffect.dashPathEffect(
                                                        floatArrayOf(7.dp.toPx(), 5.dp.toPx())
                                                    )
                                                ),
                                                cornerRadius = CornerRadius(12.dp.toPx())
                                            )
                                        }
                                        .pressClickable(enabled = !uploading) {
                                            picker.launch("image/*")
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (uploading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = BrandEmerald
                                        )
                                    } else {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                Icons.Filled.Add,
                                                contentDescription = "添加图片",
                                                tint = WarmInk3,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text("添加", fontSize = 9.sp, color = WarmInk3)
                                        }
                                    }
                                }
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val err = formError
            if (err != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFFDADA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        err,
                        fontSize = 12.sp,
                        color = Color(0xFFD64545),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFF1ECE6))
                    .pressClickable(enabled = !saving, onClick = onDismiss)
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("取消", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = WarmInk2)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(BrandEmerald, BrandEmeraldDark)))
                    .pressClickable(enabled = !saving, onClick = { save() }),
                contentAlignment = Alignment.Center
            ) {
                if (saving) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(17.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(7.dp))
                        Text("保存中…", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                } else {
                    Text(
                        if (note != null) "保存修改" else "创建记事",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun noteFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = BrandEmeraldDark,
    unfocusedBorderColor = WarmLine,
    focusedLabelColor = BrandEmeraldDark,
    cursorColor = BrandEmeraldDark
)
