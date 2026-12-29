package com.zenkit.contacts.ui

import com.zenkit.contacts.domain.model.CallLogEntry

/**
 * 系统通话记录来源抽象：ViewModel 通过它检查/申请 READ_CALL_LOG 并读取 CallLog。
 * 默认实现返回空数据，便于不涉及通话功能的单测直接构造 ViewModel。
 */
interface CallLogSource {
    fun hasReadPermission(): Boolean
    fun wasPermissionRequested(): Boolean
    fun markPermissionRequested()

    /** 按时间倒序读取最近通话记录；无权限或读取失败返回空列表。 */
    fun loadCalls(limit: Int = 200): List<CallLogEntry>

    /** 本机当前运营商名称（无网络、不查归属地库）；取不到返回 null。 */
    fun networkOperatorName(): String? = null
}

object NoopCallLogSource : CallLogSource {
    override fun hasReadPermission(): Boolean = false
    override fun wasPermissionRequested(): Boolean = false
    override fun markPermissionRequested() = Unit
    override fun loadCalls(limit: Int): List<CallLogEntry> = emptyList()
    override fun networkOperatorName(): String? = null
}
