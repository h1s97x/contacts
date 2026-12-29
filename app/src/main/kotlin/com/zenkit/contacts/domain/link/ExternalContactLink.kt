package com.zenkit.contacts.domain.link

/** 外部应用（如「电话」）跳转到联系人详情页的链接解析结果。 */
sealed interface ExternalContactLink {
    data class ById(val id: Long) : ExternalContactLink
    data class ByLookup(val lookupKey: String, val fallbackId: Long? = null) : ExternalContactLink

    companion object {
        const val SCHEME = "zenkitcontact"
        const val CONTACTS_LOOKUP_PREFIX = "content://com.android.contacts/contacts/lookup/"
        const val CONTACTS_ID_PREFIX = "content://com.android.contacts/contacts/"

        /**
         * 支持：
         * - `content://com.android.contacts/contacts/lookup/<lookupKey>[/<id>]`
         * - `content://com.android.contacts/contacts/<id>`
         * - `zenkitcontact://contact/<id>`
         * - `zenkitcontact://contact/lookup/<lookupKey>`
         * - `zenkitcontact://contact?id=<id>` / `?lookup=<key>`
         * 参数缺失或非法返回 null，由调用方回退首页。
         */
        fun parse(uri: String?): ExternalContactLink? {
            val raw = uri?.trim().orEmpty()
            if (raw.isEmpty()) return null
            if (raw.startsWith(CONTACTS_LOOKUP_PREFIX, ignoreCase = true)) {
                return parseLookupPath(raw.substring(CONTACTS_LOOKUP_PREFIX.length))
            }
            if (raw.startsWith(CONTACTS_ID_PREFIX, ignoreCase = true)) {
                val rest = raw.substring(CONTACTS_ID_PREFIX.length).trim('/')
                if (rest.isEmpty() || rest.contains('/')) return null
                return rest.toLongOrNull()?.let { ById(it) }
            }
            val schemePrefix = "$SCHEME://"
            if (!raw.startsWith(schemePrefix, ignoreCase = true)) return null
            val body = raw.substring(schemePrefix.length)
            val path = body.substringBefore('?')
            val query = if (body.contains('?')) body.substringAfter('?') else ""
            val segments = path.split('/').filter { it.isNotEmpty() }
            if (segments.isEmpty() || !segments[0].equals("contact", ignoreCase = true)) return null
            when {
                segments.size == 1 -> {
                    val id = queryParam(query, "id")?.toLongOrNull()
                    if (id != null) return ById(id)
                    val lookup = queryParam(query, "lookup")?.takeIf { it.isNotBlank() }
                    if (lookup != null) return ByLookup(cleanLookup(lookup))
                    return null
                }
                segments[1].equals("lookup", ignoreCase = true) -> {
                    val key = segments.drop(2).joinToString("/")
                    return parseLookupPath(key)
                }
                else -> {
                    val joined = segments.drop(1).joinToString("/")
                    return parseLookupPath(joined)
                }
            }
        }

        private fun parseLookupPath(path: String): ExternalContactLink? {
            val cleaned = path.trim('/')
            if (cleaned.isEmpty()) return null
            val parts = cleaned.split('/')
            val last = parts.last()
            if (parts.size >= 2 && last.all { it.isDigit() }) {
                val key = parts.dropLast(1).joinToString("/")
                if (key.isNotEmpty()) {
                    return ByLookup(lookupKey = decode(key), fallbackId = last.toLongOrNull())
                }
            }
            if (parts.size == 1 && last.all { it.isDigit() } && cleaned.length < 12) {
                // 纯数字路径按 id 处理（兼容 zenkitcontact://contact/<id> 与 lookup 退化为 id 的场景）
                return ById(last.toLong())
            }
            return ByLookup(lookupKey = decode(cleaned))
        }

        private fun cleanLookup(key: String): String = key.trim().trim('/')

        private fun queryParam(query: String, name: String): String? {
            if (query.isEmpty()) return null
            return query.split('&')
                .mapNotNull { part ->
                    val idx = part.indexOf('=')
                    if (idx <= 0) null else part.substring(0, idx) to part.substring(idx + 1)
                }
                .firstOrNull { it.first.equals(name, ignoreCase = true) }
                ?.second
                ?.let { decode(it) }
        }

        private fun decode(value: String): String = try {
            java.net.URLDecoder.decode(value, "UTF-8")
        } catch (_: Exception) {
            value
        }
    }
}
