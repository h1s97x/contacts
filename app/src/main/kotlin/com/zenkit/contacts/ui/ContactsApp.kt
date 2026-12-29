package com.zenkit.contacts.ui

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.contacts.permissions.ContactsPermissions
import com.zenkit.contacts.ui.components.AppIcon
import com.zenkit.contacts.ui.components.AppIconKind
import com.zenkit.contacts.ui.components.pressScale
import com.zenkit.contacts.ui.components.rememberContactsHaptics
import com.zenkit.contacts.ui.screen.ContactDetailScreen
import com.zenkit.contacts.ui.screen.ContactEditorScreen
import com.zenkit.contacts.ui.screen.ContactListScreen
import com.zenkit.contacts.ui.screen.PermissionCheckingScreen
import com.zenkit.contacts.ui.screen.PermissionScreen
import com.zenkit.contacts.ui.theme.ContactsShapes
import com.zenkit.contacts.ui.theme.LocalContactsPalette

private enum class AppRoute { LIST, DETAIL, EDITOR }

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
                val route = when {
                    state.editor != null -> AppRoute.EDITOR
                    state.screen == ContactsScreen.DETAIL && state.detail != null -> AppRoute.DETAIL
                    else -> AppRoute.LIST
                }
                val detailForDisplay = state.detail ?: lastDetail
                val editorForDisplay = state.editor ?: lastEditor
                AnimatedContent(
                    targetState = route,
                    transitionSpec = {
                        val transform = when {
                            // 打开编辑页：自底部上滑（弹层感）
                            targetState == AppRoute.EDITOR -> {
                                (slideInVertically(
                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                                ) { full -> full } + fadeIn(tween(160))) togetherWith
                                    fadeOut(tween(220))
                            }
                            // 关闭编辑页：向下滑出，露出详情 / 列表
                            initialState == AppRoute.EDITOR -> {
                                fadeIn(tween(220)) togetherWith
                                    (slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { full -> full } +
                                        fadeOut(tween(220)))
                            }
                            // 进入详情：自右侧推入
                            targetState == AppRoute.DETAIL -> {
                                (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { full -> full } +
                                    fadeIn(tween(160))) togetherWith
                                    (slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { full -> -full / 4 } +
                                        fadeOut(tween(300)))
                            }
                            // 返回列表：详情向右滑出
                            initialState == AppRoute.DETAIL -> {
                                (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { full -> -full / 4 } +
                                    fadeIn(tween(300))) togetherWith
                                    (slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { full -> full } +
                                        fadeOut(tween(220)))
                            }
                            else -> fadeIn(tween(200)) togetherWith fadeOut(tween(160))
                        }
                        // 返回列表时详情留在上层向右滑出；其余情况（进入详情、编辑弹层进出）新页 / 弹层在上层
                        transform.apply {
                            targetContentZIndex = if (targetState == AppRoute.LIST && initialState == AppRoute.DETAIL) -1f else 1f
                        }
                    },
                    label = "appRoute",
                ) { target ->
                    when (target) {
                        AppRoute.LIST -> ContactListScreen(state = state, viewModel = viewModel)
                        AppRoute.DETAIL -> detailForDisplay?.let {
                            ContactDetailScreen(
                                detail = it,
                                viewModel = viewModel,
                                photoVersion = state.photoVersions[it.contactId] ?: 0L,
                                photoBusy = state.photoBusy,
                            )
                        }
                        AppRoute.EDITOR -> editorForDisplay?.let { ContactEditorScreen(editor = it, viewModel = viewModel) }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 88.dp),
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
