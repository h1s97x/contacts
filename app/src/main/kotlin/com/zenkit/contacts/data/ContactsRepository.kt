package com.zenkit.contacts.data

import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactSummary

/** 写操作失败（无权限、联系人不存在、系统 Provider 异常），[message] 为可直接展示的中文提示。 */
class ContactWriteException(message: String, cause: Throwable? = null) : Exception(message, cause)

interface ContactsRepository {
    /** 读取全部可见联系人摘要；需要 READ_CONTACTS。 */
    fun loadSummaries(): List<ContactSummary>

    /** 读取单个联系人完整信息；联系人不存在时返回 null。 */
    fun loadContact(id: Long): Contact?

    /** 新建联系人，返回聚合后的联系人 id。 */
    fun createContact(draft: ContactDraft): Long

    /** 覆盖更新联系人资料（仅替换本应用管理的字段，不触碰头像等其它数据）。 */
    fun updateContact(draft: ContactDraft)

    fun deleteContact(id: Long)

    fun setStarred(id: Long, starred: Boolean)

    /** 设置联系人头像（JPEG 字节），替换已有头像。 */
    fun setPhoto(id: Long, jpeg: ByteArray)

    /** 移除联系人头像。 */
    fun clearPhoto(id: Long)
}
