package com.zenkit.contacts.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.model.ContactSummary
import com.zenkit.contacts.ui.ContactsUiState
import com.zenkit.contacts.ui.ContactsViewModel
import com.zenkit.contacts.ui.SubPage
import com.zenkit.contacts.ui.components.AppIcon
import com.zenkit.contacts.ui.components.AppIconKind
import com.zenkit.contacts.ui.components.ContactAvatar
import com.zenkit.contacts.ui.components.pressScale
import com.zenkit.contacts.ui.components.rememberContactsHaptics
import com.zenkit.contacts.ui.theme.ContactsShapes
import com.zenkit.contacts.ui.theme.LocalContactsPalette

/** 联系人管理（底部 Tab「管理」）。 */
@Composable
fun ManageScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    val duplicateCount = state.duplicateGroups.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(
                text = "联系人管理",
                style = MaterialTheme.typography.headlineLarge,
                color = palette.text,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(2.dp))
            CardSurface {
                SettingSwitchRow(
                    title = "显示联系人头像",
                    checked = state.showAvatars,
                    onCheckedChange = viewModel::setShowAvatars,
                )
                RowHairline(startPadding = 14)
                SettingSwitchRow(
                    title = "仅显示有号码的联系人",
                    checked = state.onlyWithPhone,
                    onCheckedChange = viewModel::setOnlyWithPhone,
                )
                RowHairline(startPadding = 14)
                SettingSwitchRow(
                    title = "收藏联系人置顶",
                    subtitle = "开启后收藏的联系人单独置顶分组显示",
                    checked = state.pinStarredContacts,
                    onCheckedChange = viewModel::setPinStarredContacts,
                )
            }

            CardSurface {
                SettingRow(
                    title = "要显示的联系人",
                    icon = AppIconKind.Person,
                    onClick = { viewModel.openSubPage(SubPage.MANAGE_DISPLAY) },
                )
                RowHairline(startPadding = 60)
                SettingRow(
                    title = "联系人默认保存位置",
                    icon = AppIconKind.Settings,
                    trailingText = state.defaultSaveLocation,
                    onClick = { viewModel.openSubPage(SubPage.MANAGE_SAVE_LOCATION) },
                )
                RowHairline(startPadding = 60)
                SettingRow(
                    title = "导入/导出联系人",
                    icon = AppIconKind.Import,
                    subtitle = if (state.vcardBusy) "正在处理…" else null,
                    onClick = { viewModel.openSubPage(SubPage.MANAGE_IMPORT_EXPORT) },
                )
                RowHairline(startPadding = 60)
                SettingRow(
                    title = "SIM 卡联系人",
                    icon = AppIconKind.SimCard,
                    onClick = { viewModel.openSubPage(SubPage.MANAGE_SIM) },
                )
                RowHairline(startPadding = 60)
                SettingRow(
                    title = "合并重复联系人",
                    icon = AppIconKind.Merge,
                    trailingText = if (duplicateCount > 0) "${duplicateCount}组" else "无重复",
                    onClick = { viewModel.openSubPage(SubPage.MANAGE_MERGE) },
                )
            }

            CardSurface {
                SettingRow(
                    title = "个人信息保护政策",
                    icon = AppIconKind.Privacy,
                    onClick = { viewModel.openSubPage(SubPage.MANAGE_PRIVACY) },
                )
                RowHairline(startPadding = 60)
                SettingRow(
                    title = "收集清单",
                    icon = AppIconKind.Info,
                    onClick = { viewModel.openSubPage(SubPage.MANAGE_PRIVACY) },
                )
                RowHairline(startPadding = 60)
                SettingRow(
                    title = "关于电话本",
                    icon = AppIconKind.Info,
                    onClick = { viewModel.openSubPage(SubPage.MANAGE_ABOUT) },
                )
            }
        }
    }
}

/** 管理子页通用外壳：顶栏 + 可滚动内容。 */
@Composable
private fun ManagePage(
    title: String,
    onBack: () -> Unit,
    scroll: Boolean = true,
    content: @Composable () -> Unit,
) {
    val palette = LocalContactsPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        PageTopBar(title = title, onBack = onBack)
        val base = Modifier
            .fillMaxWidth()
            .weight(1f)
        val modifier = if (scroll) {
            base
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
        } else {
            base
        }
        Column(modifier = modifier) { content() }
    }
}

