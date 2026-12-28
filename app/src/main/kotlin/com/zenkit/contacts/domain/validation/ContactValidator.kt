package com.zenkit.contacts.domain.validation

import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactPhone

data class ContactValidation(
    val nameError: String? = null,
    val companyError: String? = null,
    val jobTitleError: String? = null,
    val phoneErrors: List<String> = emptyList(),
    val emailErrors: List<String> = emptyList(),
    val noteError: String? = null,
    val generalError: String? = null,
) {
    val isValid: Boolean
        get() = nameError == null && companyError == null && jobTitleError == null &&
            phoneErrors.all { it.isEmpty() } && emailErrors.all { it.isEmpty() } &&
            noteError == null && generalError == null

    fun phoneError(index: Int): String? = phoneErrors.getOrNull(index)?.takeIf { it.isNotEmpty() }

    fun emailError(index: Int): String? = emailErrors.getOrNull(index)?.takeIf { it.isNotEmpty() }

    companion object {
        val NONE = ContactValidation()
    }
}

object ContactValidator {

    const val MAX_NAME = 60
    const val MAX_COMPANY = 100
    const val MAX_TITLE = 100
    const val MAX_NOTE = 2000

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    /** 清洗草稿：去首尾空白、丢弃空白行、按规范化号码去重。 */
    fun clean(draft: ContactDraft): ContactDraft {
        val seenPhones = HashSet<String>()
        val phones = draft.phones
            .map { it.copy(number = it.number.trim()) }
            .filter { it.number.isNotEmpty() }
            .filter { seenPhones.add(PhoneFormatter.canonicalKey(it.number)) }
        return draft.copy(
            name = draft.name.trim(),
            company = draft.company.trim(),
            jobTitle = draft.jobTitle.trim(),
            phones = phones,
            emails = draft.emails
                .map { it.copy(address = it.address.trim()) }
                .filter { it.address.isNotEmpty() },
            addresses = draft.addresses
                .map { it.copy(address = it.address.trim()) }
                .filter { it.address.isNotEmpty() },
            note = draft.note.trim(),
        )
    }

    fun validate(draft: ContactDraft): ContactValidation {
        val cleaned = clean(draft)
        val nameError = if (cleaned.name.length > MAX_NAME) "姓名过长（最多 $MAX_NAME 字）" else null
        val companyError = if (cleaned.company.length > MAX_COMPANY) "公司名称过长（最多 $MAX_COMPANY 字）" else null
        val jobTitleError = if (cleaned.jobTitle.length > MAX_TITLE) "职位过长（最多 $MAX_TITLE 字）" else null
        val noteError = if (cleaned.note.length > MAX_NOTE) "备注过长（最多 $MAX_NOTE 字）" else null

        val phoneErrors = draft.phones.map { phone ->
            val number = phone.number.trim()
            when {
                number.isEmpty() -> ""
                !PhoneFormatter.isValid(number) -> "电话号码格式不正确"
                else -> ""
            }
        }
        val emailErrors = draft.emails.map { email ->
            val address = email.address.trim()
            when {
                address.isEmpty() -> ""
                !EMAIL_REGEX.matches(address) -> "邮箱格式不正确"
                else -> ""
            }
        }

        val hasPhone = cleaned.phones.any { PhoneFormatter.isValid(it.number) }
        val hasEmail = cleaned.emails.any { EMAIL_REGEX.matches(it.address) }
        val generalError = if (cleaned.name.isEmpty() && !hasPhone && !hasEmail) {
            "请填写姓名，或至少填写一个电话号码或邮箱"
        } else {
            null
        }
        return ContactValidation(
            nameError = nameError,
            companyError = companyError,
            jobTitleError = jobTitleError,
            phoneErrors = phoneErrors,
            emailErrors = emailErrors,
            noteError = noteError,
            generalError = generalError,
        )
    }

    fun isValidEmail(address: String): Boolean = EMAIL_REGEX.matches(address.trim())
}
