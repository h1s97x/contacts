package com.zenkit.contacts.data

import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.Note
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import com.zenkit.contacts.domain.date.ContactDates
import com.zenkit.contacts.domain.format.ContactDisplay
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.ContactSummary
import com.zenkit.contacts.domain.validation.ContactValidator

/**
 * 基于系统 `ContactsContract` 的联系人读写实现。
 * 读：3 次批量查询拼列表摘要；详情按联系人 id 查 Data 行。
 * 写：ContentProviderOperation 批量提交，新建时在本地账号（ACCOUNT_TYPE/NAME 为 null）下建 RawContact。
 */
class SystemContactsRepository(context: Context) : ContactsRepository {

    private val resolver: ContentResolver = context.applicationContext.contentResolver

    override fun loadSummaries(): List<ContactSummary> {
        val phonesByContact = HashMap<Long, MutableList<String>>()
        resolver.query(
            Phone.CONTENT_URI,
            arrayOf(Phone.CONTACT_ID, Phone.NUMBER),
            null,
            null,
            "${Phone.CONTACT_ID} ASC, ${Phone.IS_SUPER_PRIMARY} DESC, ${Phone.IS_PRIMARY} DESC, ${Phone._ID} ASC",
        )?.use { c ->
            val idIdx = c.getColumnIndexOrThrow(Phone.CONTACT_ID)
            val numberIdx = c.getColumnIndexOrThrow(Phone.NUMBER)
            while (c.moveToNext()) {
                val number = c.getString(numberIdx)?.trim().orEmpty()
                if (number.isNotEmpty()) phonesByContact.getOrPut(c.getLong(idIdx)) { ArrayList() } += number
            }
        }

        val emailsByContact = HashMap<Long, MutableList<String>>()
        resolver.query(
            Email.CONTENT_URI,
            arrayOf(Email.CONTACT_ID, Email.ADDRESS),
            null,
            null,
            "${Email.CONTACT_ID} ASC, ${Email._ID} ASC",
        )?.use { c ->
            val idIdx = c.getColumnIndexOrThrow(Email.CONTACT_ID)
            val addressIdx = c.getColumnIndexOrThrow(Email.ADDRESS)
            while (c.moveToNext()) {
                val address = c.getString(addressIdx)?.trim().orEmpty()
                if (address.isNotEmpty()) emailsByContact.getOrPut(c.getLong(idIdx)) { ArrayList() } += address
            }
        }

        val result = ArrayList<ContactSummary>()
        resolver.query(
            Contacts.CONTENT_URI,
            arrayOf(
                Contacts._ID,
                Contacts.DISPLAY_NAME_PRIMARY,
                Contacts.PHOTO_THUMBNAIL_URI,
                Contacts.STARRED,
            ),
            "${Contacts.IN_VISIBLE_GROUP}=1",
            null,
            "${Contacts.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC, ${Contacts._ID} ASC",
        )?.use { c ->
            val idIdx = c.getColumnIndexOrThrow(Contacts._ID)
            val nameIdx = c.getColumnIndexOrThrow(Contacts.DISPLAY_NAME_PRIMARY)
            val photoIdx = c.getColumnIndexOrThrow(Contacts.PHOTO_THUMBNAIL_URI)
            val starredIdx = c.getColumnIndexOrThrow(Contacts.STARRED)
            while (c.moveToNext()) {
                val id = c.getLong(idIdx)
                val name = c.getString(nameIdx)
                val phones = phonesByContact[id].orEmpty()
                val emails = emailsByContact[id].orEmpty()
                val rawName = name?.trim()?.takeIf { it.isNotEmpty() }
                val displayName = rawName ?: ContactDisplay.displayName(
                    Contact(
                        id = id,
                        name = name,
                        phones = phones.map { ContactPhone(it) },
                        emails = emails.map { ContactEmail(it) },
                    ),
                )
                result += ContactSummary(
                    id = id,
                    displayName = displayName,
                    phones = phones,
                    emails = emails,
                    photoUri = c.getString(photoIdx)?.takeIf { it.isNotEmpty() },
                    starred = c.getInt(starredIdx) != 0,
                )
            }
        }
        return result
    }

