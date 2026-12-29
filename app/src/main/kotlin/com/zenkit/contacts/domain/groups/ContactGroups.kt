package com.zenkit.contacts.domain.groups

import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.model.ContactSummary

/** 一个聚合分组：标题 + 成员联系人。 */
data class ContactGroup(
    val key: String,
    val title: String,
    val contacts: List<ContactSummary>,
) {
    val count: Int get() = contacts.size
}

/** 同一显示名 + 同一首选号码（规范化后）的重复联系人。 */
data class DuplicateGroup(
    val displayName: String,
    val phoneKey: String,
    val contacts: List<ContactSummary>,
)

object DuplicateFinder {

    /** 同名同号（忽略空白、区号差异）且成员不少于 2 位的分组。 */
    fun find(contacts: List<ContactSummary>): List<DuplicateGroup> {
        val buckets = LinkedHashMap<String, MutableList<ContactSummary>>()
        contacts.forEach { contact ->
            val name = contact.displayName.filterNot { it.isWhitespace() }.lowercase()
            if (name.isEmpty()) return@forEach
            val phoneKey = contact.phones
                .map { PhoneFormatter.canonicalKey(it) }
                .firstOrNull { it.isNotEmpty() }
                ?: return@forEach
            buckets.getOrPut("$name|$phoneKey") { ArrayList() } += contact
        }
        return buckets.values
            .filter { it.size >= 2 }
            .map { group ->
                DuplicateGroup(
                    displayName = group.first().displayName,
                    phoneKey = PhoneFormatter.canonicalKey(group.first().phones.firstOrNull().orEmpty()),
                    contacts = group,
                )
            }
            .sortedWith(compareBy({ it.displayName.lowercase() }, { it.phoneKey }))
    }
}

/** 智能分组：按公司、城市、名片信息（单位 / 职位）与账号来源自动聚合联系人。 */
object SmartGroups {

    fun byCompany(contacts: List<ContactSummary>): List<ContactGroup> =
        groupByTrimmed(contacts, prefix = "company", nameOf = { it.company })

    fun byCity(contacts: List<ContactSummary>): List<ContactGroup> =
        groupByTrimmed(contacts, prefix = "city", nameOf = { it.city })

    /** 名片夹：填了单位、职位或城市任一信息的联系人。 */
    fun businessCards(contacts: List<ContactSummary>): ContactGroup {
        val members = contacts.filter {
            !it.company.isNullOrBlank() || !it.jobTitle.isNullOrBlank() || !it.city.isNullOrBlank()
        }
        return ContactGroup(key = "business", title = "名片夹", contacts = members)
    }

    /** 账号分组：按 RawContact 的账号 / 本机 / SIM 标签分组，无标签的联系人不入组。 */
    fun byAccount(contacts: List<ContactSummary>): List<ContactGroup> =
        groupByTrimmed(contacts, prefix = "account", nameOf = { it.accountLabel }) { label ->
            when (label) {
                "本机" -> "本机联系人"
                else -> label
            }
        }

    private fun groupByTrimmed(
        contacts: List<ContactSummary>,
        prefix: String,
        nameOf: (ContactSummary) -> String?,
        titleOf: (String) -> String = { it },
    ): List<ContactGroup> {
        val buckets = LinkedHashMap<String, MutableList<ContactSummary>>()
        contacts.forEach { contact ->
            val value = nameOf(contact)?.trim()?.takeIf { it.isNotEmpty() } ?: return@forEach
            buckets.getOrPut(value) { ArrayList() } += contact
        }
        return buckets.entries
            .map { (value, members) -> ContactGroup(key = "$prefix:$value", title = titleOf(value), contacts = members) }
            .sortedWith(compareByDescending<ContactGroup> { it.count }.thenBy { it.title.lowercase() })
    }
}
