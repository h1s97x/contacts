package com.zenkit.contacts.domain.calls

import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.model.CallDirection
import com.zenkit.contacts.domain.model.CallLogEntry
import java.time.Instant
import java.time.ZoneId

/** 通话记录展示文案（纯函数，固定时区便于单测）。 */
object CallLogFormatter {

    fun displayName(entry: CallLogEntry): String =
        entry.cachedName?.trim()?.takeIf { it.isNotEmpty() } ?: formatNumber(entry.number)

    fun formatNumber(number: String): String {
        val formatted = PhoneFormatter.format(number)
        return formatted.ifBlank { number.trim().ifBlank { "未知号码" } }
    }

    /** 当天 HH:mm，昨天「昨天」，同年 M/d，跨年 yyyy/M/d。 */
    fun formatTime(
        timestampMillis: Long,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        val time = Instant.ofEpochMilli(timestampMillis).atZone(zone)
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val date = time.toLocalDate()
        val today = now.toLocalDate()
        return when {
            date == today -> "%02d:%02d".format(time.hour, time.minute)
            date == today.minusDays(1) -> "昨天"
            date.year == today.year -> "${time.monthValue}/${time.dayOfMonth}"
            else -> "${time.year}/${time.monthValue}/${time.dayOfMonth}"
        }
    }

    fun directionLabel(direction: CallDirection): String = when (direction) {
        CallDirection.INCOMING -> "呼入"
        CallDirection.OUTGOING -> "呼出"
        CallDirection.MISSED -> "未接"
        CallDirection.REJECTED -> "已拒接"
        CallDirection.UNKNOWN -> "通话"
    }

    /** 通话时长文案；未接通或时长为 0 返回 null。 */
    fun duration(seconds: Long): String? {
        if (seconds <= 0) return null
        val minutes = seconds / 60
        val rest = seconds % 60
        val hours = minutes / 60
        val mins = minutes % 60
        return when {
            hours > 0 -> "${hours}时${mins}分${rest}秒"
            minutes > 0 -> "${minutes}分${rest}秒"
            else -> "${rest}秒"
        }
    }

    fun matches(entry: CallLogEntry, query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        val name = entry.cachedName?.trim().orEmpty()
        if (name.contains(q, ignoreCase = true)) return true
        val digits = q.filter { it.isDigit() }
        if (digits.isEmpty()) return false
        return PhoneFormatter.digits(entry.number).contains(digits)
    }
}
