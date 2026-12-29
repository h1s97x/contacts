package com.zenkit.contacts.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.zenkit.contacts.domain.format.PhoneFormatter

/** 拨号 / 短信 / 邮件跳转系统应用；没有对应应用时返回 false，由调用方提示。 */
object ContactIntents {

    /** 同套件「电话」应用包名（来自 phone/gradle.properties 的 APP_ID，只读核对）。 */
    const val PHONE_PACKAGE = "com.zenkit.phone"

    /** 拨号结果：交给同套件电话应用 / 回退系统默认拨号器 / 无可用应用。 */
    enum class DialOutcome { PHONE_APP, SYSTEM_DIALER, UNAVAILABLE }

    /**
     * 一律用 ACTION_DIAL（tel: URI）交给拨号应用，不直接 ACTION_CALL 抢拨号。
     * 优先显式打开同套件电话应用；未安装时回退系统默认拨号器；都不可用返回 false。
     */
    fun dial(context: Context, number: String): Boolean = dialDetailed(context, number) != DialOutcome.UNAVAILABLE

    fun dialDetailed(context: Context, number: String): DialOutcome {
        // 用 dialable 保留 *# 与 + 等拨号符号，normalize 只留数字会截断 *#100# 这类服务代码
        val target = PhoneFormatter.dialable(number).ifEmpty { number.trim() }
        if (target.isEmpty()) return DialOutcome.UNAVAILABLE
        val uri = Uri.fromParts("tel", target, null)
        val explicit = Intent(Intent.ACTION_DIAL, uri).setPackage(PHONE_PACKAGE)
        if (start(context, explicit)) return DialOutcome.PHONE_APP
        if (start(context, Intent(Intent.ACTION_DIAL, uri))) return DialOutcome.SYSTEM_DIALER
        return DialOutcome.UNAVAILABLE
    }

    /** 显式打开同套件电话应用的拨号盘（不带号码）；未安装返回 false。 */
    fun openPhoneDialer(context: Context): Boolean =
        start(context, Intent(Intent.ACTION_DIAL).setPackage(PHONE_PACKAGE)) ||
            start(context, Intent(Intent.ACTION_DIAL))

    fun sms(context: Context, number: String, body: String? = null): Boolean {
        val target = PhoneFormatter.normalize(number).ifEmpty { number.trim() }
        if (target.isEmpty()) return false
        val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", target, null))
        if (!body.isNullOrEmpty()) intent.putExtra("sms_body", body)
        return start(context, intent)
    }

    fun email(context: Context, address: String): Boolean {
        val target = address.trim()
        if (target.isEmpty()) return false
        return start(context, Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", target, null)))
    }

    /** 分享单张 vCard：优先 text/x-vcard，没有应用可处理时退回纯文本。 */
    fun shareVCard(context: Context, title: String, vcard: String): Boolean {
        val subject = title.trim().ifEmpty { "联系人" }
        if (sendChooser(context, "text/x-vcard", subject, vcard)) return true
        return sendChooser(context, "text/plain", subject, vcard)
    }

    private fun sendChooser(context: Context, mimeType: String, subject: String, text: String): Boolean {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return start(context, Intent.createChooser(send, "分享联系人"))
    }

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
