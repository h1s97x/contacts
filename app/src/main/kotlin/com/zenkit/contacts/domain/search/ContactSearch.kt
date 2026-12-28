package com.zenkit.contacts.domain.search

import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.index.Pinyin
import com.zenkit.contacts.domain.model.ContactSummary

/**
 * 联系人搜索：空格分词后每个关键字都需命中（姓名子串 / 拼音首字母前缀 / 号码片段 / 邮箱子串）。
 * 不支持全拼（如 "zhangsan"），仅支持首字母（"zs"）。
 */
object ContactSearch {

    fun filter(
        contacts: List<ContactSummary>,
        query: String,
        starredOnly: Boolean = false,
    ): List<ContactSummary> {
        val tokens = tokenize(query)
        return contacts.filter { c ->
            (!starredOnly || c.starred) && (tokens.isEmpty() || tokens.all { matches(c, it) })
        }
    }

    fun tokenize(query: String): List<String> =
        query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }

    fun matches(contact: ContactSummary, rawToken: String): Boolean {
        val token = rawToken.trim().lowercase()
        if (token.isEmpty()) return true
        val name = contact.displayName
        if (name.lowercase().contains(token)) return true

        if (token.all { it in 'a'..'z' }) {
            val upper = token.uppercase()
            if (Pinyin.initials(name).startsWith(upper)) return true
            if (name.trim().split(Regex("\\s+")).any { Pinyin.initials(it).startsWith(upper) }) return true
        }

        if (token.all { it.isDigit() || it in "+-() " }) {
            val digits = token.filter { it.isDigit() }
            if (digits.isNotEmpty()) {
                val key = canonicalDigits(digits)
                if (key.isNotEmpty() && contact.phones.any { PhoneFormatter.canonicalKey(it).contains(key) }) return true
            }
        }

        if (contact.emails.any { it.lowercase().contains(token) }) return true
        return false
    }

    private fun canonicalDigits(digits: String): String = when {
        digits.startsWith("0086") && digits.length > 11 -> digits.drop(4)
        digits.startsWith("86") && digits.length in 12..13 -> digits.drop(2)
        else -> digits
    }
}
