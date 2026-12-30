package com.zenkit.contacts.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.contacts.domain.calls.CallLogFormatter
import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.model.CallDirection
import com.zenkit.contacts.domain.model.CallLogEntry
import com.zenkit.contacts.domain.model.ContactSummary
import com.zenkit.contacts.permissions.ContactsPermissions
import com.zenkit.contacts.ui.CallFilter
import com.zenkit.contacts.ui.CallPermissionState
import com.zenkit.contacts.ui.ContactIntents
import com.zenkit.contacts.ui.ContactsUiState
import com.zenkit.contacts.ui.ContactsViewModel
import com.zenkit.contacts.ui.components.AppIcon
import com.zenkit.contacts.ui.components.AppIconKind
import com.zenkit.contacts.ui.components.ContactAvatar
import com.zenkit.contacts.ui.components.pressScale
import com.zenkit.contacts.ui.components.rememberContactsHaptics
import com.zenkit.contacts.ui.theme.ContactsShapes
import com.zenkit.contacts.ui.theme.LocalContactsPalette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 统一的拨号入口：优先交给同套件「电话」应用，回退系统拨号器并提示。 */
internal fun dialWithFeedback(
    context: android.content.Context,
    number: String,
    viewModel: ContactsViewModel,
) {
    when (ContactIntents.dialDetailed(context, number)) {
        ContactIntents.DialOutcome.PHONE_APP -> Unit
        ContactIntents.DialOutcome.SYSTEM_DIALER ->
            viewModel.notify("未找到「电话」应用，已交给系统默认拨号器")
        ContactIntents.DialOutcome.UNAVAILABLE ->
            viewModel.notify("未找到可用的电话应用")
    }
}

private enum class CallContent { PERMISSION, DENIED, LOADING, ERROR, EMPTY, NO_RESULT, LIST }

