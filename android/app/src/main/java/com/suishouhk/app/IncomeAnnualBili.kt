package com.suishouhk.app

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

private val BiliBgTop = Color(0xFF120C2B)
private val BiliBgMid = Color(0xFF22103F)
private val BiliBgBottom = Color(0xFF0A1A3F)
private val BiliPink = Color(0xFFFF5EA8)
private val BiliCyan = Color(0xFF38E8FF)
private val BiliPurple = Color(0xFF9B6CFF)
private val BiliYellow = Color(0xFFFFE066)
private val BiliGreen = Color(0xFF5CF2B8)
private val BiliBlue = Color(0xFF4D8BFF)
private val BiliText = Color(0xFFF7F4FF)
private val BiliTextDim = Color(0xFFB8B3D9)
private val BiliCardTop = Color(0xFF251943)
private val BiliCardBottom = Color(0xFF17112E)

private data class BiliPersona(
    val keyword: String,
    val description: String,
    val emoji: String
)

@Composable
internal fun IncomeAnnualBiliReport(
    year: Int,
    items: List<IncomeItem>,
    stats: IncomeStats?,
    loading: Boolean,
    failed: Boolean,
    onClose: () -> Unit,
    onPrevYear: () -> Unit,
    onNextYear: () -> Unit,
    onRetry: () -> Unit
) {
    var showDetails by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = {
            if (showDetails) showDetails = false else onClose()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BiliForceLightSystemBars()
        BiliBackdrop(Modifier.fillMaxSize()) {
            if (showDetails && stats != null) {
                BiliDetailsView(
                    year = year,
                    items = items,
                    stats = stats,
                    onBack = { showDetails = false },
                    onClose = onClose
                )
            } else {
                BiliReportView(
                    year = year,
                    items = items,
                    stats = stats,
                    loading = loading,
                    failed = failed,
                    onClose = onClose,
                    onPrevYear = onPrevYear,
                    onNextYear = onNextYear,
                    onRetry = onRetry,
                    onShowDetails = { showDetails = true }
                )
            }
        }
    }
}

@Composable
private fun BiliBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(BiliBgTop, BiliBgMid, BiliBgBottom)
            )
        )
    ) {
        Canvas(Modifier.matchParentSize()) {
            val pinkCenter = Offset(size.width * 0.92f, size.height * 0.18f)
            val pinkRadius = size.width * 0.65f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BiliPink.copy(alpha = 0.42f), Color.Transparent),
                    center = pinkCenter,
                    radius = pinkRadius
                ),
                radius = pinkRadius,
                center = pinkCenter
            )
            val blueCenter = Offset(size.width * 0.05f, size.height * 0.58f)
            val blueRadius = size.width * 0.7f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BiliBlue.copy(alpha = 0.35f), Color.Transparent),
                    center = blueCenter,
                    radius = blueRadius
                ),
                radius = blueRadius,
                center = blueCenter
            )
            val purpleCenter = Offset(size.width * 0.75f, size.height * 0.92f)
            val purpleRadius = size.width * 0.65f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BiliPurple.copy(alpha = 0.32f), Color.Transparent),
                    center = purpleCenter,
                    radius = purpleRadius
                ),
                radius = purpleRadius,
                center = purpleCenter
            )
        }
        content()
    }
}

@Composable
private fun BiliReportView(
    year: Int,
    items: List<IncomeItem>,
    stats: IncomeStats?,
    loading: Boolean,
    failed: Boolean,
    onClose: () -> Unit,
    onPrevYear: () -> Unit,
    onNextYear: () -> Unit,
    onRetry: () -> Unit,
    onShowDetails: () -> Unit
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
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BiliCircleButton(onClick = onClose) {
                Icon(
                    Icons.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = BiliText,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                "年度报告",
                color = BiliText,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            BiliYearSelector(
                year = year,
                enabled = !loading,
                onPrev = onPrevYear,
                onNext = onNextYear
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                loading -> BiliLoadingState()
                failed -> BiliErrorState(onRetry)
                stats == null || items.isEmpty() -> BiliEmptyState(year)
                else -> BiliReportBody(
                    year = year,
                    items = items,
                    stats = stats,
                    onShowDetails = onShowDetails
                )
            }
        }
    }
}

