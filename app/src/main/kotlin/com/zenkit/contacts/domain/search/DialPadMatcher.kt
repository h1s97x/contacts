package com.zenkit.contacts.domain.search

import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.index.Pinyin
import com.zenkit.contacts.domain.model.ContactSummary

/**
 * 拨号盘实时联想：
 * - 纯数字 / 前导 `+` 输入按号码片段匹配（去掉区号后包含）；
 * - 纯数字输入同时按姓名拼音首字母 T9（2=ABC … 9=WXYZ）前缀匹配；
 * - 按「号码完全一致 → 号码前缀 → 号码包含 → 拼音首字母前缀」排序，同分保持原顺序。
 */
object DialPadMatcher {

    const val MAX_RESULTS = 4

    private val T9_KEYS: Map<Char, Char> = mapOf(
        'A' to '2', 'B' to '2', 'C' to '2',
        'D' to '3', 'E' to '3', 'F' to '3',
        'G' to '4', 'H' to '4', 'I' to '4',
        'J' to '5', 'K' to '5', 'L' to '5',
        'M' to '6', 'N' to '6', 'O' to '6',
        'P' to '7', 'Q' to '7', 'R' to '7', 'S' to '7',
        'T' to '8', 'U' to '8', 'V' to '8',
        'W' to '9', 'X' to '9', 'Y' to '9', 'Z' to '9',
    )

    private data class Scored(val contact: ContactSummary, val score: Int, val order: Int)

    /** 文本的拼音首字母转九宫格数字串（如「张三」→ "97"）。 */
    fun t9Code(text: String): String = buildString {
        for (ch in Pinyin.initials(text)) {
            T9_KEYS[ch]?.let { append(it) }
        }
    }

    fun match(contacts: List<ContactSummary>, rawInput: String, limit: Int = MAX_RESULTS): List<ContactSummary> {
        val input = rawInput.trim()
        if (input.isEmpty() || limit <= 0) return emptyList()
        val digits = input.filter { it.isDigit() }
        if (digits.isEmpty()) return emptyList()
        val phoneQueryAllowed = input.all { it.isDigit() || it == '+' }
        val phoneDigits = canonicalDigits(digits)
        val t9Allowed = input.all { it.isDigit() }
        val scored = ArrayList<Scored>()
        contacts.forEachIndexed { index, contact ->
            val score = scoreOf(contact, phoneDigits, phoneQueryAllowed, t9Allowed)
            if (score >= 0) scored += Scored(contact, score, index)
        }
        return scored.sortedWith(compareBy({ it.score }, { it.order })).take(limit).map { it.contact }
    }

    private fun scoreOf(
        contact: ContactSummary,
        digits: String,
        phoneQueryAllowed: Boolean,
        t9Allowed: Boolean,
    ): Int {
        if (phoneQueryAllowed && digits.isNotEmpty()) {
            val keys = contact.phones.map { PhoneFormatter.canonicalKey(it) }.filter { it.isNotEmpty() }
            if (keys.any { it == digits }) return 0
            if (keys.any { it.startsWith(digits) }) return 1
            if (keys.any { it.contains(digits) }) return 2
        }
        if (t9Allowed) {
            val t9 = t9Code(contact.displayName)
            if (t9.isNotEmpty() && t9.startsWith(digits)) return 3
        }
        return -1
    }

    private fun canonicalDigits(digits: String): String = when {
        digits.startsWith("0086") && digits.length > 11 -> digits.drop(4)
        digits.startsWith("86") && digits.length in 12..13 -> digits.drop(2)
        else -> digits
    }
}
