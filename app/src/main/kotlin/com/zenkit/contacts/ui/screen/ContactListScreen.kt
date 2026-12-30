package com.zenkit.contacts.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.index.ContactIndex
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ListHeaderMode { TITLE, SEARCH, SELECTION }

private enum class ListContentState { LOADING, ERROR, EMPTY, NO_RESULT, LIST }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactListScreen(state: ContactsUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberContactsHaptics()
    val keyboard = LocalSoftwareKeyboardController.current
    var searching by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val selectionMode = state.selectionMode

    val closeSearch: () -> Unit = {
        searching = false
        viewModel.onQueryChange("")
        keyboard?.hide()
    }

    BackHandler(enabled = !selectionMode && searching) { closeSearch() }
    BackHandler(enabled = selectionMode) { viewModel.clearSelection() }

    val collapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 36
        }
    }

    val headerMode = when {
        selectionMode -> ListHeaderMode.SELECTION
        searching -> ListHeaderMode.SEARCH
        else -> ListHeaderMode.TITLE
    }

    // 会话内只播放一次入场动效的已出现联系人 id（普通集合，避免触发额外重组）
    val animatedIds = remember { hashSetOf<Long>() }
    // 增量渲染窗口：超大通讯录只组合前 renderLimit 位，滚动到底部或点索引条时再扩大
    val displaySections = remember(state.sections, state.renderLimit) {
        ContactIndex.window(state.sections, state.renderLimit)
    }
    val headerIndex = remember(displaySections) {
        var index = 0
        val map = HashMap<String, Int>()
        displaySections.forEach { section ->
            map[section.key] = index
            index += 1 + section.contacts.size
        }
        map
    }
    val availableKeys = remember(state.sections) { state.sections.mapTo(HashSet()) { it.key } }
    val sectionTotals = remember(state.sections) {
        state.sections.associate { it.key to it.contacts.size }
    }
    var pendingScrollKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pendingScrollKey, headerIndex) {
        val key = pendingScrollKey ?: return@LaunchedEffect
        val target = headerIndex[key] ?: return@LaunchedEffect
        listState.scrollToItem(target)
        pendingScrollKey = null
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp),
            ) {
                AnimatedContent(
                    targetState = headerMode,
                    transitionSpec = {
                        (fadeIn(tween(180)) + slideInVertically(tween(220, easing = FastOutSlowInEasing)) { -it / 5 }) togetherWith
                            (fadeOut(tween(120)) + slideOutVertically(tween(160)) { -it / 6 })
                    },
                    label = "listHeader",
                ) { mode ->
                    when (mode) {
                        ListHeaderMode.TITLE -> TitleHeader(
                            totalCount = state.totalCount,
                            collapsed = collapsed,
                            onSearch = {
                                haptics.tick()
                                searching = true
                            },
                            onEdit = {
                                haptics.tick()
                                viewModel.enterSelectingMode()
                            },
                            onManage = {
                                haptics.tick()
                                viewModel.selectTab(com.zenkit.contacts.ui.MainTab.MANAGE)
                            },
                            onSettings = {
                                haptics.tick()
                                viewModel.openSubPage(com.zenkit.contacts.ui.SubPage.MANAGE_DISPLAY)
                            },
                            onAbout = {
                                haptics.tick()
                                viewModel.openSubPage(com.zenkit.contacts.ui.SubPage.MANAGE_ABOUT)
                            },
                        )

                        ListHeaderMode.SEARCH -> SearchHeader(
                            query = state.query,
                            resultCount = state.visibleCount,
                            onQueryChange = viewModel::onQueryChange,
                            onClose = closeSearch,
                        )

                        ListHeaderMode.SELECTION -> SelectionHeader(
                            count = state.selectedCount,
                            allSelected = state.allVisibleSelected,
                            enabled = !state.batchBusy,
                            onClose = viewModel::clearSelection,
                            onToggleAll = viewModel::toggleSelectAll,
                        )
                    }
                }

                val dividerAlpha by animateFloatAsState(
                    targetValue = if (collapsed && !selectionMode) 1f else 0f,
                    animationSpec = tween(200),
                    label = "headerDivider",
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp)
                        .height(1.dp)
                        .graphicsLayer { alpha = dividerAlpha }
                        .background(palette.hairline),
                )
            }

            val contentState = when {
                state.loading && state.allContacts.isEmpty() -> ListContentState.LOADING
                state.error != null && state.allContacts.isEmpty() -> ListContentState.ERROR
                state.allContacts.isEmpty() -> ListContentState.EMPTY
                state.visibleCount == 0 -> ListContentState.NO_RESULT
                else -> ListContentState.LIST
            }

            val showEntries = !selectionMode && state.query.isBlank()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                AnimatedContent(
                    targetState = contentState,
                    transitionSpec = {
                        fadeIn(tween(240)) togetherWith fadeOut(tween(140))
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "listContent",
                ) { target ->
                    Box(Modifier.fillMaxSize()) {
                        when (target) {
                            ListContentState.LOADING -> LoadingSkeleton()

                            ListContentState.ERROR -> ListCenteredState {
                                StateBadge(AppIconKind.Person)
                                Spacer(Modifier.height(16.dp))
                                Text("读取联系人失败", style = MaterialTheme.typography.titleMedium, color = palette.text)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    state.error ?: "请稍后重试",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.muted,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(20.dp))
                                PillButton(label = "重试", primary = true, icon = AppIconKind.Check, onClick = viewModel::retryLoad)
                            }

                            ListContentState.EMPTY -> ListCenteredState {
                                StateBadge(AppIconKind.Person)
                                Spacer(Modifier.height(16.dp))
                                Text("还没有联系人", style = MaterialTheme.typography.titleMedium, color = palette.text)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "点击右下角 + 新建第一位联系人，\n联系人会保存在本机系统通讯录中。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.muted,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            ListContentState.NO_RESULT -> ListCenteredState {
                                StateBadge(AppIconKind.Search)
                                Spacer(Modifier.height(16.dp))
                                Text("没有找到匹配的联系人", style = MaterialTheme.typography.titleMedium, color = palette.text)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "试试其他关键词：姓名、拼音首字母或号码片段。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.muted,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(20.dp))
                                PillButton(label = "清除筛选", primary = false, icon = AppIconKind.Close, onClick = viewModel::clearFilters)
                            }

                            ListContentState.LIST -> {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = if (selectionMode) 132.dp else 150.dp),
                                ) {
                                    if (showEntries) {
                                        item(key = "entries") {
                                            HomeEntries(
                                                onMyCard = viewModel::openMyCard,
                                                onGroups = viewModel::openGroups,
                                            )
                                        }
                                    }
                                    displaySections.forEach { section ->
                                        stickyHeader(key = "header-${section.key}") {
                                            SectionHeader(section.key, sectionTotals[section.key] ?: section.contacts.size)
                                        }
                                        itemsIndexed(
                                            items = section.contacts,
                                            key = { _, contact -> "contact-${contact.id}" },
                                        ) { index, contact ->
                                            val first = index == 0
                                            val sectionRenderedAll = section.contacts.size == (sectionTotals[section.key] ?: section.contacts.size)
                                            val last = index == section.contacts.size - 1 && sectionRenderedAll
                                            val shape = RoundedCornerShape(
                                                topStart = if (first) 20.dp else 4.dp,
                                                topEnd = if (first) 20.dp else 4.dp,
                                                bottomStart = if (last) 20.dp else 4.dp,
                                                bottomEnd = if (last) 20.dp else 4.dp,
                                            )
                                            val animateIn = animatedIds.add(contact.id)
                                            ContactRow(
                                                contact = contact,
                                                photoVersion = state.photoVersions[contact.id] ?: 0L,
                                                showAvatar = state.showAvatars,
                                                shape = shape,
                                                selectionMode = selectionMode,
                                                selected = contact.id in state.selection,
                                                animateIn = animateIn,
                                                appearDelay = minOf(index, 8) * 26,
                                                onClick = {
                                                    haptics.tick()
                                                    viewModel.onRowClick(contact.id)
                                                },
                                                onLongClick = {
                                                    if (!selectionMode) {
                                                        haptics.longPress()
                                                        viewModel.onRowLongPress(contact.id)
                                                    }
                                                },
                                                onSwipeStar = { viewModel.requestStarToggle(contact.id) },
                                                onSwipeDial = {
                                                    val number = contact.primaryPhone
                                                    if (number != null) {
                                                        dialWithFeedback(context, number, viewModel)
                                                    } else {
                                                        viewModel.notify("该联系人没有电话号码")
                                                    }
                                                },
                                            )
                                        }
                                    }
                                    if (state.hasMore) {
                                        item(key = "load-more") {
                                            LoadMoreFooter(
                                                renderLimit = state.renderLimit,
                                                onVisible = viewModel::loadMore,
                                            )
                                        }
                                    }
                                }
                                if (state.query.isBlank()) {
                                    AlphabetIndexBar(
                                        availableKeys = availableKeys,
                                        onSelect = { key ->
                                            val target = headerIndex[key]
                                            if (target != null) {
                                                scope.launch { listState.scrollToItem(target) }
                                            } else {
                                                pendingScrollKey = key
                                                viewModel.expandToSection(key)
                                            }
                                        },
                                        modifier = Modifier.align(Alignment.CenterEnd),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 多项操作条
        AnimatedVisibility(
            visible = selectionMode,
            enter = slideInVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(150)),
            exit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .fillMaxWidth(),
        ) {
            SelectionActionBar(
                enabled = !state.batchBusy,
                onStar = { viewModel.requestBatchStar(true) },
                onUnstar = { viewModel.requestBatchStar(false) },
                onDelete = { viewModel.requestBatchDelete() },
            )
        }
    }
}

/** 首页快捷入口：我的名片 / 我的群组（绿色圆形图标）。 */
@Composable
private fun HomeEntries(
    onMyCard: () -> Unit,
    onGroups: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp)
            .clip(ContactsShapes.Card)
            .background(palette.surface)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EntryAction(icon = AppIconKind.Person, label = "我的名片", onClick = onMyCard, modifier = Modifier.weight(1f))
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(26.dp)
                .background(palette.hairline),
        )
        EntryAction(icon = AppIconKind.Group, label = "我的群组", onClick = onGroups, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun EntryAction(
    icon: AppIconKind,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.96f)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
            ) {
                haptics.tick()
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(palette.accent),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = palette.onAccent,
                strokeWidth = 2.dp,
            )
        }
        Spacer(Modifier.width(9.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = palette.text)
    }
}

