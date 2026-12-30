package com.zenkit.contacts.data

import com.zenkit.contacts.domain.model.AddressType
import com.zenkit.contacts.domain.model.ContactAddress
import com.zenkit.contacts.domain.model.ContactDate
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactIm
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.ContactRelation
import com.zenkit.contacts.domain.model.ContactWebsite
import com.zenkit.contacts.domain.model.EmailType
import com.zenkit.contacts.domain.model.ImType
import com.zenkit.contacts.domain.model.PhoneType
import com.zenkit.contacts.domain.model.RelationType
import com.zenkit.contacts.domain.model.WebsiteType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContactAssemblerTest {

    @Test
    fun assembleFullContact() {
        val rows = listOf(
            RawDataRow(DataKind.NAME, value = "张三"),
            RawDataRow(DataKind.NAME, value = "李四"),
            RawDataRow(DataKind.ORGANIZATION, value = "星河科技", secondaryValue = "产品经理"),
            RawDataRow(DataKind.ORGANIZATION, value = "别家公司", secondaryValue = "别的职位"),
            RawDataRow(DataKind.PHONE, value = "13800138000", type = ContactAssembler.PHONE_MOBILE),
            RawDataRow(DataKind.PHONE, value = " 010-12345678 ", type = ContactAssembler.PHONE_HOME),
            RawDataRow(DataKind.PHONE, value = "   ", type = ContactAssembler.PHONE_MOBILE),
            RawDataRow(DataKind.PHONE, value = "0755-1234567", type = 12),
            RawDataRow(DataKind.EMAIL, value = "zs@work.com", type = ContactAssembler.EMAIL_WORK),
            RawDataRow(DataKind.EMAIL, value = "zs@home.com", type = ContactAssembler.EMAIL_HOME),
            RawDataRow(DataKind.ADDRESS, value = "北京市朝阳区", type = ContactAssembler.ADDRESS_HOME),
            RawDataRow(DataKind.ADDRESS, value = "上海市浦东新区", type = ContactAssembler.ADDRESS_WORK),
            RawDataRow(DataKind.EVENT, value = "1990-05-20", type = ContactAssembler.EVENT_BIRTHDAY),
            RawDataRow(DataKind.EVENT, value = "--10-01", type = ContactAssembler.EVENT_ANNIVERSARY),
            RawDataRow(DataKind.EVENT, value = "2010-01-01", type = 2),
            RawDataRow(DataKind.EVENT, value = "2011-01-01", type = ContactAssembler.EVENT_BIRTHDAY),
            RawDataRow(DataKind.EVENT, value = "bad-date", type = ContactAssembler.EVENT_ANNIVERSARY),
            RawDataRow(DataKind.NOTE, value = "  喜欢喝茶  "),
            RawDataRow(DataKind.NOTE, value = "第二条备注"),
        )

        val contact = ContactAssembler.assemble(
            id = 7L,
            photoUri = "content://com.android.contacts/contacts/7/photo",
            starred = true,
            rows = rows,
        )

        assertEquals(7L, contact.id)
        assertEquals("张三", contact.name)
        assertEquals("星河科技", contact.company)
        assertEquals("产品经理", contact.jobTitle)
        assertEquals(
            listOf(
                ContactPhone("13800138000", PhoneType.MOBILE),
                ContactPhone("010-12345678", PhoneType.HOME),
                ContactPhone("0755-1234567", PhoneType.OTHER),
            ),
            contact.phones,
        )
        assertEquals(
            listOf(
                ContactEmail("zs@work.com", EmailType.WORK),
                ContactEmail("zs@home.com", EmailType.HOME),
            ),
            contact.emails,
        )
        assertEquals(
            listOf(
                ContactAddress("北京市朝阳区", AddressType.HOME),
                ContactAddress("上海市浦东新区", AddressType.WORK),
            ),
            contact.addresses,
        )
        assertEquals(ContactDate(1990, 5, 20), contact.birthday)
        assertEquals(ContactDate(null, 10, 1), contact.anniversary)
        assertEquals("喜欢喝茶", contact.note)
        assertEquals("content://com.android.contacts/contacts/7/photo", contact.photoUri)
        assertTrue(contact.starred)
        assertEquals("张三", contact.displayName)
        assertEquals("星河科技 · 产品经理", contact.subtitle)
        assertEquals("13800138000", contact.primaryPhone?.number)
    }

    @Test
    fun assembleEmptyRowsYieldsUntitledContact() {
        val contact = ContactAssembler.assemble(1L, photoUri = null, starred = false, rows = emptyList())
        assertNull(contact.name)
        assertNull(contact.company)
        assertNull(contact.jobTitle)
        assertNull(contact.birthday)
        assertNull(contact.anniversary)
        assertNull(contact.note)
        assertTrue(contact.phones.isEmpty())
        assertTrue(contact.emails.isEmpty())
        assertTrue(contact.addresses.isEmpty())
        assertEquals("未命名联系人", contact.displayName)
    }

    @Test
    fun blankNameSkippedUntilFirstNonEmpty() {
        val rows = listOf(
            RawDataRow(DataKind.NAME, value = "   "),
            RawDataRow(DataKind.NAME, value = "  王五 "),
        )
        val contact = ContactAssembler.assemble(1L, null, false, rows)
        assertEquals("王五", contact.name)
    }

    @Test
    fun invalidEventDateIgnoredWithoutBlockingLaterValidOne() {
        val rows = listOf(
            RawDataRow(DataKind.EVENT, value = "not-a-date", type = ContactAssembler.EVENT_BIRTHDAY),
            RawDataRow(DataKind.EVENT, value = "--02-30", type = ContactAssembler.EVENT_BIRTHDAY),
            RawDataRow(DataKind.EVENT, value = "1990-01-02", type = ContactAssembler.EVENT_BIRTHDAY),
        )
        val contact = ContactAssembler.assemble(1L, null, false, rows)
        assertEquals(ContactDate(1990, 1, 2), contact.birthday)
    }

    @Test
    fun organizationFieldsAreIndependent() {
        val rows = listOf(
            RawDataRow(DataKind.ORGANIZATION, value = "  ", secondaryValue = "工程师"),
            RawDataRow(DataKind.ORGANIZATION, value = "星河科技", secondaryValue = "   "),
            RawDataRow(DataKind.ORGANIZATION, value = "别家", secondaryValue = "经理"),
        )
        val contact = ContactAssembler.assemble(1L, null, false, rows)
        assertEquals("星河科技", contact.company)
        assertEquals("工程师", contact.jobTitle)
    }

    @Test
    fun phoneTypeMapping() {
        assertEquals(PhoneType.HOME, ContactAssembler.phoneType(ContactAssembler.PHONE_HOME))
        assertEquals(PhoneType.MOBILE, ContactAssembler.phoneType(ContactAssembler.PHONE_MOBILE))
        assertEquals(PhoneType.WORK, ContactAssembler.phoneType(ContactAssembler.PHONE_WORK))
        assertEquals(PhoneType.OTHER, ContactAssembler.phoneType(ContactAssembler.PHONE_OTHER))
        assertEquals(PhoneType.OTHER, ContactAssembler.phoneType(99))
        assertEquals(PhoneType.OTHER, ContactAssembler.phoneType(0))
        PhoneType.entries.forEach { type ->
            assertEquals(type, ContactAssembler.phoneType(ContactAssembler.phoneTypeCode(type)))
        }
    }

    @Test
    fun emailTypeMapping() {
        assertEquals(EmailType.HOME, ContactAssembler.emailType(ContactAssembler.EMAIL_HOME))
        assertEquals(EmailType.WORK, ContactAssembler.emailType(ContactAssembler.EMAIL_WORK))
        assertEquals(EmailType.OTHER, ContactAssembler.emailType(ContactAssembler.EMAIL_OTHER))
        assertEquals(EmailType.OTHER, ContactAssembler.emailType(9))
        EmailType.entries.forEach { type ->
            assertEquals(type, ContactAssembler.emailType(ContactAssembler.emailTypeCode(type)))
        }
    }

    @Test
    fun assembleExtendedFields() {
        val rows = listOf(
            RawDataRow(DataKind.NAME, value = "王五"),
            RawDataRow(DataKind.NICKNAME, value = "  "),
            RawDataRow(DataKind.NICKNAME, value = " 小王 "),
            RawDataRow(DataKind.NICKNAME, value = "老王"),
            RawDataRow(DataKind.WEBSITE, value = "https://a.com", type = ContactAssembler.WEBSITE_HOMEPAGE),
            RawDataRow(DataKind.WEBSITE, value = "https://blog.a.com", type = ContactAssembler.WEBSITE_BLOG),
            RawDataRow(DataKind.WEBSITE, value = "  ", type = ContactAssembler.WEBSITE_WORK),
            RawDataRow(DataKind.RELATION, value = "王大明", type = ContactAssembler.RELATION_PARENT),
            RawDataRow(DataKind.RELATION, value = "李四", type = ContactAssembler.RELATION_FRIEND),
            RawDataRow(DataKind.RELATION, value = "  ", type = ContactAssembler.RELATION_CHILD),
            RawDataRow(
                DataKind.IM,
                value = "10001",
                protocol = ContactAssembler.IM_QQ,
                customProtocol = null,
            ),
            RawDataRow(
                DataKind.IM,
                value = "wx_wangwu",
                protocol = ContactAssembler.IM_CUSTOM,
                customProtocol = "微信",
            ),
            RawDataRow(
                DataKind.IM,
                value = "skype_wangwu",
                protocol = ContactAssembler.IM_SKYPE,
                customProtocol = null,
            ),
            RawDataRow(
                DataKind.IM,
                value = "other_wangwu",
                protocol = ContactAssembler.IM_CUSTOM,
                customProtocol = "钉钉",
            ),
        )
        val contact = ContactAssembler.assemble(1L, null, false, rows)
        assertEquals("小王", contact.nickname)
        assertEquals(
            listOf(
                ContactWebsite("https://a.com", WebsiteType.HOMEPAGE),
                ContactWebsite("https://blog.a.com", WebsiteType.BLOG),
            ),
            contact.websites,
        )
        assertEquals(
            listOf(
                ContactRelation("王大明", RelationType.PARENT),
                ContactRelation("李四", RelationType.FRIEND),
            ),
            contact.relations,
        )
        assertEquals(
            listOf(
                ContactIm("10001", ImType.QQ),
                ContactIm("wx_wangwu", ImType.WECHAT),
                ContactIm("skype_wangwu", ImType.SKYPE),
                ContactIm("other_wangwu", ImType.OTHER),
            ),
            contact.ims,
        )
    }

    @Test
    fun extendedTypeMapping() {
        WebsiteType.entries.forEach { type ->
            assertEquals(type, ContactAssembler.websiteType(ContactAssembler.websiteTypeCode(type)))
        }
        assertEquals(WebsiteType.OTHER, ContactAssembler.websiteType(99))
        RelationType.entries.forEach { type ->
            assertEquals(type, ContactAssembler.relationType(ContactAssembler.relationTypeCode(type)))
        }
        assertEquals(RelationType.OTHER, ContactAssembler.relationType(99))
        ImType.entries.forEach { type ->
            val code = ContactAssembler.imProtocolCode(type)
            val custom = ContactAssembler.imCustomProtocol(type)
            assertEquals(type, ContactAssembler.imType(code, custom))
        }
        assertEquals(ImType.OTHER, ContactAssembler.imType(null, null))
        assertEquals(ImType.OTHER, ContactAssembler.imType(ContactAssembler.IM_CUSTOM, "钉钉"))
        assertEquals(ImType.WECHAT, ContactAssembler.imType(ContactAssembler.IM_CUSTOM, " 微信 "))
        assertNull(ContactAssembler.imCustomProtocol(ImType.QQ))
    }

    @Test
    fun addressTypeMapping() {
        assertEquals(AddressType.HOME, ContactAssembler.addressType(ContactAssembler.ADDRESS_HOME))
        assertEquals(AddressType.WORK, ContactAssembler.addressType(ContactAssembler.ADDRESS_WORK))
        assertEquals(AddressType.OTHER, ContactAssembler.addressType(ContactAssembler.ADDRESS_OTHER))
        assertEquals(AddressType.OTHER, ContactAssembler.addressType(0))
        AddressType.entries.forEach { type ->
            assertEquals(type, ContactAssembler.addressType(ContactAssembler.addressTypeCode(type)))
        }
    }
}
