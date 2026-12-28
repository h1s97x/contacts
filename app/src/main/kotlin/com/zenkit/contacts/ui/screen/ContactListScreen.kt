package com.zenkit.contacts.ui.screen

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.model.ContactSummary
import com.zenkit.contacts.ui.ContactsUiState
import com.zenkit.contacts.ui.ContactsViewModel
import com.zenkit.contacts.ui.PermissionUiState
import com.zenkit.contacts.ui.components.AppIcon
import com.zenkit.contacts.ui.components.AppIconKind
import com.zenkit.contacts.ui.components.ContactAvatar
import com.zenkit.contacts.ui.theme.ContactsShapes
import com.zenkit.contacts.ui.theme.LocalContactsPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactListScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    var searching by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val closeSearch: () -> Unit = {
        searching = false
        viewModel.onQueryChange("")
        keyboard?.hide()
    }

    BackHandler(enabled = searching) { closeSearch() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp),
            ) {
                if (searching) {
                    SearchField(
                        query = state.query,
                        onQueryChange = viewModel::onQueryChange,
                        onClose = closeSearch,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "联系人",
                                style = MaterialTheme.typography.headlineLarge,
                                color = palette.text,
                            )
                            Text(
                                text = "共 ${state.totalCount} 位 · 收藏 ${state.starredCount} 位",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.muted,
                            )
                        }
                        HeaderIconButton(
                            icon = AppIconKind.Search,
                            description = "搜索联系人",
                            onClick = { searching = true },
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterPill(
                        label = "全部",
                        count = state.totalCount,
                        selected = !state.starredOnly,
                        icon = null,
                        onClick = { viewModel.onStarredFilterChange(false) },
                    )
                    FilterPill(
                        label = "收藏",
                        count = state.starredCount,
                        selected = state.starredOnly,
                        icon = AppIconKind.StarFilled,
                        onClick = { viewModel.onStarredFilterChange(true) },
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = 8.dp),
            ) {
                when {
                    state.loading && state.allContacts.isEmpty() -> {
                        ListCenteredState {
                            CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp)
                            Spacer(Modifier.height(14.dp))
                            Text("正在读取联系人…", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                        }
                    }

                    state.error != null && state.allContacts.isEmpty() -> {
                        ListCenteredState {
                            StateBadge(AppIconKind.Person)
                            Spacer(Modifier.height(14.dp))
                            Text("读取联系人失败", style = MaterialTheme.typography.titleMedium, color = palette.text)
                            Spacer(Modifier.height(6.dp))
                            Text(state.error, style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                            Spacer(Modifier.height(18.dp))
                            PillButton(label = "重试", primary = true, onClick = viewModel::retryLoad)
                        }
                    }

                    state.allContacts.isEmpty() -> {
                        ListCenteredState {
                            StateBadge(AppIconKind.Person)
                            Spacer(Modifier.height(14.dp))
                            Text("还没有联系人", style = MaterialTheme.typography.titleMedium, color = palette.text)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "点击右下角 + 新建第一位联系人，\n联系人会保存在本机系统通讯录中。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.muted,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }

                    state.visibleCount == 0 -> {
                        ListCenteredState {
                            StateBadge(AppIconKind.Search)
                            Spacer(Modifier.height(14.dp))
                            Text("没有找到匹配的联系人", style = MaterialTheme.typography.titleMedium, color = palette.text)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (state.starredOnly) "还没有收藏的联系人，可在联系人详情页点击星标收藏。" else "试试其他关键词：姓名、拼音首字母或号码片段。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.muted,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                            Spacer(Modifier.height(18.dp))
                            PillButton(label = "清除筛选", primary = false, onClick = viewModel::clearFilters)
                        }
                    }

                    else -> {
                        val headerIndex = remember(state.sections) {
                            var index = 0
                            val map = HashMap<String, Int>()
                            state.sections.forEach { section ->
                                map[section.key] = index
                                index += 1 + section.contacts.size
                            }
                            map
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 120.dp),
                        ) {
                            state.sections.forEach { section ->
                                stickyHeader(key = "header-${section.key}") {
                                    SectionHeader(section.key, section.contacts.size)
                                }
                                itemsIndexed(
                                    items = section.contacts,
                                    key = { _, contact -> "contact-${contact.id}" },
                                ) { index, contact ->
                                    val first = index == 0
                                    val last = index == section.contacts.size - 1
                                    val shape = RoundedCornerShape(
                                        topStart = if (first) 18.dp else 5.dp,
                                        topEnd = if (first) 18.dp else 5.dp,
                                        bottomStart = if (last) 18.dp else 5.dp,
                                        bottomEnd = if (last) 18.dp else 5.dp,
                                    )
                                    ContactRow(
                                        contact = contact,
                                        shape = shape,
                                        onClick = { viewModel.openContact(contact.id) },
                                    )
                                }
                            }
                        }
                        AlphabetIndexBar(
                            headerIndex = headerIndex,
                            onSelect = { key ->
                                headerIndex[key]?.let { target ->
                                    scope.launch { listState.scrollToItem(target) }
                                }
                            },
                            modifier = Modifier.align(Alignment.CenterEnd),
                        )
                    }
                }
            }
        }

        if (state.permission == PermissionUiState.GRANTED) {
            FloatingActionButton(
                onClick = viewModel::newContact,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(20.dp),
                shape = CircleShape,
                containerColor = palette.accent,
                contentColor = palette.onAccent,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
            ) {
                AppIcon(
                    kind = AppIconKind.Plus,
                    contentDescription = "新建联系人",
                    tint = palette.onAccent,
                    strokeWidth = 2.4.dp,
                )
            }
        }
    }
}

