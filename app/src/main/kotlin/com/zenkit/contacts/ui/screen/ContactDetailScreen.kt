package com.zenkit.contacts.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.contacts.domain.date.ContactDates
import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.ui.ContactIntents
import com.zenkit.contacts.ui.ContactsViewModel
import com.zenkit.contacts.ui.DetailUiState
import com.zenkit.contacts.ui.components.AppIcon
import com.zenkit.contacts.ui.components.AppIconKind
import com.zenkit.contacts.ui.components.ContactAvatar
import com.zenkit.contacts.ui.theme.ContactsShapes
import com.zenkit.contacts.ui.theme.LocalContactsPalette
import java.time.LocalDate

@Composable
fun ContactDetailScreen(detail: DetailUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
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
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopIconButton(icon = AppIconKind.Back, description = "返回", onClick = viewModel::closeDetail)
            Spacer(Modifier.weight(1f))
            if (contact != null) {
                TopIconButton(
                    icon = if (contact.starred) AppIconKind.StarFilled else AppIconKind.Star,
                    description = if (contact.starred) "取消收藏" else "添加到收藏",
                    tint = if (contact.starred) palette.accent else palette.muted,
                    onClick = viewModel::requestStarToggle,
                )
                Spacer(Modifier.width(4.dp))
                TopIconButton(icon = AppIconKind.Edit, description = "编辑联系人", onClick = viewModel::editContact)
            }
        }

        when {
            contact == null && detail.loading -> {
                CenteredBox {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp)
                    Spacer(Modifier.height(14.dp))
                    Text("正在加载…", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                }
            }

            contact == null -> {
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
                        PillButton(label = "重试", primary = true, onClick = { viewModel.openContact(detail.contactId) })
                        PillButton(label = "返回列表", primary = false, onClick = viewModel::closeDetail)
                    }
                }
            }

            else -> ContactDetailContent(contact = contact, viewModel = viewModel)
        }
    }
}

@Composable
private fun ContactDetailContent(contact: Contact, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    val primaryPhone = contact.primaryPhone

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
        Spacer(Modifier.height(6.dp))
        ContactAvatar(name = contact.displayName, photoUri = contact.photoUri, size = 96.dp)
        Spacer(Modifier.height(12.dp))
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
            Text("暂无电话号码，无法拨号或发短信", style = MaterialTheme.typography.bodySmall, color = palette.muted)
        }

        if (contact.phones.isNotEmpty()) {
            DetailCard(title = "电话", icon = AppIconKind.Phone) {
                contact.phones.forEachIndexed { index, phone ->
                    if (index > 0) Hairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDial(phone.number) }
                            .padding(vertical = 10.dp),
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
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(palette.accentSoft)
                                .clickable { onSms(phone.number) },
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(
                                kind = AppIconKind.Message,
                                contentDescription = "发短信",
                                modifier = Modifier.size(17.dp),
                                tint = palette.onAccentSoft,
                                strokeWidth = 1.9.dp,
                            )
                        }
                    }
                }
            }
        }

        if (contact.emails.isNotEmpty()) {
            DetailCard(title = "邮箱", icon = AppIconKind.Email) {
                contact.emails.forEachIndexed { index, email ->
                    if (index > 0) Hairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEmail(email.address) }
                            .padding(vertical = 10.dp),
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
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(palette.accentSoft)
                                .clickable { onEmail(email.address) },
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(
                                kind = AppIconKind.Email,
                                contentDescription = "发邮件",
                                modifier = Modifier.size(17.dp),
                                tint = palette.onAccentSoft,
                                strokeWidth = 1.9.dp,
                            )
                        }
                    }
                }
            }
        }

        if (contact.addresses.isNotEmpty()) {
            DetailCard(title = "地址", icon = AppIconKind.Location) {
                contact.addresses.forEachIndexed { index, address ->
                    if (index > 0) Hairline()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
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

        val birthday = contact.birthday
        val anniversary = contact.anniversary
        if (birthday != null || anniversary != null) {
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

        val note = contact.note
        if (!note.isNullOrBlank()) {
            DetailCard(title = "备注", icon = AppIconKind.Note) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.text,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun TopIconButton(
    icon: AppIconKind,
    description: String,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = LocalContactsPalette.current.text,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(kind = icon, contentDescription = description, tint = tint)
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
            .height(46.dp)
            .clip(ContactsShapes.Pill)
            .background(background)
            .clickable(enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        AppIcon(kind = icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = contentColor, strokeWidth = 1.9.dp)
        Spacer(Modifier.width(8.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = contentColor)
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(kind = icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = palette.muted, strokeWidth = 1.9.dp)
            Spacer(Modifier.width(6.dp))
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = palette.muted)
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
            .padding(vertical = 10.dp),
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