    override fun loadContact(id: Long): Contact? {
        var found = false
        var photoUri: String? = null
        resolver.query(
            Contacts.CONTENT_URI,
            arrayOf(Contacts._ID, Contacts.PHOTO_URI, Contacts.PHOTO_THUMBNAIL_URI),
            "${Contacts._ID}=?",
            arrayOf(id.toString()),
            null,
        )?.use { c ->
            if (c.moveToFirst()) {
                found = true
                val full = c.getString(1)?.takeIf { it.isNotEmpty() }
                val thumb = c.getString(2)?.takeIf { it.isNotEmpty() }
                photoUri = full ?: thumb
            }
        }
        if (!found) return null

        var hasRawContact = false
        var starred = false
        resolver.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts._ID, RawContacts.STARRED),
            "${RawContacts.CONTACT_ID}=?",
            arrayOf(id.toString()),
            null,
        )?.use { c ->
            val starredIdx = c.getColumnIndexOrThrow(RawContacts.STARRED)
            while (c.moveToNext()) {
                hasRawContact = true
                if (c.getInt(starredIdx) != 0) starred = true
            }
        }
        if (!hasRawContact) return null

        val rows = ArrayList<RawDataRow>()
        resolver.query(
            Data.CONTENT_URI,
            arrayOf(Data.MIMETYPE, Data.DATA1, Data.DATA2, Data.DATA4),
            "${Data.CONTACT_ID}=?",
            arrayOf(id.toString()),
            "${Data.MIMETYPE} ASC, ${Data._ID} ASC",
        )?.use { c ->
            val mimeIdx = c.getColumnIndexOrThrow(Data.MIMETYPE)
            val valueIdx = c.getColumnIndexOrThrow(Data.DATA1)
            val typeIdx = c.getColumnIndexOrThrow(Data.DATA2)
            val secondaryIdx = c.getColumnIndexOrThrow(Data.DATA4)
            while (c.moveToNext()) {
                val kind = kindOf(c.getString(mimeIdx)) ?: continue
                val type = if (c.isNull(typeIdx)) 0 else c.getInt(typeIdx)
                rows += RawDataRow(kind, c.getString(valueIdx), type, c.getString(secondaryIdx))
            }
        }
        return ContactAssembler.assemble(id, photoUri, starred, rows)
    }

    override fun createContact(draft: ContactDraft): Long {
        val clean = ContactValidator.clean(draft)
        val ops = ArrayList<ContentProviderOperation>()
        ops += ContentProviderOperation.newInsert(RawContacts.CONTENT_URI)
            .withValue(RawContacts.ACCOUNT_TYPE, null)
            .withValue(RawContacts.ACCOUNT_NAME, null)
            .build()
        ops += buildDataOps(clean, rawContactId = null, backRefIndex = 0)

        return runCatchingWrite("新建联系人失败") {
            val results = resolver.applyBatch(ContactsContract.AUTHORITY, ops)
            val rawId = results.firstOrNull()?.uri?.lastPathSegment?.toLongOrNull()
                ?: throw ContactWriteException("新建联系人失败")
            var contactId = findContactIdForRaw(rawId)
            if (contactId == null) {
                // 个别机型聚合稍滞后，等待后重试一次。
                try {
                    Thread.sleep(120)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
                contactId = findContactIdForRaw(rawId)
            }
            contactId ?: throw ContactWriteException("新建联系人失败")
        }
    }

    override fun updateContact(draft: ContactDraft) {
        val id = draft.id ?: throw ContactWriteException("联系人不存在或已被删除")
        val clean = ContactValidator.clean(draft)
        runCatchingWrite("保存联系人失败") {
            val rawId = findEditableRawContact(id) ?: throw ContactWriteException("联系人不存在或已被删除")
            val ops = ArrayList<ContentProviderOperation>()
            val managedMimes = arrayOf(
                StructuredName.CONTENT_ITEM_TYPE,
                Phone.CONTENT_ITEM_TYPE,
                Email.CONTENT_ITEM_TYPE,
                StructuredPostal.CONTENT_ITEM_TYPE,
                Note.CONTENT_ITEM_TYPE,
                Organization.CONTENT_ITEM_TYPE,
            )
            // 先清掉本应用管理的资料行（保留头像、群组、关系等其它行）。
            ops += ContentProviderOperation.newDelete(Data.CONTENT_URI)
                .withSelection(
                    "${Data.RAW_CONTACT_ID}=? AND ${Data.MIMETYPE} IN (${managedMimes.joinToString(",") { "?" }})",
                    arrayOf(rawId.toString()) + managedMimes,
                )
                .build()
            ops += ContentProviderOperation.newDelete(Data.CONTENT_URI)
                .withSelection(
                    "${Data.RAW_CONTACT_ID}=? AND ${Data.MIMETYPE}=? AND ${Data.DATA2} IN (?,?)",
                    arrayOf(
                        rawId.toString(),
                        Event.CONTENT_ITEM_TYPE,
                        ContactAssembler.EVENT_BIRTHDAY.toString(),
                        ContactAssembler.EVENT_ANNIVERSARY.toString(),
                    ),
                )
                .build()
            ops += buildDataOps(clean, rawContactId = rawId, backRefIndex = -1)
            resolver.applyBatch(ContactsContract.AUTHORITY, ops)
        }
    }

    override fun deleteContact(id: Long) {
        runCatchingWrite("删除联系人失败") {
            // 按 CONTACT_ID 删除 RawContacts：本地联系人（空账号）被物理删除，可同步账号的 RawContact 标记待删，
            // 聚合联系人在所有 RawContact 删除后随即消失。
            // 实测 API 36 模拟器上直接对 Contacts 聚合 URI 执行 delete 返回 0 行，会误报「联系人不存在或已被删除」。
            val rows = resolver.delete(
                RawContacts.CONTENT_URI,
                "${RawContacts.CONTACT_ID}=?",
                arrayOf(id.toString()),
            )
            if (rows <= 0) throw ContactWriteException("联系人不存在或已被删除")
        }
    }

    override fun setStarred(id: Long, starred: Boolean) {
        runCatchingWrite("收藏操作失败") {
            val values = ContentValues().apply { put(RawContacts.STARRED, if (starred) 1 else 0) }
            val rows = resolver.update(
                RawContacts.CONTENT_URI,
                values,
                "${RawContacts.CONTACT_ID}=?",
                arrayOf(id.toString()),
            )
            if (rows <= 0) throw ContactWriteException("联系人不存在或已被删除")
        }
    }

    override fun setPhoto(id: Long, jpeg: ByteArray) {
        runCatchingWrite("保存头像失败") {
            val rawId = findEditableRawContact(id) ?: throw ContactWriteException("联系人不存在或已被删除")
            val ops = ArrayList<ContentProviderOperation>()
            ops += ContentProviderOperation.newDelete(Data.CONTENT_URI)
                .withSelection(
                    "${Data.RAW_CONTACT_ID}=? AND ${Data.MIMETYPE}=?",
                    arrayOf(rawId.toString(), Photo.CONTENT_ITEM_TYPE),
                )
                .build()
            ops += ContentProviderOperation.newInsert(Data.CONTENT_URI)
                .withValue(Data.RAW_CONTACT_ID, rawId)
                .withValue(Data.MIMETYPE, Photo.CONTENT_ITEM_TYPE)
                .withValue(Photo.PHOTO, jpeg)
                .build()
            resolver.applyBatch(ContactsContract.AUTHORITY, ops)
        }
    }

    override fun clearPhoto(id: Long) {
        runCatchingWrite("移除头像失败") {
            val rawId = findEditableRawContact(id) ?: throw ContactWriteException("联系人不存在或已被删除")
            resolver.delete(
                Data.CONTENT_URI,
                "${Data.RAW_CONTACT_ID}=? AND ${Data.MIMETYPE}=?",
                arrayOf(rawId.toString(), Photo.CONTENT_ITEM_TYPE),
            )
        }
    }

    /** 优先选本地 RawContact（账号为空），否则退回第一条。 */
    private fun findEditableRawContact(contactId: Long): Long? {
        var localId: Long? = null
        var fallbackId: Long? = null
        resolver.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts._ID, RawContacts.ACCOUNT_TYPE, RawContacts.ACCOUNT_NAME),
            "${RawContacts.CONTACT_ID}=?",
            arrayOf(contactId.toString()),
            "${RawContacts._ID} ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                val rawId = c.getLong(0)
                if (fallbackId == null) fallbackId = rawId
                if (c.getString(1).isNullOrEmpty() && c.getString(2).isNullOrEmpty()) {
                    localId = rawId
                    break
                }
            }
        }
        return localId ?: fallbackId
    }

    private fun findContactIdForRaw(rawId: Long): Long? =
        resolver.query(
            RawContacts.CONTENT_URI,
            arrayOf(RawContacts.CONTACT_ID),
            "${RawContacts._ID}=?",
            arrayOf(rawId.toString()),
            null,
        )?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }

    private fun buildDataOps(
        draft: ContactDraft,
        rawContactId: Long?,
        backRefIndex: Int,
    ): List<ContentProviderOperation> {
        val ops = ArrayList<ContentProviderOperation>()
        fun add(mimeType: String, configure: ContentProviderOperation.Builder.() -> Unit) {
            val builder = ContentProviderOperation.newInsert(Data.CONTENT_URI)
                .withValue(Data.MIMETYPE, mimeType)
            if (rawContactId != null) {
                builder.withValue(Data.RAW_CONTACT_ID, rawContactId)
            } else {
                builder.withValueBackReference(Data.RAW_CONTACT_ID, backRefIndex)
            }
            builder.configure()
            ops += builder.build()
        }

        if (draft.name.isNotEmpty()) {
            add(StructuredName.CONTENT_ITEM_TYPE) {
                withValue(StructuredName.DISPLAY_NAME, draft.name)
            }
        }
        if (draft.company.isNotEmpty() || draft.jobTitle.isNotEmpty()) {
            add(Organization.CONTENT_ITEM_TYPE) {
                if (draft.company.isNotEmpty()) withValue(Organization.COMPANY, draft.company)
                if (draft.jobTitle.isNotEmpty()) withValue(Organization.TITLE, draft.jobTitle)
            }
        }
        draft.phones.forEach { phone ->
            add(Phone.CONTENT_ITEM_TYPE) {
                withValue(Phone.NUMBER, phone.number)
                withValue(Phone.TYPE, ContactAssembler.phoneTypeCode(phone.type))
            }
        }
        draft.emails.forEach { email ->
            add(Email.CONTENT_ITEM_TYPE) {
                withValue(Email.ADDRESS, email.address)
                withValue(Email.TYPE, ContactAssembler.emailTypeCode(email.type))
            }
        }
        draft.addresses.forEach { address ->
            add(StructuredPostal.CONTENT_ITEM_TYPE) {
                withValue(StructuredPostal.FORMATTED_ADDRESS, address.address)
                withValue(StructuredPostal.TYPE, ContactAssembler.addressTypeCode(address.type))
            }
        }
        draft.birthday?.let { date ->
            add(Event.CONTENT_ITEM_TYPE) {
                withValue(Event.START_DATE, ContactDates.toIso(date))
                withValue(Event.TYPE, Event.TYPE_BIRTHDAY)
            }
        }
        draft.anniversary?.let { date ->
            add(Event.CONTENT_ITEM_TYPE) {
                withValue(Event.START_DATE, ContactDates.toIso(date))
                withValue(Event.TYPE, Event.TYPE_ANNIVERSARY)
            }
        }
        if (draft.note.isNotEmpty()) {
            add(Note.CONTENT_ITEM_TYPE) {
                withValue(Note.NOTE, draft.note)
            }
        }
        return ops
    }

    private fun kindOf(mimeType: String?): DataKind? = when (mimeType) {
        StructuredName.CONTENT_ITEM_TYPE -> DataKind.NAME
        Phone.CONTENT_ITEM_TYPE -> DataKind.PHONE
        Email.CONTENT_ITEM_TYPE -> DataKind.EMAIL
        StructuredPostal.CONTENT_ITEM_TYPE -> DataKind.ADDRESS
        Event.CONTENT_ITEM_TYPE -> DataKind.EVENT
        Note.CONTENT_ITEM_TYPE -> DataKind.NOTE
        Organization.CONTENT_ITEM_TYPE -> DataKind.ORGANIZATION
        else -> null
    }

    private inline fun <T> runCatchingWrite(fallbackMessage: String, block: () -> T): T = try {
        block()
    } catch (e: ContactWriteException) {
        throw e
    } catch (e: SecurityException) {
        throw ContactWriteException("没有修改联系人的权限，请在系统设置中允许后重试", e)
    } catch (e: Exception) {
        throw ContactWriteException(fallbackMessage, e)
    }
}
