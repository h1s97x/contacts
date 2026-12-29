package com.zenkit.contacts.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import com.zenkit.contacts.domain.vcard.VCard
import com.zenkit.contacts.permissions.ContactsPermissions
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.roundToInt

/** ViewModel 依赖的系统能力抽象，便于 JVM 单测注入内存实现。 */
interface ContactsEnvironment {
    fun hasReadPermission(): Boolean
    fun wasPermissionRequested(): Boolean
    fun markPermissionRequested()

    /** 读取用户选择文档的文本内容。 */
    fun readText(uri: String): String

    /** 把文本写入用户选择的目标文档，返回是否写入成功。 */
    fun writeText(uri: String, text: String): Boolean

    /** 读取用户选择的图片并缩放压缩为头像用 JPEG 字节。 */
    fun loadAvatarJpeg(uri: String): ByteArray

    /** 本机私有偏好：布尔设置（显示头像、仅显示有号码等）。 */
    fun getBooleanPref(key: String, defaultValue: Boolean): Boolean = defaultValue

    fun putBooleanPref(key: String, value: Boolean) = Unit

    /** 本机私有偏好的字符串值（我的名片、收藏分组、紧急联系人、医疗信息等 JSON / 文本）。 */
    fun getStringPref(key: String, defaultValue: String = ""): String = defaultValue

    fun putStringPref(key: String, value: String) = Unit
}

class AndroidContactsEnvironment(context: Context) : ContactsEnvironment {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun hasReadPermission(): Boolean = ContactsPermissions.hasRead(appContext)

    override fun wasPermissionRequested(): Boolean = prefs.getBoolean(KEY_PERMISSION_REQUESTED, false)

    override fun markPermissionRequested() {
        prefs.edit().putBoolean(KEY_PERMISSION_REQUESTED, true).apply()
    }

    override fun getBooleanPref(key: String, defaultValue: Boolean): Boolean =
        prefs.getBoolean(key, defaultValue)

    override fun putBooleanPref(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    override fun getStringPref(key: String, defaultValue: String): String =
        prefs.getString(key, defaultValue) ?: defaultValue

    override fun putStringPref(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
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

    override fun loadAvatarJpeg(uri: String): ByteArray {
        val bitmap = decodeScaled(Uri.parse(uri), MAX_AVATAR_PX) ?: throw IOException("无法读取所选图片")
        try {
            val out = ByteArrayOutputStream()
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, AVATAR_QUALITY, out)) throw IOException("无法读取所选图片")
            return out.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    /** 解码并按最长边不超过 [maxSize] 缩放；尺寸非法或解码失败返回 null。 */
    private fun decodeScaled(uri: Uri, maxSize: Int): Bitmap? {
        val resolver = appContext.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(resolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val maxDim = maxOf(w, h)
                if (maxDim > maxSize && maxDim > 0) {
                    val scale = maxSize.toFloat() / maxDim
                    decoder.setTargetSize(
                        (w * scale).roundToInt().coerceAtLeast(1),
                        (h * scale).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxDim / (sample * 2) >= maxSize) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val decodedMax = maxOf(decoded.width, decoded.height)
        if (decodedMax <= maxSize || decodedMax <= 0) return decoded
        val scale = maxSize.toFloat() / decodedMax
        val scaled = Bitmap.createScaledBitmap(
            decoded,
            (decoded.width * scale).roundToInt().coerceAtLeast(1),
            (decoded.height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    companion object {
        const val MAX_IMPORT_BYTES = 16 * 1024 * 1024
        const val MAX_AVATAR_PX = 720
        const val AVATAR_QUALITY = 85
        private const val PREFS_NAME = "contacts_prefs"
        private const val KEY_PERMISSION_REQUESTED = "permission_requested"
    }
}
