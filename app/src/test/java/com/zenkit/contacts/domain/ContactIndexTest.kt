package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.index.ContactIndex
import com.zenkit.contacts.domain.model.ContactSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ContactIndexTest {

    private fun summary(id: Long, name: String) = ContactSummary(id = id, displayName = name)

    @Test
    fun sectionKeyUsesFirstCharacterInitial() {
        assertEquals("Z", ContactIndex.sectionKey("张三"))
        assertEquals("A", ContactIndex.sectionKey("Alice"))
        assertEquals("A", ContactIndex.sectionKey("alice"))
        assertEquals("L", ContactIndex.sectionKey("李四"))
        assertEquals("#", ContactIndex.sectionKey("123"))
        assertEquals("#", ContactIndex.sectionKey(""))
        assertEquals("#", ContactIndex.sectionKey("   "))
        assertEquals("Z", ContactIndex.sectionKey("  张三"))
    }

    @Test
    fun orderWeightsLettersThenOther() {
        assertEquals(0, ContactIndex.order("A"))
        assertEquals(12, ContactIndex.order("M"))
        assertEquals(25, ContactIndex.order("Z"))
        assertEquals(26, ContactIndex.order("#"))
    }

    @Test
    fun sortByNameUsesChineseCollation() {
        val items = listOf(summary(1, "张三"), summary(2, "李四"), summary(3, "阿明"), summary(4, "白龙"))
        val sorted = ContactIndex.sortByName(items) { it.displayName }
        assertEquals(listOf("阿明", "白龙", "李四", "张三"), sorted.map { it.displayName })
    }

    @Test
    fun buildSectionsGroupsAndOrdersKeys() {
        val contacts = listOf(
            summary(1, "张三"),
            summary(2, "李四"),
            summary(3, "Alice"),
            summary(4, "123"),
            summary(5, "赵六"),
            summary(6, "王五"),
            summary(7, "阿明"),
        )
        val sections = ContactIndex.buildSections(contacts)
        assertEquals(listOf("A", "L", "W", "Z", "#"), sections.map { it.key })
        assertEquals(listOf("Alice", "阿明"), sections.first { it.key == "A" }.contacts.map { it.displayName })
        assertEquals(listOf("李四"), sections.first { it.key == "L" }.contacts.map { it.displayName })
        assertEquals(listOf("王五"), sections.first { it.key == "W" }.contacts.map { it.displayName })
        // 同组内按拼音排序：张(zhang) 在 赵(zhao) 之前
        assertEquals(listOf("张三", "赵六"), sections.first { it.key == "Z" }.contacts.map { it.displayName })
        assertEquals(listOf("123"), sections.first { it.key == "#" }.contacts.map { it.displayName })
    }

    @Test
    fun buildSectionsOmitsEmptyKeys() {
        assertTrue(ContactIndex.buildSections(emptyList()).isEmpty())
        val sections = ContactIndex.buildSections(listOf(summary(1, "张三")))
        assertEquals(listOf("Z"), sections.map { it.key })
    }

    @Test
    fun windowTruncatesAcrossSections() {
        val contacts = listOf(
            summary(1, "Alice"),
            summary(2, "Amy"),
            summary(3, "Bob"),
            summary(4, "张三"),
            summary(5, "123"),
        )
        val sections = ContactIndex.buildSections(contacts)
        assertEquals(listOf("A", "B", "Z", "#"), sections.map { it.key })

        // 截断在 A 组中间
        val firstTwo = ContactIndex.window(sections, 2)
        assertEquals(listOf("A"), firstTwo.map { it.key })
        assertEquals(listOf("Alice", "Amy"), firstTwo.single().contacts.map { it.displayName })

        // 跨组截断：A(2) + B(1) + Z 组只取前 1 位
        val four = ContactIndex.window(sections, 4)
        assertEquals(listOf("A", "B", "Z"), four.map { it.key })
        assertEquals(listOf("张三"), four.last().contacts.map { it.displayName })

        // 上限不小于总数返回全部
        assertEquals(sections, ContactIndex.window(sections, 5))
        assertEquals(sections, ContactIndex.window(sections, 99))

        // 非正上限返回空
        assertTrue(ContactIndex.window(sections, 0).isEmpty())
        assertTrue(ContactIndex.window(sections, -3).isEmpty())
        assertTrue(ContactIndex.window(emptyList(), 10).isEmpty())
    }
}
