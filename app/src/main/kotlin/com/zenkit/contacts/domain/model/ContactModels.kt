package com.zenkit.contacts.domain.model

import com.zenkit.contacts.domain.format.ContactDisplay

enum class PhoneType(val displayName: String) {
    MOBILE("手机"),
    HOME("住宅"),
    WORK("工作"),
    FAX_WORK("工作传真"),
    FAX_HOME("住宅传真"),
    PAGER("寻呼机"),
    CALLBACK("回拨"),
    OTHER("其他"),
}

enum class EmailType(val displayName: String) {
    HOME("个人"),
    WORK("工作"),
    OTHER("其他"),
}

enum class AddressType(val displayName: String) {
    HOME("住宅"),
    WORK("工作"),
    OTHER("其他"),
}

enum class WebsiteType(val displayName: String) {
    HOMEPAGE("主页"),
    WORK("工作"),
    BLOG("博客"),
    OTHER("其他"),
}

enum class RelationType(val displayName: String) {
    PARENT("父母"),
    CHILD("子女"),
    FRIEND("朋友"),
    MANAGER("上级"),
    RELATIVE("亲属"),
    OTHER("其他"),
}

enum class ImType(val displayName: String) {
    QQ("QQ"),
    WECHAT("微信"),
    SKYPE("Skype"),
    OTHER("其他"),
}

data class ContactPhone(val number: String = "", val type: PhoneType = PhoneType.MOBILE)

data class ContactWebsite(val url: String = "", val type: WebsiteType = WebsiteType.HOMEPAGE)

data class ContactRelation(val name: String = "", val type: RelationType = RelationType.OTHER)

data class ContactIm(val handle: String = "", val type: ImType = ImType.OTHER)

data class ContactEmail(val address: String = "", val type: EmailType = EmailType.OTHER)

data class ContactAddress(val address: String = "", val type: AddressType = AddressType.HOME)

/** 生日/纪念日；[year] 为 null 表示只记月日（对应 provider 的 `--MM-DD` 格式）。 */
data class ContactDate(val year: Int?, val month: Int, val day: Int)

/**
 * 联系人完整信息（对应一个聚合联系人）。
 * [displayName] / [initials] / [subtitle] 为派生展示字段，避免各层重复拼接。
 */
data class Contact(
    val id: Long,
    val name: String? = null,
    val company: String? = null,
    val jobTitle: String? = null,
    val phones: List<ContactPhone> = emptyList(),
    val emails: List<ContactEmail> = emptyList(),
    val addresses: List<ContactAddress> = emptyList(),
    val birthday: ContactDate? = null,
    val anniversary: ContactDate? = null,
    val note: String? = null,
    val photoUri: String? = null,
    val starred: Boolean = false,
    val nickname: String? = null,
    val websites: List<ContactWebsite> = emptyList(),
    val relations: List<ContactRelation> = emptyList(),
    val ims: List<ContactIm> = emptyList(),
) {
    val displayName: String get() = ContactDisplay.displayName(this)
    val initials: String get() = ContactDisplay.initials(displayName)
    val subtitle: String? get() = ContactDisplay.subtitle(company, jobTitle)
    val primaryPhone: ContactPhone? get() = phones.firstOrNull()
}

/** 列表页使用的轻量模型：只含列表展示、分组、搜索所需字段。 */
data class ContactSummary(
    val id: Long,
    val displayName: String,
    val phones: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val photoUri: String? = null,
    val starred: Boolean = false,
    val company: String? = null,
    val city: String? = null,
    val jobTitle: String? = null,
    val accountLabel: String? = null,
    val addresses: List<String> = emptyList(),
    val note: String? = null,
    val nickname: String? = null,
    val websites: List<String> = emptyList(),
    val relations: List<String> = emptyList(),
    val ims: List<String> = emptyList(),
) {
    val primaryPhone: String? get() = phones.firstOrNull()
}

/** 新建/编辑表单模型；[id] 为 null 表示新建。 */
data class ContactDraft(
    val id: Long? = null,
    val name: String = "",
    val company: String = "",
    val jobTitle: String = "",
    val phones: List<ContactPhone> = emptyList(),
    val emails: List<ContactEmail> = emptyList(),
    val addresses: List<ContactAddress> = emptyList(),
    val birthday: ContactDate? = null,
    val anniversary: ContactDate? = null,
    val note: String = "",
    val photoUri: String? = null,
    val nickname: String = "",
    val websites: List<ContactWebsite> = emptyList(),
    val relations: List<ContactRelation> = emptyList(),
    val ims: List<ContactIm> = emptyList(),
) {
    companion object {
        fun from(contact: Contact): ContactDraft = ContactDraft(
            id = contact.id,
            name = contact.name.orEmpty(),
            company = contact.company.orEmpty(),
            jobTitle = contact.jobTitle.orEmpty(),
            phones = contact.phones,
            emails = contact.emails,
            addresses = contact.addresses,
            birthday = contact.birthday,
            anniversary = contact.anniversary,
            note = contact.note.orEmpty(),
            photoUri = contact.photoUri,
            nickname = contact.nickname.orEmpty(),
            websites = contact.websites,
            relations = contact.relations,
            ims = contact.ims,
        )
    }
}
