package com.zenkit.contacts.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zenkit.contacts.domain.date.ContactDates
import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.vcard.VCard
import com.zenkit.contacts.ui.ContactIntents
import com.zenkit.contacts.ui.ContactsViewModel
import com.zenkit.contacts.ui.DetailUiState
import com.zenkit.contacts.ui.components.AppIcon
import com.zenkit.contacts.ui.components.AppIconKind
import com.zenkit.contacts.ui.components.AvatarColors
import com.zenkit.contacts.ui.components.ContactAvatar
import com.zenkit.contacts.ui.components.Reveal
import com.zenkit.contacts.ui.components.pressScale
import com.zenkit.contacts.ui.components.rememberContactsHaptics
import com.zenkit.contacts.ui.theme.ContactsShapes
import com.zenkit.contacts.ui.theme.LocalContactsPalette
import java.time.LocalDate

@Composable
fun ContactDetailScreen(
    detail: DetailUiState,
    viewModel: ContactsViewModel,
    photoVersion: Long = 0L,
    photoBusy: Boolean = false,
) {
    val palette = LocalContactsPalette.current
    val context = LocalContext.current
    val contact = detail.contact

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp)
                .padding(top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopIconButton(icon = AppIconKind.Back, description = "返回", onClick = viewModel::closeDetail)
            Spacer(Modifier.weight(1f))
            if (contact != null) {
                TopIconButton(
                    icon = AppIconKind.Share,
                    description = "分享联系人",
                    onClick = {
                        val shared = ContactIntents.shareVCard(context, contact.displayName, VCard.write(contact))
                        if (!shared) viewModel.notify("未找到可用的分享应用")
                    },
                )
                Spacer(Modifier.width(8.dp))
                StarButton(starred = contact.starred, onClick = viewModel::requestStarToggle)
                Spacer(Modifier.width(8.dp))
                TopIconButton(icon = AppIconKind.Edit, description = "编辑联系人", onClick = viewModel::editContact)
            }
        }

        val contentKey = when {
            contact != null -> "content"
            detail.loading -> "loading"
            else -> "error"
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            AnimatedContent(
                targetState = contentKey,
                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(140)) },
                label = "detailContent",
            ) { key ->
                when (key) {
                    "content" -> contact?.let {
                        ContactDetailContent(
                            contact = it,
                            viewModel = viewModel,
                            photoVersion = photoVersion,
                            photoBusy = photoBusy,
                        )
                    }
                    "loading" -> Reveal(shown = true) {
                        CenteredBox {
                            CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp)
                            Spacer(Modifier.height(14.dp))
                            Text("正在加载…", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                        }
                    }
                    else -> Reveal(shown = true) {
                        CenteredBox {
                            StateBadge(AppIconKind.Person)
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = detail.error ?: "读取联系人失败，请稍后重试",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.text,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(18.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PillButton(label = "重试", primary = true, onClick = { viewModel.openContact(detail.contactId) }, icon = AppIconKind.Check)
                                PillButton(label = "返回列表", primary = false, onClick = viewModel::closeDetail)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactDetailContent(
    contact: Contact,
    viewModel: ContactsViewModel,
    photoVersion: Long,
    photoBusy: Boolean,
) {
    val palette = LocalContactsPalette.current
    val context = LocalContext.current
    val haptics = rememberContactsHaptics()
    val today = remember { LocalDate.now() }
    val primaryPhone = contact.primaryPhone
    var shown by remember { mutableStateOf(false) }
    var avatarMenu by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) viewModel.updatePhoto(uri.toString())
    }
    val launchPicker: () -> Unit = {
        runCatching { pickImageLauncher.launch("image/*") }.onFailure {
            viewModel.notify("未找到可用的图片选择器")
        }
    }

    val onDial: (String) -> Unit = { number ->
        if (!ContactIntents.dial(context, number)) viewModel.notify("未找到可用的电话应用")
    }
    val onSms: (String) -> Unit = { number ->
        if (!ContactIntents.sms(context, number)) viewModel.notify("未找到可用的短信应用")
    }
    val onEmail: (String) -> Unit = { address ->
        if (!ContactIntents.email(context, address)) viewModel.notify("未找到可用的邮件应用")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .navigationBarsPadding()
            .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 头部：头像 + 姓名 + 副标题
        Reveal(shown = shown, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(6.dp))
                val avatarTint = AvatarColors.forName(contact.displayName)
                // 点头像：无头像直接选图；已有头像先询问更换或移除
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(
                            enabled = !photoBusy,
                            onClick = {
                                haptics.tick()
                                if (contact.photoUri != null) avatarMenu = true else launchPicker()
                            },
                        ),
                ) {
                    ContactAvatar(
                        name = contact.displayName,
                        photoUri = contact.photoUri,
                        size = 104.dp,
                        version = photoVersion,
                        modifier = Modifier.shadow(
                            elevation = 14.dp,
                            shape = CircleShape,
                            clip = false,
                            ambientColor = avatarTint.copy(alpha = 0.35f),
                            spotColor = avatarTint.copy(alpha = 0.45f),
                        ),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (photoBusy) "正在处理头像…" else "点击头像可更换或移除",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = contact.displayName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.text,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                contact.subtitle?.let { subtitle ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // 主操作
        Reveal(shown = shown, delayMs = 70, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DetailAction(
                        label = "拨号",
                        icon = AppIconKind.Phone,
                        primary = true,
                        enabled = primaryPhone != null,
                        modifier = Modifier.weight(1f),
                        onClick = { primaryPhone?.let { onDial(it.number) } },
                    )
                    DetailAction(
                        label = "短信",
                        icon = AppIconKind.Message,
                        primary = false,
                        enabled = primaryPhone != null,
                        modifier = Modifier.weight(1f),
                        onClick = { primaryPhone?.let { onSms(it.number) } },
                    )
                }
                if (primaryPhone == null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "暂无电话号码，无法拨号或发短信",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        if (contact.phones.isNotEmpty()) {
            Reveal(shown = shown, delayMs = 120, modifier = Modifier.fillMaxWidth()) {
                DetailCard(title = "电话", icon = AppIconKind.Phone) {
                    contact.phones.forEachIndexed { index, phone ->
                        if (index > 0) Hairline()
                        val rowInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(
                                    interactionSource = rowInteraction,
                                    indication = LocalIndication.current,
                                ) {
                                    haptics.tick()
                                    onDial(phone.number)
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = phone.type.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.muted,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = PhoneFormatter.format(phone.number),
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = palette.text,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            CircleActionButton(
                                icon = AppIconKind.Message,
                                description = "发短信",
                                onClick = { onSms(phone.number) },
                            )
                        }
                    }
                }
            }
        }

        if (contact.emails.isNotEmpty()) {
            Reveal(shown = shown, delayMs = 170, modifier = Modifier.fillMaxWidth()) {
                DetailCard(title = "邮箱", icon = AppIconKind.Email) {
                    contact.emails.forEachIndexed { index, email ->
                        if (index > 0) Hairline()
                        val rowInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(
                                    interactionSource = rowInteraction,
                                    indication = LocalIndication.current,
                                ) {
                                    haptics.tick()
                                    onEmail(email.address)
                                }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = email.type.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.muted,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = email.address,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.text,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            CircleActionButton(
                                icon = AppIconKind.Email,
                                description = "发邮件",
                                onClick = { onEmail(email.address) },
                            )
                        }
                    }
                }
            }
        }

        if (contact.addresses.isNotEmpty()) {
            Reveal(shown = shown, delayMs = 220, modifier = Modifier.fillMaxWidth()) {
                DetailCard(title = "地址", icon = AppIconKind.Location) {
                    contact.addresses.forEachIndexed { index, address ->
                        if (index > 0) Hairline()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = address.type.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.muted,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = address.address,
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.text,
                            )
                        }
                    }
                }
            }
        }

        val birthday = contact.birthday
        val anniversary = contact.anniversary
        if (birthday != null || anniversary != null) {
            Reveal(shown = shown, delayMs = 220, modifier = Modifier.fillMaxWidth()) {
                DetailCard(title = "重要日期", icon = AppIconKind.Birthday) {
                    if (birthday != null) {
                        InfoRow(label = "生日", value = ContactDates.birthdaySummary(birthday, today))
                    }
                    if (birthday != null && anniversary != null) Hairline()
                    if (anniversary != null) {
                        InfoRow(label = "纪念日", value = ContactDates.anniversarySummary(anniversary, today))
                    }
                }
            }
        }

        val note = contact.note
        if (!note.isNullOrBlank()) {
            Reveal(shown = shown, delayMs = 220, modifier = Modifier.fillMaxWidth()) {
                DetailCard(title = "备注", icon = AppIconKind.Note) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.text,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }

    if (avatarMenu) {
        AlertDialog(
            onDismissRequest = { avatarMenu = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = palette.surface,
            titleContentColor = palette.text,
            title = {
                Text("联系人头像", style = MaterialTheme.typography.titleMedium)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AvatarMenuAction(
                        icon = AppIconKind.Edit,
                        label = "更换头像",
                        tint = palette.onAccentSoft,
                        soft = palette.accentSoft,
                        onClick = {
                            avatarMenu = false
                            launchPicker()
                        },
                    )
                    AvatarMenuAction(
                        icon = AppIconKind.Delete,
                        label = "移除头像",
                        tint = palette.danger,
                        soft = palette.dangerSoft,
                        onClick = {
                            avatarMenu = false
                            viewModel.removePhoto()
                        },
                    )
                }
            },
            confirmButton = {},
        )
    }
}

@Composable
private fun AvatarMenuAction(
    icon: AppIconKind,
    label: String,
    tint: Color,
    soft: Color,
    onClick: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, pressedScale = 0.97f)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surfaceAlt)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
            ) {
                haptics.tick()
                onClick()
            }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(soft),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = tint,
                strokeWidth = 1.9.dp,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = palette.text)
    }
}

