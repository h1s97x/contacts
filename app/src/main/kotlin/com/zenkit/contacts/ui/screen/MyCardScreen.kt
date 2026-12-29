package com.zenkit.contacts.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.zenkit.contacts.domain.model.MyCard
import com.zenkit.contacts.ui.ContactsUiState
import com.zenkit.contacts.ui.ContactsViewModel
import com.zenkit.contacts.ui.components.AppIconKind
import com.zenkit.contacts.ui.components.ContactAvatar
import com.zenkit.contacts.ui.theme.LocalContactsPalette

/** 我的名片：机主资料可编辑并保存在本机（不写入系统通讯录、不上传）。 */
@Composable
fun MyCardScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(state.myCard.name) }
    var phone by rememberSaveable { mutableStateOf(state.myCard.phone) }
    var company by rememberSaveable { mutableStateOf(state.myCard.company) }
    var email by rememberSaveable { mutableStateOf(state.myCard.email) }
    // 机主资料异步加载或保存后回写时，仅同步用户尚未改动的字段，避免覆盖正在输入的内容。
    var syncedCard by remember { mutableStateOf(state.myCard) }
    LaunchedEffect(state.myCard) {
        val incoming = state.myCard
        if (incoming == syncedCard) return@LaunchedEffect
        if (name == syncedCard.name) name = incoming.name
        if (phone == syncedCard.phone) phone = incoming.phone
        if (company == syncedCard.company) company = incoming.company
        if (email == syncedCard.email) email = incoming.email
        syncedCard = incoming
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .imePadding(),
    ) {
        PageTopBar(title = "我的名片", onBack = viewModel::closeSubPage)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(8.dp))
            ContactAvatar(
                name = name.trim().ifEmpty { "我" },
                photoUri = state.myCard.photoUri,
                size = 88.dp,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "名片保存在本机，不会上传到网络",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
            Spacer(Modifier.height(18.dp))

            CardSurface {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    FormTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = "姓名 / 昵称",
                        placeholder = "输入你的名字",
                    )
                    FormTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = "电话号码",
                        placeholder = "输入你的号码",
                        keyboardType = KeyboardType.Phone,
                    )
                    FormTextField(
                        value = company,
                        onValueChange = { company = it },
                        label = "公司 / 单位",
                        placeholder = "选填",
                    )
                    FormTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = "邮箱",
                        placeholder = "选填",
                        keyboardType = KeyboardType.Email,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "首次使用时会优先读取系统通讯录中的机主资料；你在这里修改的内容仅保存在本机。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PillButton(
                    label = "保存名片",
                    primary = true,
                    icon = AppIconKind.Check,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        viewModel.saveMyCard(
                            MyCard(
                                name = name,
                                phone = phone,
                                company = company,
                                email = email,
                                photoUri = state.myCard.photoUri,
                            ),
                        )
                    },
                )
                val trimmedPhone = phone.trim()
                if (trimmedPhone.isNotEmpty()) {
                    PillButton(
                        label = "拨号",
                        primary = false,
                        icon = AppIconKind.Phone,
                        onClick = { dialWithFeedback(context, trimmedPhone, viewModel) },
                    )
                }
            }
        }
    }
}
