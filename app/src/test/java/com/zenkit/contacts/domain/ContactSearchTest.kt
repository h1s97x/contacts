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

    @Test
    fun companySubstringAndPinyinMatch() {
        val contacts = listOf(
            ContactSummary(id = 20, displayName = "赵六", company = "腾讯科技", jobTitle = "产品经理"),
            ContactSummary(id = 21, displayName = "钱七", company = "Acme Studio", jobTitle = "Android 工程师"),
        )
        fun names(query: String): List<String> = ContactSearch.filter(contacts, query).map { it.displayName }

        assertEquals(listOf("赵六"), names("腾讯"))
        assertEquals(listOf("赵六"), names("科技"))
        assertEquals(listOf("赵六"), names("tx"))
        assertEquals(listOf("赵六"), names("txk"))
        assertEquals(listOf("赵六"), names("tengxun"))
        assertEquals(listOf("赵六"), names("tengxunk"))
        assertEquals(listOf("钱七"), names("acme"))
        assertEquals(listOf("钱七"), names("STUDIO"))
        assertTrue(names("阿里").isEmpty())
    }

    @Test
    fun jobTitleSubstringAndPinyinMatch() {
        val contacts = listOf(
            ContactSummary(id = 20, displayName = "赵六", company = "腾讯科技", jobTitle = "产品经理"),
            ContactSummary(id = 21, displayName = "钱七", company = "Acme Studio", jobTitle = "Android 工程师"),
        )
        fun names(query: String): List<String> = ContactSearch.filter(contacts, query).map { it.displayName }

        assertEquals(listOf("赵六"), names("产品"))
        assertEquals(listOf("赵六"), names("产品经理"))
        assertEquals(listOf("赵六"), names("cpjl"))
        assertEquals(listOf("赵六"), names("jingli"))
        assertEquals(listOf("钱七"), names("android"))
        assertEquals(listOf("钱七"), names("工程师"))
        assertEquals(listOf("钱七"), names("gcs"))
        assertTrue(names("设计师").isEmpty())
    }

    @Test
    fun addressAndNoteSubstringMatch() {
        val contacts = listOf(
            ContactSummary(
                id = 30,
                displayName = "孙八",
                addresses = listOf("广东省深圳市南山区科技园"),
                city = "深圳",
                note = "大学室友，喜欢打羽毛球",
            ),
            ContactSummary(id = 31, displayName = "周九", addresses = listOf("北京市海淀区中关村"), note = "供应商联系人"),
        )
        fun names(query: String): List<String> = ContactSearch.filter(contacts, query).map { it.displayName }

        assertEquals(listOf("孙八"), names("南山"))
        assertEquals(listOf("孙八"), names("科技园"))
        assertEquals(listOf("孙八"), names("深圳"))
        assertEquals(listOf("周九"), names("海淀"))
        assertEquals(listOf("孙八"), names("羽毛球"))
        assertEquals(listOf("周九"), names("供应商"))
        assertTrue(names("杭州").isEmpty())
    }

    @Test
    fun extendedFieldsMatch() {
        val contact = ContactSummary(
            id = 4,
            displayName = "赵六",
            nickname = "小赵同学",
            websites = listOf("https://zhaoliu.example.com"),
            relations = listOf("钱七"),
            ims = listOf("wx_zhaoliu"),
        )
        val list = listOf(contact)
        fun hits(query: String): Boolean = ContactSearch.filter(list, query).isNotEmpty()
        assertTrue(hits("小赵"))
        assertTrue(hits("EXAMPLE.COM"))
        assertTrue(hits("钱七"))
        assertTrue(hits("WX_ZHAO"))
        assertTrue(hits("小赵 钱七"))
        assertFalse(hits("小赵 不存在"))
    }

    @Test
    fun multiTokenMatchesAcrossDifferentFields() {
        val contacts = listOf(
            ContactSummary(
                id = 40,
                displayName = "吴十",
                phones = listOf("13700137000"),
                company = "腾讯科技",
                jobTitle = "产品经理",
                addresses = listOf("广东省深圳市南山区"),
                note = "大学室友",
            ),
        )
        fun names(query: String): List<String> = ContactSearch.filter(contacts, query).map { it.displayName }

        assertEquals(listOf("吴十"), names("腾讯 产品"))
        assertEquals(listOf("吴十"), names("tx 137001"))
        assertEquals(listOf("吴十"), names("南山 室友"))
        assertTrue(names("腾讯 北京").isEmpty())
    }
}
