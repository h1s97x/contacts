package com.zenkit.contacts.domain.index

import com.zenkit.contacts.domain.model.ContactSummary
import java.text.Collator
import java.util.Locale

data class ContactSection(val key: String, val contacts: List<ContactSummary>)

/** 通讯录 A–Z 分组：分组键取显示名首字母，组内按中文拼音排序。 */
object ContactIndex {

    const val OTHER = "#"
    private val LETTERS = ('A'..'Z').map { it.toString() }

    fun sectionKey(name: String): String {
        val first = name.trim().firstOrNull() ?: return OTHER
        val initial = Pinyin.initialOf(first)
        return if (initial == '#') OTHER else initial.toString()
    }

    fun <T> sortByName(items: List<T>, name: (T) -> String): List<T> {
        val collator = Collator.getInstance(Locale.CHINA)
        return items.sortedWith { a, b ->
            val cmp = collator.compare(name(a), name(b))
            if (cmp != 0) cmp else name(a).compareTo(name(b))
        }
    }

    fun buildSections(contacts: List<ContactSummary>): List<ContactSection> {
        val grouped = contacts.groupBy { sectionKey(it.displayName) }
        val keys = buildList {
            LETTERS.forEach { if (grouped.containsKey(it)) add(it) }
            if (grouped.containsKey(OTHER)) add(OTHER)
        }
        return keys.map { key ->
            ContactSection(key, sortByName(grouped.getValue(key)) { it.displayName })
        }
    }

    /** 排序权重：A=0 … Z=25，#=26。 */
    fun order(key: String): Int =
        if (key == OTHER) 26 else (key.firstOrNull()?.let { it - 'A' } ?: 26).coerceIn(0, 26)
}