@Composable
private fun NoteText(text: String, modifier: Modifier = Modifier) {
    val palette = LocalContactsPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = palette.muted,
        modifier = modifier.padding(horizontal = 6.dp, vertical = 10.dp),
    )
}

// ---------------- 要显示的联系人 ----------------

@Composable
fun ManageDisplayScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    ManagePage(title = "要显示的联系人", onBack = viewModel::closeSubPage) {
        NoteText("关闭后，该来源下的联系人不会显示在联系人列表中；不会删除系统通讯录中的数据。")
        val accounts = state.accountOptions
        if (accounts.isEmpty()) {
            SimpleEmptyHint("暂无可选择的账号来源")
        } else {
            CardSurface {
                accounts.forEachIndexed { index, account ->
                    if (index > 0) RowHairline()
                    SettingSwitchRow(
                        title = account,
                        subtitle = "${state.allContacts.count { it.accountLabel == account }} 位联系人",
                        checked = account !in state.hiddenAccounts,
                        onCheckedChange = { visible -> viewModel.setAccountVisible(account, visible) },
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        NoteText("当前列表共显示 ${state.visibleCount} 位联系人。")
    }
}

// ---------------- 联系人默认保存位置 ----------------

@Composable
fun ManageSaveLocationScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    ManagePage(title = "联系人默认保存位置", onBack = viewModel::closeSubPage) {
        Spacer(Modifier.height(6.dp))
        CardSurface {
            listOf("本机", "SIM 卡").forEachIndexed { index, option ->
                if (index > 0) RowHairline()
                val selected = state.defaultSaveLocation == option
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                        ) {
                            haptics.tick()
                            viewModel.setDefaultSaveLocation(option)
                        }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.text,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        AppIcon(
                            kind = AppIconKind.Check,
                            contentDescription = "已选择",
                            modifier = Modifier.size(20.dp),
                            tint = palette.accent,
                            strokeWidth = 2.2.dp,
                        )
                    }
                }
            }
        }
        NoteText("当前版本新建联系人统一保存到系统通讯录的默认账号；SIM 卡联系人仅支持查看。此选项作为本机偏好保存，用于标记你的选择。")
    }
}

// ---------------- 导入 / 导出 ----------------

@Composable
fun ManageImportExportScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.importVCard(uri.toString())
    }
    val launchImport: () -> Unit = {
        runCatching {
            importLauncher.launch(arrayOf("text/x-vcard", "text/vcard", "text/plain", "*/*"))
        }.onFailure {
            viewModel.notify("未找到可用的文件管理器")
        }
    }
    ManagePage(title = "导入/导出联系人", onBack = viewModel::closeSubPage) {
        Spacer(Modifier.height(6.dp))
        CardSurface {
            SettingSwitchRow(
                title = "导入时跳过重复联系人",
                subtitle = "按号码、邮箱或同名同公司与已有联系人判重",
                checked = state.skipDuplicateOnImport,
                onCheckedChange = viewModel::setSkipDuplicateOnImport,
            )
        }
        CardSurface {
            SettingRow(
                title = "从文件导入联系人",
                subtitle = "选择 .vcf 文件，可一次导入多位联系人",
                icon = AppIconKind.Import,
                onClick = launchImport,
            )
            RowHairline(startPadding = 60)
            SettingRow(
                title = "导出全部联系人",
                subtitle = "共 ${state.totalCount} 位联系人，保存为 .vcf 文件",
                icon = AppIconKind.Export,
                trailing = if (state.vcardBusy) {
                    {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = palette.accent,
                            strokeWidth = 2.dp,
                        )
                    }
                } else {
                    null
                },
                onClick = viewModel::exportAll,
            )
        }
        NoteText("导入与导出均使用系统文件选择器在本机完成，不会联网。导出的 vCard 包含姓名、电话、邮箱、地址、生日、纪念日与备注。开启「导入时跳过重复联系人」后，与已有联系人或文件内前序名片重复的条目会被跳过并汇总提示，默认关闭。")
        if (state.vcardBusy) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), color = palette.accent, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("正在处理，请稍候…", style = MaterialTheme.typography.bodySmall, color = palette.muted)
            }
        }
    }
}

