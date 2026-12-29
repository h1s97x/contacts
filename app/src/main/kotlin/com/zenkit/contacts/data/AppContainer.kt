package com.zenkit.contacts.data

import android.content.Context
import com.zenkit.contacts.ui.CallLogSource

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val contactsRepository: ContactsRepository = SystemContactsRepository(appContext)
    val callLogSource: CallLogSource = AndroidCallLogSource(appContext)
}
