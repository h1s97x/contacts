package com.zenkit.contacts

import android.app.Application
import com.zenkit.contacts.data.AppContainer

class ContactsApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
