package com.zenkit.contacts

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.zenkit.contacts.ui.ContactsApp
import com.zenkit.contacts.ui.ContactsViewModel
import com.zenkit.contacts.ui.theme.ContactsTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ContactsViewModel by viewModels {
        val container = (application as ContactsApplication).container
        ContactsViewModel.factory(container.contactsRepository, applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.handleExternalLink(intent?.data?.toString())
        setContent {
            ContactsTheme {
                ContactsApp(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleExternalLink(intent.data?.toString())
    }

    override fun onResume() {
        super.onResume()
        viewModel.onResume()
    }
}