@Composable
private fun TitleHeader(
    totalCount: Int,
    collapsed: Boolean,
    onSearch: () -> Unit,
    onEdit: () -> Unit,
    onManage: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    var menuOpen by remember { mutableStateOf(false) }
    val topPadding by animateDpAsState(
        targetValue = if (collapsed) 4.dp else 10.dp,
        animationSpec = tween(220),
        label = "titleTopPadding",
    )
    val subtitleAlpha by animateFloatAsState(
        targetValue = if (collapsed) 0f else 1f,
        animationSpec = tween(200),
        label = "subtitleAlpha",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topPadding, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "联系人",
                style = MaterialTheme.typography.headlineLarge,
                color = palette.text,
            )
            Text(
                text = "${totalCount}个联系人",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .graphicsLayer { alpha = subtitleAlpha },
            )
        }
        HeaderIconButton(
            icon = AppIconKind.Search,
            description = "搜索联系人",
            onClick = onSearch,
        )
        Spacer(Modifier.width(8.dp))
        Box {
            HeaderIconButton(
                icon = AppIconKind.More,
                description = "更多操作",
                onClick = { menuOpen = true },
            )
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                shape = ContactsShapes.Menu,
                containerColor = palette.surface,
                shadowElevation = 8.dp,
            ) {
                HomeMenuItem(AppIconKind.Edit, "编辑") {
                    menuOpen = false
                    onEdit()
                }
                HomeMenuItem(AppIconKind.Settings, "联系人管理") {
                    menuOpen = false
                    onManage()
                }
                HomeMenuItem(AppIconKind.Settings, "设置") {
                    menuOpen = false
                    onSettings()
                }
                HomeMenuItem(AppIconKind.Info, "关于") {
                    menuOpen = false
                    onAbout()
                }
            }
        }
    }
}

