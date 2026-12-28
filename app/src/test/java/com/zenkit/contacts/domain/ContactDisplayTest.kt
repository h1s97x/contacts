package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.format.ContactDisplay
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.EmailType
import com.zenkit.contacts.domain.model.PhoneType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ContactDisplayTest {

    @Test
    fun displayNameUsesNameFirst() {
        val contact = Contact(
            id = 1,
            name = "张三",
            company = "星河科技",
            phones = listOf(ContactPhone("13800138000")),
            emails = listOf(ContactEmail("zs@example.com", EmailType.OTHER)),
        )
        assertEquals("张三", contact.displayName)
    }

    @Test
    fun displayNameFallsBackThroughCompanyPhoneEmail() {
        assertEquals(
            "星河科技",
            Contact(id = 1, name = "  ", company = "星河科技", phones = listOf(ContactPhone("13800138000"))).displayName,
        )
        assertEquals(
            "138 0013 8000",
            Contact(id = 1, phones = listOf(ContactPhone("13800138000"))).displayName,
        )
        assertEquals(
            "zs@example.com",
            Contact(id = 1, emails = listOf(ContactEmail("zs@example.com"))).displayName,
        )
        assertEquals(ContactDisplay.UNTITLED, Contact(id = 1).displayName)
        assertEquals("未命名联系人", ContactDisplay.UNTITLED)
    }

    @Test
    fun subtitleJoinsCompanyAndTitle() {
        val contact = Contact(id = 1, name = "张三", company = "星河科技", jobTitle = "产品经理")
        assertEquals("星河科技 · 产品经理", contact.subtitle)
        assertEquals("产品经理", ContactDisplay.subtitle("  ", "产品经理"))
        assertEquals("星河科技", ContactDisplay.subtitle("星河科技", null))
        assertNull(ContactDisplay.subtitle(null, null))
        assertNull(ContactDisplay.subtitle("  ", "  "))
    }

    @Test
    fun initialsForChineseLatinAndOthers() {
        assertEquals("张", ContactDisplay.initials("张三"))
        assertEquals("张", ContactDisplay.initials(" 张三 "))
        assertEquals("AS", ContactDisplay.initials("Alice Smith"))
        assertEquals("MJ", ContactDisplay.initials("Mary Jane Watson"))
        assertEquals("A", ContactDisplay.initials("Alice"))
        assertEquals("B", ContactDisplay.initials("  bob  "))
        assertEquals("#", ContactDisplay.initials(""))
        assertEquals("#", ContactDisplay.initials("   "))
        assertEquals("#", ContactDisplay.initials("123"))
        assertEquals("#", ContactDisplay.initials("—"))
    }

    @Test
    fun primaryPhoneIsFirstPhone() {
        val contact = Contact(
            id = 1,
            phones = listOf(ContactPhone("13800138000", PhoneType.MOBILE), ContactPhone("01012345678", PhoneType.HOME)),
        )
        assertEquals("13800138000", contact.primaryPhone?.number)
        assertNull(Contact(id = 2).primaryPhone)
    }

    @Test
    fun initialsOfFallbackDisplayName() {
        val contact = Contact(id = 1, company = "Acme Corp")
        assertEquals("Acme Corp", contact.displayName)
        assertEquals("AC", contact.initials)
    }
}