@Composable
fun CallsScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    val context = LocalContext.current
    val haptics = rememberContactsHaptics()
    var searching by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var detailEntry by remember { mutableStateOf<CallLogEntry?>(null) }

    BackHandler(enabled = searching) {
        searching = false
        viewModel.onCallQueryChange("")
    }

    // 号码 → 联系人（用于显示头像与「查看联系人」）
    val contactByNumber = remember(state.allContacts) {
        val map = HashMap<String, ContactSummary>()
        state.allContacts.forEach { contact ->
            contact.phones.forEach { phone ->
                val key = PhoneFormatter.canonicalKey(phone)
                if (key.isNotEmpty()) map.putIfAbsent(key, contact)
            }
        }
        map
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (searching) {
                    CallSearchField(
                        query = state.callQuery,
                        onQueryChange = viewModel::onCallQueryChange,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    val closeInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .pressScale(closeInteraction, pressedScale = 0.93f)
                            .clip(ContactsShapes.Pill)
                            .clickable(
                                interactionSource = closeInteraction,
                                indication = LocalIndication.current,
                            ) {
                                haptics.tick()
                                searching = false
                                viewModel.onCallQueryChange("")
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Text("取消", style = MaterialTheme.typography.labelLarge, color = palette.onAccentSoft)
                    }
                } else {
                    Text(
                        text = "通话",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.text,
                        modifier = Modifier.weight(1f),
                    )
                    TopCircleButton(
                        icon = AppIconKind.Search,
                        description = "搜索通话记录",
                        onClick = {
                            haptics.tick()
                            searching = true
                        },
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
                            CallMenuItem(AppIconKind.DialPad, "打开拨号盘") {
                                menuOpen = false
                                viewModel.openDialPad()
                            }
                            CallMenuItem(AppIconKind.Import, "刷新通话记录") {
                                menuOpen = false
                                viewModel.retryCallLog()
                            }
                        }
                    }
                }
            }

            if (state.callPermission == CallPermissionState.GRANTED) {
                Row(
                    modifier = Modifier.padding(top = 6.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CallFilterPill(
                        label = "全部",
                        selected = state.callFilter == CallFilter.ALL,
                        onClick = {
                            haptics.tick()
                            viewModel.onCallFilterChange(CallFilter.ALL)
                        },
                    )
                    CallFilterPill(
                        label = if (state.missedCallCount > 0) "未接 ${state.missedCallCount}" else "未接",
                        selected = state.callFilter == CallFilter.MISSED,
                        onClick = {
                            haptics.tick()
                            viewModel.onCallFilterChange(CallFilter.MISSED)
                        },
                    )
                }
            }
        }

        val contentState = when {
            state.callPermission == CallPermissionState.NEED_REQUEST -> CallContent.PERMISSION
            state.callPermission == CallPermissionState.DENIED -> CallContent.DENIED
            state.callLoading && !state.callLogLoaded -> CallContent.LOADING
            state.callError != null && state.callLog.isEmpty() -> CallContent.ERROR
            state.callLog.isEmpty() -> CallContent.EMPTY
            state.callEntries.isEmpty() -> CallContent.NO_RESULT
            else -> CallContent.LIST
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when (contentState) {
                CallContent.PERMISSION -> CallCenteredState {
                    StateBadge(AppIconKind.Phone)
                    Spacer(Modifier.height(16.dp))
                    Text("查看通话记录", style = MaterialTheme.typography.titleMedium, color = palette.text)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "授权读取通话记录后，这里会显示本机最近的呼入、呼出与未接电话。\n通话记录只在内存中展示，不会保存副本或上传。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    PillButton(
                        label = "允许访问通话记录",
                        primary = true,
                        icon = AppIconKind.Phone,
                        onClick = viewModel::requestCallLogPermission,
                    )
                }

                CallContent.DENIED -> CallCenteredState {
                    StateBadge(AppIconKind.Phone)
                    Spacer(Modifier.height(16.dp))
                    Text("未获得通话记录权限", style = MaterialTheme.typography.titleMedium, color = palette.text)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "可以在系统设置中为「电话本」开启通话记录权限，或重新授权。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton(label = "重新授权", primary = true, icon = AppIconKind.Check, onClick = viewModel::requestCallLogPermission)
                        PillButton(
                            label = "去设置",
                            primary = false,
                            onClick = { ContactsPermissions.openAppSettings(context) },
                        )
                    }
                }

                CallContent.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp)
                }

                CallContent.ERROR -> CallCenteredState {
                    StateBadge(AppIconKind.Phone)
                    Spacer(Modifier.height(16.dp))
                    Text("读取通话记录失败", style = MaterialTheme.typography.titleMedium, color = palette.text)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        state.callError ?: "请稍后重试",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    PillButton(label = "重试", primary = true, icon = AppIconKind.Check, onClick = viewModel::retryCallLog)
                }

                CallContent.EMPTY -> CallCenteredState {
                    StateBadge(AppIconKind.Phone)
                    Spacer(Modifier.height(16.dp))
                    Text("暂无通话记录", style = MaterialTheme.typography.titleMedium, color = palette.text)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "拨打电话后，呼入、呼出与未接记录会显示在这里。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                    )
                }

                CallContent.NO_RESULT -> CallCenteredState {
                    StateBadge(AppIconKind.Search)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        if (state.callFilter == CallFilter.MISSED && state.callQuery.isNotBlank()) "没有匹配的未接来电" else "没有找到匹配的通话记录",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.text,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "试试其他姓名或号码片段。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    PillButton(
                        label = "清除筛选",
                        primary = false,
                        icon = AppIconKind.Close,
                        onClick = {
                            viewModel.onCallQueryChange("")
                            viewModel.onCallFilterChange(CallFilter.ALL)
                        },
                    )
                }

                CallContent.LIST -> {
                    val now = System.currentTimeMillis()
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 168.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(items = state.callEntries, key = { "call-${it.id}" }) { entry ->
                            val matched = contactByNumber[PhoneFormatter.canonicalKey(entry.number)]
                            CallRow(
                                entry = entry,
                                nowMillis = now,
                                photoUri = matched?.photoUri,
                                operatorName = state.operatorName,
                                onClick = { dialWithFeedback(context, entry.number, viewModel) },
                                onDetail = { detailEntry = entry },
                            )
                        }
                    }
                }
            }
        }
    }

    detailEntry?.let { entry ->
        CallDetailDialog(
            entry = entry,
            contactId = state.contactIdForNumber(entry.number),
            vCardName = contactByNumber[PhoneFormatter.canonicalKey(entry.number)]?.displayName,
            onDismiss = { detailEntry = null },
            onDial = {
                detailEntry = null
                dialWithFeedback(context, entry.number, viewModel)
            },
            onSms = {
                detailEntry = null
                if (!ContactIntents.sms(context, entry.number)) viewModel.notify("未找到可用的短信应用")
            },
            onOpenContact = { id ->
                detailEntry = null
                viewModel.openContact(id)
            },
        )
    }
}

