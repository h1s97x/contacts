package com.zenkit.contacts.data

import com.zenkit.contacts.domain.date.ContactDates
import com.zenkit.contacts.domain.model.AddressType
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactAddress
import com.zenkit.contacts.domain.model.ContactDate
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.EmailType
import com.zenkit.contacts.domain.model.PhoneType

/** 通讯录 Data 表中与联系人资料相关的数据类型。 */
enum class DataKind {
    NAME,
    PHONE,
    EMAIL,
    ADDRESS,
    EVENT,
    NOTE,
    ORGANIZATION,
}

/** 从 `ContactsContract.Data` 读出的一行；[value] 对应 DATA1，[secondaryValue] 对应 DATA4。 */
data class RawDataRow(
    val kind: DataKind,
    val value: String? = null,
    val type: Int = 0,
    val secondaryValue: String? = null,
)

/**
 * 把 Data 行装配成领域模型。纯 Kotlin，方便单测；
 * 类型常量与 `ContactsContract.CommonDataKinds` 保持一致（不直接引用 Android 常量）。
 */
object ContactAssembler {

    const val EVENT_ANNIVERSARY = 1
    const val EVENT_BIRTHDAY = 3

    const val PHONE_HOME = 1
    const val PHONE_MOBILE = 2
    const val PHONE_WORK = 3
    const val PHONE_OTHER = 7

    const val EMAIL_HOME = 1
    const val EMAIL_WORK = 2
    const val EMAIL_OTHER = 3

    const val ADDRESS_HOME = 1
    const val ADDRESS_WORK = 2
    const val ADDRESS_OTHER = 3

    fun phoneType(type: Int): PhoneType = when (type) {
        PHONE_MOBILE -> PhoneType.MOBILE
        PHONE_HOME -> PhoneType.HOME
        PHONE_WORK -> PhoneType.WORK
        else -> PhoneType.OTHER
    }

    fun phoneTypeCode(type: PhoneType): Int = when (type) {
        PhoneType.MOBILE -> PHONE_MOBILE
        PhoneType.HOME -> PHONE_HOME
        PhoneType.WORK -> PHONE_WORK
        PhoneType.OTHER -> PHONE_OTHER
    }

    fun emailType(type: Int): EmailType = when (type) {
        EMAIL_HOME -> EmailType.HOME
        EMAIL_WORK -> EmailType.WORK
        else -> EmailType.OTHER
    }

    fun emailTypeCode(type: EmailType): Int = when (type) {
        EmailType.HOME -> EMAIL_HOME
        EmailType.WORK -> EMAIL_WORK
        EmailType.OTHER -> EMAIL_OTHER
    }

    fun addressType(type: Int): AddressType = when (type) {
        ADDRESS_HOME -> AddressType.HOME
        ADDRESS_WORK -> AddressType.WORK
        else -> AddressType.OTHER
    }

    fun addressTypeCode(type: AddressType): Int = when (type) {
        AddressType.HOME -> ADDRESS_HOME
        AddressType.WORK -> ADDRESS_WORK
        AddressType.OTHER -> ADDRESS_OTHER
    }

    /** 同类型多条时取第一条非空值；未知事件类型（如其他纪念日）忽略。 */
    fun assemble(
        id: Long,
        photoUri: String?,
        starred: Boolean,
        rows: List<RawDataRow>,
    ): Contact {
        var name: String? = null
        var company: String? = null
        var jobTitle: String? = null
        var birthday: ContactDate? = null
        var anniversary: ContactDate? = null
        var note: String? = null
        val phones = ArrayList<ContactPhone>()
        val emails = ArrayList<ContactEmail>()
        val addresses = ArrayList<ContactAddress>()

        rows.forEach { row ->
            val value = row.value?.trim().orEmpty()
            when (row.kind) {
                DataKind.NAME -> if (name == null && value.isNotEmpty()) name = value
                DataKind.ORGANIZATION -> {
                    if (company == null && value.isNotEmpty()) company = value
                    val title = row.secondaryValue?.trim().orEmpty()
                    if (jobTitle == null && title.isNotEmpty()) jobTitle = title
                }
                DataKind.PHONE -> if (value.isNotEmpty()) phones += ContactPhone(value, phoneType(row.type))
                DataKind.EMAIL -> if (value.isNotEmpty()) emails += ContactEmail(value, emailType(row.type))
                DataKind.ADDRESS -> if (value.isNotEmpty()) addresses += ContactAddress(value, addressType(row.type))
                DataKind.EVENT -> {
                    val date = ContactDates.parse(value) ?: return@forEach
                    when (row.type) {
                        EVENT_BIRTHDAY -> if (birthday == null) birthday = date
                        EVENT_ANNIVERSARY -> if (anniversary == null) anniversary = date
                    }
                }
                DataKind.NOTE -> if (note == null && row.value?.isNotBlank() == true) note = row.value.trim()
            }
        }

        return Contact(
            id = id,
            name = name,
            company = company,
            jobTitle = jobTitle,
            phones = phones,
            emails = emails,
            addresses = addresses,
            birthday = birthday,
            anniversary = anniversary,
            note = note,
            photoUri = photoUri,
            starred = starred,
        )
    }
}
