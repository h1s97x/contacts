package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.groups.DuplicateFinder
import com.zenkit.contacts.domain.groups.SmartGroups
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.ContactSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ContactGroupsTest {

    private val contacts = listOf(
        ContactSummary(id = 1, displayName = "张三", phones = listOf("13800138000"), company = "腾讯", city = "深圳", jobTitle = "工程师", accountLabel = "本机"),
        ContactSummary(id = 2, displayName = "张 三", phones = listOf("+86 138-0013-8000"), company = "腾讯", city = "深圳", accountLabel = "本机"),
        ContactSummary(id = 3, displayName = "李四", phones = listOf("13900139000"), company = "阿里", city = "杭州", accountLabel = "alice@gmail.com"),
        ContactSummary(id = 4, displayName = "王五", phones = listOf("13700137000")),
        ContactSummary(id = 5, displayName = "赵六", phones = listOf("13600136000"), city = "杭州"),
        ContactSummary(id = 6, displayName = "张三", phones = listOf("13500135000"), company = "腾讯"),
    )

    @Test
    fun duplicateFinderGroupsSharedPhoneAndNameCompany() {
        val groups = DuplicateFinder.find(contacts)
        assertEquals(1, groups.size)
        assertEquals(setOf(1L, 2L, 6L), groups.first().contacts.map { it.id }.toSet())
        assertEquals("号码相同", groups.first().reason)
        // 同名不同公司且号码不同的 7 号不算重复
        val withDifferentCompany = contacts + ContactSummary(
            id = 7,
            displayName = "张三",
            phones = listOf("13400134000"),
            company = "阿里",
        )
        val expanded = DuplicateFinder.find(withDifferentCompany)
        assertEquals(1, expanded.size)
        assertTrue(expanded.none { group -> group.contacts.any { it.id == 7L } })
    }

    @Test
    fun duplicateFinderIgnoresContactsWithoutIdentityInfo() {
        val list = listOf(
            ContactSummary(id = 1, displayName = "张三"),
            ContactSummary(id = 2, displayName = "张三"),
        )
        assertTrue(DuplicateFinder.find(list).isEmpty())
    }

    @Test
    fun duplicateFinderGroupsBySharedEmailIgnoringCase() {
        val list = listOf(
            ContactSummary(id = 1, displayName = "张三", emails = listOf("Same@Example.com")),
            ContactSummary(id = 2, displayName = "张先生", emails = listOf(" same@example.com ")),
            ContactSummary(id = 3, displayName = "李四", emails = listOf("other@example.com")),
        )
        val groups = DuplicateFinder.find(list)
        assertEquals(1, groups.size)
        assertEquals(setOf(1L, 2L), groups.single().contacts.map { it.id }.toSet())
        assertEquals("邮箱相同", groups.single().reason)
    }

    @Test
    fun duplicateFinderGroupsSameNameAndCompanyWithoutPhone() {
        val list = listOf(
            ContactSummary(id = 1, displayName = "张三", company = "腾讯"),
            ContactSummary(id = 2, displayName = "张 三", company = " 腾讯 "),
            ContactSummary(id = 3, displayName = "张三", company = "阿里"),
        )
        val groups = DuplicateFinder.find(list)
        assertEquals(1, groups.size)
        assertEquals(setOf(1L, 2L), groups.single().contacts.map { it.id }.toSet())
        assertEquals("同名同公司", groups.single().reason)
    }

    @Test
    fun duplicateFinderMergesTransitiveGroups() {
        val list = listOf(
            ContactSummary(id = 1, displayName = "张三", phones = listOf("13800138000"), emails = listOf("a@example.com")),
            ContactSummary(id = 2, displayName = "张三", phones = listOf("+86 138-0013-8000")),
            ContactSummary(id = 3, displayName = "李四", phones = listOf("13900139000"), emails = listOf("A@EXAMPLE.COM")),
            ContactSummary(id = 4, displayName = "王五", phones = listOf("13700137000")),
        )
        val groups = DuplicateFinder.find(list)
        assertEquals(1, groups.size)
        assertEquals(setOf(1L, 2L, 3L), groups.single().contacts.map { it.id }.toSet())
        assertEquals("号码相同", groups.single().reason)
    }

    @Test
    fun partitionNewDraftsSkipsExistingAndInFileDuplicates() {
        val existing = listOf(
            ContactSummary(
                id = 1,
                displayName = "张三",
                phones = listOf("+86 138-0013-8000"),
                emails = listOf("a@example.com"),
                company = "腾讯",
            ),
        )
        val drafts = listOf(
            ContactDraft(name = "李四", phones = listOf(ContactPhone("13800138000"))),
            ContactDraft(name = "李四", phones = listOf(ContactPhone("13900139000"))),
            ContactDraft(name = "李四", phones = listOf(ContactPhone("139-0013-9000"))),
            ContactDraft(name = "张三", company = "腾讯"),
            ContactDraft(name = "张三", company = "阿里"),
            ContactDraft(name = "王五", emails = listOf(ContactEmail("A@EXAMPLE.COM"))),
            ContactDraft(name = "空名片"),
        )
        val (kept, skipped) = DuplicateFinder.partitionNewDrafts(drafts, existing)
        assertEquals(listOf("李四", "张三", "空名片"), kept.map { it.name })
        assertEquals("阿里", kept[1].company)
        assertEquals("13900139000", kept.first().phones.first().number)
        assertEquals(4, skipped)
    }

    @Test
    fun byCompanyGroupsAndSortsByCount() {
        val groups = SmartGroups.byCompany(contacts)
        assertEquals(listOf("腾讯", "阿里"), groups.map { it.title })
        assertEquals(3, groups.first().count)
    }

    @Test
    fun byCityGroupsContactsWithCity() {
        val groups = SmartGroups.byCity(contacts)
        assertEquals(setOf("深圳", "杭州"), groups.map { it.title }.toSet())
        assertEquals(2, groups.first { it.title == "深圳" }.count)
    }

    @Test
    fun businessCardsIncludeCompanyCityOrTitle() {
        val group = SmartGroups.businessCards(contacts)
        assertEquals(setOf(1L, 2L, 3L, 5L, 6L), group.contacts.map { it.id }.toSet())
        assertEquals("名片夹", group.title)
    }

    @Test
    fun byAccountGroupsByAccountLabel() {
        val groups = SmartGroups.byAccount(contacts)
        val titles = groups.map { it.title }.toSet()
        assertEquals(setOf("本机联系人", "alice@gmail.com"), titles)
    }
}
