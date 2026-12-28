package com.zenkit.contacts.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.contacts.ui.PermissionUiState
import com.zenkit.contacts.ui.components.AppIcon
import com.zenkit.contacts.ui.components.AppIconKind
import com.zenkit.contacts.ui.theme.ContactsShapes
import com.zenkit.contacts.ui.theme.LocalContactsPalette

@Composable
fun PermissionCheckingScreen() {
    val palette = LocalContactsPalette.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = palette.accent, strokeWidth = 3.dp)
    }
}

@Composable
fun PermissionScreen(
    mode: PermissionUiState,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    val denied = mode == PermissionUiState.DENIED

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(palette.accentSoft),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    kind = AppIconKind.Person,
                    contentDescription = null,
                    modifier = Modifier.size(44.dp),
                    tint = palette.onAccentSoft,
                    strokeWidth = 1.8.dp,
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = if (denied) "需要通讯录权限" else "欢迎使用联系人",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.text,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (denied) {
                    "你之前拒绝了通讯录权限，暂时无法显示联系人。可以点击下方按钮重新授权，或前往系统设置开启「联系人」权限。"
                } else {
                    "联系人是一款纯本地的通讯录工具，需要你允许访问系统通讯录后才能显示和管理联系人。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(22.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ContactsShapes.Card)
                    .background(palette.surface)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                PermissionPoint("读取联系人", "显示姓名、头像、号码，并按 A–Z 分组")
                Spacer(Modifier.height(12.dp))
                PermissionPoint("保存修改", "新建、编辑、删除和收藏会写入系统通讯录")
                Spacer(Modifier.height(12.dp))
                PermissionPoint("完全离线", "不申请网络权限，不上传任何数据")
            }

            Spacer(Modifier.height(24.dp))
            PermissionButton(text = if (denied) "重新授权" else "允许访问通讯录", primary = true, onClick = onAllow)
            if (denied) {
                Spacer(Modifier.height(10.dp))
                PermissionButton(text = "前往系统设置", primary = false, onClick = onOpenSettings)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "权限仅用于本机读写系统通讯录，可随时在系统设置中关闭。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PermissionPoint(title: String, description: String) {
    val palette = LocalContactsPalette.current
    Row(verticalAlignment = Alignment.Top) {
        AppIcon(
            kind = AppIconKind.Check,
            contentDescription = null,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp),
            tint = palette.onAccentSoft,
            strokeWidth = 2.2.dp,
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.text,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = palette.muted,
            )
        }
    }
}

@Composable
private fun PermissionButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(ContactsShapes.Pill)
            .background(if (primary) palette.accent else palette.surface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                color = if (primary) palette.onAccent else palette.text,
            )
        }
    }
}
