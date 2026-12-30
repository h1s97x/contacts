package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.model.ContactSummary
import com.zenkit.contacts.domain.search.DialPadMatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DialPadMatcherTest {

    private val zhangSan = ContactSummary(id = 1, displayName = "张三", phones = listOf("13800138000"))
    private val liSi = ContactSummary(id = 2, displayName = "李四", phones = listOf("13900139000"))
    private val alice = ContactSummary(id = 3, displayName = "Alice", phones = listOf("+86 136 0013 6000"))
    private val zhaoLiuNoPhone = ContactSummary(id = 4, displayName = "赵六")
    private val all = listOf(zhangSan, liSi, alice, zhaoLiuNoPhone)

    private fun names(input: String, limit: Int = DialPadMatcher.MAX_RESULTS): List<String> =
        DialPadMatcher.match(all, input, limit).map { it.displayName }

    @Test
    fun blankOrSymbolOnlyInputReturnsEmpty() {
        assertTrue(names("").isEmpty())
        assertTrue(names("   ").isEmpty())
        assertTrue(names("*").isEmpty())
        assertTrue(names("#").isEmpty())
        assertTrue(names("+").isEmpty())
        assertTrue(names("*21#").isEmpty())
        assertTrue(names("138", limit = 0).isEmpty())
    }

    @Test
    fun t9CodeMapsPinyinInitialsAndLatinLetters() {
        assertEquals("97", DialPadMatcher.t9Code("张三"))
        assertEquals("57", DialPadMatcher.t9Code("李四"))
        assertEquals("25423", DialPadMatcher.t9Code("Alice"))
        assertEquals("", DialPadMatcher.t9Code("123"))
        assertEquals("97", DialPadMatcher.t9Code("张 三"))
    }

    @Test
    fun phoneFragmentMatchesAndCountryCodeIsStripped() {
        assertEquals(listOf("张三"), names("138"))
        assertEquals(listOf("张三"), names("8000"))
        assertEquals(listOf("张三"), names("+8613800138000"))
        assertEquals(listOf("张三"), names("008613800138000"))
        assertEquals(listOf("Alice"), names("1360013"))
        assertEquals(listOf("Alice"), names("+8613600136000"))
    }

    @Test
    fun t9InitialsPrefixMatchesNamesIncludingContactsWithoutPhone() {
        assertEquals(listOf("张三"), names("97"))
        assertEquals(listOf("李四"), names("57"))
        assertEquals(listOf("Alice"), names("254"))
        assertEquals(listOf("Alice"), names("25423"))
        assertEquals(listOf("赵六"), names("95"))
        assertTrue(names("2542x").isEmpty())
        assertTrue(names("555").isEmpty())
    }

    @Test
    fun orderingPrefersExactThenPrefixThenContainsThenT9() {
        val contacts = listOf(
            ContactSummary(id = 1, displayName = "张三", phones = listOf("12397000000")),
            ContactSummary(id = 2, displayName = "李四", phones = listOf("97500000000")),
            ContactSummary(id = 3, displayName = "王五", phones = listOf("97")),
            ContactSummary(id = 4, displayName = "曾七", phones = listOf("13500000000")),
            ContactSummary(id = 5, displayName = "赵六", phones = listOf("13600000000")),
        )
        val matched = DialPadMatcher.match(contacts, "97").map { it.displayName }
        assertEquals(listOf("王五", "李四", "张三", "曾七"), matched)
    }

    @Test
    fun limitCapsResultsAndT9WithPlusOrSymbolsDisabled() {
        val contacts = (1..8).map { index ->
            ContactSummary(id = index.toLong(), displayName = "用户$index", phones = listOf("1380013800$index"))
        }
        assertEquals(4, DialPadMatcher.match(contacts, "138").size)
        assertEquals(listOf("用户1", "用户2"), DialPadMatcher.match(contacts, "138", limit = 2).map { it.displayName })

        // 含符号输入不按 T9 匹配，只按号码数字匹配
        val t9Only = ContactSummary(id = 9, displayName = "张三", phones = listOf("13900139000"))
        assertTrue(DialPadMatcher.match(listOf(t9Only), "*97#").isEmpty())
        assertTrue(DialPadMatcher.match(listOf(t9Only), "+97").isEmpty())
    }
}
