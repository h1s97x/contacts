package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.model.ContactSummary
import com.zenkit.contacts.domain.search.ContactSearch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContactSearchTest {

    private val zhangSan = ContactSummary(
        id = 1,
        displayName = "张三",
        phones = listOf("13800138000", "010-12345678"),
        emails = listOf("zhangsan@example.com"),
        starred = true,
    )
    private val liSi = ContactSummary(
        id = 2,
        displayName = "李四",
        phones = listOf("13900139000"),
        emails = listOf("lisi@test.com"),
    )
    private val wangWu = ContactSummary(
        id = 3,
        displayName = "王五",
        phones = emptyList(),
        emails = listOf("wangwu@test.com"),
    )
    private val all = listOf(zhangSan, liSi, wangWu)

    private fun names(query: String, starredOnly: Boolean = false): List<String> =
        ContactSearch.filter(all, query, starredOnly).map { it.displayName }

    @Test
    fun blankQueryReturnsAllContacts() {
        assertEquals(listOf("张三", "李四", "王五"), names(""))
        assertEquals(listOf("张三", "李四", "王五"), names("   "))
    }

    @Test
    fun tokenizeSplitsOnWhitespaceAndLowercases() {
        assertEquals(listOf("张", "三"), ContactSearch.tokenize("  张  三 "))
        assertEquals(emptyList(), ContactSearch.tokenize("  "))
    }

    @Test
    fun nameSubstringMatches() {
        assertEquals(listOf("张三"), names("张"))
        assertEquals(listOf("李四"), names("四"))
        assertEquals(emptyList(), names("欧阳"))
    }

    @Test
    fun pinyinInitialsPrefixMatches() {
        assertEquals(listOf("张三"), names("zs"))
        assertEquals(listOf("张三"), names("ZS"))
        assertEquals(listOf("张三"), names("z"))
        assertEquals(listOf("李四"), names("ls"))
        assertEquals(emptyList(), names("sz"))
    }

    @Test
    fun multipleTokensRequireAllMatches() {
        assertEquals(listOf("张三"), names("张 138"))
        assertEquals(listOf("张三"), names("zs 138001"))
        assertEquals(emptyList(), names("张 139"))
    }

    @Test
    fun phoneFragmentMatches() {
        assertEquals(listOf("张三"), names("13800138000"))
        assertEquals(listOf("张三"), names("8000"))
        assertEquals(listOf("张三"), names("1234"))
        assertEquals(listOf("李四"), names("139"))
        assertEquals(emptyList(), names("0000"))
    }

    @Test
    fun phoneCountryCodeVariantsMatch() {
        assertEquals(listOf("张三"), names("+8613800138000"))
        assertEquals(listOf("张三"), names("008613800138000"))
        assertEquals(listOf("张三"), names("8613800138000"))
    }

    @Test
    fun emailSubstringMatchesIgnoringCase() {
        assertEquals(listOf("张三"), names("example.com"))
        assertEquals(listOf("张三"), names("EXAMPLE"))
        assertEquals(listOf("李四"), names("lisi@"))
        assertEquals(listOf("王五"), names("wangwu"))
    }

    @Test
    fun starredOnlyFilterCombinesWithQuery() {
        assertEquals(listOf("张三"), names("", starredOnly = true))
        assertEquals(listOf("张三"), names("张", starredOnly = true))
        assertTrue(names("王", starredOnly = true).isEmpty())
    }

    @Test
    fun individualTokenMatching() {
        assertTrue(ContactSearch.matches(zhangSan, "张三"))
        assertFalse(ContactSearch.matches(zhangSan, "不存在"))
        assertTrue(ContactSearch.matches(zhangSan, ""))
    }

    @Test
    fun fullPinyinAndMixedInputMatch() {
        assertEquals(listOf("张三"), names("zhangsan"))
        assertEquals(listOf("张三"), names("ZhangSan"))
        assertEquals(listOf("张三"), names("zhangs"))
        assertEquals(listOf("张三"), names("zhang"))
        assertEquals(listOf("李四"), names("lisi"))
        assertEquals(listOf("王五"), names("wangwu"))
        assertEquals(listOf("张三"), names("张 zhangsan"))
        assertTrue(names("zhangsanli").isEmpty())
    }

    @Test
    fun polyphoneReadingsMatch() {
        val names = listOf(
            ContactSummary(id = 10, displayName = "曾小明"),
            ContactSummary(id = 11, displayName = "单田芳"),
            ContactSummary(id = 12, displayName = "乐乐"),
        )
        assertEquals(listOf("曾小明"), ContactSearch.filter(names, "zengxiaoming").map { it.displayName })
        assertEquals(listOf("曾小明"), ContactSearch.filter(names, "ceng").map { it.displayName })
        assertEquals(listOf("单田芳"), ContactSearch.filter(names, "shan").map { it.displayName })
        assertEquals(listOf("单田芳"), ContactSearch.filter(names, "shantianfang").map { it.displayName })
        assertEquals(listOf("乐乐"), ContactSearch.filter(names, "yueyue").map { it.displayName })
    }
}
