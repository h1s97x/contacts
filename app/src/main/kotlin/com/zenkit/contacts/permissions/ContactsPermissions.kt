package com.zenkit.contacts.permissions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings

object ContactsPermissions {

    const val READ = Manifest.permission.READ_CONTACTS
    const val WRITE = Manifest.permission.WRITE_CONTACTS
    val ALL = arrayOf(READ, WRITE)

    fun hasRead(context: Context): Boolean = granted(context, READ)

    fun hasWrite(context: Context): Boolean = granted(context, WRITE)

    fun hasAll(context: Context): Boolean = hasRead(context) && hasWrite(context)

    fun openAppSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // 部分定制系统没有应用详情页，忽略即可。
        }
    }

    private fun granted(context: Context, permission: String): Boolean =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
}
