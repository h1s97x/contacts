package com.zenkit.contacts.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import android.telephony.TelephonyManager
import com.zenkit.contacts.domain.model.CallDirection
import com.zenkit.contacts.domain.model.CallLogEntry
import com.zenkit.contacts.ui.CallLogSource

/** 读取系统 CallLog 与运营商名称；不建本地数据库副本，只做内存读取。 */
class AndroidCallLogSource(context: Context) : CallLogSource {

    private val appContext = context.applicationContext

    override fun hasReadPermission(): Boolean =
        appContext.checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    override fun wasPermissionRequested(): Boolean =
        prefs().getBoolean(KEY_REQUESTED, false)

    override fun markPermissionRequested() {
        prefs().edit().putBoolean(KEY_REQUESTED, true).apply()
    }

    override fun loadCalls(limit: Int): List<CallLogEntry> {
        if (!hasReadPermission()) return emptyList()
        val result = ArrayList<CallLogEntry>()
        try {
            appContext.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(
                    CallLog.Calls._ID,
                    CallLog.Calls.NUMBER,
                    CallLog.Calls.CACHED_NAME,
                    CallLog.Calls.TYPE,
                    CallLog.Calls.DATE,
                    CallLog.Calls.DURATION,
                    CallLog.Calls.PHONE_ACCOUNT_ID,
                ),
                null,
                null,
                "${CallLog.Calls.DATE} DESC",
            )?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(CallLog.Calls._ID)
                val numberIdx = c.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                val nameIdx = c.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
                val typeIdx = c.getColumnIndexOrThrow(CallLog.Calls.TYPE)
                val dateIdx = c.getColumnIndexOrThrow(CallLog.Calls.DATE)
                val durationIdx = c.getColumnIndexOrThrow(CallLog.Calls.DURATION)
                val accountIdx = c.getColumnIndex(CallLog.Calls.PHONE_ACCOUNT_ID)
                while (c.moveToNext() && result.size < limit) {
                    val number = c.getString(numberIdx)?.trim().orEmpty()
                    if (number.isEmpty()) continue
                    val account = if (accountIdx >= 0 && !c.isNull(accountIdx)) c.getString(accountIdx) else null
                    result += CallLogEntry(
                        id = c.getLong(idIdx),
                        number = number,
                        cachedName = c.getString(nameIdx)?.trim()?.takeIf { it.isNotEmpty() },
                        direction = mapDirection(c.getInt(typeIdx)),
                        timestampMillis = c.getLong(dateIdx),
                        durationSeconds = c.getLong(durationIdx),
                        simLabel = account?.takeIf { it.isNotBlank() }?.let { simLabelOf(it) },
                    )
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        } catch (_: Exception) {
            return result
        }
        return result
    }

    override fun networkOperatorName(): String? = try {
        val tm = appContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        tm?.networkOperatorName?.trim()?.takeIf { it.isNotEmpty() }
    } catch (_: SecurityException) {
        null
    } catch (_: Exception) {
        null
    }

    private fun simLabelOf(accountId: String): String {
        val digits = accountId.trim()
        return when (digits) {
            "0" -> "SIM 1"
            "1" -> "SIM 2"
            else -> "SIM"
        }
    }

    private fun mapDirection(type: Int): CallDirection = when (type) {
        CallLog.Calls.INCOMING_TYPE -> CallDirection.INCOMING
        CallLog.Calls.OUTGOING_TYPE -> CallDirection.OUTGOING
        CallLog.Calls.MISSED_TYPE -> CallDirection.MISSED
        CallLog.Calls.REJECTED_TYPE -> CallDirection.REJECTED
        else -> CallDirection.UNKNOWN
    }

    private fun prefs() = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "contacts_prefs"
        private const val KEY_REQUESTED = "call_log_permission_requested"
    }
}
