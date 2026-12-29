package com.zenkit.contacts.domain.model

/** 我的名片（机主资料）：优先读系统 Profile，用户可在本应用内改写并保存在本机。 */
data class MyCard(
    val name: String = "",
    val phone: String = "",
    val company: String = "",
    val email: String = "",
    val photoUri: String? = null,
) {
    val isEmpty: Boolean get() = name.isBlank() && phone.isBlank() && company.isBlank() && email.isBlank()
}

/** 紧急联系人（仅保存在本机私有偏好中，不写入系统通讯录）。 */
data class EmergencyInfo(
    val name: String = "",
    val relation: String = "",
    val phone: String = "",
) {
    val isEmpty: Boolean get() = name.isBlank() && relation.isBlank() && phone.isBlank()
}

/** 医疗信息（仅保存在本机私有偏好中）。 */
data class MedicalInfo(
    val bloodType: String = "",
    val allergies: String = "",
    val conditions: String = "",
    val medications: String = "",
    val note: String = "",
) {
    val isEmpty: Boolean get() = bloodType.isBlank() && allergies.isBlank() &&
        conditions.isBlank() && medications.isBlank() && note.isBlank()
}
