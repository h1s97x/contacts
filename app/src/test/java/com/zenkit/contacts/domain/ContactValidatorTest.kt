package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.model.ContactAddress
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.EmailType
import com.zenkit.contacts.domain.model.PhoneType
import com.zenkit.contacts.domain.validation.ContactValidation
import com.zenkit.contacts.domain.validation.ContactValidator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContactValidatorTest {

    @Test
    fun validDraftPasses() {
        val draft = ContactDraft(
            name = "张三",
            phones = listOf(ContactPhone("13800138000", PhoneType.MOBILE)),
            emails = listOf(ContactEmail("zhangsan@example.com", EmailType.OTHER)),
        )
        val result = ContactValidator.validate(draft)
        assertTrue(result.isValid)
        assertNull(result.generalError)
        assertNull(result.phoneError(0))
        assertNull(result.emailError(0))
        assertTrue(ContactValidation.NONE.isValid)
    }

    @Test
    fun emptyDraftRequiresNameOrPhoneOrEmail() {
        val result = ContactValidator.validate(ContactDraft())
        assertFalse(result.isValid)
        assertNotNull(result.generalError)
        assertNull(result.nameError)

        val blankRow = ContactValidator.validate(ContactDraft(phones = listOf(ContactPhone("")), emails = listOf(ContactEmail(" "))))
        assertFalse(blankRow.isValid)
        assertNotNull(blankRow.generalError)
        assertNull(blankRow.phoneError(0))
        assertNull(blankRow.emailError(0))
    }

    @Test
    fun anySingleIdentifierIsEnough() {
        assertTrue(ContactValidator.validate(ContactDraft(name = "张三")).isValid)
        assertTrue(ContactValidator.validate(ContactDraft(phones = listOf(ContactPhone("13800138000")))).isValid)
        assertTrue(ContactValidator.validate(ContactDraft(emails = listOf(ContactEmail("a@b.com")))).isValid)
    }

    @Test
    fun invalidPhoneReported() {
        val result = ContactValidator.validate(
            ContactDraft(name = "张三", phones = listOf(ContactPhone("13800138000"), ContactPhone("1234"))),
        )
        assertFalse(result.isValid)
        assertNull(result.phoneError(0))
        assertNotNull(result.phoneError(1))
        assertEquals("电话号码格式不正确", result.phoneErrors[1])
        assertNull(result.generalError)
    }

    @Test
    fun invalidPhoneWithoutOtherIdentifierAlsoTriggersGeneralError() {
        val result = ContactValidator.validate(ContactDraft(phones = listOf(ContactPhone("abc"))))
        assertFalse(result.isValid)
        assertNotNull(result.phoneError(0))
        assertNotNull(result.generalError)
    }

    @Test
    fun invalidEmailReported() {
        val result = ContactValidator.validate(
            ContactDraft(name = "张三", emails = listOf(ContactEmail("a@b"))),
        )
        assertFalse(result.isValid)
        assertEquals("邮箱格式不正确", result.emailErrors[0])
        assertNotNull(result.emailError(0))
        assertNull(result.generalError)

        assertFalse(ContactValidator.validate(ContactDraft(emails = listOf(ContactEmail("not-an-email")))).isValid)
    }

    @Test
    fun lengthLimitsEnforced() {
        val phone = listOf(ContactPhone("13800138000"))
        assertNull(ContactValidator.validate(ContactDraft(name = "a".repeat(60), phones = phone)).nameError)
        assertNotNull(ContactValidator.validate(ContactDraft(name = "a".repeat(61), phones = phone)).nameError)
        assertNotNull(ContactValidator.validate(ContactDraft(company = "a".repeat(101), phones = phone)).companyError)
        assertNull(ContactValidator.validate(ContactDraft(company = "a".repeat(100), phones = phone)).companyError)
        assertNotNull(ContactValidator.validate(ContactDraft(jobTitle = "a".repeat(101), phones = phone)).jobTitleError)
        assertNotNull(ContactValidator.validate(ContactDraft(note = "a".repeat(2001), phones = phone)).noteError)
        assertNull(ContactValidator.validate(ContactDraft(note = "a".repeat(2000), phones = phone)).noteError)
    }

    @Test
    fun cleanTrimsDropsBlankRowsAndDedupesPhones() {
        val draft = ContactDraft(
            name = " 张三 ",
            company = " 星河科技 ",
            jobTitle = " 产品经理 ",
            note = " 喜欢喝茶 ",
            phones = listOf(
                ContactPhone(" 13800138000 ", PhoneType.MOBILE),
                ContactPhone("   "),
                ContactPhone("+86 138-0013-8000", PhoneType.WORK),
                ContactPhone("13900139000", PhoneType.WORK),
            ),
            emails = listOf(ContactEmail(" a@b.com "), ContactEmail("")),
            addresses = listOf(ContactAddress(" 北京市朝阳区 "), ContactAddress("   ")),
        )
        val cleaned = ContactValidator.clean(draft)
        assertEquals("张三", cleaned.name)
        assertEquals("星河科技", cleaned.company)
        assertEquals("产品经理", cleaned.jobTitle)
        assertEquals("喜欢喝茶", cleaned.note)
        assertEquals(
            listOf(ContactPhone("13800138000", PhoneType.MOBILE), ContactPhone("13900139000", PhoneType.WORK)),
            cleaned.phones,
        )
        assertEquals(listOf(ContactEmail("a@b.com")), cleaned.emails)
        assertEquals(listOf(ContactAddress("北京市朝阳区")), cleaned.addresses)
    }

    @Test
    fun outOfRangeErrorsAreNull() {
        val validation = ContactValidation(phoneErrors = listOf(""), emailErrors = listOf(""))
        assertNull(validation.phoneError(0))
        assertNull(validation.phoneError(5))
        assertNull(validation.phoneError(-1))
        assertNull(validation.emailError(3))
    }

    @Test
    fun emailRegex() {
        assertTrue(ContactValidator.isValidEmail("zhangsan@example.com"))
        assertTrue(ContactValidator.isValidEmail(" a.b+c@sub.example.cn "))
        assertFalse(ContactValidator.isValidEmail("a@b"))
        assertFalse(ContactValidator.isValidEmail("a b@c.com"))
        assertFalse(ContactValidator.isValidEmail(""))
        assertFalse(ContactValidator.isValidEmail("中文@example.com"))
    }
}