@Composable
private fun TopIconButton(
    icon: AppIconKind,
    description: String,
    onClick: () -> Unit,
    tint: Color = LocalContactsPalette.current.text,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressScale(interaction, pressedScale = 0.88f)
            .size(42.dp)
            .clip(CircleShape)
            .background(palette.surface)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
            ) {
                haptics.tick()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(kind = icon, contentDescription = description, tint = tint)
    }
}

/** 收藏按钮：图标在实心 / 空心之间弹跳切换。 */
@Composable
private fun StarButton(
    starred: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressScale(interaction, pressedScale = 0.86f)
            .size(42.dp)
            .clip(CircleShape)
            .background(palette.surface)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
            ) {
                haptics.tick()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = starred,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.6f)) togetherWith
                    (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.6f))
            },
            label = "starIcon",
        ) { on ->
            AppIcon(
                kind = if (on) AppIconKind.StarFilled else AppIconKind.Star,
                contentDescription = if (on) "取消收藏" else "添加到收藏",
                tint = if (on) palette.accent else palette.text,
            )
        }
    }
}

@Composable
private fun DetailAction(
    label: String,
    icon: AppIconKind,
    primary: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val interaction = remember { MutableInteractionSource() }
    val shape = ContactsShapes.Pill
    val background = if (primary) {
        if (enabled) palette.accent else palette.accent.copy(alpha = 0.35f)
    } else {
        palette.surface
    }
    val contentColor = if (primary) {
        if (enabled) palette.onAccent else palette.onAccent.copy(alpha = 0.6f)
    } else {
        if (enabled) palette.text else palette.muted
    }
    Row(
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.95f)
            .height(48.dp)
            .then(
                if (primary && enabled) {
                    Modifier.shadow(
                        elevation = 8.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = palette.accent.copy(alpha = 0.3f),
                        spotColor = palette.accent.copy(alpha = 0.4f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(background)
            .then(if (primary) Modifier else Modifier.border(1.dp, palette.hairline, shape))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
            ) {
                if (enabled) haptics.tick()
                onClick()
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        AppIcon(kind = icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = contentColor, strokeWidth = 1.9.dp)
        Spacer(Modifier.width(8.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = contentColor)
    }
}

@Composable
private fun CircleActionButton(
    icon: AppIconKind,
    description: String,
    onClick: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressScale(interaction, pressedScale = 0.86f)
            .size(36.dp)
            .clip(CircleShape)
            .background(palette.accentSoft)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
            ) {
                haptics.tick()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            kind = icon,
            contentDescription = description,
            modifier = Modifier.size(17.dp),
            tint = palette.onAccentSoft,
            strokeWidth = 1.9.dp,
        )
    }
}

@Composable
private fun DetailCard(
    title: String,
    icon: AppIconKind,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalContactsPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .clip(ContactsShapes.Card)
            .background(palette.surface)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    kind = icon,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = palette.onAccentSoft,
                    strokeWidth = 2.dp,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.text,
            )
        }
        Spacer(Modifier.height(2.dp))
        content()
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val palette = LocalContactsPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 10.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = palette.muted)
        Spacer(Modifier.height(2.dp))
        Text(text = value, style = MaterialTheme.typography.bodyLarge, color = palette.text)
    }
}

@Composable
private fun Hairline() {
    val palette = LocalContactsPalette.current
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(palette.hairline),
    )
}

@Composable
private fun CenteredBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            content()
        }
    }
}
