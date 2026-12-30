package com.zenkit.contacts.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.contacts.domain.date.ContactDates
import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.EmergencyInfo
import com.zenkit.contacts.domain.model.MedicalInfo
import com.zenkit.contacts.domain.qr.QrCodeEncoder
import com.zenkit.contacts.domain.qr.QrMatrix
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
    val haptics = rememberContactsHaptics()
    val contact = detail.contact
    var menuOpen by remember { mutableStateOf(false) }
    var qrOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp)
                .padding(top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageTopBarSlotBack(onBack = viewModel::closeDetail)
            Spacer(Modifier.weight(1f))
            if (contact != null) {
                TopCircleButton(
                    icon = AppIconKind.QrCode,
                    description = "联系人二维码",
                    onClick = {
                        haptics.tick()
                        qrOpen = true
                    },
                )
                Spacer(Modifier.width(8.dp))
                TopCircleButton(
                    icon = AppIconKind.Edit,
                    description = "编辑联系人",
                    onClick = viewModel::editContact,
                )
                Spacer(Modifier.width(8.dp))
                Box {
                    TopCircleButton(
                        icon = AppIconKind.More,
                        description = "更多操作",
                        onClick = {
                            haptics.tick()
                            menuOpen = true
                        },
                    )
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        shape = ContactsShapes.Menu,
                        containerColor = palette.surface,
                        shadowElevation = 8.dp,
                    ) {
                        DetailMenuItem(AppIconKind.Share, "分享联系人") {
                            menuOpen = false
                            val shared = ContactIntents.shareVCard(context, contact.displayName, VCard.write(contact))
                            if (!shared) viewModel.notify("未找到可用的分享应用")
                        }
                        DetailMenuItem(
                            icon = if (contact.starred) AppIconKind.StarFilled else AppIconKind.Star,
                            label = if (contact.starred) "取消收藏" else "添加到收藏",
                        ) {
                            menuOpen = false
                            viewModel.requestStarToggle()
                        }
                        DetailMenuItem(AppIconKind.Delete, "删除联系人", tint = palette.danger) {
                            menuOpen = false
                            viewModel.requestDelete()
                        }
                    }
                }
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
                            detail = detail,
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

    if (qrOpen && contact != null) {
        QrDialog(
            contact = contact,
            onDismiss = { qrOpen = false },
            onShare = {
                val shared = ContactIntents.shareVCard(context, contact.displayName, VCard.write(contact))
                if (!shared) viewModel.notify("未找到可用的分享应用")
            },
        )
    }
}

/** 详情页返回按钮：继承统一圆形按钮样式。 */
@Composable
private fun PageTopBarSlotBack(onBack: () -> Unit) {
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
                onBack()
            },
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(kind = AppIconKind.Back, contentDescription = "返回", tint = palette.text)
    }
}