@Composable
private fun BiliYearSelector(
    year: Int,
    enabled: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .pressClickable(enabled = enabled, onClick = onPrev),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.ChevronLeft,
                contentDescription = "上一年",
                tint = BiliText.copy(alpha = if (enabled) 0.95f else 0.3f),
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            "$year",
            color = BiliText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Box(
            modifier = Modifier
                .size(32.dp)
                .pressClickable(enabled = enabled, onClick = onNext),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = "下一年",
                tint = BiliText.copy(alpha = if (enabled) 0.95f else 0.3f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BiliCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.10f))
            .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
            .pressClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun BiliLoadingState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = BiliCyan)
            Spacer(Modifier.height(12.dp))
            Text(
                "正在生成你的年度报告…",
                color = BiliText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "把你的这一年，装进一场星光里",
                color = BiliTextDim,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun BiliErrorState(onRetry: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("😵", fontSize = 44.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                "年度报告加载失败",
                color = BiliText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "检查网络后再试一次",
                color = BiliTextDim,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onRetry) {
                Text("重试", color = BiliCyan)
            }
        }
    }
}

@Composable
private fun BiliEmptyState(year: Int) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("📺", fontSize = 52.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                "$year 年还没有收入记录",
                color = BiliText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "先记下第一笔，明年的报告就有故事了",
                color = BiliTextDim,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun BiliReportBody(
    year: Int,
    items: List<IncomeItem>,
    stats: IncomeStats,
    onShowDetails: () -> Unit
) {
    val annual = remember(items, year) { computeAnnual(items, year) }
    val totalIncome = stats.totalIncome
    val totalHours = stats.totalHours
    val mine = remember(annual, totalIncome) { biliPersona(annual, totalIncome) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "cover") {
            RevealOnEnter(0, Modifier.fillMaxWidth()) {
                BiliCover(year = year, annual = annual, stats = stats)
            }
        }
        item(key = "persona") {
            RevealOnEnter(1, Modifier.fillMaxWidth()) {
                BiliPersonaCard(mine)
            }
        }
        item(key = "time") {
            RevealOnEnter(2, Modifier.fillMaxWidth()) {
                BiliTimeChapter(
                    stats = stats,
                    annual = annual,
                    totalIncome = totalIncome,
                    totalHours = totalHours
                )
            }
        }
        item(key = "chart") {
            RevealOnEnter(3, Modifier.fillMaxWidth()) {
                BiliChartChapter(annual)
            }
        }
        item(key = "rest") {
            RevealOnEnter(4, Modifier.fillMaxWidth()) {
                BiliRestChapter(year, annual)
            }
        }
        item(key = "single_double") {
            RevealOnEnter(5, Modifier.fillMaxWidth()) {
                BiliSingleDoubleChapter(annual)
            }
        }
        item(key = "highlights") {
            RevealOnEnter(6, Modifier.fillMaxWidth()) {
                BiliHighlightsChapter(annual)
            }
        }
        item(key = "map") {
            RevealOnEnter(7, Modifier.fillMaxWidth()) {
                BiliIncomeMapChapter(annual, totalIncome)
            }
        }
        item(key = "industry") {
            RevealOnEnter(8, Modifier.fillMaxWidth()) {
                BiliIndustryChapter(stats)
            }
        }
        item(key = "details") {
            RevealOnEnter(9, Modifier.fillMaxWidth()) {
                BiliDetailsButton(onShowDetails)
            }
        }
        item(key = "footer") {
            Text(
                "每一笔收入，都是你认真生活过的证据。",
                color = BiliTextDim,
                fontSize = 10.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun biliPersona(annual: AnnualSummary, totalIncome: Double): BiliPersona {
    val attendance = annual.attendance
    val doubleRatio = if (annual.workDays > 0) annual.doubleDays.toDouble() / annual.workDays else 0.0
    val restRatio = if (annual.totalDays > 0) annual.restDays.toDouble() / annual.totalDays else 0.0
    return when {
        annual.workDays == 0 -> BiliPersona(
            "佛系观察员",
            "今年还没有开工记录，先好好充电，明年再出发。",
            "🛋️"
        )
        attendance >= 90.0 -> BiliPersona(
            "全勤铁人",
            "出勤率 ${String.format(Locale.US, "%.0f", attendance)}%，今年几乎没有停下来过。",
            "💪"
        )
        doubleRatio >= 0.55 -> BiliPersona(
            "双工战神",
            "双工 ${annual.doubleDays} 天，占工作日的 ${String.format(Locale.US, "%.0f", doubleRatio * 100)}%。",
            "⚡"
        )
        restRatio >= 0.35 -> BiliPersona(
            "松弛感大师",
            "休息 ${annual.restDays} 天，劳逸结合拿捏得刚刚好。",
            "🌴"
        )
        annual.singleDays >= annual.doubleDays -> BiliPersona(
            "单工稳健派",
            "单工 ${annual.singleDays} 天，稳稳地把每一笔钱赚到手。",
            "🌿"
        )
        else -> BiliPersona(
            "搞钱小能手",
            "年度总收入 HK$ ${moneyText(totalIncome)}，每一分都是实力。",
            "🚀"
        )
    }
}

@Composable
private fun BiliCover(year: Int, annual: AnnualSummary, stats: IncomeStats) {
    val totalIncome = stats.totalIncome
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(totalIncome) {
        reveal.snapTo(0f)
        reveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 1200,
                easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)
            )
        )
    }
    val shownIncome = totalIncome * reveal.value.toDouble()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF2B0E66),
                        Color(0xFF5A2BD8),
                        Color(0xFF104A9E)
                    )
                )
            )
            .padding(22.dp)
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = BiliPink.copy(alpha = 0.22f),
                radius = size.width * 0.45f,
                center = Offset(size.width * 1.0f, size.height * 0.05f)
            )
            drawCircle(
                color = BiliCyan.copy(alpha = 0.14f),
                radius = size.width * 0.38f,
                center = Offset(0f, size.height * 0.95f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.width * 0.32f,
                center = Offset(size.width * 0.82f, size.height * 0.82f)
            )
        }

        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        "YEAR IN REVIEW",
                        color = BiliText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(BiliPink, BiliPurple))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                "$year",
                style = TextStyle(
                    brush = Brush.linearGradient(listOf(Color.White, BiliCyan)),
                    fontSize = 66.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-2.0).sp
                )
            )
            Text(
                "你的收入年度报告",
                color = BiliText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "每一份努力，都值得被看见。",
                color = BiliTextDim,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(20.dp))
            Text(
                "这一年，你一共赚了",
                color = BiliTextDim,
                fontSize = 11.sp
            )
            Text(
                "HK$ ${String.format(Locale.US, "%,.2f", shownIncome)}",
                color = BiliYellow,
                fontSize = 31.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.8).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BiliCoverStat("${annual.workDays}", "工作天", Modifier.weight(1f))
                BiliCoverStat("${annual.restDays}", "休息天", Modifier.weight(1f))
                BiliCoverStat(
                    String.format(Locale.US, "%.0f%%", annual.attendance),
                    "出勤率",
                    Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "向下滑动，解锁你的年度数据 ↓",
                color = BiliTextDim,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun BiliCoverStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.10f))
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Text(
            value,
            color = BiliText,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            color = BiliTextDim,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun BiliPersonaCard(persona: BiliPersona) {
    BiliCard(accent = BiliPink) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "✨ 你的年度关键词",
                    color = BiliPink,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    persona.keyword,
                    color = BiliText,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.5).sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    persona.description,
                    color = BiliTextDim,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(persona.emoji, fontSize = 46.sp)
        }
    }
}