@Composable
private fun CallSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalContactsPalette.current
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(ContactsShapes.Pill)
            .background(palette.surface)
            .border(1.dp, palette.hairline, ContactsShapes.Pill)
            .padding(start = 14.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(kind = AppIconKind.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = palette.muted)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text("搜索姓名或号码", style = MaterialTheme.typography.bodyMedium, color = palette.muted, maxLines = 1)
            }
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, color = palette.text),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(palette.accent),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CallMenuItem(icon: AppIconKind, label: String, onClick: () -> Unit) {
    val palette = LocalContactsPalette.current
    DropdownMenuItem(
        text = { Text(label, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = {
            AppIcon(kind = icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = palette.onAccentSoft)
        },
        onClick = onClick,
    )
}

@Composable
private fun CallFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressScale(interaction, pressedScale = 0.94f)
            .clip(ContactsShapes.Pill)
            .background(if (selected) palette.accent else palette.surface)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.onAccent else palette.muted,
        )
    }
}

@Composable
private fun CallRow(
    entry: CallLogEntry,
    nowMillis: Long,
    photoUri: String?,
    operatorName: String?,
    onClick: () -> Unit,
    onDetail: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val interaction = remember { MutableInteractionSource() }
    val detailInteraction = remember { MutableInteractionSource() }
    val missed = entry.direction == CallDirection.MISSED
    val name = CallLogFormatter.displayName(entry)
    val showNumberLine = !entry.cachedName.isNullOrBlank() && PhoneFormatter.digits(entry.number).isNotEmpty()
    val directionIcon = when (entry.direction) {
        CallDirection.INCOMING -> AppIconKind.CallIncoming
        CallDirection.OUTGOING -> AppIconKind.CallOutgoing
        CallDirection.MISSED -> AppIconKind.CallMissed
        CallDirection.REJECTED -> AppIconKind.Close
        CallDirection.UNKNOWN -> AppIconKind.Phone
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(68.dp)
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
        ContactAvatar(name = name, photoUri = photoUri, size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                color = if (missed) palette.danger else palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(
                    kind = directionIcon,
                    contentDescription = CallLogFormatter.directionLabel(entry.direction),
                    modifier = Modifier.size(13.dp),
                    tint = if (missed) palette.danger else palette.muted,
                    strokeWidth = 1.9.dp,
                )
                if (showNumberLine) {
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = CallLogFormatter.formatNumber(entry.number),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                val sim = entry.simLabel?.trim().orEmpty()
                if (sim.isNotEmpty()) {
                    Spacer(Modifier.width(6.dp))
                    SimTag(text = sim)
                }
                if (!operatorName.isNullOrBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = operatorName,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = CallLogFormatter.formatTime(entry.timestampMillis, nowMillis),
            style = MaterialTheme.typography.bodySmall,
            color = if (missed) palette.danger else palette.muted,
        )
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .pressScale(detailInteraction, pressedScale = 0.86f)
                .size(36.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = detailInteraction,
                    indication = LocalIndication.current,
                ) {
                    haptics.tick()
                    onDetail()
                },
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = AppIconKind.Info,
                contentDescription = "通话详情",
                modifier = Modifier.size(19.dp),
                tint = palette.muted,
                strokeWidth = 1.9.dp,
            )
        }
    }
}

@Composable
private fun SimTag(text: String) {
    val palette = LocalContactsPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(palette.accentSoft)
            .padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 12.sp),
            color = palette.onAccentSoft,
            maxLines = 1,
        )
    }
}

@Composable
private fun CallCenteredState(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
    }
}

