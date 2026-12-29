package com.zenkit.contacts.ui.screen

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.model.ContactSummary
import com.zenkit.contacts.ui.ContactsUiState
import com.zenkit.contacts.ui.ContactsViewModel
import com.zenkit.contacts.ui.components.AppIcon
import com.zenkit.contacts.ui.components.AppIconKind
import com.zenkit.contacts.ui.components.ContactAvatar
import com.zenkit.contacts.ui.components.pressScale
import com.zenkit.contacts.ui.components.rememberContactsHaptics
import com.zenkit.contacts.ui.theme.ContactsShapes
import com.zenkit.contacts.ui.theme.LocalContactsPalette

/** 我的群组：VIP 联系人 + 智能分组（公司 / 城市 / 名片夹）+ 账号分组。 */
@Composable
fun GroupsScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        PageTopBar(title = "我的群组", onBack = viewModel::closeSubPage)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
        ) {
            // VIP 联系人
            CardSurface {
                GroupRow(
                    icon = AppIconKind.StarFilled,
                    title = "VIP 联系人",
                    subtitle = if (state.vipContacts.isEmpty()) "还没有添加 VIP 联系人，点击添加" else "${state.vipContacts.size} 位联系人",
                    iconTint = palette.onAccentSoft,
                    iconSoft = palette.accentSoft,
                    onClick = {
                        viewModel.openGroup(
                            title = "VIP 联系人",
                            memberIds = state.vipContacts.map { it.id },
                            isVip = true,
                        )
                    },
                )
            }

            // 公司
            GroupSectionTitle("公司")
            if (state.companyGroups.isEmpty()) {
                SimpleEmptyHint("暂无填写公司信息的联系人")
            } else {
                CardSurface {
                    state.companyGroups.forEachIndexed { index, group ->
                        if (index > 0) RowHairline()
                        GroupRow(
                            icon = AppIconKind.Settings,
                            title = group.title,
                            subtitle = "${group.count} 位联系人",
                            onClick = { viewModel.openGroup(group.title, group.contacts.map { it.id }) },
                        )
                    }
                }
            }

            // 城市
            GroupSectionTitle("城市")
            if (state.cityGroups.isEmpty()) {
                SimpleEmptyHint("暂无填写城市信息的联系人")
            } else {
                CardSurface {
                    state.cityGroups.forEachIndexed { index, group ->
                        if (index > 0) RowHairline()
                        GroupRow(
                            icon = AppIconKind.Location,
                            title = group.title,
                            subtitle = "${group.count} 位联系人",
                            onClick = { viewModel.openGroup(group.title, group.contacts.map { it.id }) },
                        )
                    }
                }
            }

            // 名片夹
            GroupSectionTitle("名片夹")
            val business = state.businessCardGroup
            if (business.contacts.isEmpty()) {
                SimpleEmptyHint("暂无填写单位、职位或城市的联系人")
            } else {
                CardSurface {
                    GroupRow(
                        icon = AppIconKind.Person,
                        title = "名片夹",
                        subtitle = "${business.count} 位联系人（填写了单位、职位或城市）",
                        onClick = { viewModel.openGroup(business.title, business.contacts.map { it.id }) },
                    )
                }
            }

            // 账号分组：没有账号来源时整段隐藏
            if (state.accountGroups.isNotEmpty()) {
                GroupSectionTitle("账号分组")
                CardSurface {
                    state.accountGroups.forEachIndexed { index, group ->
                        if (index > 0) RowHairline()
                        GroupRow(
                            icon = AppIconKind.SimCard,
                            title = group.title,
                            subtitle = "${group.count} 位联系人",
                            onClick = { viewModel.openGroup(group.title, group.contacts.map { it.id }) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupSectionTitle(text: String) {
    GroupLabel(text = text, modifier = Modifier.padding(start = 0.dp))
}

@Composable
private fun GroupRow(
    icon: AppIconKind,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    iconTint: androidx.compose.ui.graphics.Color = LocalContactsPalette.current.onAccentSoft,
    iconSoft: androidx.compose.ui.graphics.Color = LocalContactsPalette.current.accentSoft,
) {
    SettingRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        iconTint = iconTint,
        iconSoft = iconSoft,
        onClick = onClick,
    )
}

/** 群组成员列表；VIP 分组支持添加与移除。 */
@Composable
fun GroupMembersScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    var pickerOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        PageTopBar(
            title = state.groupTitle ?: "群组",
            onBack = viewModel::closeSubPage,
            trailing = {
                if (state.groupIsVip) {
                    TopCircleButton(
                        icon = AppIconKind.Plus,
                        description = "添加 VIP 联系人",
                        tint = palette.onAccentSoft,
                        onClick = { pickerOpen = true },
                    )
                }
            },
        )

        val members = state.groupContacts
        if (members.isEmpty()) {
            SimpleEmptyHint(
                text = if (state.groupIsVip) "还没有 VIP 联系人\n点击右上角 + 从联系人中添加" else "这个群组里还没有联系人",
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(items = members, key = { "group-member-${it.id}" }) { contact ->
                    MemberRow(
                        contact = contact,
                        showRemove = state.groupIsVip,
                        onClick = { viewModel.openContact(contact.id) },
                        onRemove = { viewModel.removeVip(contact.id) },
                    )
                }
            }
        }
    }

    if (pickerOpen) {
        val candidates = state.visibleContacts.filter { it.id !in state.vipIds }
        AlertDialog(
            onDismissRequest = { pickerOpen = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = palette.surface,
            titleContentColor = palette.text,
            title = { Text("添加 VIP 联系人", style = MaterialTheme.typography.titleMedium) },
            text = {
                if (candidates.isEmpty()) {
                    Text("所有联系人都已在 VIP 分组中。", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        candidates.forEach { contact ->
                            val interaction = remember(contact.id) { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressScale(interaction, pressedScale = 0.98f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = LocalIndication.current,
                                    ) { viewModel.addVip(contact.id) }
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ContactAvatar(name = contact.displayName, photoUri = contact.photoUri, size = 36.dp)
                                Spacer(Modifier.width(10.dp))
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
                                    kind = AppIconKind.Plus,
                                    contentDescription = "添加",
                                    modifier = Modifier.size(18.dp),
                                    tint = palette.onAccentSoft,
                                    strokeWidth = 2.1.dp,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                PillButton(label = "完成", primary = true, onClick = { pickerOpen = false })
            },
        )
    }
}

@Composable
private fun MemberRow(
    contact: ContactSummary,
    showRemove: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val interaction = remember { MutableInteractionSource() }
    val removeInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .pressScale(interaction, pressedScale = 0.98f)
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
            ) {
                haptics.tick()
                onClick()
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ContactAvatar(name = contact.displayName, photoUri = contact.photoUri, size = 42.dp)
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
        if (showRemove) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .pressScale(removeInteraction, pressedScale = 0.94f)
                    .clip(ContactsShapes.Pill)
                    .background(palette.surfaceAlt)
                    .clickable(
                        interactionSource = removeInteraction,
                        indication = LocalIndication.current,
                    ) {
                        haptics.tick()
                        onRemove()
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text("移除", style = MaterialTheme.typography.labelMedium, color = palette.danger)
            }
        }
    }
}