@Composable
private fun HomeMenuItem(icon: AppIconKind, label: String, onClick: () -> Unit) {
    val palette = LocalContactsPalette.current
    DropdownMenuItem(
        text = { Text(label, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = {
            AppIcon(
                kind = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = palette.onAccentSoft,
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun SearchHeader(
    query: String,
    resultCount: Int,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val cancelInteraction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .pressScale(cancelInteraction, pressedScale = 0.93f)
                    .clip(ContactsShapes.Pill)
                    .clickable(
                        interactionSource = cancelInteraction,
                        indication = LocalIndication.current,
                    ) {
                        haptics.tick()
                        onClose()
                    }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
            ) {
                Text("取消", style = MaterialTheme.typography.labelLarge, color = palette.onAccentSoft)
            }
        }
        AnimatedVisibility(
            visible = query.isNotBlank(),
            enter = fadeIn(tween(150)) + expandVertically(tween(180)),
            exit = fadeOut(tween(100)) + shrinkVertically(tween(140)),
        ) {
            Text(
                text = if (resultCount > 0) "找到 $resultCount 位联系人" else "没有匹配的联系人",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 2.dp),
            )
        }
    }
}

@Composable
private fun SelectionHeader(
    count: Int,
    allSelected: Boolean,
    enabled: Boolean,
    onClose: () -> Unit,
    onToggleAll: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val closeInteraction = remember { MutableInteractionSource() }
    val allInteraction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .pressScale(closeInteraction, pressedScale = 0.88f)
                .clip(CircleShape)
                .background(palette.surface)
                .clickable(
                    interactionSource = closeInteraction,
                    indication = LocalIndication.current,
                    enabled = enabled,
                ) {
                    haptics.tick()
                    onClose()
                },
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = AppIconKind.Close,
                contentDescription = "退出多选",
                modifier = Modifier.size(20.dp),
                tint = palette.text,
                strokeWidth = 2.2.dp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = "已选 $count 项",
            style = MaterialTheme.typography.titleLarge,
            color = palette.text,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .pressScale(allInteraction, pressedScale = 0.94f)
                .clip(ContactsShapes.Pill)
                .background(palette.surface)
                .clickable(
                    interactionSource = allInteraction,
                    indication = LocalIndication.current,
                    enabled = enabled,
                ) {
                    haptics.tick()
                    onToggleAll()
                }
                .padding(horizontal = 16.dp, vertical = 9.dp),
        ) {
            Text(
                text = if (allSelected) "取消全选" else "全选",
                style = MaterialTheme.typography.labelLarge,
                color = palette.onAccentSoft,
            )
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
    val haptics = rememberContactsHaptics()
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(44.dp)
            .pressScale(interaction, pressedScale = 0.88f)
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
        AppIcon(kind = icon, contentDescription = description, tint = palette.text)
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholderText: String = "搜索姓名、拼音首字母或号码",
) {
    val palette = LocalContactsPalette.current
    val focusRequester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (focused) palette.accent.copy(alpha = 0.65f) else palette.hairline,
        animationSpec = tween(180),
        label = "searchBorder",
    )
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(ContactsShapes.Pill)
            .background(palette.surface)
            .border(1.dp, borderColor, ContactsShapes.Pill)
            .padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(kind = AppIconKind.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = palette.muted)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = placeholderText,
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
                    .focusRequester(focusRequester)
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.6f),
            exit = fadeOut(tween(80)) + scaleOut(targetScale = 0.6f),
        ) {
            val clearInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .pressScale(clearInteraction, pressedScale = 0.85f)
                    .clip(CircleShape)
                    .background(palette.surfaceAlt)
                    .clickable(
                        interactionSource = clearInteraction,
                        indication = LocalIndication.current,
                    ) { onQueryChange("") },
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    kind = AppIconKind.Close,
                    contentDescription = "清空搜索",
                    modifier = Modifier.size(13.dp),
                    tint = palette.muted,
                    strokeWidth = 2.2.dp,
                )
            }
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
            .padding(start = 26.dp, end = 34.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(width = 3.dp, height = 12.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(palette.accent),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = key,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                letterSpacing = 0.4.sp,
                lineHeight = 16.sp,
            ),
            color = palette.onAccentSoft,
        )
        Spacer(Modifier.width(6.dp))
        Text(text = count.toString(), style = MaterialTheme.typography.labelSmall, color = palette.muted)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContactRow(
    contact: ContactSummary,
    photoVersion: Long,
    showAvatar: Boolean,
    shape: Shape,
    selectionMode: Boolean,
    selected: Boolean,
    animateIn: Boolean,
    appearDelay: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onSwipeStar: () -> Unit,
    onSwipeDial: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val appear = remember(contact.id) { Animatable(if (animateIn) 0f else 1f) }
    LaunchedEffect(contact.id) {
        if (appear.value < 1f) {
            if (appearDelay > 0) delay(appearDelay.toLong())
            appear.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
        }
    }
    val currentSelection by rememberUpdatedState(selectionMode)
    val currentStar by rememberUpdatedState(onSwipeStar)
    val currentDial by rememberUpdatedState(onSwipeDial)
    val swipeState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (!currentSelection) {
                        haptics.tick()
                        currentDial()
                    }
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    if (!currentSelection) {
                        haptics.tick()
                        currentStar()
                    }
                    false
                }
                SwipeToDismissBoxValue.Settled -> true
            }
        },
    )
    val interaction = remember { MutableInteractionSource() }
    val background by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) palette.accentSoft else palette.surface,
        animationSpec = tween(180),
        label = "rowBg",
    )
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) palette.accent.copy(alpha = 0.4f) else Color.Transparent,
        animationSpec = tween(180),
        label = "rowBorder",
    )
    SwipeToDismissBox(
        state = swipeState,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 32.dp, top = 2.dp, bottom = 2.dp)
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 14.dp.toPx()
            }
            .height(64.dp),
        enableDismissFromStartToEnd = !selectionMode,
        enableDismissFromEndToStart = !selectionMode,
        gesturesEnabled = !selectionMode,
        backgroundContent = { SwipeActionBackground(shape = shape, starred = contact.starred) },
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .pressScale(interaction, pressedScale = 0.978f)
                .clip(shape)
                .background(background)
                .border(1.dp, borderColor, shape)
                .combinedClickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(
                visible = selectionMode,
                enter = fadeIn(tween(140)) + expandHorizontally(tween(180)),
                exit = fadeOut(tween(100)) + shrinkHorizontally(tween(160)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SelectionIndicator(selected = selected)
                    Spacer(Modifier.width(10.dp))
                }
            }
            if (showAvatar) {
                ContactAvatar(name = contact.displayName, photoUri = contact.photoUri, size = 44.dp, version = photoVersion)
                Spacer(Modifier.width(12.dp))
            }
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
}

