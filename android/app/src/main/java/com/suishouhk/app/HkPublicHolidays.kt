package com.suishouhk.app

import java.time.LocalDate

internal data class HkPublicHoliday(
    val date: LocalDate,
    val name: String
)

/**
 * 香港公眾假期（紅日）及假期名稱。
 *
 * 2025–2027 為政府已公布及 1823 iCal 的日期。
 * 2028–2030 政府尚未憲報公布，暫按香港天文台農曆／節氣表及《公眾假期條例》
 * 的星期日補假規則推算；政府日後公布後如有差異需更新。
 * 每組 17 天，已排除每個星期日，並以平日的補假日代替。
 */
internal object HkPublicHolidays {
    private data class HolidaySpec(val month: Int, val day: Int, val name: String)

    private val specsByYear: Map<Int, List<HolidaySpec>> = mapOf(
        2025 to listOf(
            HolidaySpec(1, 1, "一月一日"),
            HolidaySpec(1, 29, "農曆年初一"),
            HolidaySpec(1, 30, "農曆年初二"),
            HolidaySpec(1, 31, "農曆年初三"),
            HolidaySpec(4, 4, "清明節"),
            HolidaySpec(4, 18, "耶穌受難節"),
            HolidaySpec(4, 19, "耶穌受難節翌日"),
            HolidaySpec(4, 21, "復活節星期一"),
            HolidaySpec(5, 1, "勞動節"),
            HolidaySpec(5, 5, "佛誕"),
            HolidaySpec(5, 31, "端午節"),
            HolidaySpec(7, 1, "香港特別行政區成立紀念日"),
            HolidaySpec(10, 1, "國慶日"),
            HolidaySpec(10, 7, "中秋節翌日"),
            HolidaySpec(10, 29, "重陽節"),
            HolidaySpec(12, 25, "聖誕節"),
            HolidaySpec(12, 26, "聖誕節後第一個周日")
        ),
        2026 to listOf(
            HolidaySpec(1, 1, "一月一日"),
            HolidaySpec(2, 17, "農曆年初一"),
            HolidaySpec(2, 18, "農曆年初二"),
            HolidaySpec(2, 19, "農曆年初三"),
            HolidaySpec(4, 3, "耶穌受難節"),
            HolidaySpec(4, 4, "耶穌受難節翌日"),
            HolidaySpec(4, 6, "清明節翌日"),
            HolidaySpec(4, 7, "復活節星期一翌日"),
            HolidaySpec(5, 1, "勞動節"),
            HolidaySpec(5, 25, "佛誕翌日"),
            HolidaySpec(6, 19, "端午節"),
            HolidaySpec(7, 1, "香港特別行政區成立紀念日"),
            HolidaySpec(9, 26, "中秋節翌日"),
            HolidaySpec(10, 1, "國慶日"),
            HolidaySpec(10, 19, "重陽節翌日"),
            HolidaySpec(12, 25, "聖誕節"),
            HolidaySpec(12, 26, "聖誕節後第一個周日")
        ),
        2027 to listOf(
            HolidaySpec(1, 1, "一月一日"),
            HolidaySpec(2, 6, "農曆年初一"),
            HolidaySpec(2, 8, "農曆年初三"),
            HolidaySpec(2, 9, "農曆年初四"),
            HolidaySpec(3, 26, "耶穌受難節"),
            HolidaySpec(3, 27, "耶穌受難節翌日"),
            HolidaySpec(3, 29, "復活節星期一"),
            HolidaySpec(4, 5, "清明節"),
            HolidaySpec(5, 1, "勞動節"),
            HolidaySpec(5, 13, "佛誕"),
            HolidaySpec(6, 9, "端午節"),
            HolidaySpec(7, 1, "香港特別行政區成立紀念日"),
            HolidaySpec(9, 16, "中秋節翌日"),
            HolidaySpec(10, 1, "國慶日"),
            HolidaySpec(10, 8, "重陽節"),
            HolidaySpec(12, 25, "聖誕節"),
            HolidaySpec(12, 27, "聖誕節後第一個周日")
        ),
        2028 to listOf(
            HolidaySpec(1, 1, "一月一日"),
            HolidaySpec(1, 26, "農曆年初一"),
            HolidaySpec(1, 27, "農曆年初二"),
            HolidaySpec(1, 28, "農曆年初三"),
            HolidaySpec(4, 4, "清明節"),
            HolidaySpec(4, 14, "耶穌受難節"),
            HolidaySpec(4, 15, "耶穌受難節翌日"),
            HolidaySpec(4, 17, "復活節星期一"),
            HolidaySpec(5, 1, "勞動節"),
            HolidaySpec(5, 2, "佛誕"),
            HolidaySpec(5, 29, "端午節翌日"),
            HolidaySpec(7, 1, "香港特別行政區成立紀念日"),
            HolidaySpec(10, 2, "國慶日翌日"),
            HolidaySpec(10, 4, "中秋節翌日"),
            HolidaySpec(10, 26, "重陽節"),
            HolidaySpec(12, 25, "聖誕節"),
            HolidaySpec(12, 26, "聖誕節後第一個周日")
        ),
        2029 to listOf(
            HolidaySpec(1, 1, "一月一日"),
            HolidaySpec(2, 13, "農曆年初一"),
            HolidaySpec(2, 14, "農曆年初二"),
            HolidaySpec(2, 15, "農曆年初三"),
            HolidaySpec(3, 30, "耶穌受難節"),
            HolidaySpec(3, 31, "耶穌受難節翌日"),
            HolidaySpec(4, 2, "復活節星期一"),
            HolidaySpec(4, 4, "清明節"),
            HolidaySpec(5, 1, "勞動節"),
            HolidaySpec(5, 21, "佛誕翌日"),
            HolidaySpec(6, 16, "端午節"),
            HolidaySpec(7, 2, "香港特別行政區成立紀念日翌日"),
            HolidaySpec(9, 24, "中秋節後第二日"),
            HolidaySpec(10, 1, "國慶日"),
            HolidaySpec(10, 16, "重陽節"),
            HolidaySpec(12, 25, "聖誕節"),
            HolidaySpec(12, 26, "聖誕節後第一個周日")
        ),
        2030 to listOf(
            HolidaySpec(1, 1, "一月一日"),
            HolidaySpec(2, 4, "農曆年初二"),
            HolidaySpec(2, 5, "農曆年初三"),
            HolidaySpec(2, 6, "農曆年初四"),
            HolidaySpec(4, 5, "清明節"),
            HolidaySpec(4, 19, "耶穌受難節"),
            HolidaySpec(4, 20, "耶穌受難節翌日"),
            HolidaySpec(4, 22, "復活節星期一"),
            HolidaySpec(5, 1, "勞動節"),
            HolidaySpec(5, 9, "佛誕"),
            HolidaySpec(6, 5, "端午節"),
            HolidaySpec(7, 1, "香港特別行政區成立紀念日"),
            HolidaySpec(9, 13, "中秋節翌日"),
            HolidaySpec(10, 1, "國慶日"),
            HolidaySpec(10, 5, "重陽節"),
            HolidaySpec(12, 25, "聖誕節"),
            HolidaySpec(12, 26, "聖誕節後第一個周日")
        )
    )

    private val holidaysByYear: Map<Int, List<HkPublicHoliday>> = specsByYear.mapValues { entry ->
        val year = entry.key
        entry.value
            .map { HkPublicHoliday(LocalDate.of(year, it.month, it.day), it.name) }
            .sortedBy { it.date }
    }

    private val allHolidays: List<HkPublicHoliday> =
        holidaysByYear.values.flatten().sortedBy { it.date }

    private val holidayDates: Set<LocalDate> = allHolidays.map { it.date }.toSet()

    fun isPublicHoliday(date: LocalDate): Boolean = date in holidayDates

    fun holidaysForYear(year: Int): List<HkPublicHoliday> =
        holidaysByYear[year].orEmpty()

    fun nextHoliday(from: LocalDate): HkPublicHoliday? =
        allHolidays.firstOrNull { !it.date.isBefore(from) }
}