@Composable
private fun HeaderIconButton(
    icon: AppIconKind,
    description: String,
    onClick: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(palette.surface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(kind = icon, contentDescription = description, tint = palette.text)
    }
}

@Composable
private fun FilterPill(
    label: String,
    count: Int,
    selected: Boolean,
    icon: AppIconKind?,
    onClick: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    Row(
        modifier = Modifier
            .clip(ContactsShapes.Pill)
            .background(if (selected) palette.accent else palette.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected && icon != null) {
            AppIcon(kind = icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = palette.onAccent)
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.onAccent else palette.text,
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.onAccent.copy(alpha = 0.72f) else palette.muted,
        )
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalContactsPalette.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(ContactsShapes.Pill)
            .background(palette.surface)
            .padding(start = 14.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(kind = AppIconKind.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = palette.muted)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "搜索姓名、拼音首字母或号码",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.muted,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, color = palette.text),
                cursorBrush = SolidColor(palette.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        }
        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(kind = AppIconKind.Close, contentDescription = "清空搜索", modifier = Modifier.size(15.dp), tint = palette.muted)
            }
        }
        Box(
            modifier = Modifier
                .clip(ContactsShapes.Pill)
                .clickable(onClick = onClose)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Text("取消", style = MaterialTheme.typography.labelLarge, color = palette.onAccentSoft)
        }
    }
}

@Composable
private fun SectionHeader(key: String, count: Int) {
    val palette = LocalContactsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
            .padding(start = 28.dp, end = 30.dp, top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
            color = palette.onAccentSoft,
        )
        Spacer(Modifier.width(6.dp))
        Text(text = count.toString(), style = MaterialTheme.typography.labelSmall, color = palette.muted)
    }
}

@Composable
private fun ContactRow(
    contact: ContactSummary,
    shape: Shape,
    onClick: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 30.dp, top = 2.dp, bottom = 2.dp)
            .height(62.dp)
            .clip(shape)
            .background(palette.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ContactAvatar(name = contact.displayName, photoUri = contact.photoUri, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = contact.displayName,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val phone = contact.primaryPhone
            val secondary = if (phone != null) PhoneFormatter.format(phone) else contact.emails.firstOrNull()
            if (!secondary.isNullOrEmpty()) {
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (contact.starred) {
            Spacer(Modifier.width(8.dp))
            AppIcon(
                kind = AppIconKind.StarFilled,
                contentDescription = "已收藏",
                modifier = Modifier.size(16.dp),
                tint = palette.accent,
            )
        }
    }
}

@Composable
private fun AlphabetIndexBar(
    headerIndex: Map<String, Int>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalContactsPalette.current
    val letters = remember { ('A'..'Z').map { it.toString() } + "#" }
    var activeKey by remember { mutableStateOf<String?>(null) }

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 2.dp)
                .width(24.dp)
                .pointerInput(headerIndex) {
                    fun keyAt(y: Float): String {
                        val itemHeight = size.height / letters.size.toFloat()
                        val index = (y / itemHeight).toInt().coerceIn(0, letters.size - 1)
                        return letters[index]
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var current = keyAt(down.position.y)
                        activeKey = current
                        onSelect(current)
                        down.consume()
                        drag(down.id) { change ->
                            val next = keyAt(change.position.y)
                            if (next != current) {
                                current = next
                                activeKey = next
                                onSelect(next)
                            }
                            change.consume()
                        }
                        activeKey = null
                    }
                },
        ) {
            letters.forEach { letter ->
                val available = headerIndex.containsKey(letter)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = letter,
                        fontSize = 10.sp,
                        fontWeight = if (activeKey == letter) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            activeKey == letter -> palette.onAccent
                            available -> palette.onAccentSoft
                            else -> palette.muted.copy(alpha = 0.45f)
                        },
                    )
                }
            }
        }
        val active = activeKey
        if (active != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 40.dp)
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(palette.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = active,
                    color = palette.onAccent,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ListCenteredState(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            content()
        }
    }
}

@Composable
fun StateBadge(icon: AppIconKind) {
    val palette = LocalContactsPalette.current
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(palette.accentSoft),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(kind = icon, contentDescription = null, modifier = Modifier.size(32.dp), tint = palette.onAccentSoft, strokeWidth = 1.8.dp)
    }
}

@Composable
fun PillButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: AppIconKind? = null,
    enabled: Boolean = true,
) {
    val palette = LocalContactsPalette.current
    val background = when {
        primary && enabled -> palette.accent
        primary -> palette.accent.copy(alpha = 0.35f)
        else -> palette.surface
    }
    val contentColor = when {
        primary && enabled -> palette.onAccent
        primary -> palette.onAccent.copy(alpha = 0.6f)
        enabled -> palette.text
        else -> palette.muted
    }
    Row(
        modifier = modifier
            .clip(ContactsShapes.Pill)
            .background(background)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 11.dp)
            .alpha(if (enabled) 1f else 0.8f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            AppIcon(kind = icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = contentColor, strokeWidth = 1.9.dp)
            Spacer(Modifier.width(6.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = contentColor)
    }
}
