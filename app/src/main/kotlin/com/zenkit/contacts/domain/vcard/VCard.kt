package com.zenkit.contacts.domain.vcard

import com.zenkit.contacts.domain.date.ContactDates
import com.zenkit.contacts.domain.format.ContactDisplay
import com.zenkit.contacts.domain.model.AddressType
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactAddress
import com.zenkit.contacts.domain.model.ContactDate
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.EmailType
import com.zenkit.contacts.domain.model.PhoneType
import com.zenkit.contacts.domain.validation.ContactValidator
import java.nio.charset.Charset

/**
 * 联系人 vCard 读写（纯 Kotlin，无第三方依赖）。
 *
 * - 写出 vCard 3.0（FN / N / ORG / TITLE / TEL / EMAIL / ADR / BDAY / X-ANNIVERSARY / NOTE），行尾 CRLF；
 * - 读取兼容 2.1 / 3.0 / 4.0 常见写法：折行、Quoted-Printable、`\n` 等转义、带组名前缀的属性、大小写不敏感；
 * - 不解析照片（PHOTO）与未知属性，解析结果经 [ContactValidator.clean] 清洗。
 */
object VCard {

    private const val CRLF = "\r\n"
    private const val MAX_IMPORT_CARDS = 5000

    // ---------- 写出 ----------

    fun write(contact: Contact): String = buildString {
        append("BEGIN:VCARD").append(CRLF)
        append("VERSION:3.0").append(CRLF)
        val display = contact.displayName
        val name = contact.name?.trim()?.takeIf { it.isNotEmpty() }
            ?: display.takeIf { it != ContactDisplay.UNTITLED }
        if (name != null) {
            append("FN:").append(escape(name)).append(CRLF)
            append("N:").append(escape(name)).append(";;;;").append(CRLF)
        }
        contact.company?.trim()?.takeIf { it.isNotEmpty() }?.let {
            append("ORG:").append(escape(it)).append(CRLF)
        }
        contact.jobTitle?.trim()?.takeIf { it.isNotEmpty() }?.let {
            append("TITLE:").append(escape(it)).append(CRLF)
        }
        contact.phones.forEach { phone ->
            val type = when (phone.type) {
                PhoneType.MOBILE -> "CELL"
                PhoneType.HOME -> "HOME"
                PhoneType.WORK -> "WORK"
                PhoneType.OTHER -> "VOICE"
            }
            append("TEL;TYPE=").append(type).append(':').append(escape(phone.number)).append(CRLF)
        }
        contact.emails.forEach { email ->
            val type = when (email.type) {
                EmailType.HOME -> "HOME"
                EmailType.WORK -> "WORK"
                EmailType.OTHER -> "INTERNET"
            }
            append("EMAIL;TYPE=").append(type).append(':').append(escape(email.address)).append(CRLF)
        }
        contact.addresses.forEach { address ->
            val type = when (address.type) {
                AddressType.HOME -> "HOME"
                AddressType.WORK -> "WORK"
                AddressType.OTHER -> "OTHER"
            }
            append("ADR;TYPE=").append(type).append(":;;").append(escape(address.address)).append(";;;;").append(CRLF)
        }
        contact.birthday?.let { append("BDAY:").append(ContactDates.toIso(it)).append(CRLF) }
        contact.anniversary?.let { append("X-ANNIVERSARY:").append(ContactDates.toIso(it)).append(CRLF) }
        contact.note?.trim()?.takeIf { it.isNotEmpty() }?.let {
            append("NOTE:").append(escape(it)).append(CRLF)
        }
        append("END:VCARD").append(CRLF)
    }

    fun writeAll(contacts: List<Contact>): String = buildString {
        contacts.forEach { append(write(it)) }
    }

