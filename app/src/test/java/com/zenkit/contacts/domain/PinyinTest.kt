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
}
