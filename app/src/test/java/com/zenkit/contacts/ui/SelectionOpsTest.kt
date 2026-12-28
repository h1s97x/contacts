package com.zenkit.contacts.ui

import com.zenkit.contacts.ui.selection.BatchOutcome
import com.zenkit.contacts.ui.selection.SelectionOps
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SelectionOpsTest {

    @Test
    fun toggleAddsAndRemoves() {
        assertEquals(setOf(1L), SelectionOps.toggle(emptySet(), 1L))
        assertEquals(setOf(1L, 2L), SelectionOps.toggle(setOf(1L), 2L))
        assertEquals(setOf(2L), SelectionOps.toggle(setOf(1L, 2L), 1L))
        assertEquals(emptySet(), SelectionOps.toggle(setOf(1L), 1L))
    }

    @Test
    fun toggleAllSelectsAllVisibleWhenNotAllSelected() {
        val result = SelectionOps.toggleAll(setOf(99L), setOf(1L, 2L, 3L))
        assertEquals(setOf(99L, 1L, 2L, 3L), result)
    }

    @Test
    fun toggleAllClearsVisibleWhenAllSelected() {
        val result = SelectionOps.toggleAll(setOf(1L, 2L, 99L), setOf(1L, 2L))
        assertEquals(setOf(99L), result)
    }

    @Test
    fun toggleAllWithEmptyVisibleIsNoOp() {
        assertEquals(setOf(1L), SelectionOps.toggleAll(setOf(1L), emptySet()))
    }

    @Test
    fun pruneDropsInvisibleSelection() {
        assertEquals(setOf(2L), SelectionOps.prune(setOf(1L, 2L, 3L), setOf(2L, 4L)))
        assertEquals(emptySet(), SelectionOps.prune(setOf(1L), setOf(2L)))
        assertEquals(emptySet(), SelectionOps.prune(emptySet(), setOf(1L)))
    }

    @Test
    fun batchOutcomeAllSucceededMessage() {
        val outcome = BatchOutcome(action = "删除", total = 3, succeeded = 3)
        assertTrue(outcome.allSucceeded)
        assertEquals(0, outcome.failed)
        assertEquals("已删除 3 位联系人", outcome.message())
    }

    @Test
    fun batchOutcomePartialMessage() {
        val outcome = BatchOutcome(action = "收藏", total = 3, succeeded = 2, failure = "没有修改联系人的权限")
        assertFalse(outcome.allSucceeded)
        assertEquals("已收藏 2 位，1 位失败（没有修改联系人的权限）", outcome.message())
    }

    @Test
    fun batchOutcomeTotalFailureMessage() {
        val outcome = BatchOutcome(action = "删除", total = 2, succeeded = 0, failure = "联系人不存在")
        assertEquals("删除失败：联系人不存在", outcome.message())
        val fallback = BatchOutcome(action = "删除", total = 2, succeeded = 0)
        assertEquals("删除失败：请稍后重试", fallback.message())
    }

    @Test
    fun batchOutcomeEmptyMessage() {
        assertEquals("", BatchOutcome(action = "删除", total = 0, succeeded = 0).message())
    }
}