/** 列表行滑动背景：右滑露出左侧「拨号」，左滑露出右侧「收藏 / 取消收藏」。 */
@Composable
private fun SwipeActionBackground(shape: Shape, starred: Boolean) {
    val palette = LocalContactsPalette.current
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .background(palette.accent)
                .padding(start = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                kind = AppIconKind.Phone,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = palette.onAccent,
                strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(6.dp))
            Text("拨号", style = MaterialTheme.typography.labelLarge, color = palette.onAccent)
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .background(palette.accentSoft)
                .padding(end = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            Text(
                text = if (starred) "取消收藏" else "收藏",
                style = MaterialTheme.typography.labelLarge,
                color = palette.onAccentSoft,
            )
            Spacer(Modifier.width(6.dp))
            AppIcon(
                kind = if (starred) AppIconKind.StarFilled else AppIconKind.Star,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = palette.onAccentSoft,
                strokeWidth = 2.dp,
            )
        }
    }
}

@Composable
private fun SelectionIndicator(selected: Boolean) {
    val palette = LocalContactsPalette.current
    val background by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) palette.accent else Color.Transparent,
        animationSpec = tween(160),
        label = "indicatorBg",
    )
    val borderColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) palette.accent else palette.muted.copy(alpha = 0.5f),
        animationSpec = tween(160),
        label = "indicatorBorder",
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.92f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "indicatorScale",
    )
    Box(
        modifier = Modifier
            .size(22.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(background)
            .border(1.8.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = selected,
            enter = scaleIn(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), initialScale = 0.4f) + fadeIn(tween(120)),
            exit = fadeOut(tween(80)) + scaleOut(tween(100), targetScale = 0.4f),
        ) {
            AppIcon(
                kind = AppIconKind.Check,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = palette.onAccent,
                strokeWidth = 2.6.dp,
            )
        }
    }
}