    private fun escape(value: String): String = buildString {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                ';' -> append("\\;")
                ',' -> append("\\,")
                '\n' -> append("\\n")
                '\r' -> Unit
                else -> append(ch)
            }
        }
    }

    // ---------- 读取 ----------

    /** 字节流转文本：去 UTF-8 BOM，优先按 UTF-8 严格解码，失败时回退 GBK（老式中文 vCard）。 */
    fun decode(bytes: ByteArray): String {
        val start = if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) 3 else 0
        val body = if (start == 0) bytes else bytes.copyOfRange(start, bytes.size)
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
        return try {
            decoder.decode(java.nio.ByteBuffer.wrap(body)).toString()
        } catch (_: java.nio.charset.CharacterCodingException) {
            String(body, Charset.forName("GBK"))
        }
    }

    fun parse(text: String): List<ContactDraft> {
        val result = ArrayList<ContactDraft>()
        var card: CardBuilder? = null
        for (line in logicalLines(text)) {
            if (line.isBlank()) continue
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            val header = line.substring(0, colon)
            val rawValue = line.substring(colon + 1)
            val tokens = splitHeader(header)
            if (tokens.isEmpty()) continue
            val name = tokens.first().substringAfterLast('.').uppercase()
            val params = parseParams(tokens.drop(1))
            if (name == "BEGIN" && rawValue.trim().equals("VCARD", ignoreCase = true)) {
                card = CardBuilder()
                continue
            }
            val current = card ?: continue
            if (name == "END" && rawValue.trim().equals("VCARD", ignoreCase = true)) {
                card = null
                if (result.size >= MAX_IMPORT_CARDS) break
                current.build()?.let { result += it }
                continue
            }
            val value = decodeValue(rawValue, params)
            when (name) {
                "FN" -> if (value.isNotBlank()) current.fn = value
                "N" -> if (value.isNotBlank() && current.n == null) {
                    current.n = value.split(';')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        // N: 姓;名;... 常见中文名片把全名放在姓里，英文名片姓、名分列
                        .let { parts -> if (parts.size >= 2) "${parts[1]} ${parts[0]}" else parts.joinToString(" ") }
                        .trim()
                }
                "ORG" -> if (current.company == null) current.company = value.substringBefore(';').trim()
                "TITLE" -> if (current.jobTitle == null) current.jobTitle = value.trim()
                "TEL" -> {
                    val number = value.trim()
                    if (number.isNotEmpty()) {
                        val type = when (paramType(params)) {
                            "CELL" -> PhoneType.MOBILE
                            "HOME" -> PhoneType.HOME
                            "WORK" -> PhoneType.WORK
                            else -> PhoneType.OTHER
                        }
                        current.phones += ContactPhone(number, type)
                    }
                }
                "EMAIL" -> {
                    val address = value.trim()
                    if (address.isNotEmpty()) {
                        val type = when (paramType(params)) {
                            "HOME" -> EmailType.HOME
                            "WORK" -> EmailType.WORK
                            else -> EmailType.OTHER
                        }
                        current.emails += ContactEmail(address, type)
                    }
                }
                "ADR" -> {
                    val formatted = value.split(';')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .joinToString(" ")
                    if (formatted.isNotEmpty()) {
                        val type = when (paramType(params)) {
                            "HOME" -> AddressType.HOME
                            "WORK" -> AddressType.WORK
                            else -> AddressType.OTHER
                        }
                        current.addresses += ContactAddress(formatted, type)
                    }
                }
                "BDAY" -> if (current.birthday == null) current.birthday = parseDate(value)
                "ANNIVERSARY", "X-ANNIVERSARY" -> if (current.anniversary == null) current.anniversary = parseDate(value)
                "NOTE" -> if (value.isNotBlank()) {
                    current.note = current.note?.let { "$it\n$value" } ?: value
                }
            }
        }
        // 容错：缺少 END:VCARD 的残缺名片也尝试收下（仍遵守导入张数上限）
        if (result.size < MAX_IMPORT_CARDS) card?.build()?.let { result += it }
        return result
    }

    private class CardBuilder {
        var fn: String? = null
        var n: String? = null
        var company: String? = null
        var jobTitle: String? = null
        val phones = ArrayList<ContactPhone>()
        val emails = ArrayList<ContactEmail>()
        val addresses = ArrayList<ContactAddress>()
        var birthday: ContactDate? = null
        var anniversary: ContactDate? = null
        var note: String? = null

        fun build(): ContactDraft? {
            val name = (fn?.trim()?.takeIf { it.isNotEmpty() } ?: n?.trim().orEmpty()).orEmpty()
            val draft = ContactDraft(
                name = name,
                company = company.orEmpty(),
                jobTitle = jobTitle.orEmpty(),
                phones = phones,
                emails = emails,
                addresses = addresses,
                birthday = birthday,
                anniversary = anniversary,
                note = note.orEmpty(),
            )
            val cleaned = ContactValidator.clean(draft)
            val empty = cleaned.name.isEmpty() && cleaned.company.isEmpty() && cleaned.phones.isEmpty() &&
                cleaned.emails.isEmpty() && cleaned.addresses.isEmpty() && cleaned.birthday == null &&
                cleaned.anniversary == null && cleaned.note.isEmpty() && cleaned.jobTitle.isEmpty()
            return if (empty) null else cleaned
        }
    }

    /** 展开折行（CRLF / LF / CR），并拼接 Quoted-Printable 软换行（行尾 `=`）。 */
    private fun logicalLines(text: String): List<String> {
        val raw = text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val logical = ArrayList<String>()
        var i = 0
        while (i < raw.size) {
            var line = raw[i]
            i += 1
            if (line.isEmpty()) continue
            while (i < raw.size && raw[i].isNotEmpty() && (raw[i][0] == ' ' || raw[i][0] == '\t')) {
                line += raw[i].substring(1)
                i += 1
            }
            val upper = line.uppercase()
            if (upper.contains("QUOTED-PRINTABLE") || upper.contains("ENCODING=Q")) {
                while (line.endsWith("=") && i < raw.size) {
                    line = line.dropLast(1) + raw[i]
                    i += 1
                }
            }
            logical += line
        }
        return logical
    }

    /** 按分号切属性头，忽略引号内的分号（如 `ADR;TYPE="HOME;X"`）。 */
    private fun splitHeader(header: String): List<String> {
        val parts = ArrayList<String>()
        val sb = StringBuilder()
        var quoted = false
        for (ch in header) {
            when {
                ch == '"' -> quoted = !quoted
                ch == ';' && !quoted -> {
                    parts += sb.toString()
                    sb.setLength(0)
                }
                else -> sb.append(ch)
            }
        }
        parts += sb.toString()
        return parts
    }

    private fun parseParams(tokens: List<String>): Map<String, List<String>> {
        val map = HashMap<String, MutableList<String>>()
        tokens.forEach { token ->
            val eq = token.indexOf('=')
            if (eq < 0) {
                val key = token.trim().uppercase()
                if (key.isNotEmpty()) map.getOrPut("TYPE") { ArrayList() } += key
            } else {
                val key = token.substring(0, eq).trim().uppercase()
                val values = token.substring(eq + 1)
                    .split(',')
                    .map { it.trim().trim('"').uppercase() }
                    .filter { it.isNotEmpty() }
                map.getOrPut(key) { ArrayList() } += values
            }
        }
        return map
    }

    private fun paramType(params: Map<String, List<String>>): String =
        params["TYPE"]?.firstOrNull()?.uppercase().orEmpty()

    private fun decodeValue(raw: String, params: Map<String, List<String>>): String {
        val encoding = params["ENCODING"]?.firstOrNull().orEmpty()
        val decoded = if (encoding == "QUOTED-PRINTABLE" || encoding == "Q") {
            val charset = runCatching { Charset.forName(params["CHARSET"]?.firstOrNull() ?: "UTF-8") }
                .getOrDefault(Charsets.UTF_8)
            String(decodeQuotedPrintable(raw), charset)
        } else {
            raw
        }
        return unescape(decoded)
    }

    private fun decodeQuotedPrintable(text: String): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (ch == '=' && i + 2 < text.length) {
                val hex = text.substring(i + 1, i + 3)
                val value = hex.toIntOrNull(16)
                if (value != null) {
                    out.write(value)
                    i += 3
                    continue
                }
            }
            if (ch.code < 0x80) {
                out.write(ch.code)
            } else {
                // 非 ASCII 字符按 UTF-8 写出，交给目标字符集兼容处理
                out.write(ch.toString().toByteArray(Charsets.UTF_8))
            }
            i += 1
        }
        return out.toByteArray()
    }

    private fun unescape(value: String): String = buildString {
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (val next = value[i + 1]) {
                    'n', 'N' -> append('\n')
                    '\\' -> append('\\')
                    ';' -> append(';')
                    ',' -> append(',')
                    else -> {
                        append('\\')
                        append(next)
                    }
                }
                i += 2
            } else {
                append(ch)
                i += 1
            }
        }
    }

    private fun parseDate(raw: String): ContactDate? {
        var text = raw.trim()
        if (text.isEmpty()) return null
        // 去掉 vCard 4.0 的类型前缀或时间部分
        if (text.contains('T')) text = text.substringBefore('T')
        if (text.startsWith("DATE:", ignoreCase = true)) text = text.substring(5)
        text = text.trim()
        ContactDates.parse(text)?.let { return it }
        if (text.startsWith("--") && text.length == 6 && text.substring(2).all { it.isDigit() }) {
            return ContactDate(null, text.substring(2, 4).toInt(), text.substring(4, 6).toInt())
                .takeIf { ContactDates.isValid(it) }
        }
        if (text.length == 8 && text.all { it.isDigit() }) {
            return ContactDate(text.substring(0, 4).toInt(), text.substring(4, 6).toInt(), text.substring(6, 8).toInt())
                .takeIf { ContactDates.isValid(it) }
        }
        if (text.length == 4 && text.all { it.isDigit() }) {
            return ContactDate(null, text.substring(0, 2).toInt(), text.substring(2, 4).toInt())
                .takeIf { ContactDates.isValid(it) }
        }
        return null
    }
}
