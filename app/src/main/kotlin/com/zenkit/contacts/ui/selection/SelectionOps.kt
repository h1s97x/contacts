package com.zenkit.contacts.ui.selection

/** 多选模式的纯集合运算。 */
object SelectionOps {

    /** 点按切换选中状态。 */
    fun toggle(selection: Set<Long>, id: Long): Set<Long> =
        if (id in selection) selection - id else selection + id

    /** 全选 / 取消全选当前可见联系人；全选后再次调用会取消这些项。 */
    fun toggleAll(selection: Set<Long>, visibleIds: Set<Long>): Set<Long> =
        if (visibleIds.isNotEmpty() && visibleIds.all { it in selection }) {
            selection - visibleIds
        } else {
            selection + visibleIds
        }

    /** 过滤 / 刷新后剔除已不可见的选中项；没有选中项时直接返回原集合。 */
    fun prune(selection: Set<Long>, visibleIds: Set<Long>): Set<Long> =
        if (selection.isEmpty()) selection else selection.intersect(visibleIds)
}

/** 批量写操作（收藏 / 取消收藏 / 删除）的结果与中文提示文案。 */
data class BatchOutcome(
    val action: String,
    val total: Int,
    val succeeded: Int,
    val failure: String? = null,
) {
    val failed: Int get() = total - succeeded
    val allSucceeded: Boolean get() = failed == 0

    fun message(): String = when {
        total <= 0 -> ""
        failed == 0 -> "已$action $total 位联系人"
        succeeded == 0 -> "${action}失败：${failure ?: "请稍后重试"}"
        else -> "已$action $succeeded 位，$failed 位失败" + (failure?.let { "（$it）" } ?: "")
    }
}
