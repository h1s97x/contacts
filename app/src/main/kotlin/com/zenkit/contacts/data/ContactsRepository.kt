package com.zenkit.contacts.data

import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactSummary
import com.zenkit.contacts.domain.model.MyCard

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

    /** 读取系统机主资料（`ContactsContract.Profile`）；没有资料或不可读返回 null。 */
    fun loadOwnerCard(): MyCard? = null

    /** 读取 SIM 卡联系人（`content://icc/adn`），尽力而为；不支持或失败返回空列表。 */
    fun loadSimContacts(): List<ContactSummary> = emptyList()

    /** 用 `AggregationExceptions` 把每个分组内的 RawContact 聚合到一起，返回处理的分组数。 */
    fun mergeContacts(groups: List<List<Long>>): Int = 0

    /** 通过 lookup key 查联系人 id；找不到返回 null。 */
    fun findContactIdByLookup(lookupKey: String): Long? = null
}
