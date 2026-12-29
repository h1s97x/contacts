package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.format.PhoneFormatter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhoneFormatterTest {

    @Test
    fun normalizeKeepsLeadingPlusAndDigits() {
        assertEquals("+8613800138000", PhoneFormatter.normalize("+86 138-0013-8000"))
        assertEquals("01012345678", PhoneFormatter.normalize("(010) 1234-5678"))
        assertEquals("", PhoneFormatter.normalize("abc"))
        assertEquals("", PhoneFormatter.normalize(""))
        assertEquals("", PhoneFormatter.normalize("   "))
    }

    @Test
    fun digitsExtractsOnlyNumbers() {
        assertEquals("8613800138000", PhoneFormatter.digits("+86 138 0013 8000"))
        assertEquals("", PhoneFormatter.digits("+-() "))
    }

    @Test
    fun canonicalKeyStripsChinaCountryCode() {
        assertEquals("13800138000", PhoneFormatter.canonicalKey("+8613800138000"))
        assertEquals("13800138000", PhoneFormatter.canonicalKey("008613800138000"))
        assertEquals("13800138000", PhoneFormatter.canonicalKey("8613800138000"))
        assertEquals("13800138000", PhoneFormatter.canonicalKey("138 0013 8000"))
        assertEquals("14155550100", PhoneFormatter.canonicalKey("+1 4155550100"))
        assertEquals("01012345678", PhoneFormatter.canonicalKey("010-12345678"))
    }

    @Test
    fun formatMobileLandlineAndInternational() {
        assertEquals("138 0013 8000", PhoneFormatter.format("13800138000"))
        assertEquals("138 0013 8000", PhoneFormatter.format("138-0013-8000"))
        assertEquals("+86 138 0013 8000", PhoneFormatter.format("+8613800138000"))
        assertEquals("+86 138 0013 8000", PhoneFormatter.format("+86 138 0013 8000"))
        assertEquals("010 1234 5678", PhoneFormatter.format("010-12345678"))
        assertEquals("021 1234 5678", PhoneFormatter.format("021-12345678"))
        assertEquals("0755 123 4567", PhoneFormatter.format("0755-1234567"))
        assertEquals("+14155550100", PhoneFormatter.format("+1 415-555-0100"))
    }

    @Test
    fun formatFallsBackToDigitsOrRawText() {
        assertEquals("888", PhoneFormatter.format("内线888"))
        assertEquals("abc", PhoneFormatter.format("abc"))
    }

    @Test
    fun isValidRequiresFiveToFifteenDigits() {
        assertFalse(PhoneFormatter.isValid("1234"))
        assertFalse(PhoneFormatter.isValid(""))
        assertFalse(PhoneFormatter.isValid("abc"))
        assertTrue(PhoneFormatter.isValid("12345"))
        assertTrue(PhoneFormatter.isValid("+86 138 0013 8000"))
        assertTrue(PhoneFormatter.isValid("123456789012345"))
        assertFalse(PhoneFormatter.isValid("1234567890123456"))
    }

    @Test
    fun dialableKeepsServiceCodeSymbolsAndStripsSeparators() {
        assertEquals("*100#", PhoneFormatter.dialable("*100#"))
        assertEquals("+8613800138000", PhoneFormatter.dialable("+86 138-0013-8000"))
        assertEquals("01012345678", PhoneFormatter.dialable("(010) 1234.5678"))
        assertEquals("**61*13800138000#", PhoneFormatter.dialable("**61*13800138000#"))
        assertEquals("10086,1;2", PhoneFormatter.dialable("10086,1;2"))
        // 仅符号没有数字时视为无效拨号
        assertEquals("", PhoneFormatter.dialable("+"))
        assertEquals("", PhoneFormatter.dialable("##"))
        assertEquals("", PhoneFormatter.dialable("abc"))
        assertEquals("", PhoneFormatter.dialable(""))
        assertEquals("", PhoneFormatter.dialable("   "))
    }

    @Test
    fun digitCountCountsDigits() {
        assertEquals(11, PhoneFormatter.digitCount("138-0013-8000"))
        assertEquals(0, PhoneFormatter.digitCount(""))
    }
}