@Composable
private fun SelectionActionBar(
    enabled: Boolean,
    onStar: () -> Unit,
    onUnstar: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val shape = RoundedCornerShape(28.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (palette.isDark) 0.5f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (palette.isDark) 0.6f else 0.2f),
            )
            .clip(shape)
            .background(palette.surface)
            .border(1.dp, palette.hairline, shape)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BatchAction(
            icon = AppIconKind.Star,
            label = "收藏",
            enabled = enabled,
            onClick = {
                haptics.tick()
                onStar()
            },
        )
        BatchAction(
            icon = AppIconKind.StarFilled,
            label = "取消收藏",
            enabled = enabled,
            onClick = {
                haptics.tick()
                onUnstar()
            },
        )
        BatchAction(
            icon = AppIconKind.Delete,
            label = "删除",
            enabled = enabled,
            tint = palette.danger,
            soft = palette.dangerSoft,
            emphasized = true,
            onClick = {
                haptics.tick()
                onDelete()
            },
        )
    }
}

@Composable
private fun RowScope.BatchAction(
    icon: AppIconKind,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    tint: Color = LocalContactsPalette.current.onAccentSoft,
    soft: Color = LocalContactsPalette.current.accentSoft,
    emphasized: Boolean = false,
) {
    val palette = LocalContactsPalette.current
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .weight(1f)
            .padding(vertical = 2.dp)
            .pressScale(interaction, pressedScale = 0.93f)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(vertical = 6.dp)
            .alpha(if (enabled) 1f else 0.5f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(soft),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = tint,
                strokeWidth = 1.9.dp,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (emphasized) tint else palette.text,
        )
    }
}

