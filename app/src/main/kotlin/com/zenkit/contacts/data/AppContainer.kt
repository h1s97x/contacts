package com.zenkit.contacts.data

import android.content.Context

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val contactsRepository: ContactsRepository = SystemContactsRepository(appContext)
}
