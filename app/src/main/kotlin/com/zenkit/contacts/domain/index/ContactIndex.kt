package com.zenkit.contacts.domain.index

import com.zenkit.contacts.domain.model.ContactSummary
import java.text.Collator
import java.util.Locale

data class ContactSection(val key: String, val contacts: List<ContactSummary>)

/** 通讯录 A–Z 分组：分组键取显示名首字母，组内按中文拼音排序。 */
object ContactIndex {

    const val OTHER = "#"

    /** 收藏置顶分组：开启置顶后，收藏联系人在此分组内单独展示。 */
    const val PINNED = "收藏"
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

    fun buildSections(contacts: List<ContactSummary>, pinStarred: Boolean = false): List<ContactSection> {
        val pinned = if (pinStarred) sortByName(contacts.filter { it.starred }) { it.displayName } else emptyList()
        val rest = if (pinStarred) contacts.filterNot { it.starred } else contacts
        val grouped = rest.groupBy { sectionKey(it.displayName) }
        val keys = buildList {
            LETTERS.forEach { if (grouped.containsKey(it)) add(it) }
            if (grouped.containsKey(OTHER)) add(OTHER)
        }
        return buildList {
            if (pinned.isNotEmpty()) add(ContactSection(PINNED, pinned))
            keys.forEach { key ->
                add(ContactSection(key, sortByName(grouped.getValue(key)) { it.displayName }))
            }
        }
    }

    /** 排序权重：收藏置顶=-1，A=0 … Z=25，#=26。 */
    fun order(key: String): Int = when {
        key == PINNED -> -1
        key == OTHER -> 26
        else -> (key.firstOrNull()?.let { it - 'A' } ?: 26).coerceIn(0, 26)
    }

    /** 按顺序截取前 [limit] 位联系人用于增量渲染；分组超出上限时截断该组，后续分组不再包含。 */
    fun window(sections: List<ContactSection>, limit: Int): List<ContactSection> {
        if (limit <= 0) return emptyList()
        var remaining = limit
        val result = ArrayList<ContactSection>(sections.size)
        for (section in sections) {
            if (remaining <= 0) break
            if (section.contacts.size <= remaining) {
                result.add(section)
                remaining -= section.contacts.size
            } else {
                result.add(section.copy(contacts = section.contacts.take(remaining)))
                remaining = 0
            }
        }
        return result
    }
}