@Composable
private fun LoadMoreFooter(
    renderLimit: Int,
    onVisible: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    LaunchedEffect(renderLimit) { onVisible() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            color = palette.accent,
            strokeWidth = 2.dp,
        )
        Spacer(Modifier.width(8.dp))
        Text("正在加载更多联系人…", style = MaterialTheme.typography.bodySmall, color = palette.muted)
    }
}

@Composable
private fun LoadingSkeleton() {
    val palette = LocalContactsPalette.current
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -360f,
        targetValue = 1080f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1300, easing = LinearEasing)),
        label = "shimmerX",
    )
    val brush = Brush.linearGradient(
        colors = listOf(palette.shimmerBase, palette.shimmerHighlight, palette.shimmerBase),
        start = Offset(x, 0f),
        end = Offset(x + 320f, 160f),
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, top = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(width = 3.dp, height = 12.dp).clip(RoundedCornerShape(2.dp)).background(palette.shimmerBase))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(width = 22.dp, height = 12.dp).clip(RoundedCornerShape(6.dp)).background(brush))
            Spacer(Modifier.width(6.dp))
            Box(Modifier.size(width = 14.dp, height = 10.dp).clip(RoundedCornerShape(5.dp)).background(brush))
        }
        repeat(8) { index ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp, bottom = 2.dp)
                    .height(64.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = if (index == 0) 20.dp else 4.dp,
                            topEnd = if (index == 0) 20.dp else 4.dp,
                            bottomStart = 4.dp,
                            bottomEnd = 4.dp,
                        ),
                    )
                    .background(palette.surface)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(brush),
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.42f)
                            .height(13.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(brush),
                    )
                    Spacer(Modifier.height(9.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.28f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(brush),
                    )
                }
            }
        }
    }
}

