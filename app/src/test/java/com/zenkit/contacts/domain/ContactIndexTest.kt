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
}
