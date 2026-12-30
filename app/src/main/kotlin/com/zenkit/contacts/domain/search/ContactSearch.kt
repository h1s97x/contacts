package com.zenkit.contacts.domain.search

import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.index.Pinyin
import com.zenkit.contacts.domain.model.ContactSummary

/**
 * 联系人搜索：空格分词后每个关键字都需命中
 * （姓名 / 昵称 / 公司 / 职位 / 地址 / 备注 / 邮箱 / 网站 / 关系 / IM 子串，拼音，号码片段）。
 * 拼音支持首字母（"zs"）、全拼（"zhangsan"）与二者混输（"zhangs"），并识别常见多音字；
 * 姓名、公司与职位均可按拼音匹配。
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
        val company = contact.company.orEmpty()
        val jobTitle = contact.jobTitle.orEmpty()
        if (name.lowercase().contains(token)) return true
        if (company.isNotEmpty() && company.lowercase().contains(token)) return true
        if (jobTitle.isNotEmpty() && jobTitle.lowercase().contains(token)) return true

        if (token.all { it in 'a'..'z' }) {
            if (Pinyin.matchesLetters(name, token)) return true
            if (company.isNotEmpty() && Pinyin.matchesLetters(company, token)) return true
            if (jobTitle.isNotEmpty() && Pinyin.matchesLetters(jobTitle, token)) return true
        }

        if (token.all { it.isDigit() || it in "+-() " }) {
            val digits = token.filter { it.isDigit() }
            if (digits.isNotEmpty()) {
                val key = canonicalDigits(digits)
                if (key.isNotEmpty() && contact.phones.any { PhoneFormatter.canonicalKey(it).contains(key) }) return true
            }
        }

        if (contact.addresses.any { it.lowercase().contains(token) }) return true
        if (contact.city?.lowercase()?.contains(token) == true) return true
        if (contact.note?.lowercase()?.contains(token) == true) return true
        if (contact.emails.any { it.lowercase().contains(token) }) return true
        if (contact.nickname?.lowercase()?.contains(token) == true) return true
        if (contact.websites.any { it.lowercase().contains(token) }) return true
        if (contact.relations.any { it.lowercase().contains(token) }) return true
        if (contact.ims.any { it.lowercase().contains(token) }) return true
        return false
    }

    private fun canonicalDigits(digits: String): String = when {
        digits.startsWith("0086") && digits.length > 11 -> digits.drop(4)
        digits.startsWith("86") && digits.length in 12..13 -> digits.drop(2)
        else -> digits
    }
}
