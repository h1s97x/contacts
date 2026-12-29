package com.zenkit.contacts.ui

import android.content.Context
import android.net.Uri
import com.zenkit.contacts.domain.vcard.VCard
import com.zenkit.contacts.permissions.ContactsPermissions
import java.io.ByteArrayOutputStream
import java.io.IOException

/** ViewModel 依赖的系统能力抽象，便于 JVM 单测注入内存实现。 */
interface ContactsEnvironment {
    fun hasReadPermission(): Boolean
    fun wasPermissionRequested(): Boolean
    fun markPermissionRequested()

    /** 读取用户选择文档的文本内容。 */
    fun readText(uri: String): String

    /** 把文本写入用户选择的目标文档，返回是否写入成功。 */
    fun writeText(uri: String, text: String): Boolean
}

class AndroidContactsEnvironment(context: Context) : ContactsEnvironment {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun hasReadPermission(): Boolean = ContactsPermissions.hasRead(appContext)

    override fun wasPermissionRequested(): Boolean = prefs.getBoolean(KEY_PERMISSION_REQUESTED, false)

    override fun markPermissionRequested() {
        prefs.edit().putBoolean(KEY_PERMISSION_REQUESTED, true).apply()
    }

    override fun readText(uri: String): String {
        val stream = appContext.contentResolver.openInputStream(Uri.parse(uri))
            ?: throw IOException("无法打开所选文件")
        val bytes = stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_IMPORT_BYTES) throw IOException("文件过大")
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
        return VCard.decode(bytes)
    }

    override fun writeText(uri: String, text: String): Boolean {
        val stream = appContext.contentResolver.openOutputStream(Uri.parse(uri), "wt") ?: return false
        stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
        return true
    }

    companion object {
        const val MAX_IMPORT_BYTES = 16 * 1024 * 1024
        private const val PREFS_NAME = "contacts_prefs"
        private const val KEY_PERMISSION_REQUESTED = "permission_requested"
    }
}
