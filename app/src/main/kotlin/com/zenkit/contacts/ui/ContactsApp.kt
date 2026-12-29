package com.zenkit.contacts.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.contacts.permissions.ContactsPermissions
import com.zenkit.contacts.ui.components.AppIcon
import com.zenkit.contacts.ui.components.AppIconKind
import com.zenkit.contacts.ui.components.pressScale
import com.zenkit.contacts.ui.components.rememberContactsHaptics
import com.zenkit.contacts.ui.screen.CallsScreen
import com.zenkit.contacts.ui.screen.ContactDetailScreen
import com.zenkit.contacts.ui.screen.ContactEditorScreen
import com.zenkit.contacts.ui.screen.ContactListScreen
import com.zenkit.contacts.ui.screen.DialPadSheet
import com.zenkit.contacts.ui.screen.GroupMembersScreen
import com.zenkit.contacts.ui.screen.GroupsScreen
import com.zenkit.contacts.ui.screen.ManageAboutScreen
import com.zenkit.contacts.ui.screen.ManageDisplayScreen
import com.zenkit.contacts.ui.screen.ManageImportExportScreen
import com.zenkit.contacts.ui.screen.ManageMergeScreen
import com.zenkit.contacts.ui.screen.ManagePrivacyScreen
import com.zenkit.contacts.ui.screen.ManageSaveLocationScreen
import com.zenkit.contacts.ui.screen.ManageScreen
import com.zenkit.contacts.ui.screen.ManageSimScreen
import com.zenkit.contacts.ui.screen.MyCardScreen
import com.zenkit.contacts.ui.screen.PermissionCheckingScreen
import com.zenkit.contacts.ui.screen.PermissionScreen
import com.zenkit.contacts.ui.theme.ContactsShapes
import com.zenkit.contacts.ui.theme.LocalContactsPalette

private enum class AppRoute {
    CALLS,
    CONTACTS,
    MANAGE,
    DETAIL,
    EDITOR,
    MY_CARD,
    GROUPS,
    GROUP_MEMBERS,
    MANAGE_DISPLAY,
    MANAGE_SAVE_LOCATION,
    MANAGE_IMPORT_EXPORT,
    MANAGE_SIM,
    MANAGE_MERGE,
    MANAGE_PRIVACY,
    MANAGE_ABOUT,
}

private val AppRoute.isTabRoute: Boolean
    get() = this == AppRoute.CALLS || this == AppRoute.CONTACTS || this == AppRoute.MANAGE

private data class TabSpec(
    val tab: MainTab,
    val route: AppRoute,
    val label: String,
    val icon: AppIconKind,
)

private val TAB_SPECS = listOf(
    TabSpec(MainTab.CALLS, AppRoute.CALLS, "通话", AppIconKind.Phone),
    TabSpec(MainTab.CONTACTS, AppRoute.CONTACTS, "联系人", AppIconKind.Person),
    TabSpec(MainTab.MANAGE, AppRoute.MANAGE, "管理", AppIconKind.Settings),
)

