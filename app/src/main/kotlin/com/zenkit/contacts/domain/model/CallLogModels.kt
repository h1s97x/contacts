package com.zenkit.contacts.domain.model

enum class CallDirection { INCOMING, OUTGOING, MISSED, REJECTED, UNKNOWN }

/** 系统通话记录的一条摘要。 */
data class CallLogEntry(
    val id: Long,
    val number: String,
    val cachedName: String? = null,
    val direction: CallDirection = CallDirection.UNKNOWN,
    val timestampMillis: Long = 0L,
    val durationSeconds: Long = 0L,
    val simLabel: String? = null,
)
