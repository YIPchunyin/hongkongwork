package com.suishouhk.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import java.time.LocalDate

private val HolidayAccent = Color(0xFFDC2626)
private val HolidayAccentSoft = Color(0xFFFFE4E6)
private val HolidayRowDivider = Color(0xFFF1F5F9)

@Composable
internal fun PublicHolidayDetailPage(
    today: LocalDate = LocalDate.now(),
    onDismiss: () -> Unit
) {
    val currentYear = today.year
    val nextHolidayDate = remember(today) {
        HkPublicHolidays.nextHoliday(today)?.date
    }
    val currentHolidays = remember(today) {
        HkPublicHolidays.holidaysForYear(currentYear)
            .filter { !it.date.isBefore(today) }
    }
    val nextYearHolidays = remember(today) {
        HkPublicHolidays.holidaysForYear(currentYear + 1)
            .filter { !it.date.isBefore(today) }
    }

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
                            "香港红日",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = WarmInk
                        )
                        Text(
                            "今年及明年 · 公众假期",
                            fontSize = 10.sp,
                            color = WarmInk3
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp)
                ) {
                    HolidayYearSection(
                        year = currentYear,
                        label = "今年",
                        holidays = currentHolidays,
                        nextHolidayDate = nextHolidayDate,
                        remainingLabel = true,
                        emptyText = "今年红日已过完"
                    )
                    Spacer(Modifier.height(18.dp))
                    HolidayYearSection(
                        year = currentYear + 1,
                        label = "明年",
                        holidays = nextYearHolidays,
                        nextHolidayDate = nextHolidayDate
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "资料来源：香港特区政府 / 香港天文台（2028–2030 为推算）",
                        fontSize = 10.sp,
                        color = WarmInk3,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HolidayYearSection(
    year: Int,
    label: String,
    holidays: List<HkPublicHoliday>,
    nextHolidayDate: LocalDate?,
    remainingLabel: Boolean = false,
    emptyText: String = "暂无假期数据"
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "$year 年",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = WarmInk
        )
        Spacer(Modifier.width(8.dp))
        Text(
            label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = HolidayAccent,
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(HolidayAccentSoft)
                .padding(horizontal = 7.dp, vertical = 3.dp)
        )
        Spacer(Modifier.weight(1f))
        Text(
            if (remainingLabel) "剩余 ${holidays.size} 天" else "${holidays.size} 天",
            fontSize = 11.sp,
            color = WarmInk3
        )
    }

    if (holidays.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            border = BorderStroke(1.dp, WarmLine),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                emptyText,
                fontSize = 12.sp,
                color = WarmInk3,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, WarmLine),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            holidays.forEachIndexed { index, holiday ->
                HolidayRow(
                    holiday = holiday,
                    isNext = holiday.date == nextHolidayDate
                )
                if (index != holidays.lastIndex) {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .height(1.dp)
                            .background(HolidayRowDivider)
                    )
                }
            }
        }
    }
}

@Composable
private fun HolidayRow(
    holiday: HkPublicHoliday,
    isNext: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.width(58.dp)) {
            Text(
                "${holiday.date.monthValue}月${holiday.date.dayOfMonth}日",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = HolidayAccent,
                maxLines = 1
            )
            Spacer(Modifier.height(1.dp))
            Text(
                weekdayLabel(holiday.date),
                fontSize = 10.sp,
                color = WarmInk3,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            holiday.name,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = WarmInk,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (isNext) {
            Spacer(Modifier.width(8.dp))
            Text(
                "下一个",
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = HolidayAccent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(HolidayAccentSoft)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }
    }
}

private fun weekdayLabel(date: LocalDate): String = when (date.dayOfWeek.value) {
    1 -> "周一"
    2 -> "周二"
    3 -> "周三"
    4 -> "周四"
    5 -> "周五"
    6 -> "周六"
    else -> "周日"
}