@Composable
fun ContactsApp(viewModel: ContactsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val palette = LocalContactsPalette.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // 退场动画期间保留上一帧的详情 / 编辑数据，避免内容瞬间空白
    var lastDetail by remember { mutableStateOf<DetailUiState?>(null) }
    var lastEditor by remember { mutableStateOf<EditorUiState?>(null) }
    SideEffect {
        state.detail?.let { lastDetail = it }
        state.editor?.let { lastEditor = it }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
        viewModel.onPermissionResult()
    }

    val callLogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.onCallPermissionResult()
    }

    val saveVCardLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/x-vcard"),
    ) { uri ->
        if (uri != null) viewModel.saveVCardTo(uri.toString()) else viewModel.cancelExport()
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ContactsEvent.Message -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(event.text)
                }
                ContactsEvent.RequestPermission -> {
                    runCatching { permissionLauncher.launch(ContactsPermissions.ALL) }
                }
                ContactsEvent.RequestCallLogPermission -> {
                    runCatching { callLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG) }
                        .onFailure { viewModel.onCallPermissionResult() }
                }
                is ContactsEvent.RequestSaveVCard -> {
                    runCatching { saveVCardLauncher.launch(event.suggestedName) }.onFailure {
                        viewModel.cancelExport()
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar("未找到可用的文件管理器")
                    }
                }
            }
        }
    }

    val granted = state.permission == PermissionUiState.GRANTED
    BackHandler(enabled = granted && state.editor != null) {
        viewModel.requestBackFromEditor()
    }
    BackHandler(enabled = granted && state.editor == null && state.screen == ContactsScreen.DETAIL) {
        viewModel.closeDetail()
    }
    BackHandler(
        enabled = granted && state.editor == null && state.screen != ContactsScreen.DETAIL && state.subPage != SubPage.NONE,
    ) {
        viewModel.closeSubPage()
    }
    BackHandler(enabled = granted && state.dialPadOpen) {
        viewModel.closeDialPad()
    }

    val route = when {
        state.editor != null -> AppRoute.EDITOR
        state.screen == ContactsScreen.DETAIL && state.detail != null -> AppRoute.DETAIL
        else -> when (state.subPage) {
            SubPage.MY_CARD -> AppRoute.MY_CARD
            SubPage.GROUPS -> AppRoute.GROUPS
            SubPage.GROUP_MEMBERS -> AppRoute.GROUP_MEMBERS
            SubPage.MANAGE_DISPLAY -> AppRoute.MANAGE_DISPLAY
            SubPage.MANAGE_SAVE_LOCATION -> AppRoute.MANAGE_SAVE_LOCATION
            SubPage.MANAGE_IMPORT_EXPORT -> AppRoute.MANAGE_IMPORT_EXPORT
            SubPage.MANAGE_SIM -> AppRoute.MANAGE_SIM
            SubPage.MANAGE_MERGE -> AppRoute.MANAGE_MERGE
            SubPage.MANAGE_PRIVACY -> AppRoute.MANAGE_PRIVACY
            SubPage.MANAGE_ABOUT -> AppRoute.MANAGE_ABOUT
            SubPage.NONE -> when (state.tab) {
                MainTab.CALLS -> AppRoute.CALLS
                MainTab.CONTACTS -> AppRoute.CONTACTS
                MainTab.MANAGE -> AppRoute.MANAGE
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        when (state.permission) {
            PermissionUiState.CHECKING -> PermissionCheckingScreen()
            PermissionUiState.ONBOARDING, PermissionUiState.DENIED -> PermissionScreen(
                mode = state.permission,
                onAllow = viewModel::requestPermission,
                onOpenSettings = { ContactsPermissions.openAppSettings(context) },
            )
            PermissionUiState.GRANTED -> {
                val detailForDisplay = state.detail ?: lastDetail
                val editorForDisplay = state.editor ?: lastEditor
                AnimatedContent(
                    targetState = route,
                    transitionSpec = {
                        val transform = when {
                            // 打开编辑页：自底部上滑（弹层感）
                            targetState == AppRoute.EDITOR -> {
                                (
                                    slideInVertically(
                                        animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                                    ) { full -> full } + fadeIn(tween(160))
                                    ) togetherWith
                                    fadeOut(tween(220))
                            }
                            // 关闭编辑页：向下滑出，露出详情 / 列表
                            initialState == AppRoute.EDITOR -> {
                                fadeIn(tween(220)) togetherWith
                                    (
                                        slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { full -> full } +
                                            fadeOut(tween(220))
                                        )
                            }
                            // 进入详情：自右侧推入
                            targetState == AppRoute.DETAIL -> {
                                (
                                    slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { full -> full } +
                                        fadeIn(tween(160))
                                    ) togetherWith
                                    (
                                        slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { full -> -full / 4 } +
                                            fadeOut(tween(300))
                                        )
                            }
                            // 关闭详情：详情向右滑出
                            initialState == AppRoute.DETAIL -> {
                                (
                                    slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { full -> -full / 4 } +
                                        fadeIn(tween(300))
                                    ) togetherWith
                                    (
                                        slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { full -> full } +
                                            fadeOut(tween(220))
                                        )
                            }
                            else -> fadeIn(tween(200)) togetherWith fadeOut(tween(160))
                        }
                        // 关闭详情时详情留在上层向右滑出；其余情况（进入详情、编辑弹层进出）新页 / 弹层在上层
                        transform.apply {
                            targetContentZIndex = if (initialState == AppRoute.DETAIL && targetState != AppRoute.EDITOR) -1f else 1f
                        }
                    },
                    label = "appRoute",
                ) { target ->
                    when (target) {
                        AppRoute.CALLS -> CallsScreen(state = state, viewModel = viewModel)
                        AppRoute.CONTACTS -> ContactListScreen(state = state, viewModel = viewModel)
                        AppRoute.MANAGE -> ManageScreen(state = state, viewModel = viewModel)
                        AppRoute.DETAIL -> detailForDisplay?.let {
                            ContactDetailScreen(
                                detail = it,
                                viewModel = viewModel,
                                photoVersion = state.photoVersions[it.contactId] ?: 0L,
                                photoBusy = state.photoBusy,
                            )
                        }
                        AppRoute.EDITOR -> editorForDisplay?.let { ContactEditorScreen(editor = it, viewModel = viewModel) }
                        AppRoute.MY_CARD -> MyCardScreen(state = state, viewModel = viewModel)
                        AppRoute.GROUPS -> GroupsScreen(state = state, viewModel = viewModel)
                        AppRoute.GROUP_MEMBERS -> GroupMembersScreen(state = state, viewModel = viewModel)
                        AppRoute.MANAGE_DISPLAY -> ManageDisplayScreen(state = state, viewModel = viewModel)
                        AppRoute.MANAGE_SAVE_LOCATION -> ManageSaveLocationScreen(state = state, viewModel = viewModel)
                        AppRoute.MANAGE_IMPORT_EXPORT -> ManageImportExportScreen(state = state, viewModel = viewModel)
                        AppRoute.MANAGE_SIM -> ManageSimScreen(state = state, viewModel = viewModel)
                        AppRoute.MANAGE_MERGE -> ManageMergeScreen(state = state, viewModel = viewModel)
                        AppRoute.MANAGE_PRIVACY -> ManagePrivacyScreen(state = state, viewModel = viewModel)
                        AppRoute.MANAGE_ABOUT -> ManageAboutScreen(state = state, viewModel = viewModel)
                    }
                }

                if (route.isTabRoute && !state.selectionMode && !state.dialPadOpen) {
                    BottomCapsuleBar(
                        current = route,
                        onSelect = viewModel::selectTab,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 14.dp),
                    )
                }

                if (!state.selectionMode && !state.dialPadOpen) {
                    when (route) {
                        AppRoute.CALLS -> CircleFab(
                            icon = AppIconKind.DialPad,
                            description = "打开拨号盘",
                            onClick = viewModel::openDialPad,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .navigationBarsPadding()
                                .padding(end = 20.dp, bottom = 94.dp),
                        )
                        AppRoute.CONTACTS -> CircleFab(
                            icon = AppIconKind.Plus,
                            description = "新建联系人",
                            onClick = viewModel::newContact,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .navigationBarsPadding()
                                .padding(end = 20.dp, bottom = 94.dp),
                        )
                        else -> Unit
                    }
                }

                if (state.dialPadOpen) {
                    DialPadSheet(state = state, viewModel = viewModel)
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = if (granted && route.isTabRoute) 112.dp else 48.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = if (palette.isDark) palette.surfaceAlt else palette.text,
                contentColor = if (palette.isDark) palette.text else palette.surface,
                actionColor = palette.accent,
                dismissActionContentColor = palette.muted,
            )
        }
    }

    state.confirm?.let { dialog ->
        ConfirmDialog(
            dialog = dialog,
            onConfirm = viewModel::confirmDialog,
            onDismiss = viewModel::cancelDialog,
        )
    }
}

/** 底部悬浮胶囊导航：通话 / 联系人 / 管理。 */
@Composable
private fun BottomCapsuleBar(
    current: AppRoute,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val outerShape = RoundedCornerShape(30.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp)
            .shadow(
                elevation = 16.dp,
                shape = outerShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.6f),
            )
            .clip(outerShape)
            .background(palette.surface)
            .border(1.dp, palette.hairline, outerShape)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TAB_SPECS.forEach { spec ->
            val selected = spec.route == current
            val interaction = remember(spec.tab) { MutableInteractionSource() }
            val itemShape = RoundedCornerShape(24.dp)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .pressScale(interaction, pressedScale = 0.96f)
                    .clip(itemShape)
                    .background(if (selected) palette.accent else Color.Transparent)
                    .clickable(
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                    ) {
                        haptics.tick()
                        if (!selected) onSelect(spec.tab)
                    }
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(
                    kind = spec.icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (selected) palette.onAccent else palette.muted,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = spec.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) palette.onAccent else palette.muted,
                )
            }
        }
    }
}

