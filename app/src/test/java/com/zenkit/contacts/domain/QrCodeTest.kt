package com.zenkit.contacts.domain

import com.zenkit.contacts.domain.qr.QrCodeEncoder
import com.zenkit.contacts.domain.qr.QrMatrix
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QrCodeTest {

    private fun assertFinder(matrix: QrMatrix, originX: Int, originY: Int) {
        for (dy in 0 until 7) {
            for (dx in 0 until 7) {
                val border = dx == 0 || dy == 0 || dx == 6 || dy == 6
                val center = dx in 2..4 && dy in 2..4
                assertEquals(border || center, matrix.isDark(originX + dx, originY + dy), "finder($dx,$dy)@($originX,$originY)")
            }
        }
    }

    private fun assertAlignment(matrix: QrMatrix, cx: Int, cy: Int) {
        for (dy in -2..2) {
            for (dx in -2..2) {
                val ring = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                assertEquals(ring != 1, matrix.isDark(cx + dx, cy + dy), "alignment($dx,$dy)@($cx,$cy)")
            }
        }
    }

    @Test
    fun emptyTextProducesVersion1MatrixWithFindersAndTiming() {
        val matrix = assertNotNull(QrCodeEncoder.encodeText(""))
        assertEquals(1, matrix.version)
        assertEquals(21, matrix.size)
        assertFinder(matrix, 0, 0)
        assertFinder(matrix, matrix.size - 7, 0)
        assertFinder(matrix, 0, matrix.size - 7)
        // 固定深色模块
        assertTrue(matrix.isDark(8, matrix.size - 8))
        // 水平 / 垂直计时图形：偶数位置为深色
        for (i in 8..matrix.size - 9) {
            assertEquals(i % 2 == 0, matrix.isDark(i, 6))
            assertEquals(i % 2 == 0, matrix.isDark(6, i))
        }
    }

    @Test
    fun byteLengthSelectsExpectedVersion() {
        val v1 = assertNotNull(QrCodeEncoder.encodeText("A".repeat(17)))
        assertEquals(1, v1.version)
        assertEquals(21, v1.size)

        val v2 = assertNotNull(QrCodeEncoder.encodeText("A".repeat(18)))
        assertEquals(2, v2.version)
        assertEquals(25, v2.size)

        val v2Max = assertNotNull(QrCodeEncoder.encodeText("A".repeat(32)))
        assertEquals(2, v2Max.version)

        val v3 = assertNotNull(QrCodeEncoder.encodeText("A".repeat(33)))
        assertEquals(3, v3.version)
        assertEquals(29, v3.size)

        val v7 = assertNotNull(QrCodeEncoder.encodeText("A".repeat(135)))
        assertEquals(7, v7.version)
        assertEquals(45, v7.size)
        assertFinder(v7, 0, 0)
        assertFinder(v7, v7.size - 7, 0)
        assertFinder(v7, 0, v7.size - 7)
        assertTrue(v7.isDark(8, v7.size - 8))
        // 版本 7 起包含校正图形：位于 (22,22)、(38,22)、(22,38)、(38,38)
        assertAlignment(v7, 22, 22)
        assertAlignment(v7, 38, 22)
        assertAlignment(v7, 22, 38)
        assertAlignment(v7, 38, 38)
    }

    @Test
    fun utf8BytesCountTowardsCapacity() {
        // 每个汉字 3 字节 UTF-8：5 个汉字 = 15 字节，加头部仍可放入版本 1；7 个汉字 = 21 字节 → 版本 2
        val v1 = assertNotNull(QrCodeEncoder.encodeText("联系人二三"))
        assertEquals(1, v1.version)
        val v2 = assertNotNull(QrCodeEncoder.encodeText("联系人二三四五"))
        assertEquals(2, v2.version)
    }

    @Test
    fun encodingIsDeterministicAndDependsOnContent() {
        val a1 = assertNotNull(QrCodeEncoder.encodeText("https://example.com/contact"))
        val a2 = assertNotNull(QrCodeEncoder.encodeText("https://example.com/contact"))
        val b = assertNotNull(QrCodeEncoder.encodeText("https://example.com/contact2"))
        assertEquals(a1.version, a2.version)
        var same = true
        var differs = false
        for (y in 0 until a1.size) {
            for (x in 0 until a1.size) {
                if (a1.isDark(x, y) != a2.isDark(x, y)) same = false
                if (a1.isDark(x, y) != b.isDark(x, y)) differs = true
            }
        }
        assertTrue(same)
        assertTrue(differs)
    }

    @Test
    fun oversizedTextReturnsNull() {
        assertNull(QrCodeEncoder.encodeText("A".repeat(2000)))
    }

    @Test
    fun versionBoundariesCoverMaxVersionAndNullBeyondCapacity() {
        val v9 = assertNotNull(QrCodeEncoder.encodeText("A".repeat(230)))
        assertEquals(9, v9.version)
        // 版本 10 起长度字段变为 16 位：231 字节需要版本 10
        val v10 = assertNotNull(QrCodeEncoder.encodeText("A".repeat(231)))
        assertEquals(10, v10.version)
        assertEquals(57, v10.size)
        val v10Max = assertNotNull(QrCodeEncoder.encodeText("A".repeat(271)))
        assertEquals(10, v10Max.version)
        val v11 = assertNotNull(QrCodeEncoder.encodeText("A".repeat(272)))
        assertEquals(11, v11.version)

        // 版本 15 为支持的最大版本（约 520 字节），再大回退为 null
        val v15 = assertNotNull(QrCodeEncoder.encodeText("A".repeat(520)))
        assertEquals(15, v15.version)
        assertEquals(77, v15.size)
        assertFinder(v15, 0, 0)
        assertFinder(v15, v15.size - 7, 0)
        assertFinder(v15, 0, v15.size - 7)
        assertNull(QrCodeEncoder.encodeText("A".repeat(521)))
    }

    @Test
    fun matrixNeverReportsOutOfBoundsModulesInsideGrid() {
        val matrix = assertNotNull(QrCodeEncoder.encodeText("MECARD:N:张三;TEL:13800138000;;"))
        var dark = 0
        for (y in 0 until matrix.size) {
            for (x in 0 until matrix.size) {
                if (matrix.isDark(x, y)) dark += 1
            }
        }
        assertTrue(dark > matrix.size * matrix.size / 6)
        assertFalse(dark == matrix.size * matrix.size)
    }
}