@Composable
private fun BiliChapterHeader(
    number: String,
    title: String,
    subtitle: String,
    accent: Color = BiliPink
) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            number,
            color = accent.copy(alpha = 0.85f),
            fontSize = 34.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-1.2).sp
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                title,
                color = BiliText,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                subtitle,
                color = BiliTextDim,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun BiliCard(
    modifier: Modifier = Modifier,
    accent: Color = BiliPink,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(listOf(BiliCardTop, BiliCardBottom))
            )
            .border(1.dp, accent.copy(alpha = 0.28f), shape)
            .padding(16.dp)
    ) {
        Column(content = content)
    }
}

@Composable
private fun BiliStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    sub: String? = null,
    valueSize: TextUnit = 18.sp
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.20f), BiliCardBottom)
                )
            )
            .border(1.dp, accent.copy(alpha = 0.24f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            label,
            color = BiliTextDim,
            fontSize = 10.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            color = BiliText,
            fontSize = valueSize,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!sub.isNullOrEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                sub,
                color = BiliTextDim,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BiliTimeChapter(
    stats: IncomeStats,
    annual: AnnualSummary,
    totalIncome: Double,
    totalHours: Double
) {
    val avgMonthly = totalIncome / 12.0
    val avgDaily = if (annual.workDays > 0) totalIncome / annual.workDays else 0.0
    val avgHoursPerDay = if (annual.workDays > 0) totalHours / annual.workDays else 0.0
    val hourly = if (totalHours > 0) totalIncome / totalHours else 0.0

    Column {
        BiliChapterHeader(
            number = "01",
            title = "时间账单",
            subtitle = "你的一年，花在了哪里",
            accent = BiliCyan
        )
        Spacer(Modifier.height(10.dp))
        BiliCard(accent = BiliCyan) {
            Text("总工时", color = BiliTextDim, fontSize = 10.sp)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    String.format(Locale.US, "%.1f", totalHours),
                    color = BiliCyan,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-1.0).sp
                )
                Text(
                    " h",
                    color = BiliTextDim,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 5.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BiliStatTile(
                    label = "收入记录",
                    value = "${stats.totalRecords} 笔",
                    accent = BiliPink,
                    modifier = Modifier.weight(1f)
                )
                BiliStatTile(
                    label = "月均收入",
                    value = "HK$ ${moneyText(avgMonthly)}",
                    accent = BiliPurple,
                    valueSize = 16.sp,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BiliStatTile(
                    label = "日均收入",
                    value = "HK$ ${moneyText(avgDaily)}",
                    accent = BiliGreen,
                    valueSize = 16.sp,
                    modifier = Modifier.weight(1f)
                )
                BiliStatTile(
                    label = "日平均工时",
                    value = "${String.format(Locale.US, "%.1f", avgHoursPerDay)} h",
                    accent = BiliBlue,
                    valueSize = 16.sp,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "按总工时计算，你的平均时薪约为 HK$ ${String.format(Locale.US, "%.1f", hourly)}。",
                color = BiliTextDim,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun BiliChartChapter(annual: AnnualSummary) {
    var tab by remember { mutableStateOf(0) }
    val labels: List<String>
    val values: List<Float>
    val accent: Color
    val caption: String
    when (tab) {
        0 -> {
            labels = (1..12).map { "${it}月" }
            values = annual.monthlyIncome
            accent = BiliCyan
            caption = if (annual.bestMonth > 0) {
                "最佳月份：${annual.bestMonth}月 · HK$ ${moneyText(annual.bestMonthIncome)}"
            } else {
                "还没有月度收入记录"
            }
        }
        1 -> {
            labels = listOf("日", "一", "二", "三", "四", "五", "六")
            values = annual.weekdayTotals
            accent = BiliPink
            val best = annual.weekdayTotals.indices.maxByOrNull { annual.weekdayTotals[it] } ?: -1
            val names = listOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")
            caption = if (best >= 0) "你的收入高峰在${names[best]}" else "还没有星期收入数据"
        }
        else -> {
            labels = listOf("Q1", "Q2", "Q3", "Q4")
            values = annual.quarterlyIncome.map { it.toFloat() }
            accent = BiliYellow
            val best = annual.quarterlyIncome.indices.maxByOrNull { annual.quarterlyIncome[it] } ?: -1
            caption = if (best >= 0) "收入最高的季度是 Q${best + 1}" else "还没有季度收入数据"
        }
    }

    Column {
        BiliChapterHeader(
            number = "02",
            title = "月度节奏",
            subtitle = "一年的收入，像一场有高有低的潮汐",
            accent = BiliPink
        )
        Spacer(Modifier.height(10.dp))
        BiliCard(accent = BiliPink) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("月度", "星期", "季度").forEachIndexed { index, label ->
                    val active = tab == index
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (active) {
                                    Brush.linearGradient(listOf(BiliPink, BiliPurple))
                                } else {
                                    Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.06f),
                                            Color.White.copy(alpha = 0.06f)
                                        )
                                    )
                                }
                            )
                            .border(
                                1.dp,
                                if (active) Color.Transparent else Color.White.copy(alpha = 0.14f),
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { tab = index }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            label,
                            color = if (active) Color.White else BiliTextDim,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            BiliBarChart(
                values = values,
                labels = labels,
                accent = accent
            )
            Spacer(Modifier.height(10.dp))
            Text(
                caption,
                color = BiliTextDim,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun BiliBarChart(
    values: List<Float>,
    labels: List<String>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val maxValue = values.maxOrNull()?.takeIf { it > 0f } ?: 1f
    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            values.forEach { value ->
                val fraction = (value / maxValue).coerceIn(0f, 1f)
                val barHeight = maxOf(4f, fraction * 108f)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .width(12.dp)
                            .height(barHeight.dp)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(accent, accent.copy(alpha = 0.35f))
                                )
                            )
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            labels.forEach { label ->
                Text(
                    label,
                    color = BiliTextDim,
                    fontSize = 8.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BiliRestChapter(year: Int, annual: AnnualSummary) {
    var style by remember(year) { mutableStateOf(1) }
    val defaultMonth = if (year == LocalDate.now().year) LocalDate.now().monthValue else 1
    var selectedMonth by remember(year) { mutableStateOf(defaultMonth) }

    Column {
        BiliChapterHeader(
            number = "03",
            title = "休息日图鉴",
            subtitle = "拼命赚钱，也认真充电",
            accent = BiliYellow
        )
        Spacer(Modifier.height(10.dp))
        BiliCard(accent = BiliYellow) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "🌙 每月休息天数",
                    color = BiliText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                BiliRestStyleToggle(style) { style = it }
            }
            Spacer(Modifier.height(12.dp))
            if (style == 0) {
                BiliRestChart(year, annual, selectedMonth) { selectedMonth = it }
            } else {
                BiliRestGrid(year, annual)
            }
        }
    }
}

@Composable
private fun BiliRestStyleToggle(style: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, BiliYellow.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
            .padding(2.dp)
    ) {
        listOf("新版", "旧版").forEachIndexed { index, label ->
            val active = style == index
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (active) {
                            Brush.linearGradient(listOf(BiliYellow, BiliPink))
                        } else {
                            Brush.linearGradient(
                                listOf(Color.Transparent, Color.Transparent)
                            )
                        }
                    )
                    .clickable { onChange(index) }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    label,
                    color = if (active) Color(0xFF151026) else BiliTextDim,
                    fontSize = 10.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun BiliRestGrid(year: Int, annual: AnnualSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in 0 until 3) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0 until 4) {
                    val month = row * 4 + col + 1
                    val rest = annual.monthlyRestDays[month - 1].toInt()
                    val total = YearMonth.of(year, month).lengthOfMonth()
                    val pct = if (total > 0) rest * 100f / total else 0f
                    val single = annual.monthlySingleDays[month - 1]
                    val double = annual.monthlyDoubleDays[month - 1]
                    val shape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, BiliYellow.copy(alpha = 0.12f), shape)
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "${month}月",
                            color = BiliText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "$rest",
                            color = BiliYellow,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            "/${total}天",
                            color = BiliTextDim,
                            fontSize = 8.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.10f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                                    .height(4.dp)
                                    .background(BiliYellow)
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "${pct.toInt()}%",
                            color = BiliYellow.copy(alpha = 0.85f),
                            fontSize = 8.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("单$single", color = BiliGreen, fontSize = 8.sp, fontWeight = FontWeight.Medium)
                            Text("双$double", color = BiliPurple, fontSize = 8.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "全年 单工 ${annual.singleDays} 天 · 双工 ${annual.doubleDays} 天",
            color = BiliTextDim,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun BiliRestChart(
    year: Int,
    annual: AnnualSummary,
    selectedMonth: Int,
    onSelectMonth: (Int) -> Unit
) {
    val monthValues = (1..12).map { annual.monthlyRestDays[it - 1].toInt() }
    val maxRest = maxOf(monthValues.maxOrNull() ?: 0, 1)
    val avgRest = annual.restDays / 12.0
    val restRate = if (annual.totalDays > 0) annual.restDays * 100.0 / annual.totalDays else 0.0
    val selectedRest = monthValues.getOrElse(selectedMonth - 1) { 0 }
    val selectedTotal = YearMonth.of(year, selectedMonth).lengthOfMonth()
    val selectedPct = if (selectedTotal > 0) selectedRest * 100f / selectedTotal else 0f

    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BiliRestSummary(
                label = "全年休息",
                value = "${annual.restDays}",
                unit = "天",
                accent = BiliYellow,
                modifier = Modifier.weight(1f)
            )
            BiliRestSummary(
                label = "休息率",
                value = String.format(Locale.US, "%.0f", restRate),
                unit = "%",
                accent = BiliPink,
                modifier = Modifier.weight(1f)
            )
            BiliRestSummary(
                label = "月均",
                value = String.format(Locale.US, "%.1f", avgRest),
                unit = "天",
                accent = BiliCyan,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            Row(Modifier.fillMaxSize()) {
                monthValues.forEachIndexed { index, rest ->
                    val selected = index + 1 == selectedMonth
                    val fraction = if (rest <= 0) 0f else rest.toFloat() / maxRest
                    val barHeight = maxOf(3f, fraction * 110f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(
                                if (selected) BiliYellow.copy(alpha = 0.07f) else Color.Transparent,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectMonth(index + 1) }
                    ) {
                        Text(
                            if (rest > 0) "$rest" else "0",
                            color = if (selected) BiliYellow else BiliTextDim,
                            fontSize = 8.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 2.dp)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .width(if (selected) 13.dp else 10.dp)
                                .height(barHeight.dp)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(
                                    if (rest <= 0) {
                                        Brush.verticalGradient(
                                            listOf(Color.White.copy(alpha = 0.15f), Color.White.copy(alpha = 0.15f))
                                        )
                                    } else {
                                        Brush.verticalGradient(
                                            listOf(
                                                if (selected) BiliYellow else BiliYellow.copy(alpha = 0.65f),
                                                BiliYellow.copy(alpha = 0.20f)
                                            )
                                        )
                                    }
                                )
                        )
                    }
                }
            }
            Canvas(Modifier.matchParentSize()) {
                val y = size.height - 110.dp.toPx() * (avgRest / maxRest.toFloat()).toFloat().coerceIn(0f, 1f)
                drawLine(
                    color = BiliCyan.copy(alpha = 0.6f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.2.dp.toPx()
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            for (month in 1..12) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectMonth(month) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${month}月",
                        color = if (month == selectedMonth) BiliYellow else BiliTextDim,
                        fontSize = 8.sp,
                        fontWeight = if (month == selectedMonth) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(BiliYellow.copy(alpha = 0.08f))
                .border(1.dp, BiliYellow.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "${selectedMonth}月",
                        color = BiliText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "$selectedRest",
                        color = BiliYellow,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        " 天 / $selectedTotal 天",
                        color = BiliTextDim,
                        fontSize = 9.sp
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    "休息率 ${String.format(Locale.US, "%.0f", selectedPct)}%",
                    color = BiliTextDim,
                    fontSize = 10.sp
                )
            }
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawArc(
                        color = BiliYellow.copy(alpha = 0.18f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = BiliYellow,
                        startAngle = -90f,
                        sweepAngle = 360f * (selectedPct.coerceIn(0f, 100f) / 100f),
                        useCenter = false,
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Text(
                    "${selectedPct.toInt()}%",
                    color = BiliYellow,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "全年 单工 ${annual.singleDays} 天 · 双工 ${annual.doubleDays} 天",
            color = BiliTextDim,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun BiliRestSummary(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.10f))
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Text(label, color = accent.copy(alpha = 0.85f), fontSize = 9.sp)
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                color = accent,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
            Spacer(Modifier.width(2.dp))
            Text(unit, color = BiliTextDim, fontSize = 9.sp)
        }
    }
}

@Composable
private fun BiliSingleDoubleChapter(annual: AnnualSummary) {
    Column {
        BiliChapterHeader(
            number = "04",
            title = "单工 vs 双工",
            subtitle = "多上一班，多赚多少？",
            accent = BiliGreen
        )
        Spacer(Modifier.height(10.dp))
        BiliCard(accent = BiliGreen) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BiliPairBlock(
                    label = "单工",
                    days = annual.singleDays,
                    income = annual.singleIncome,
                    accent = BiliGreen,
                    modifier = Modifier.weight(1f)
                )
                BiliPairBlock(
                    label = "双工",
                    days = annual.doubleDays,
                    income = annual.doubleIncome,
                    accent = BiliPurple,
                    modifier = Modifier.weight(1f)
                )
            }
            if (annual.singleDays > 0 && annual.doubleDays > 0) {
                Spacer(Modifier.height(10.dp))
                val singleAvg = annual.singleIncome / annual.singleDays
                val doubleAvg = annual.doubleIncome / annual.doubleDays
                val diff = doubleAvg - singleAvg
                Text(
                    if (diff >= 0) {
                        "双工日日均比单工高 HK$ ${moneyText(diff)}"
                    } else {
                        "单工日日均比双工高 HK$ ${moneyText(-diff)}"
                    },
                    color = BiliYellow,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                "单工 = 当天只上 1 个班次；双工 = 当天上 2 个或以上班次",
                color = BiliTextDim,
                fontSize = 9.sp
            )
        }
    }
}

@Composable
private fun BiliPairBlock(
    label: String,
    days: Int,
    income: Double,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(accent.copy(alpha = 0.32f), BiliCardBottom)
                )
            )
            .border(1.dp, accent.copy(alpha = 0.28f), shape)
            .padding(12.dp)
    ) {
        Text(label, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(
            "$days 天",
            color = BiliText,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black
        )
        Spacer(Modifier.height(2.dp))
        Text(
            "HK$ ${moneyText(income)}",
            color = BiliTextDim,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BiliHighlightsChapter(annual: AnnualSummary) {
    Column {
        BiliChapterHeader(
            number = "05",
            title = "年度高光",
            subtitle = "那些值得记住的数字",
            accent = BiliYellow
        )
        Spacer(Modifier.height(10.dp))
        BiliCard(accent = BiliYellow) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BiliStatTile(
                    label = "最佳月份",
                    value = if (annual.bestMonth > 0) "${annual.bestMonth}月" else "—",
                    accent = BiliYellow,
                    sub = if (annual.bestMonth > 0) "HK$ ${moneyText(annual.bestMonthIncome)}" else null,
                    modifier = Modifier.weight(1f)
                )
                BiliStatTile(
                    label = "最长连续开工",
                    value = "${annual.maxWorkStreak} 天",
                    accent = BiliGreen,
                    sub = annual.maxWorkStreakRange,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BiliStatTile(
                    label = "最长连续休息",
                    value = "${annual.maxRestStreak} 天",
                    accent = BiliCyan,
                    sub = annual.maxRestStreakRange,
                    modifier = Modifier.weight(1f)
                )
                BiliStatTile(
                    label = "高收入日集中度",
                    value = String.format(Locale.US, "%.1f%%", annual.top20Share),
                    accent = BiliPink,
                    sub = "前 ${annual.top20Days} 天贡献",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BiliIncomeMapChapter(annual: AnnualSummary, totalIncome: Double) {
    Column {
        BiliChapterHeader(
            number = "06",
            title = "收入地图",
            subtitle = "半年、星期与季度的收入分布",
            accent = BiliBlue
        )
        Spacer(Modifier.height(10.dp))
        BiliCard(accent = BiliBlue) {
            Text("上下半年", color = BiliTextDim, fontSize = 10.sp)
            BiliShareRow("上半年", annual.h1Days, annual.h1Income, totalIncome, BiliBlue)
            BiliShareRow("下半年", annual.h2Days, annual.h2Income, totalIncome, BiliYellow)
            Spacer(Modifier.height(8.dp))
            Text("工作日 vs 周末", color = BiliTextDim, fontSize = 10.sp)
            BiliShareRow("平日", annual.weekdayDays, annual.weekdayIncome, totalIncome, BiliGreen)
            BiliShareRow("周末", annual.weekendDays, annual.weekendIncome, totalIncome, BiliPink)
            Spacer(Modifier.height(12.dp))
            Text("季度总结", color = BiliTextDim, fontSize = 10.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (q in 0..3) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(BiliCardBottom)
                            .border(1.dp, BiliBlue.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "Q${q + 1}",
                            color = listOf(BiliCyan, BiliPink, BiliYellow, BiliPurple)[q],
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "HK$ ${moneyText(annual.quarterlyIncome[q])}",
                            color = BiliText,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${annual.quarterlyWorkDays[q]} 天",
                            color = BiliTextDim,
                            fontSize = 8.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BiliShareRow(
    label: String,
    days: Int,
    income: Double,
    total: Double,
    accent: Color
) {
    val pct = if (total > 0) (income / total).coerceIn(0.0, 1.0) else 0.0
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = BiliText, fontSize = 11.sp)
            Spacer(Modifier.width(5.dp))
            Text("$days 天", color = BiliTextDim, fontSize = 9.sp)
            Spacer(Modifier.weight(1f))
            Text(
                "HK$ ${moneyText(income)}",
                color = BiliText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color.White.copy(alpha = 0.08f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(pct.toFloat())
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(accent)
            )
        }
    }
}

@Composable
private fun BiliIndustryChapter(stats: IncomeStats) {
    val industries = stats.industryTotals.toList().sortedByDescending { it.second }.take(4)
    val companies = stats.companyTotals.toList().sortedByDescending { it.second }.take(4)

    Column {
        BiliChapterHeader(
            number = "07",
            title = "行业与公司",
            subtitle = "你的钱，主要从哪里来",
            accent = BiliPurple
        )
        Spacer(Modifier.height(10.dp))
        BiliCard(accent = BiliPurple) {
            BiliRankSection("行业分布", industries, BiliCyan)
            Spacer(Modifier.height(14.dp))
            BiliRankSection("公司收入", companies, BiliPink)
        }
    }
}

@Composable
private fun BiliRankSection(
    title: String,
    entries: List<Pair<String, Double>>,
    accent: Color
) {
    Text(title, color = BiliTextDim, fontSize = 10.sp)
    Spacer(Modifier.height(6.dp))
    if (entries.isEmpty()) {
        Text("暂无数据", color = BiliTextDim, fontSize = 10.sp)
        return
    }
    val max = entries.maxOfOrNull { it.second }?.takeIf { it > 0.0 } ?: 1.0
    entries.forEach { (name, amount) ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                name.ifBlank { "其他" },
                color = BiliText,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "HK$ ${moneyText(amount)}",
                color = BiliText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.08f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((amount / max).toFloat().coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(accent)
            )
        }
    }
}

@Composable
private fun BiliDetailsButton(onShowDetails: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(Brush.linearGradient(listOf(BiliPink, BiliPurple)))
                .pressClickable(onClick = onShowDetails)
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "查看完整年度数据",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "包含每日收入、行业、公司等更详细的数据",
            color = BiliTextDim,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun BiliDetailsView(
    year: Int,
    items: List<IncomeItem>,
    stats: IncomeStats,
    onBack: () -> Unit,
    onClose: () -> Unit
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
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BiliCircleButton(onClick = onBack) {
                Icon(
                    Icons.Filled.ArrowBack,
                    contentDescription = "返回年度报告",
                    tint = BiliText,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                "$year 完整年度数据",
                color = BiliText,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text(
                    "月度",
                    color = BiliText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 10.dp)
                .padding(bottom = 10.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(WarmPage)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp)
                    .padding(top = 12.dp, bottom = 24.dp)
            ) {
                IncomeAnnualSection(items, stats, year)
            }
        }
    }
}

@Composable
private fun BiliForceLightSystemBars() {
    val view = LocalView.current
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = (view.parent as? DialogWindowProvider)?.window
            ?: context.findActivity()?.window
        if (window == null) {
            onDispose {}
        } else {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            val oldStatus = controller.isAppearanceLightStatusBars
            val oldNav = controller.isAppearanceLightNavigationBars
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
            onDispose {
                controller.isAppearanceLightStatusBars = oldStatus
                controller.isAppearanceLightNavigationBars = oldNav
            }
        }
    }
}

private tailrec fun Context.findActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