// ---------------- SIM 卡联系人 ----------------

@Composable
fun ManageSimScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        PageTopBar(
            title = "SIM 卡联系人",
            onBack = viewModel::closeSubPage,
            trailing = {
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .pressScale(interaction, pressedScale = 0.94f)
                        .clip(ContactsShapes.Pill)
                        .background(palette.surface)
                        .clickable(
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                        ) {
                            haptics.tick()
                            viewModel.refreshSimContacts()
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text("刷新", style = MaterialTheme.typography.labelLarge, color = palette.onAccentSoft)
                }
            },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
        ) {
            NoteText("SIM 卡联系人由系统读取，仅支持查看；点击可拨号。部分设备或运营商 SIM 卡不支持读取。")
            when {
                state.simLoading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp)
                }
                state.simContacts.isEmpty() -> SimpleEmptyHint("未读取到 SIM 卡联系人\n可能设备未插卡、SIM 卡为空或系统不支持读取")
                else -> CardSurface {
                    state.simContacts.forEachIndexed { index, contact ->
                        if (index > 0) RowHairline()
                        SimContactRow(
                            contact = contact,
                            onClick = { contact.primaryPhone?.let { dialWithFeedback(context, it, viewModel) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SimContactRow(contact: ContactSummary, onClick: () -> Unit) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
            ) {
                haptics.tick()
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ContactAvatar(name = contact.displayName, photoUri = null, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = contact.displayName,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            contact.primaryPhone?.let { phone ->
                Text(
                    text = PhoneFormatter.format(phone),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        AppIcon(
            kind = AppIconKind.Phone,
            contentDescription = "拨号",
            modifier = Modifier.size(18.dp),
            tint = palette.onAccentSoft,
            strokeWidth = 1.9.dp,
        )
    }
}

// ---------------- 合并重复联系人 ----------------

@Composable
fun ManageMergeScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    ManagePage(title = "合并重复联系人", onBack = viewModel::closeSubPage) {
        NoteText("按号码相同、邮箱相同或同名同公司识别重复联系人（自动忽略空格、大小写与区号差异），存在传递关系时归为同一组。合并由系统通讯录完成，可保留各方资料；合并前会再次确认。")
        if (state.mergeBusy) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = palette.accent, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("正在合并，请稍候…", style = MaterialTheme.typography.bodySmall, color = palette.muted)
            }
        }
        val groups = state.duplicateGroups
        if (groups.isEmpty()) {
            SimpleEmptyHint("没有发现重复联系人")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CardSurface {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = "共发现 ${groups.size} 组重复联系人",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.text,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "按号码、邮箱或同名同公司识别，合并前会再次确认",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.muted,
                        )
                        Spacer(Modifier.height(10.dp))
                        PillButton(
                            label = "一键合并全部（${groups.size} 组）",
                            primary = true,
                            icon = AppIconKind.Merge,
                            enabled = !state.mergeBusy,
                            onClick = viewModel::requestMergeAll,
                        )
                    }
                }
                groups.forEach { group ->
                    CardSurface {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconBadge(icon = AppIconKind.Merge)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = group.displayName,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sample = group.contacts.firstOrNull()
                                    val samplePhone = sample?.primaryPhone?.takeIf { it.isNotBlank() } ?: group.phoneKey
                                    val sampleEmail = sample?.emails?.firstOrNull().orEmpty()
                                    val sampleCompany = sample?.company.orEmpty()
                                    val evidence = when {
                                        samplePhone.isNotBlank() -> PhoneFormatter.format(samplePhone)
                                        sampleEmail.isNotBlank() -> sampleEmail
                                        sampleCompany.isNotBlank() -> sampleCompany
                                        else -> ""
                                    }
                                    val subtitle = buildString {
                                        append("${group.contacts.size} 位重复 · ${group.reason}")
                                        if (evidence.isNotBlank()) append(" · $evidence")
                                    }
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            group.contacts.forEach { contact ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(palette.accent),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = buildString {
                                            append("编号 ${contact.id}")
                                            if (!contact.accountLabel.isNullOrBlank()) append(" · ${contact.accountLabel}")
                                            if (contact.phones.size > 1) append(" · ${contact.phones.size} 个号码")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            PillButton(
                                label = "合并这 ${group.contacts.size} 位联系人",
                                primary = true,
                                icon = AppIconKind.Merge,
                                enabled = !state.mergeBusy,
                                onClick = {
                                    viewModel.requestMerge(group.displayName, group.contacts.map { it.id })
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------- 隐私政策 / 收集清单 ----------------

@Composable
fun ManagePrivacyScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    ManagePage(title = "个人信息保护政策", onBack = viewModel::closeSubPage) {
        Spacer(Modifier.height(6.dp))
        CardSurface {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrivacyBlock(
                    title = "离线运行，不联网",
                    body = "本应用未申请网络权限，所有功能均在本机完成，不会上传、同步或共享你的任何个人数据。",
                )
                PrivacyBlock(
                    title = "联系人数据",
                    body = "联系人读写均通过系统通讯录（ContactsProvider）完成，数据保存在系统通讯录中，本应用不另建私有联系人数据库。",
                )
                PrivacyBlock(
                    title = "通话记录",
                    body = "获得通话记录权限后，仅在内存中读取系统 CallLog 用于「通话」页展示，不保存副本、不上传；运营商名称仅取自系统当前网络信息，不查询网络归属地。",
                )
                PrivacyBlock(
                    title = "拨号与联动",
                    body = "拨号一律通过系统 ACTION_DIAL 交给本机电话应用完成，本应用不直接拨出电话；拨号盘号码仅临时使用，关闭后即清空。",
                )
                PrivacyBlock(
                    title = "本机保存的信息",
                    body = "我的名片、VIP 分组、紧急联系人、医疗信息、显示偏好与默认保存位置仅保存在本机应用私有存储中，卸载应用后即清除。",
                )
                PrivacyBlock(
                    title = "第三方与统计",
                    body = "本应用不接入第三方 SDK，不采集设备标识，不做统计分析，不含广告。",
                )
            }
        }
        GroupLabel(text = "收集清单")
        CardSurface {
            CollectRow("联系人（系统通讯录）", "读取、新建、编辑、删除、分组、导入导出")
            RowHairline()
            CollectRow("通话记录（系统 CallLog）", "仅在内存中展示通话记录，可随时在系统设置中撤回权限")
            RowHairline()
            CollectRow("SIM 卡联系人", "仅读取并展示，用于查看与拨号")
            RowHairline()
            CollectRow("本机偏好与本机信息", "保存在应用私有存储，仅本机可见")
        }
    }
}

@Composable
private fun PrivacyBlock(title: String, body: String) {
    val palette = LocalContactsPalette.current
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = palette.text,
        )
        Spacer(Modifier.height(2.dp))
        Text(text = body, style = MaterialTheme.typography.bodyMedium, color = palette.muted)
    }
}

@Composable
private fun CollectRow(title: String, content: String) {
    val palette = LocalContactsPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge, color = palette.text)
        Spacer(Modifier.height(2.dp))
        Text(text = content, style = MaterialTheme.typography.bodySmall, color = palette.muted)
    }
}

// ---------------- 关于 ----------------

@Composable
fun ManageAboutScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    val context = LocalContext.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.1"
        }.getOrDefault("0.0.1")
    }
    ManagePage(title = "关于电话本", onBack = viewModel::closeSubPage) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.accentSoft)
                    .border(1.dp, palette.accent.copy(alpha = 0.25f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    kind = AppIconKind.Person,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = palette.onAccentSoft,
                    strokeWidth = 1.9.dp,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "电话本",
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "版本 $versionName",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )
        }
        Spacer(Modifier.height(20.dp))
        CardSurface {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrivacyBlock(
                    title = "轻量、离线的联系人管理",
                    body = "采用 ColorOS 风格深色界面，支持拼音检索、分组管理、重复联系人合并、vCard 导入导出与二维码分享。",
                )
                PrivacyBlock(
                    title = "与「电话」应用联动",
                    body = "拨号交给本机电话应用（未安装时回退系统默认拨号器）；在电话应用里点击联系人可回到本应用查看详情。",
                )
                PrivacyBlock(
                    title = "权限说明",
                    body = "联系人读写权限用于管理系统通讯录；通话记录权限用于展示「通话」页；不申请网络权限。",
                )
            }
        }
    }
}
