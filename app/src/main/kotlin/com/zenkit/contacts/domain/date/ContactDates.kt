package com.zenkit.contacts.domain.date

import com.zenkit.contacts.domain.model.ContactDate
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** 生日/纪念日的解析、格式化、周岁与倒数计算。 */
object ContactDates {

    private val ISO_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val NO_YEAR_REGEX = Regex("^--(\\d{2})-(\\d{2})$")

    fun isLeapYear(year: Int): Boolean = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isLeapYear(year)) 29 else 28
        else -> 0
    }

    fun isValid(date: ContactDate): Boolean {
        val year = date.year
        if (year != null && year !in 1900..2100) return false
        if (date.month !in 1..12) return false
        return date.day in 1..daysInMonth(year ?: 2000, date.month)
    }

    /** 解析 `yyyy-MM-dd` 或 `--MM-DD`；非法日期返回 null。 */
    fun parse(raw: String?): ContactDate? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        if (ISO_REGEX.matches(text)) {
            val date = ContactDate(
                year = text.substring(0, 4).toInt(),
                month = text.substring(5, 7).toInt(),
                day = text.substring(8, 10).toInt(),
            )
            return date.takeIf { isValid(it) }
        }
        val match = NO_YEAR_REGEX.matchEntire(text) ?: return null
        val month = match.groupValues[1].toInt()
        val day = match.groupValues[2].toInt()
        return ContactDate(null, month, day).takeIf { isValid(it) }
    }

    fun toIso(date: ContactDate): String {
        val month = date.month.toString().padStart(2, '0')
        val day = date.day.toString().padStart(2, '0')
        return if (date.year != null) "${date.year.toString().padStart(4, '0')}-$month-$day" else "--$month-$day"
    }

    fun format(date: ContactDate): String =
        if (date.year != null) "${date.year}年${date.month}月${date.day}日" else "${date.month}月${date.day}日"

    /** 周岁；无年份或日期在未来时返回 null。 */
    fun age(date: ContactDate, today: LocalDate): Int? {
        val year = date.year ?: return null
        if (today.year < year) return null
        var value = today.year - year
        if (today.monthValue < date.month || (today.monthValue == date.month && today.dayOfMonth < date.day)) {
            value -= 1
        }
        return value.coerceAtLeast(0).takeIf { today >= LocalDate.of(year, date.month, minOf(date.day, daysInMonth(year, date.month))) }
    }

    /** 下一次周年日期（当天算今天；2 月 29 日在平年落到 2 月 28 日）。 */
    fun nextOccurrence(date: ContactDate, today: LocalDate): LocalDate {
        val thisYear = occurrenceIn(date, today.year)
        return if (thisYear.isBefore(today)) occurrenceIn(date, today.year + 1) else thisYear
    }

    fun daysUntil(date: ContactDate, today: LocalDate): Long =
        ChronoUnit.DAYS.between(today, nextOccurrence(date, today))

    fun relativeLabel(date: ContactDate, today: LocalDate): String = when (val days = daysUntil(date, today)) {
        0L -> "今天"
        1L -> "明天"
        else -> "还有 $days 天"
    }

    fun birthdaySummary(date: ContactDate, today: LocalDate): String {
        val parts = ArrayList<String>()
        parts += format(date)
        age(date, today)?.let { parts += "${it} 岁" }
        parts += relativeLabel(date, today)
        return parts.joinToString(" · ")
    }

    fun anniversarySummary(date: ContactDate, today: LocalDate): String {
        val parts = ArrayList<String>()
        parts += format(date)
        val year = date.year
        if (year != null && today.year >= year) {
            val ordinal = today.year - year
            if (ordinal > 0) parts += "第 ${ordinal + 1} 年"
        }
        parts += relativeLabel(date, today)
        return parts.joinToString(" · ")
    }

    private fun occurrenceIn(date: ContactDate, year: Int): LocalDate {
        val day = minOf(date.day, daysInMonth(year, date.month))
        return LocalDate.of(year, date.month, day)
    }

    /** Material3 DatePicker 使用 UTC 零点毫秒；无年份时按 2000 年（闰年，兼容 2 月 29 日）预填。 */
    fun toPickerMillis(date: ContactDate): Long =
        LocalDate.of(date.year ?: 2000, date.month, date.day)
            .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun fromPickerMillis(millis: Long): ContactDate {
        val d = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
        return ContactDate(d.year, d.monthValue, d.dayOfMonth)
    }
}
