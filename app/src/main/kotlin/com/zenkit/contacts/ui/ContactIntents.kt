package com.zenkit.contacts.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.zenkit.contacts.domain.format.PhoneFormatter

/** 拨号 / 短信 / 邮件跳转系统应用；没有对应应用时返回 false，由调用方提示。 */
object ContactIntents {

    fun dial(context: Context, number: String): Boolean {
        val target = PhoneFormatter.normalize(number).ifEmpty { number.trim() }
        if (target.isEmpty()) return false
        return start(context, Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", target, null)))
    }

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

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