private val CALL_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm")

@Composable
private fun CallDetailDialog(
    entry: CallLogEntry,
    contactId: Long?,
    vCardName: String?,
    onDismiss: () -> Unit,
    onDial: () -> Unit,
    onSms: () -> Unit,
    onOpenContact: (Long) -> Unit,
) {
    val palette = LocalContactsPalette.current
    val time = remember(entry.timestampMillis) {
        Instant.ofEpochMilli(entry.timestampMillis).atZone(ZoneId.systemDefault()).format(CALL_TIME_FORMAT)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = palette.surface,
        titleContentColor = palette.text,
        textContentColor = palette.muted,
        title = {
            Text(
                text = CallLogFormatter.displayName(entry),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column {
                CallInfoLine("号码", CallLogFormatter.formatNumber(entry.number))
                CallInfoLine("类型", CallLogFormatter.directionLabel(entry.direction))
                CallInfoLine("时间", time)
                CallLogFormatter.duration(entry.durationSeconds)?.let { CallInfoLine("时长", it) }
                entry.simLabel?.takeIf { it.isNotBlank() }?.let { CallInfoLine("SIM 卡", it) }
                Spacer(Modifier.height(10.dp))
                DialogActionRow(AppIconKind.Phone, "拨号", palette.accentSoft, palette.onAccentSoft, onDial)
                Spacer(Modifier.height(8.dp))
                DialogActionRow(AppIconKind.Message, "发短信", palette.accentSoft, palette.onAccentSoft, onSms)
                if (contactId != null) {
                    Spacer(Modifier.height(8.dp))
                    DialogActionRow(
                        icon = AppIconKind.Person,
                        label = if (vCardName != null) "查看联系人「$vCardName」" else "查看联系人",
                        soft = palette.accentSoft,
                        tint = palette.onAccentSoft,
                        onClick = { onOpenContact(contactId) },
                    )
                }
            }
        },
        confirmButton = {
            PillButton(label = "关闭", primary = false, onClick = onDismiss)
        },
    )
}

@Composable
private fun CallInfoLine(label: String, value: String) {
    val palette = LocalContactsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = palette.muted, modifier = Modifier.width(56.dp))
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = palette.text)
    }
}