@Composable
private fun AlphabetIndexBar(
    availableKeys: Set<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentHaptics by rememberUpdatedState(haptics)
    val letters = remember { ('A'..'Z').map { it.toString() } + "#" }
    var activeKey by remember { mutableStateOf<String?>(null) }
    var lastActive by remember { mutableStateOf("A") }

    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 2.dp)
                .width(26.dp)
                .pointerInput(availableKeys) {
                    fun rawKeyAt(y: Float): String {
                        val itemHeight = size.height / letters.size.toFloat()
                        val index = (y / itemHeight).toInt().coerceIn(0, letters.size - 1)
                        return letters[index]
                    }
                    fun keyAt(y: Float): String {
                        val raw = rawKeyAt(y)
                        if (availableKeys.contains(raw)) return raw
                        val from = letters.indexOf(raw)
                        for (i in from + 1 until letters.size) {
                            if (availableKeys.contains(letters[i])) return letters[i]
                        }
                        for (i in from - 1 downTo 0) {
                            if (availableKeys.contains(letters[i])) return letters[i]
                        }
                        return raw
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var current = keyAt(down.position.y)
                        activeKey = current
                        lastActive = current
                        currentHaptics.select()
                        currentOnSelect(current)
                        down.consume()
                        drag(down.id) { change ->
                            val next = keyAt(change.position.y)
                            if (next != current) {
                                current = next
                                activeKey = next
                                lastActive = next
                                currentHaptics.select()
                                currentOnSelect(next)
                            }
                            change.consume()
                        }
                        activeKey = null
                    }
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            letters.forEach { letter ->
                val available = availableKeys.contains(letter)
                val isActive = activeKey == letter
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = letter,
                        fontSize = 10.sp,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            isActive -> palette.accent
                            available -> palette.onAccentSoft
                            else -> palette.muted.copy(alpha = 0.4f)
                        },
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = activeKey != null,
            enter = fadeIn(tween(90)) + scaleIn(
                initialScale = 0.55f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
            ),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.75f, animationSpec = tween(140)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 38.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = CircleShape,
                        ambientColor = palette.accent.copy(alpha = 0.45f),
                        spotColor = palette.accent.copy(alpha = 0.5f),
                    )
                    .clip(CircleShape)
                    .background(palette.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = lastActive,
                    color = palette.onAccent,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ListCenteredState(content: @Composable ColumnScope.() -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(240)) + scaleIn(
                initialScale = 0.94f,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
            ),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
        }
    }
}

@Composable
fun StateBadge(icon: AppIconKind) {
    val palette = LocalContactsPalette.current
    val brush = remember(palette) {
        Brush.linearGradient(
            colors = listOf(
                palette.accentSoft,
                lerpToAccent(palette.accentSoft, palette.accent),
            ),
        )
    }
    Box(
        modifier = Modifier
            .size(78.dp)
            .clip(CircleShape)
            .background(brush)
            .border(1.dp, palette.accent.copy(alpha = 0.14f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(kind = icon, contentDescription = null, modifier = Modifier.size(34.dp), tint = palette.onAccentSoft, strokeWidth = 1.8.dp)
    }
}

private fun lerpToAccent(soft: Color, accent: Color): Color =
    Color(
        red = soft.red * 0.84f + accent.red * 0.16f,
        green = soft.green * 0.84f + accent.green * 0.16f,
        blue = soft.blue * 0.84f + accent.blue * 0.16f,
        alpha = 1f,
    )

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
    val haptics = rememberContactsHaptics()
    val interaction = remember { MutableInteractionSource() }
    val background = when {
        primary && enabled -> palette.accent
        primary -> palette.accent.copy(alpha = 0.35f)
        else -> palette.surface
    }
    val contentColor = when {
        primary && enabled -> palette.onAccent
        primary -> palette.onAccent.copy(alpha = 0.6f)
        else -> palette.text
    }
    Row(
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.95f)
            .clip(ContactsShapes.Pill)
            .background(background)
            .then(if (primary) Modifier else Modifier.border(1.dp, palette.hairline, ContactsShapes.Pill))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
            ) {
                if (enabled) haptics.tick()
                onClick()
            }
            .padding(horizontal = 22.dp, vertical = 12.dp)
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
