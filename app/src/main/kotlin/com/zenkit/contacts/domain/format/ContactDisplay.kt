package com.zenkit.contacts.domain.format

import com.zenkit.contacts.domain.index.Pinyin
import com.zenkit.contacts.domain.model.Contact

/** 联系人展示文案：显示名回退链、头像缩写、副标题。 */
object ContactDisplay {

    const val UNTITLED = "未命名联系人"

    /** 姓名 → 公司 → 首个号码（格式化）→ 邮箱 → 未命名联系人。 */
    fun displayName(contact: Contact): String =
        contact.name?.trim()?.takeIf { it.isNotEmpty() }
            ?: contact.company?.trim()?.takeIf { it.isNotEmpty() }
            ?: contact.phones.firstNotNullOfOrNull { p ->
                PhoneFormatter.format(p.number).takeIf { it.isNotEmpty() }
            }
            ?: contact.emails.firstNotNullOfOrNull { e -> e.address.trim().takeIf { it.isNotEmpty() } }
            ?: UNTITLED

    fun subtitle(company: String?, jobTitle: String?): String? =
        listOfNotNull(
            company?.trim()?.takeIf { it.isNotEmpty() },
            jobTitle?.trim()?.takeIf { it.isNotEmpty() },
        ).joinToString(" · ").takeIf { it.isNotEmpty() }

    /** 头像占位文字：中文取首字，拉丁名取前两个词首字母，其余用 `#`。 */
    fun initials(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "#"
        val first = trimmed.first()
        if (Pinyin.isCjk(first)) return first.toString()
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val letters = words.mapNotNull { word ->
            word.firstOrNull()?.takeIf { it.isLetter() }?.uppercaseChar()
        }
        return if (letters.isEmpty()) "#" else letters.take(2).joinToString("")
    }
}
