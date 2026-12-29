package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.index.Pinyin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PinyinTest {

    @Test
    fun initialOfCommonChineseCharacters() {
        assertEquals('A', Pinyin.initialOf('阿'))
        assertEquals('A', Pinyin.initialOf('啊'))
        assertEquals('B', Pinyin.initialOf('八'))
        assertEquals('C', Pinyin.initialOf('陈'))
        assertEquals('L', Pinyin.initialOf('李'))
        assertEquals('W', Pinyin.initialOf('王'))
        assertEquals('Z', Pinyin.initialOf('张'))
        assertEquals('Z', Pinyin.initialOf('中'))
        assertEquals('Z', Pinyin.initialOf('匝'))
    }

    @Test
    fun initialOfAsciiLettersAndOthers() {
        assertEquals('A', Pinyin.initialOf('A'))
        assertEquals('A', Pinyin.initialOf('a'))
        assertEquals('Z', Pinyin.initialOf('z'))
        assertEquals('#', Pinyin.initialOf('1'))
        assertEquals('#', Pinyin.initialOf('，'))
        assertEquals('#', Pinyin.initialOf(' '))
    }

    @Test
    fun rareCharactersFallIntoOtherBucket() {
        // GB2312 二级字库（生僻字）无法按一级字库边界定位，归入 #
        assertEquals('#', Pinyin.initialOf('龘'))
    }

    @Test
    fun isCjkRecognizesUnifiedIdeographs() {
        assertTrue(Pinyin.isCjk('张'))
        assertTrue(Pinyin.isCjk('中'))
        assertFalse(Pinyin.isCjk('a'))
        assertFalse(Pinyin.isCjk('1'))
    }

    @Test
    fun initialsOfChineseName() {
        assertEquals("ZS", Pinyin.initials("张三"))
        assertEquals("ZS", Pinyin.initials("张 三"))
        assertEquals("L", Pinyin.initials("李"))
        assertEquals("", Pinyin.initials(""))
    }

    @Test
    fun initialsSkipsDigitsPunctuationAndRareCharacters() {
        assertEquals("ZS", Pinyin.initials("张三 138"))
        assertEquals("ZS", Pinyin.initials("张-三"))
        assertEquals("", Pinyin.initials("123 ！"))
        assertEquals("Z", Pinyin.initials("张龘"))
    }

    @Test
    fun initialsKeepsLatinLettersUppercased() {
        assertEquals("ALICE", Pinyin.initials("Alice"))
        assertEquals("ZHANGSAN", Pinyin.initials("Zhang San"))
    }

    @Test
    fun fullPinyinOfCommonNames() {
        assertEquals("zhangsan", Pinyin.fullPinyin("张三"))
        assertEquals("lisi", Pinyin.fullPinyin("李四"))
        assertEquals("wangwu", Pinyin.fullPinyin("王五"))
        assertEquals("zhangsan", Pinyin.fullPinyin("张 三"))
        assertEquals("alice", Pinyin.fullPinyin("Alice"))
        assertEquals("", Pinyin.fullPinyin("123 ！"))
    }

    @Test
    fun fullPinyinMatchesInitialOfFirstChar() {
        // 全拼主读音的首字母应与首字母索引一致（抽样常见姓氏）
        for (name in listOf("张三", "李四", "王五", "陈六", "赵七", "欧阳", "上海")) {
            val full = Pinyin.fullPinyin(name).first()
            assertEquals(Pinyin.initialOf(name.first()).lowercaseChar(), full, name)
        }
    }

    @Test
    fun polyphoneReadingsCoverCommonNameVariants() {
        assertEquals(setOf("ceng", "zeng"), Pinyin.readingsOf('曾').toSet())
        assertEquals(setOf("dan", "chan", "shan"), Pinyin.readingsOf('单').toSet())
        assertEquals(setOf("jie", "xie"), Pinyin.readingsOf('解').toSet())
        assertEquals(setOf("zhang", "chang"), Pinyin.readingsOf('长').toSet())
        assertEquals(setOf("le", "yue"), Pinyin.readingsOf('乐').toSet())
        assertTrue(Pinyin.readingsOf('龘').isEmpty())
    }

    @Test
    fun matchesLettersSupportsFullPinyinInitialsAndMixed() {
        assertTrue(Pinyin.matchesLetters("张三", "zhangsan"))
        assertTrue(Pinyin.matchesLetters("张三", "zhangs"))
        assertTrue(Pinyin.matchesLetters("张三", "zhang"))
        assertTrue(Pinyin.matchesLetters("张三", "z"))
        assertTrue(Pinyin.matchesLetters("张三", "zs"))
        assertTrue(Pinyin.matchesLetters("张三", "san"))
        assertFalse(Pinyin.matchesLetters("张三", "sz"))
        assertFalse(Pinyin.matchesLetters("张三", "angsan"))
    }

    @Test
    fun matchesLettersHandlesPolyphonesAndLatinNames() {
        assertTrue(Pinyin.matchesLetters("曾小贤", "zengxiaoxian"))
        assertTrue(Pinyin.matchesLetters("曾小贤", "ceng"))
        assertTrue(Pinyin.matchesLetters("单雄信", "shanxiongxin"))
        assertTrue(Pinyin.matchesLetters("Alice", "alice"))
        assertTrue(Pinyin.matchesLetters("Alice", "ali"))
        assertFalse(Pinyin.matchesLetters("123", "a"))
    }
}
