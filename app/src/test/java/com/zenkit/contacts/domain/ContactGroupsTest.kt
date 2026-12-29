package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.groups.DuplicateFinder
import com.zenkit.contacts.domain.groups.SmartGroups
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
    fun duplicateFinderGroupsSameNameAndSameNumber() {
        val groups = DuplicateFinder.find(contacts)
        assertEquals(1, groups.size)
        assertEquals(setOf(1L, 2L), groups.first().contacts.map { it.id }.toSet())
        // 同名的 6 号号码不同，不算重复
        assertTrue(groups.none { group -> group.contacts.any { it.id == 6L } })
    }

    @Test
    fun duplicateFinderIgnoresContactsWithoutPhone() {
        val list = listOf(
            ContactSummary(id = 1, displayName = "张三"),
            ContactSummary(id = 2, displayName = "张三"),
        )
        assertTrue(DuplicateFinder.find(list).isEmpty())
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