@Composable
private fun DetailMenuItem(
    icon: AppIconKind,
    label: String,
    tint: Color = LocalContactsPalette.current.onAccentSoft,
    onClick: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    DropdownMenuItem(
        text = { Text(label, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = {
            AppIcon(kind = icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = tint)
        },
        onClick = onClick,
    )
}

@Composable
private fun ContactDetailContent(
    contact: Contact,
    detail: DetailUiState,
    viewModel: ContactsViewModel,
    photoVersion: Long,
    photoBusy: Boolean,
) {
    val palette = LocalContactsPalette.current
    val context = LocalContext.current
    val haptics = rememberContactsHaptics()
    val today = remember { LocalDate.now() }
    var shown by remember { mutableStateOf(false) }
    var avatarMenu by remember { mutableStateOf(false) }
    var emergencyOpen by remember { mutableStateOf(false) }
    var medicalOpen by remember { mutableStateOf(false) }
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

    val onDial: (String) -> Unit = { number -> dialWithFeedback(context, number, viewModel) }
    val onSms: (String) -> Unit = { number ->
        if (!ContactIntents.sms(context, number)) viewModel.notify("未找到可用的短信应用")
    }
    val onEmail: (String) -> Unit = { address ->
        if (!ContactIntents.email(context, address)) viewModel.notify("未找到可用的邮件应用")
    }
    val recentKey = detail.recentNumber?.let { PhoneFormatter.canonicalKey(it) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .navigationBarsPadding()
            .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // 头部：大头像 + 姓名 + 副标题
        Reveal(shown = shown, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(4.dp))
                val avatarTint = AvatarColors.forName(contact.displayName)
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
                        size = 112.dp,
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
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (photoBusy) "正在处理头像…" else "点击头像可更换或移除",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                )
                Spacer(Modifier.height(6.dp))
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
                contact.nickname?.takeIf { it.isNotBlank() }?.let { nickname ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "昵称：$nickname",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // 电话卡片：点按号码直接交给「电话」应用拨号
        if (contact.phones.isEmpty()) {
            Spacer(Modifier.height(14.dp))
            CardSurface {
                SimpleEmptyHint("暂无电话号码，点击右上角编辑添加")
            }
        } else {
            contact.phones.forEachIndexed { index, phone ->
                Reveal(shown = shown, delayMs = 60 + index * 40, modifier = Modifier.fillMaxWidth()) {
                    PhoneCard(
                        phone = phone,
                        isRecent = recentKey != null && PhoneFormatter.canonicalKey(phone.number) == recentKey,
                        onDial = { onDial(phone.number) },
                        onSms = { onSms(phone.number) },
                    )
                }
            }
        }

        // 紧急联系人
        Reveal(shown = shown, delayMs = 140, modifier = Modifier.fillMaxWidth()) {
            InfoCard(
                icon = AppIconKind.Emergency,
                iconTint = palette.danger,
                iconSoft = palette.dangerSoft,
                title = "紧急联系人",
                lines = emergencyLines(detail.emergency),
                emptyHint = "点击添加紧急联系人信息",
                onClick = {
                    haptics.tick()
                    emergencyOpen = true
                },
            )
        }

        // 医疗信息
        Reveal(shown = shown, delayMs = 180, modifier = Modifier.fillMaxWidth()) {
            InfoCard(
                icon = AppIconKind.Medical,
                iconTint = palette.onAccentSoft,
                iconSoft = palette.accentSoft,
                title = "医疗信息",
                lines = medicalLines(detail.medical),
                emptyHint = "点击添加血型、过敏史等医疗信息",
                onClick = {
                    haptics.tick()
                    medicalOpen = true
                },
            )
        }

        if (contact.emails.isNotEmpty()) {
            Reveal(shown = shown, delayMs = 210, modifier = Modifier.fillMaxWidth()) {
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
            Reveal(shown = shown, delayMs = 240, modifier = Modifier.fillMaxWidth()) {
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

        if (contact.websites.isNotEmpty()) {
            Reveal(shown = shown, delayMs = 245, modifier = Modifier.fillMaxWidth()) {
                DetailCard(title = "网站", icon = AppIconKind.Share) {
                    contact.websites.forEachIndexed { index, website ->
                        if (index > 0) Hairline()
                        InfoRow(label = website.type.displayName, value = website.url)
                    }
                }
            }
        }

        if (contact.relations.isNotEmpty()) {
            Reveal(shown = shown, delayMs = 250, modifier = Modifier.fillMaxWidth()) {
                DetailCard(title = "关系", icon = AppIconKind.Person) {
                    contact.relations.forEachIndexed { index, relation ->
                        if (index > 0) Hairline()
                        InfoRow(label = relation.type.displayName, value = relation.name)
                    }
                }
            }
        }

        if (contact.ims.isNotEmpty()) {
            Reveal(shown = shown, delayMs = 255, modifier = Modifier.fillMaxWidth()) {
                DetailCard(title = "即时通讯", icon = AppIconKind.Message) {
                    contact.ims.forEachIndexed { index, im ->
                        if (index > 0) Hairline()
                        InfoRow(label = im.type.displayName, value = im.handle)
                    }
                }
            }
        }

        val birthday = contact.birthday
        val anniversary = contact.anniversary
        if (birthday != null || anniversary != null) {
            Reveal(shown = shown, delayMs = 260, modifier = Modifier.fillMaxWidth()) {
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
            Reveal(shown = shown, delayMs = 280, modifier = Modifier.fillMaxWidth()) {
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

    if (emergencyOpen) {
        EmergencyDialog(
            initial = detail.emergency,
            onDismiss = { emergencyOpen = false },
            onSave = { info ->
                emergencyOpen = false
                viewModel.saveEmergency(contact.id, info)
            },
        )
    }

    if (medicalOpen) {
        MedicalDialog(
            initial = detail.medical,
            onDismiss = { medicalOpen = false },
            onSave = { info ->
                medicalOpen = false
                viewModel.saveMedical(contact.id, info)
            },
        )
    }
}

private fun emergencyLines(info: EmergencyInfo): List<String> {
    if (info.isEmpty) return emptyList()
    val head = listOfNotNull(
        info.name.takeIf { it.isNotBlank() },
        info.relation.takeIf { it.isNotBlank() }?.let { "（$it）" },
    ).joinToString("")
    return listOfNotNull(
        head.takeIf { it.isNotBlank() }?.let { "姓名：$it" },
        info.phone.takeIf { it.isNotBlank() }?.let { "电话：$it" },
    )
}

private fun medicalLines(info: MedicalInfo): List<String> {
    if (info.isEmpty) return emptyList()
    return listOfNotNull(
        info.bloodType.takeIf { it.isNotBlank() }?.let { "血型：$it" },
        info.allergies.takeIf { it.isNotBlank() }?.let { "过敏史：$it" },
        info.conditions.takeIf { it.isNotBlank() }?.let { "既往病史：$it" },
        info.medications.takeIf { it.isNotBlank() }?.let { "常用药物：$it" },
        info.note.takeIf { it.isNotBlank() }?.let { "备注：$it" },
    )
}

/** 详情页电话卡片：大号号码 + 类型副标题 + 「最近」角标 + 短信按钮。 */
@Composable
private fun PhoneCard(
    phone: ContactPhone,
    isRecent: Boolean,
    onDial: () -> Unit,
    onSms: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .pressScale(interaction, pressedScale = 0.98f)
            .clip(ContactsShapes.Card)
            .background(palette.surface)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
            ) {
                haptics.tick()
                onDial()
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = PhoneFormatter.format(phone.number),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isRecent) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.accentSoft)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "最近",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                            color = palette.onAccentSoft,
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = phone.type.displayName,
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
            )
        }
        Spacer(Modifier.width(10.dp))
        CircleActionButton(
            icon = AppIconKind.Message,
            description = "发短信",
            onClick = onSms,
        )
    }
}

/** 可编辑的信息卡片（紧急联系人 / 医疗信息）：图标 + 标题 + 摘要或空提示 + 箭头。 */
@Composable
private fun InfoCard(
    icon: AppIconKind,
    iconTint: Color,
    iconSoft: Color,
    title: String,
    lines: List<String>,
    emptyHint: String,
    onClick: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .pressScale(interaction, pressedScale = 0.98f)
            .clip(ContactsShapes.Card)
            .background(palette.surface)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon = icon, tint = iconTint, soft = iconSoft, size = 36)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.text,
            )
            Spacer(Modifier.height(2.dp))
            if (lines.isEmpty()) {
                Text(
                    text = emptyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            } else {
                lines.forEach { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        AppIcon(
            kind = AppIconKind.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = palette.muted,
            strokeWidth = 1.9.dp,
        )
    }
}

@Composable
private fun EmergencyDialog(
    initial: EmergencyInfo,
    onDismiss: () -> Unit,
    onSave: (EmergencyInfo) -> Unit,
) {
    val palette = LocalContactsPalette.current
    var name by remember { mutableStateOf(initial.name) }
    var relation by remember { mutableStateOf(initial.relation) }
    var phone by remember { mutableStateOf(initial.phone) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = palette.surface,
        titleContentColor = palette.text,
        title = { Text("紧急联系人", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormTextField(value = name, onValueChange = { name = it }, label = "姓名", placeholder = "紧急联系人姓名")
                FormTextField(value = relation, onValueChange = { relation = it }, label = "关系", placeholder = "如：父母、配偶、朋友")
                FormTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = "电话",
                    placeholder = "紧急联系电话",
                    keyboardType = KeyboardType.Phone,
                )
                Text(
                    text = "仅保存在本机，不会写入系统通讯录。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
        },
        confirmButton = {
            PillButton(
                label = "保存",
                primary = true,
                onClick = { onSave(EmergencyInfo(name = name, relation = relation, phone = phone)) },
            )
        },
        dismissButton = {
            PillButton(label = "取消", primary = false, onClick = onDismiss)
        },
    )
}

@Composable
private fun MedicalDialog(
    initial: MedicalInfo,
    onDismiss: () -> Unit,
    onSave: (MedicalInfo) -> Unit,
) {
    val palette = LocalContactsPalette.current
    var bloodType by remember { mutableStateOf(initial.bloodType) }
    var allergies by remember { mutableStateOf(initial.allergies) }
    var conditions by remember { mutableStateOf(initial.conditions) }
    var medications by remember { mutableStateOf(initial.medications) }
    var note by remember { mutableStateOf(initial.note) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = palette.surface,
        titleContentColor = palette.text,
        title = { Text("医疗信息", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormTextField(value = bloodType, onValueChange = { bloodType = it }, label = "血型", placeholder = "如：A / B / O / AB")
                FormTextField(value = allergies, onValueChange = { allergies = it }, label = "过敏史", placeholder = "药物或食物过敏")
                FormTextField(value = conditions, onValueChange = { conditions = it }, label = "既往病史", placeholder = "选填")
                FormTextField(value = medications, onValueChange = { medications = it }, label = "常用药物", placeholder = "选填")
                FormTextField(value = note, onValueChange = { note = it }, label = "备注", placeholder = "选填")
                Text(
                    text = "仅保存在本机，不会写入系统通讯录。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                )
            }
        },
        confirmButton = {
            PillButton(
                label = "保存",
                primary = true,
                onClick = {
                    onSave(
                        MedicalInfo(
                            bloodType = bloodType,
                            allergies = allergies,
                            conditions = conditions,
                            medications = medications,
                            note = note,
                        ),
                    )
                },
            )
        },
        dismissButton = {
            PillButton(label = "取消", primary = false, onClick = onDismiss)
        },
    )
}

// ---------------- 二维码 ----------------

@Composable
private fun QrDialog(
    contact: Contact,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val matrix = remember(contact) {
        val vcard = VCard.write(contact)
        QrCodeEncoder.encodeText(vcard) ?: QrCodeEncoder.encodeText(
            buildString {
                append(contact.displayName)
                contact.primaryPhone?.let { append("\n").append(it.number) }
            },
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = palette.surface,
        titleContentColor = palette.text,
        title = { Text("联系人二维码", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (matrix != null) {
                    QrCanvas(matrix = matrix, modifier = Modifier.size(248.dp))
                } else {
                    Text(
                        text = "联系人信息过长，无法生成二维码",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = contact.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "用相机或其他手机扫描，可保存为联系人名片",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    textAlign = TextAlign.Center,
                )
            }
        },
        confirmButton = {
            PillButton(label = "分享联系人", primary = true, icon = AppIconKind.Share, onClick = onShare)
        },
        dismissButton = {
            PillButton(label = "关闭", primary = false, onClick = onDismiss)
        },
    )
}

/** 纯 Canvas 绘制二维码（白底黑块，四周保留 4 模块静区）。 */
@Composable
private fun QrCanvas(matrix: QrMatrix, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val quiet = 4
            val total = matrix.size + quiet * 2
            val cell = size.minDimension / total
            for (y in 0 until matrix.size) {
                for (x in 0 until matrix.size) {
                    if (matrix.isDark(x, y)) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset((x + quiet) * cell, (y + quiet) * cell),
                            size = Size(cell + 0.35f, cell + 0.35f),
                        )
                    }
                }
            }
        }
    }
}

// ---------------- 通用小组件 ----------------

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
