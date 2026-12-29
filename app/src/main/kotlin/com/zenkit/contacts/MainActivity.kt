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
        // 仅在首次创建时消费外部跳转，避免旋转等配置变更重建时重复打开详情覆盖当前界面
        if (savedInstanceState == null) {
            viewModel.handleExternalLink(intent?.data?.toString())
        }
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
