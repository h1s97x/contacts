package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.date.ContactDates
import com.zenkit.contacts.domain.model.ContactDate
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContactDatesTest {

    @Test
    fun leapYearAndDaysInMonth() {
        assertFalse(ContactDates.isLeapYear(1900))
        assertTrue(ContactDates.isLeapYear(2000))
        assertTrue(ContactDates.isLeapYear(2024))
        assertFalse(ContactDates.isLeapYear(2025))
        assertEquals(29, ContactDates.daysInMonth(2024, 2))
        assertEquals(28, ContactDates.daysInMonth(2025, 2))
        assertEquals(30, ContactDates.daysInMonth(2025, 4))
        assertEquals(31, ContactDates.daysInMonth(2025, 12))
        assertEquals(0, ContactDates.daysInMonth(2025, 13))
    }

    @Test
    fun parseValidFormats() {
        assertEquals(ContactDate(1990, 5, 20), ContactDates.parse("1990-05-20"))
        assertEquals(ContactDate(1990, 5, 20), ContactDates.parse(" 1990-05-20 "))
        assertEquals(ContactDate(null, 5, 20), ContactDates.parse("--05-20"))
        assertEquals(ContactDate(null, 2, 29), ContactDates.parse("--02-29"))
        assertEquals(ContactDate(2024, 2, 29), ContactDates.parse("2024-02-29"))
    }

    @Test
    fun parseRejectsInvalidInput() {
        assertNull(ContactDates.parse(null))
        assertNull(ContactDates.parse(""))
        assertNull(ContactDates.parse("1990-5-20"))
        assertNull(ContactDates.parse("1990-02-30"))
        assertNull(ContactDates.parse("2023-02-29"))
        assertNull(ContactDates.parse("1990-13-01"))
        assertNull(ContactDates.parse("1990-00-10"))
        assertNull(ContactDates.parse("1899-12-31"))
        assertNull(ContactDates.parse("2101-01-01"))
        assertNull(ContactDates.parse("--02-30"))
        assertNull(ContactDates.parse("not-a-date"))
    }

    @Test
    fun toIsoAndFormat() {
        assertEquals("1990-05-20", ContactDates.toIso(ContactDate(1990, 5, 20)))
        assertEquals("--05-03", ContactDates.toIso(ContactDate(null, 5, 3)))
        assertEquals("1990年5月20日", ContactDates.format(ContactDate(1990, 5, 20)))
        assertEquals("5月20日", ContactDates.format(ContactDate(null, 5, 20)))
    }

    @Test
    fun isValidChecksBounds() {
        assertTrue(ContactDates.isValid(ContactDate(1900, 1, 1)))
        assertTrue(ContactDates.isValid(ContactDate(2100, 12, 31)))
        assertFalse(ContactDates.isValid(ContactDate(1899, 1, 1)))
        assertTrue(ContactDates.isValid(ContactDate(null, 2, 29)))
        assertFalse(ContactDates.isValid(ContactDate(2023, 2, 29)))
        assertFalse(ContactDates.isValid(ContactDate(null, 4, 31)))
    }

    @Test
    fun ageCountsCompletedYears() {
        val date = ContactDate(1990, 5, 20)
        assertEquals(34, ContactDates.age(date, LocalDate.of(2025, 5, 19)))
        assertEquals(35, ContactDates.age(date, LocalDate.of(2025, 5, 20)))
        assertEquals(35, ContactDates.age(date, LocalDate.of(2025, 12, 31)))
        assertEquals(0, ContactDates.age(date, LocalDate.of(1990, 5, 20)))
        assertNull(ContactDates.age(ContactDate(null, 5, 20), LocalDate.of(2025, 5, 20)))
        assertNull(ContactDates.age(date, LocalDate.of(1989, 12, 31)))
    }

    @Test
    fun nextOccurrenceHandlesTodayAndLeapDay() {
        assertEquals(
            LocalDate.of(2025, 2, 28),
            ContactDates.nextOccurrence(ContactDate(1990, 2, 29), LocalDate.of(2025, 1, 1)),
        )
        assertEquals(
            LocalDate.of(2025, 2, 28),
            ContactDates.nextOccurrence(ContactDate(1990, 2, 29), LocalDate.of(2024, 3, 1)),
        )
        assertEquals(
            LocalDate.of(2024, 2, 29),
            ContactDates.nextOccurrence(ContactDate(1990, 2, 29), LocalDate.of(2024, 2, 1)),
        )
        assertEquals(
            LocalDate.of(2025, 5, 20),
            ContactDates.nextOccurrence(ContactDate(1990, 5, 20), LocalDate.of(2025, 5, 20)),
        )
        assertEquals(
            LocalDate.of(2026, 5, 20),
            ContactDates.nextOccurrence(ContactDate(1990, 5, 20), LocalDate.of(2025, 5, 21)),
        )
    }

    @Test
    fun daysUntilAndRelativeLabel() {
        val today = LocalDate.of(2024, 12, 30)
        val newYear = ContactDate(null, 1, 1)
        assertEquals(2L, ContactDates.daysUntil(newYear, today))
        assertEquals("还有 2 天", ContactDates.relativeLabel(newYear, today))
        assertEquals("今天", ContactDates.relativeLabel(newYear, LocalDate.of(2025, 1, 1)))
        assertEquals("明天", ContactDates.relativeLabel(newYear, LocalDate.of(2024, 12, 31)))
    }

    @Test
    fun birthdaySummary() {
        assertEquals(
            "1990年5月20日 · 35 岁 · 今天",
            ContactDates.birthdaySummary(ContactDate(1990, 5, 20), LocalDate.of(2025, 5, 20)),
        )
        assertEquals(
            "1990年5月20日 · 34 岁 · 明天",
            ContactDates.birthdaySummary(ContactDate(1990, 5, 20), LocalDate.of(2025, 5, 19)),
        )
        assertEquals(
            "5月20日 · 还有 3 天",
            ContactDates.birthdaySummary(ContactDate(null, 5, 20), LocalDate.of(2025, 5, 17)),
        )
    }

    @Test
    fun anniversarySummary() {
        assertEquals(
            "2020年10月1日 · 第 6 年 · 还有 3 天",
            ContactDates.anniversarySummary(ContactDate(2020, 10, 1), LocalDate.of(2025, 9, 28)),
        )
        assertEquals(
            "2020年10月1日 · 第 6 年 · 今天",
            ContactDates.anniversarySummary(ContactDate(2020, 10, 1), LocalDate.of(2025, 10, 1)),
        )
        // 当年纪念日不显示「第 1 年」
        assertEquals(
            "2025年10月1日 · 还有 3 天",
            ContactDates.anniversarySummary(ContactDate(2025, 10, 1), LocalDate.of(2025, 9, 28)),
        )
        assertEquals(
            "10月1日 · 还有 3 天",
            ContactDates.anniversarySummary(ContactDate(null, 10, 1), LocalDate.of(2025, 9, 28)),
        )
    }

    @Test
    fun pickerMillisRoundTrip() {
        val date = ContactDate(1990, 5, 20)
        val millis = ContactDates.toPickerMillis(date)
        assertEquals(LocalDate.of(1990, 5, 20).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), millis)
        assertEquals(date, ContactDates.fromPickerMillis(millis))

        val noYear = ContactDate(null, 5, 20)
        assertEquals(ContactDate(2000, 5, 20), ContactDates.fromPickerMillis(ContactDates.toPickerMillis(noYear)))
    }
}
