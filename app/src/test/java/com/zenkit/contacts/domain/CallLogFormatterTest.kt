package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.calls.CallLogFormatter
import com.zenkit.contacts.domain.model.CallDirection
import com.zenkit.contacts.domain.model.CallLogEntry
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CallLogFormatterTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant().toEpochMilli()

    private val now = millis(2026, 12, 28, 21, 0)

    @Test
    fun timeTodayShowsHourMinute() {
        assertEquals("20:39", CallLogFormatter.formatTime(millis(2026, 12, 28, 20, 39), now, zone))
    }

    @Test
    fun timeYesterdayShowsYesterday() {
        assertEquals("昨天", CallLogFormatter.formatTime(millis(2026, 12, 27, 9, 5), now, zone))
    }

    @Test
    fun timeSameYearShowsMonthDay() {
        assertEquals("12/26", CallLogFormatter.formatTime(millis(2026, 12, 26, 8, 0), now, zone))
        assertEquals("1/3", CallLogFormatter.formatTime(millis(2026, 1, 3, 8, 0), now, zone))
    }

    @Test
    fun timeOtherYearShowsFullDate() {
        assertEquals("2025/12/31", CallLogFormatter.formatTime(millis(2025, 12, 31, 23, 59), now, zone))
    }

    @Test
    fun displayNamePrefersCachedName() {
        val named = CallLogEntry(id = 1, number = "13800138000", cachedName = "张三")
        assertEquals("张三", CallLogFormatter.displayName(named))
        val blank = CallLogEntry(id = 2, number = "13800138000", cachedName = "  ")
        assertEquals("138 0013 8000", CallLogFormatter.displayName(blank))
    }

    @Test
    fun formatNumberHandlesBlank() {
        assertEquals("未知号码", CallLogFormatter.formatNumber("   "))
        assertEquals("138 0013 8000", CallLogFormatter.formatNumber("13800138000"))
    }

    @Test
    fun durationFormats() {
        assertNull(CallLogFormatter.duration(0))
        assertEquals("45秒", CallLogFormatter.duration(45))
        assertEquals("2分5秒", CallLogFormatter.duration(125))
        assertEquals("1时0分0秒", CallLogFormatter.duration(3600))
    }

    @Test
    fun matchesByNameOrDigits() {
        val entry = CallLogEntry(id = 3, number = "13800138000", cachedName = "张三", direction = CallDirection.MISSED)
        assertTrue(CallLogFormatter.matches(entry, ""))
        assertTrue(CallLogFormatter.matches(entry, "张"))
        assertTrue(CallLogFormatter.matches(entry, "1380"))
        assertFalse(CallLogFormatter.matches(entry, "李四"))
        assertFalse(CallLogFormatter.matches(entry, "99"))
    }
}