/** 绿色圆形悬浮按钮（联系人页「+」与通话页拨号盘）。 */
@Composable
private fun CircleFab(
    icon: AppIconKind,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(58.dp)
            .pressScale(interaction, pressedScale = 0.92f)
            .shadow(
                elevation = 14.dp,
                shape = CircleShape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f),
            )
            .clip(CircleShape)
            .background(palette.accent)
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
            modifier = Modifier.size(26.dp),
            tint = palette.onAccent,
            strokeWidth = 2.2.dp,
        )
    }
}

@Composable
private fun ConfirmDialog(
    dialog: ConfirmDialogState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val haptics = rememberContactsHaptics()
    val iconInfo: Triple<AppIconKind, Color, Color> = when (dialog.action) {
        ConfirmAction.SAVE_NEW -> Triple(AppIconKind.Plus, palette.accentSoft, palette.onAccentSoft)
        ConfirmAction.SAVE_EDIT -> Triple(AppIconKind.Edit, palette.accentSoft, palette.onAccentSoft)
        ConfirmAction.DELETE, ConfirmAction.DELETE_SELECTED -> Triple(AppIconKind.Delete, palette.dangerSoft, palette.danger)
        ConfirmAction.STAR_ON, ConfirmAction.STAR_SELECTED -> Triple(AppIconKind.StarFilled, palette.accentSoft, palette.onAccentSoft)
        ConfirmAction.STAR_OFF, ConfirmAction.UNSTAR_SELECTED -> Triple(AppIconKind.Star, palette.accentSoft, palette.onAccentSoft)
        ConfirmAction.DISCARD -> Triple(AppIconKind.Close, palette.dangerSoft, palette.danger)
        ConfirmAction.MERGE_DUPLICATES -> Triple(AppIconKind.Merge, palette.accentSoft, palette.onAccentSoft)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = palette.surface,
        titleContentColor = palette.text,
        textContentColor = palette.muted,
        icon = {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(iconInfo.second),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    kind = iconInfo.first,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = iconInfo.third,
                    strokeWidth = 2.dp,
                )
            }
        },
        title = {
            Text(text = dialog.title, style = MaterialTheme.typography.titleMedium)
        },
        text = {
            Text(text = dialog.message, style = MaterialTheme.typography.bodyMedium)
        },
        confirmButton = {
            DialogActionButton(
                label = dialog.confirmLabel,
                container = if (dialog.destructive) palette.danger else palette.accent,
                content = if (dialog.destructive) palette.onDanger else palette.onAccent,
                onClick = {
                    if (dialog.destructive) haptics.reject() else haptics.confirm()
                    onConfirm()
                },
            )
        },
        dismissButton = {
            DialogActionButton(
                label = "取消",
                container = palette.surfaceAlt,
                content = palette.text,
                onClick = {
                    haptics.tick()
                    onDismiss()
                },
            )
        },
    )
}

@Composable
private fun DialogActionButton(
    label: String,
    container: Color,
    content: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pressScale(interaction, pressedScale = 0.94f)
            .clip(ContactsShapes.Pill)
            .background(container)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 22.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = content)
    }
}
