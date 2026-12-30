package com.zenkit.contacts.data

import com.zenkit.contacts.domain.date.ContactDates
import com.zenkit.contacts.domain.model.AddressType
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactAddress
import com.zenkit.contacts.domain.model.ContactDate
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactIm
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.ContactRelation
import com.zenkit.contacts.domain.model.ContactWebsite
import com.zenkit.contacts.domain.model.EmailType
import com.zenkit.contacts.domain.model.ImType
import com.zenkit.contacts.domain.model.PhoneType
import com.zenkit.contacts.domain.model.RelationType
import com.zenkit.contacts.domain.model.WebsiteType

/** 通讯录 Data 表中与联系人资料相关的数据类型。 */
enum class DataKind {
    NAME,
    PHONE,
    EMAIL,
    ADDRESS,
    EVENT,
    NOTE,
    ORGANIZATION,
    NICKNAME,
    WEBSITE,
    RELATION,
    IM,
}

/**
 * 从 `ContactsContract.Data` 读出的一行：`value` 对应 DATA1，`type` 对应 DATA2，
 * `secondaryValue` 对应 DATA4，`protocol` 对应 DATA5，`customProtocol` 对应 DATA6。
 */
data class RawDataRow(
    val kind: DataKind,
    val value: String? = null,
    val type: Int = 0,
    val secondaryValue: String? = null,
    val protocol: Int? = null,
    val customProtocol: String? = null,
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
    const val PHONE_FAX_WORK = 4
    const val PHONE_FAX_HOME = 5
    const val PHONE_PAGER = 6
    const val PHONE_OTHER = 7
    const val PHONE_CALLBACK = 8

    const val EMAIL_HOME = 1
    const val EMAIL_WORK = 2
    const val EMAIL_OTHER = 3

    const val ADDRESS_HOME = 1
    const val ADDRESS_WORK = 2
    const val ADDRESS_OTHER = 3

    const val WEBSITE_HOMEPAGE = 1
    const val WEBSITE_BLOG = 2
    const val WEBSITE_WORK = 5
    const val WEBSITE_OTHER = 7

    const val RELATION_CUSTOM = 0
    const val RELATION_CHILD = 3
    const val RELATION_FRIEND = 6
    const val RELATION_MANAGER = 7
    const val RELATION_PARENT = 9
    const val RELATION_RELATIVE = 12

    const val IM_OTHER = 0
    const val IM_SKYPE = 3
    const val IM_QQ = 4
    const val IM_CUSTOM = -1
    const val IM_CUSTOM_WECHAT = "微信"

    fun phoneType(type: Int): PhoneType = when (type) {
        PHONE_MOBILE -> PhoneType.MOBILE
        PHONE_HOME -> PhoneType.HOME
        PHONE_WORK -> PhoneType.WORK
        PHONE_FAX_WORK -> PhoneType.FAX_WORK
        PHONE_FAX_HOME -> PhoneType.FAX_HOME
        PHONE_PAGER -> PhoneType.PAGER
        PHONE_CALLBACK -> PhoneType.CALLBACK
        else -> PhoneType.OTHER
    }

    fun phoneTypeCode(type: PhoneType): Int = when (type) {
        PhoneType.MOBILE -> PHONE_MOBILE
        PhoneType.HOME -> PHONE_HOME
        PhoneType.WORK -> PHONE_WORK
        PhoneType.FAX_WORK -> PHONE_FAX_WORK
        PhoneType.FAX_HOME -> PHONE_FAX_HOME
        PhoneType.PAGER -> PHONE_PAGER
        PhoneType.CALLBACK -> PHONE_CALLBACK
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

    fun websiteType(type: Int): WebsiteType = when (type) {
        WEBSITE_HOMEPAGE -> WebsiteType.HOMEPAGE
        WEBSITE_BLOG -> WebsiteType.BLOG
        WEBSITE_WORK -> WebsiteType.WORK
        else -> WebsiteType.OTHER
    }

    fun websiteTypeCode(type: WebsiteType): Int = when (type) {
        WebsiteType.HOMEPAGE -> WEBSITE_HOMEPAGE
        WebsiteType.BLOG -> WEBSITE_BLOG
        WebsiteType.WORK -> WEBSITE_WORK
        WebsiteType.OTHER -> WEBSITE_OTHER
    }

    fun relationType(type: Int): RelationType = when (type) {
        RELATION_PARENT -> RelationType.PARENT
        RELATION_CHILD -> RelationType.CHILD
        RELATION_FRIEND -> RelationType.FRIEND
        RELATION_MANAGER -> RelationType.MANAGER
        RELATION_RELATIVE -> RelationType.RELATIVE
        else -> RelationType.OTHER
    }

    fun relationTypeCode(type: RelationType): Int = when (type) {
        RelationType.PARENT -> RELATION_PARENT
        RelationType.CHILD -> RELATION_CHILD
        RelationType.FRIEND -> RELATION_FRIEND
        RelationType.MANAGER -> RELATION_MANAGER
        RelationType.RELATIVE -> RELATION_RELATIVE
        RelationType.OTHER -> RELATION_CUSTOM
    }

    fun imType(protocol: Int?, customProtocol: String?): ImType = when (protocol) {
        IM_QQ -> ImType.QQ
        IM_SKYPE -> ImType.SKYPE
        IM_CUSTOM -> if (customProtocol?.trim().equals(IM_CUSTOM_WECHAT, ignoreCase = true) == true) {
            ImType.WECHAT
        } else {
            ImType.OTHER
        }
        else -> ImType.OTHER
    }

    fun imProtocolCode(type: ImType): Int = when (type) {
        ImType.QQ -> IM_QQ
        ImType.SKYPE -> IM_SKYPE
        ImType.WECHAT -> IM_CUSTOM
        ImType.OTHER -> IM_OTHER
    }

    fun imCustomProtocol(type: ImType): String? = when (type) {
        ImType.WECHAT -> IM_CUSTOM_WECHAT
        else -> null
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
        var nickname: String? = null
        val phones = ArrayList<ContactPhone>()
        val emails = ArrayList<ContactEmail>()
        val addresses = ArrayList<ContactAddress>()
        val websites = ArrayList<ContactWebsite>()
        val relations = ArrayList<ContactRelation>()
        val ims = ArrayList<ContactIm>()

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
                DataKind.NICKNAME -> if (nickname == null && value.isNotEmpty()) nickname = value
                DataKind.WEBSITE -> if (value.isNotEmpty()) websites += ContactWebsite(value, websiteType(row.type))
                DataKind.RELATION -> if (value.isNotEmpty()) relations += ContactRelation(value, relationType(row.type))
                DataKind.IM -> if (value.isNotEmpty()) {
                    ims += ContactIm(value, imType(row.protocol, row.customProtocol))
                }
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
            nickname = nickname,
            websites = websites,
            relations = relations,
            ims = ims,
        )
    }
}