@Composable
private fun DialogActionRow(
    icon: AppIconKind,
    label: String,
    soft: Color,
    tint: Color,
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
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon = icon, tint = tint, soft = soft, size = 32)
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---------------- 拨号盘 ----------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DialPadSheet(state: ContactsUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    val context = LocalContext.current
    val haptics = rememberContactsHaptics()
    val input = state.dialPadInput

    Box(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.scrim)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { viewModel.closeDialPad() },
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(ContactsShapes.Sheet)
                .background(palette.surface)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 14.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.hairline),
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (input.isEmpty()) {
                    Text("输入号码", style = MaterialTheme.typography.titleLarge, color = palette.muted)
                } else {
                    Text(
                        text = formatDialInput(input),
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (input.isNotEmpty()) {
                    val clearInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .pressScale(clearInteraction, pressedScale = 0.86f)
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(palette.surfaceAlt)
                            .clickable(
                                interactionSource = clearInteraction,
                                indication = LocalIndication.current,
                            ) {
                                haptics.tick()
                                viewModel.dialPadClear()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(kind = AppIconKind.Close, contentDescription = "清空号码", modifier = Modifier.size(14.dp), tint = palette.muted, strokeWidth = 2.2.dp)
                    }
                }
            }
            val matches = state.dialPadMatches
            if (matches.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.surfaceAlt),
                ) {
                    matches.forEach { contact ->
                        DialPadMatchRow(
                            contact = contact,
                            photoVersion = state.photoVersions[contact.id] ?: 0L,
                            onOpen = {
                                viewModel.finishDial()
                                viewModel.openContact(contact.id)
                            },
                            onDial = contact.primaryPhone?.let { number ->
                                {
                                    dialWithFeedback(context, number, viewModel)
                                    viewModel.finishDial()
                                }
                            },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            } else {
                Spacer(Modifier.height(6.dp))
            }
            val keys = listOf(
                Triple("1", "", ""),
                Triple("2", "ABC", ""),
                Triple("3", "DEF", ""),
                Triple("4", "GHI", ""),
                Triple("5", "JKL", ""),
                Triple("6", "MNO", ""),
                Triple("7", "PQRS", ""),
                Triple("8", "TUV", ""),
                Triple("9", "WXYZ", ""),
                Triple("*", "", ""),
                Triple("0", "+", "+"),
                Triple("#", "", ""),
            )
            keys.chunked(3).forEach { rowKeys ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    rowKeys.forEach { (digit, sub, longText) ->
                        DialKey(
                            digit = digit,
                            sub = sub,
                            onLongClick = if (longText.isNotEmpty()) {
                                {
                                    haptics.tick()
                                    viewModel.dialPadAppend(longText)
                                }
                            } else {
                                null
                            },
                            onClick = {
                                haptics.tick()
                                viewModel.dialPadAppend(digit)
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                val callInteraction = remember { MutableInteractionSource() }
                val enabled = input.isNotEmpty()
                Box(
                    modifier = Modifier
                        .pressScale(callInteraction, pressedScale = 0.9f)
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(if (enabled) palette.accent else palette.accent.copy(alpha = 0.35f))
                        .clickable(
                            interactionSource = callInteraction,
                            indication = LocalIndication.current,
                            enabled = enabled,
                        ) {
                            haptics.confirm()
                            val number = input
                            dialWithFeedback(context, number, viewModel)
                            viewModel.finishDial()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        kind = AppIconKind.Phone,
                        contentDescription = "拨打",
                        modifier = Modifier.size(26.dp),
                        tint = if (enabled) palette.onAccent else palette.onAccent.copy(alpha = 0.6f),
                        strokeWidth = 2.1.dp,
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(62.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (input.isNotEmpty()) {
                        val backInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .pressScale(backInteraction, pressedScale = 0.86f)
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = backInteraction,
                                    indication = LocalIndication.current,
                                ) {
                                    haptics.tick()
                                    viewModel.dialPadBackspace()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            AppIcon(
                                kind = AppIconKind.Backspace,
                                contentDescription = "删除一位",
                                modifier = Modifier.size(24.dp),
                                tint = palette.text,
                                strokeWidth = 1.9.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialPadMatchRow(
    contact: ContactSummary,
    photoVersion: Long,
    onOpen: () -> Unit,
    onDial: (() -> Unit)?,
) {
    val palette = LocalContactsPalette.current
    val rowInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = rowInteraction,
                indication = LocalIndication.current,
                onClick = onOpen,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ContactAvatar(
            name = contact.displayName,
            photoUri = contact.photoUri,
            size = 34.dp,
            version = photoVersion,
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = contact.displayName,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = contact.primaryPhone?.let { PhoneFormatter.format(it) }.orEmpty()
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onDial != null) {
            val dialInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .pressScale(dialInteraction, pressedScale = 0.88f)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.18f))
                    .clickable(
                        interactionSource = dialInteraction,
                        indication = LocalIndication.current,
                        onClick = onDial,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    kind = AppIconKind.Phone,
                    contentDescription = "拨打 ${contact.displayName}",
                    modifier = Modifier.size(16.dp),
                    tint = palette.accent,
                    strokeWidth = 2.0.dp,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DialKey(
    digit: String,
    sub: String,
    onLongClick: (() -> Unit)?,
    onClick: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressScale(interaction, pressedScale = 0.9f)
            .size(width = 84.dp, height = 64.dp)
            .clip(RoundedCornerShape(24.dp))
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = digit,
                fontSize = 27.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Medium,
                color = palette.text,
            )
            if (sub.isNotEmpty()) {
                Text(
                    text = sub,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.muted,
                )
            }
        }
    }
}

/** 拨号盘显示：3-4-4 分段，便于阅读。 */
private fun formatDialInput(input: String): String {
    if (input.length <= 3) return input
    val parts = mutableListOf(input.substring(0, 3))
    var i = 3
    while (i < input.length) {
        val end = minOf(i + 4, input.length)
        parts += input.substring(i, end)
        i = end
    }
    return parts.joinToString(" ")
}
