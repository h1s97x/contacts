package com.zenkit.contacts.data

import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.AggregationExceptions
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Event
import android.provider.ContactsContract.CommonDataKinds.Im
import android.provider.ContactsContract.CommonDataKinds.Nickname
import android.provider.ContactsContract.CommonDataKinds.Note
import android.provider.ContactsContract.CommonDataKinds.Organization
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.Photo
import android.provider.ContactsContract.CommonDataKinds.Relation
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal
import android.provider.ContactsContract.CommonDataKinds.Website
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import com.zenkit.contacts.domain.date.ContactDates
import com.zenkit.contacts.domain.format.ContactDisplay
import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.ContactSummary
import com.zenkit.contacts.domain.model.MyCard
import com.zenkit.contacts.domain.validation.ContactValidator

/**
 * 基于系统 `ContactsContract` 的联系人读写实现。
 * 读：多次批量查询拼列表摘要；详情按联系人 id 查 Data 行。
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

        // 公司 / 职位：用于「我的群组」的公司分组与名片夹。
        val companyByContact = HashMap<Long, String>()
        val jobTitleByContact = HashMap<Long, String>()
        runCatching {
            resolver.query(
                Data.CONTENT_URI,
                arrayOf(Data.CONTACT_ID, Organization.COMPANY, Organization.TITLE),
                "${Data.MIMETYPE}=?",
                arrayOf(Organization.CONTENT_ITEM_TYPE),
                "${Data.CONTACT_ID} ASC, ${Data._ID} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val company = c.getString(1)?.trim().orEmpty()
                    val title = c.getString(2)?.trim().orEmpty()
                    if (company.isNotEmpty() && !companyByContact.containsKey(id)) companyByContact[id] = company
                    if (title.isNotEmpty() && !jobTitleByContact.containsKey(id)) jobTitleByContact[id] = title
                }
            }
        }

        // 城市与完整地址：城市用于分组，地址用于搜索；兼取 FORMATTED_ADDRESS 并在缺失时拼接省市街道。
        val cityByContact = HashMap<Long, String>()
        val addressesByContact = HashMap<Long, MutableList<String>>()
        runCatching {
            resolver.query(
                Data.CONTENT_URI,
                arrayOf(
                    Data.CONTACT_ID,
                    StructuredPostal.CITY,
                    StructuredPostal.FORMATTED_ADDRESS,
                    StructuredPostal.STREET,
                ),
                "${Data.MIMETYPE}=?",
                arrayOf(StructuredPostal.CONTENT_ITEM_TYPE),
                "${Data.CONTACT_ID} ASC, ${Data._ID} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val city = c.getString(1)?.trim().orEmpty()
                    val formatted = c.getString(2)?.trim().orEmpty()
                    val street = c.getString(3)?.trim().orEmpty()
                    if (city.isNotEmpty() && !cityByContact.containsKey(id)) cityByContact[id] = city
                    val address = formatted.ifEmpty { street }
                    if (address.isNotEmpty() && addressesByContact[id]?.contains(address) != true) {
                        addressesByContact.getOrPut(id) { ArrayList() } += address
                    }
                }
            }
        }

        // 备注：用于搜索。
        val noteByContact = HashMap<Long, String>()
        runCatching {
            resolver.query(
                Data.CONTENT_URI,
                arrayOf(Data.CONTACT_ID, Note.NOTE),
                "${Data.MIMETYPE}=?",
                arrayOf(Note.CONTENT_ITEM_TYPE),
                "${Data.CONTACT_ID} ASC, ${Data._ID} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val note = c.getString(1)?.trim().orEmpty()
                    if (note.isNotEmpty() && !noteByContact.containsKey(id)) noteByContact[id] = note
                }
            }
        }

        // 昵称 / 网站 / 关系 / IM：用于搜索。
        val nicknameByContact = HashMap<Long, String>()
        val websitesByContact = HashMap<Long, MutableList<String>>()
        val relationsByContact = HashMap<Long, MutableList<String>>()
        val imsByContact = HashMap<Long, MutableList<String>>()
        runCatching {
            resolver.query(
                Data.CONTENT_URI,
                arrayOf(Data.CONTACT_ID, Data.MIMETYPE, Data.DATA1),
                "${Data.MIMETYPE} IN (?,?,?,?)",
                arrayOf(
                    Nickname.CONTENT_ITEM_TYPE,
                    Website.CONTENT_ITEM_TYPE,
                    Relation.CONTENT_ITEM_TYPE,
                    Im.CONTENT_ITEM_TYPE,
                ),
                "${Data.CONTACT_ID} ASC, ${Data._ID} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val mime = c.getString(1)
                    val value = c.getString(2)?.trim().orEmpty()
                    if (value.isEmpty()) continue
                    when (mime) {
                        Nickname.CONTENT_ITEM_TYPE -> if (!nicknameByContact.containsKey(id)) nicknameByContact[id] = value
                        Website.CONTENT_ITEM_TYPE -> websitesByContact.getOrPut(id) { ArrayList() } += value
                        Relation.CONTENT_ITEM_TYPE -> relationsByContact.getOrPut(id) { ArrayList() } += value
                        Im.CONTENT_ITEM_TYPE -> imsByContact.getOrPut(id) { ArrayList() } += value
                    }
                }
            }
        }

        // 账号 / 本机 / SIM 标签：用于「我的群组」的账号分组。
        val accountByContact = HashMap<Long, String>()
        runCatching {
            resolver.query(
                RawContacts.CONTENT_URI,
                arrayOf(RawContacts.CONTACT_ID, RawContacts.ACCOUNT_TYPE, RawContacts.ACCOUNT_NAME),
                null,
                null,
                "${RawContacts.CONTACT_ID} ASC, ${RawContacts._ID} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    if (!accountByContact.containsKey(id)) {
                        accountByContact[id] = accountLabelOf(c.getString(1), c.getString(2))
                    }
                }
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
                    company = companyByContact[id],
                    city = cityByContact[id],
                    jobTitle = jobTitleByContact[id],
                    accountLabel = accountByContact[id],
                    addresses = addressesByContact[id].orEmpty(),
                    note = noteByContact[id],
                    nickname = nicknameByContact[id],
                    websites = websitesByContact[id].orEmpty(),
                    relations = relationsByContact[id].orEmpty(),
                    ims = imsByContact[id].orEmpty(),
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
            arrayOf(Data.MIMETYPE, Data.DATA1, Data.DATA2, Data.DATA4, Data.DATA5, Data.DATA6),
            "${Data.CONTACT_ID}=?",
            arrayOf(id.toString()),
            "${Data.MIMETYPE} ASC, ${Data._ID} ASC",
        )?.use { c ->
            val mimeIdx = c.getColumnIndexOrThrow(Data.MIMETYPE)
            val valueIdx = c.getColumnIndexOrThrow(Data.DATA1)
            val typeIdx = c.getColumnIndexOrThrow(Data.DATA2)
            val secondaryIdx = c.getColumnIndexOrThrow(Data.DATA4)
            val protocolIdx = c.getColumnIndexOrThrow(Data.DATA5)
            val customIdx = c.getColumnIndexOrThrow(Data.DATA6)
            while (c.moveToNext()) {
                val kind = kindOf(c.getString(mimeIdx)) ?: continue
                val type = if (c.isNull(typeIdx)) 0 else c.getInt(typeIdx)
                val protocol = if (c.isNull(protocolIdx)) null else c.getInt(protocolIdx)
                rows += RawDataRow(
                    kind = kind,
                    value = c.getString(valueIdx),
                    type = type,
                    secondaryValue = c.getString(secondaryIdx),
                    protocol = protocol,
                    customProtocol = c.getString(customIdx),
                )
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
                Nickname.CONTENT_ITEM_TYPE,
                Website.CONTENT_ITEM_TYPE,
                Relation.CONTENT_ITEM_TYPE,
                Im.CONTENT_ITEM_TYPE,
            )
            // 先清掉本应用管理的资料行（保留头像、群组等其它行）。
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

    override fun loadOwnerCard(): MyCard? = try {
        var profileId: Long? = null
        var name = ""
        var photo: String? = null
        resolver.query(
            ContactsContract.Profile.CONTENT_URI,
            arrayOf(
                ContactsContract.Profile._ID,
                ContactsContract.Profile.DISPLAY_NAME,
                ContactsContract.Profile.PHOTO_URI,
            ),
            null,
            null,
            null,
        )?.use { c ->
            if (c.moveToFirst()) {
                profileId = if (c.isNull(0)) null else c.getLong(0)
                name = c.getString(1)?.trim().orEmpty()
                photo = if (c.isNull(2)) null else c.getString(2)?.takeIf { it.isNotEmpty() }
            }
        }
        val id = profileId
        if (id == null && name.isEmpty()) {
            null
        } else {
            var phone = ""
            var email = ""
            var company = ""
            if (id != null) {
                runCatching {
                    resolver.query(
                        Phone.CONTENT_URI,
                        arrayOf(Phone.NUMBER),
                        "${Phone.CONTACT_ID}=?",
                        arrayOf(id.toString()),
                        "${Phone.IS_SUPER_PRIMARY} DESC, ${Phone._ID} ASC",
                    )?.use { c -> if (c.moveToFirst()) phone = c.getString(0)?.trim().orEmpty() }
                }
                runCatching {
                    resolver.query(
                        Email.CONTENT_URI,
                        arrayOf(Email.ADDRESS),
                        "${Email.CONTACT_ID}=?",
                        arrayOf(id.toString()),
                        "${Email._ID} ASC",
                    )?.use { c -> if (c.moveToFirst()) email = c.getString(0)?.trim().orEmpty() }
                }
                runCatching {
                    resolver.query(
                        Data.CONTENT_URI,
                        arrayOf(Organization.COMPANY),
                        "${Data.CONTACT_ID}=? AND ${Data.MIMETYPE}=?",
                        arrayOf(id.toString(), Organization.CONTENT_ITEM_TYPE),
                        "${Data._ID} ASC",
                    )?.use { c -> if (c.moveToFirst()) company = c.getString(0)?.trim().orEmpty() }
                }
            }
            MyCard(name = name, phone = phone, company = company, email = email, photoUri = photo)
        }
    } catch (_: Exception) {
        null
    }

    override fun loadSimContacts(): List<ContactSummary> {
        val result = ArrayList<ContactSummary>()
        try {
            val uri = Uri.parse("content://icc/adn")
            resolver.query(uri, arrayOf("_id", "name", "number"), null, null, null)?.use { c ->
                val idIdx = c.getColumnIndex("_id")
                val nameIdx = c.getColumnIndex("name")
                val numberIdx = c.getColumnIndex("number")
                var row = 0L
                while (c.moveToNext() && result.size < MAX_SIM_CONTACTS) {
                    row++
                    val number = if (numberIdx >= 0) c.getString(numberIdx)?.trim().orEmpty() else ""
                    val simName = if (nameIdx >= 0) c.getString(nameIdx)?.trim().orEmpty() else ""
                    if (number.isEmpty() && simName.isEmpty()) continue
                    val simId = if (idIdx >= 0 && !c.isNull(idIdx)) c.getLong(idIdx) else row
                    // SIM 联系人用负数 id，与系统通讯录 id 区分，列表里只读展示。
                    val stableId = if (simId >= 0) -(simId + 1) else simId
                    result += ContactSummary(
                        id = stableId,
                        displayName = simName.ifEmpty { PhoneFormatter.format(number) },
                        phones = if (number.isNotEmpty()) listOf(number) else emptyList(),
                        accountLabel = "SIM 卡",
                    )
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return result
    }

    override fun mergeContacts(groups: List<List<Long>>): Int {
        var mergedGroups = 0
        groups.forEach { contactIds ->
            val rawIds = contactIds.flatMap { rawContactIdsOf(it) }.distinct()
            if (rawIds.size < 2) return@forEach
            runCatchingWrite("合并联系人失败") {
                val anchor = rawIds.first()
                val ops = ArrayList<ContentProviderOperation>()
                rawIds.drop(1).forEach { other ->
                    ops += ContentProviderOperation.newUpdate(AggregationExceptions.CONTENT_URI)
                        .withValue(AggregationExceptions.TYPE, AggregationExceptions.TYPE_KEEP_TOGETHER)
                        .withValue(AggregationExceptions.RAW_CONTACT_ID1, anchor)
                        .withValue(AggregationExceptions.RAW_CONTACT_ID2, other)
                        .build()
                }
                if (ops.isNotEmpty()) resolver.applyBatch(ContactsContract.AUTHORITY, ops)
            }
            mergedGroups++
        }
        return mergedGroups
    }

    override fun findContactIdByLookup(lookupKey: String): Long? {
        val key = lookupKey.trim().trim('/')
        if (key.isEmpty()) return null
        return try {
            resolver.query(
                Contacts.CONTENT_URI,
                arrayOf(Contacts._ID),
                "${Contacts.LOOKUP_KEY}=?",
                arrayOf(key),
                null,
            )?.use { c -> if (c.moveToFirst()) c.getLong(0) else null }
        } catch (_: Exception) {
            null
        }
    }

    private fun rawContactIdsOf(contactId: Long): List<Long> {
        val ids = ArrayList<Long>()
        runCatching {
            resolver.query(
                RawContacts.CONTENT_URI,
                arrayOf(RawContacts._ID),
                "${RawContacts.CONTACT_ID}=?",
                arrayOf(contactId.toString()),
                "${RawContacts._ID} ASC",
            )?.use { c -> while (c.moveToNext()) ids += c.getLong(0) }
        }
        return ids
    }

    private fun accountLabelOf(accountType: String?, accountName: String?): String {
        val type = accountType?.trim().orEmpty()
        val name = accountName?.trim().orEmpty()
        return when {
            type.isEmpty() && name.isEmpty() -> "本机"
            type.contains("sim", ignoreCase = true) -> "SIM 卡"
            name.isNotEmpty() -> name
            else -> type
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
        if (draft.nickname.isNotEmpty()) {
            add(Nickname.CONTENT_ITEM_TYPE) {
                withValue(Nickname.NAME, draft.nickname)
                withValue(Nickname.TYPE, Nickname.TYPE_DEFAULT)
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
        draft.websites.forEach { website ->
            add(Website.CONTENT_ITEM_TYPE) {
                withValue(Website.URL, website.url)
                withValue(Website.TYPE, ContactAssembler.websiteTypeCode(website.type))
            }
        }
        draft.relations.forEach { relation ->
            add(Relation.CONTENT_ITEM_TYPE) {
                withValue(Relation.NAME, relation.name)
                withValue(Relation.TYPE, ContactAssembler.relationTypeCode(relation.type))
            }
        }
        draft.ims.forEach { im ->
            add(Im.CONTENT_ITEM_TYPE) {
                withValue(Im.DATA, im.handle)
                withValue(Im.TYPE, Im.TYPE_OTHER)
                withValue(Im.PROTOCOL, ContactAssembler.imProtocolCode(im.type))
                ContactAssembler.imCustomProtocol(im.type)?.let { withValue(Im.CUSTOM_PROTOCOL, it) }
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
        Nickname.CONTENT_ITEM_TYPE -> DataKind.NICKNAME
        Website.CONTENT_ITEM_TYPE -> DataKind.WEBSITE
        Relation.CONTENT_ITEM_TYPE -> DataKind.RELATION
        Im.CONTENT_ITEM_TYPE -> DataKind.IM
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

    private companion object {
        const val MAX_SIM_CONTACTS = 5000
    }
}
