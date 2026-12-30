package com.zenkit.contacts.domain.groups

import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactSummary

/** 一个聚合分组：标题 + 成员联系人。 */
data class ContactGroup(
    val key: String,
    val title: String,
    val contacts: List<ContactSummary>,
) {
    val count: Int get() = contacts.size
}

/** 重复联系人的一个分组；[reason] 为识别依据（号码相同 / 邮箱相同 / 同名同公司）。 */
data class DuplicateGroup(
    val displayName: String,
    val phoneKey: String,
    val contacts: List<ContactSummary>,
    val reason: String = "同名同号",
)

object DuplicateFinder {

    /**
     * 重复联系人检测：号码相同、邮箱相同或同名同公司（非空）任一命中即视为重复，
     * 并按传递关系合并为同一组（如 A 与 B 同号、B 与 C 同邮箱则三人成一组）。
     */
    fun find(contacts: List<ContactSummary>): List<DuplicateGroup> {
        if (contacts.size < 2) return emptyList()
        val parent = IntArray(contacts.size) { it }
        fun rootOf(index: Int): Int {
            var root = index
            while (parent[root] != root) root = parent[root]
            var current = index
            while (parent[current] != current) {
                val next = parent[current]
                parent[current] = root
                current = next
            }
            return root
        }

        fun union(a: Int, b: Int) {
            val rootA = rootOf(a)
            val rootB = rootOf(b)
            if (rootA != rootB) parent[rootB] = rootA
        }

        val ownerByToken = HashMap<String, Int>()
        contacts.forEachIndexed { index, contact ->
            for (token in identityTokens(contact)) {
                val owner = ownerByToken[token]
                if (owner == null) ownerByToken[token] = index else union(owner, index)
            }
        }

        val buckets = LinkedHashMap<Int, MutableList<Int>>()
        contacts.indices.forEach { index ->
            buckets.getOrPut(rootOf(index)) { ArrayList() } += index
        }
        return buckets.values
            .filter { it.size >= 2 }
            .map { indices ->
                val group = indices.map { contacts[it] }
                val samplePhone = group.asSequence()
                    .flatMap { it.phones.asSequence() }
                    .firstOrNull { PhoneFormatter.canonicalKey(it).isNotEmpty() }
                    .orEmpty()
                DuplicateGroup(
                    displayName = group.first().displayName,
                    phoneKey = PhoneFormatter.canonicalKey(samplePhone),
                    contacts = group,
                    reason = resolveReason(group),
                )
            }
            .sortedWith(compareBy({ it.displayName.lowercase() }, { it.phoneKey }))
    }

    /** 从导入名片中筛出无法与已有联系人（及前序导入名片）判重的新名片，返回「保留列表 to 跳过数」。 */
    fun partitionNewDrafts(
        drafts: List<ContactDraft>,
        existing: List<ContactSummary>,
    ): Pair<List<ContactDraft>, Int> {
        val seen = HashSet<String>()
        existing.forEach { seen += identityTokens(it) }
        val kept = ArrayList<ContactDraft>()
        var skipped = 0
        drafts.forEach { draft ->
            val tokens = identityTokens(draft)
            if (tokens.any { it in seen }) {
                skipped += 1
            } else {
                kept += draft
                seen += tokens
            }
        }
        return kept to skipped
    }

    /** 联系人的判重标识集合：规范化号码、规范化邮箱、非空的「姓名 + 公司」组合。 */
    fun identityTokens(contact: ContactSummary): Set<String> =
        identityTokens(contact.displayName, contact.company, contact.phones, contact.emails)

    fun identityTokens(draft: ContactDraft): Set<String> =
        identityTokens(
            name = draft.name,
            company = draft.company,
            phones = draft.phones.map { it.number },
            emails = draft.emails.map { it.address },
        )

    private fun identityTokens(
        name: String,
        company: String?,
        phones: List<String>,
        emails: List<String>,
    ): Set<String> {
        val tokens = HashSet<String>()
        phones.forEach { raw ->
            val key = PhoneFormatter.canonicalKey(raw)
            if (key.isNotEmpty()) tokens += "phone:$key"
        }
        emails.forEach { raw ->
            val value = raw.trim().lowercase()
            if (value.isNotEmpty()) tokens += "email:$value"
        }
        val nameKey = normalizeName(name)
        val companyKey = company?.trim()?.lowercase().orEmpty()
        if (nameKey.isNotEmpty() && companyKey.isNotEmpty()) {
            tokens += "namecompany:$nameKey|$companyKey"
        }
        return tokens
    }

    private fun resolveReason(group: List<ContactSummary>): String {
        val phoneCounts = HashMap<String, Int>()
        val emailCounts = HashMap<String, Int>()
        group.forEach { contact ->
            contact.phones
                .map { PhoneFormatter.canonicalKey(it) }
                .filter { it.isNotEmpty() }
                .distinct()
                .forEach { phoneCounts[it] = (phoneCounts[it] ?: 0) + 1 }
            contact.emails
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .distinct()
                .forEach { emailCounts[it] = (emailCounts[it] ?: 0) + 1 }
        }
        if (phoneCounts.values.any { it >= 2 }) return "号码相同"
        if (emailCounts.values.any { it >= 2 }) return "邮箱相同"
        return "同名同公司"
    }

    private fun normalizeName(raw: String): String =
        raw.trim().filterNot { it.isWhitespace() }.lowercase()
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
