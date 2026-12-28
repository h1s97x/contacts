package com.zenkit.contacts.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.contacts.domain.date.ContactDates
import com.zenkit.contacts.domain.model.AddressType
import com.zenkit.contacts.domain.model.ContactDate
import com.zenkit.contacts.domain.model.EmailType
import com.zenkit.contacts.domain.model.PhoneType
import com.zenkit.contacts.ui.ContactsViewModel
import com.zenkit.contacts.ui.EditorUiState
import com.zenkit.contacts.ui.components.AppIcon
import com.zenkit.contacts.ui.components.AppIconKind
import com.zenkit.contacts.ui.theme.ContactsShapes
import com.zenkit.contacts.ui.theme.LocalContactsPalette
import java.time.LocalDate

private enum class DateField { BIRTHDAY, ANNIVERSARY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactEditorScreen(editor: EditorUiState, viewModel: ContactsViewModel) {
    val palette = LocalContactsPalette.current
    val draft = editor.draft
    var pickerTarget by remember { mutableStateOf<DateField?>(null) }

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
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !editor.saving) { viewModel.requestBackFromEditor() },
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(kind = AppIconKind.Back, contentDescription = "返回", tint = palette.text)
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (editor.isNew) "新建联系人" else "编辑联系人",
                style = MaterialTheme.typography.titleLarge,
                color = palette.text,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 28.dp),
        ) {
            // 基本信息
            FormCard {
                FormTextField(
                    value = draft.name,
                    onValueChange = viewModel::updateName,
                    label = "姓名",
                    error = editor.validation.nameError,
                )
                Spacer(Modifier.height(10.dp))
                FormTextField(
                    value = draft.company,
                    onValueChange = viewModel::updateCompany,
                    label = "公司",
                    error = editor.validation.companyError,
                )
                Spacer(Modifier.height(10.dp))
                FormTextField(
                    value = draft.jobTitle,
                    onValueChange = viewModel::updateJobTitle,
                    label = "职位",
                    error = editor.validation.jobTitleError,
                )
            }

            // 电话
            FormCard(title = "电话", actionLabel = "添加电话", onAction = viewModel::addPhone) {
                if (draft.phones.isEmpty()) {
                    EmptyHint("还没有电话，点击右上角「添加电话」")
                }
                draft.phones.forEachIndexed { index, phone ->
                    if (index > 0) Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        TypeSelector(
                            current = phone.type.displayName,
                            options = PhoneType.entries.map { it.displayName },
                            onSelect = { i -> viewModel.updatePhone(index, phone.copy(type = PhoneType.entries[i])) },
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        FormTextField(
                            value = phone.number,
                            onValueChange = { viewModel.updatePhone(index, phone.copy(number = it)) },
                            label = "电话号码",
                            error = editor.validation.phoneError(index),
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        )
                        RemoveButton(description = "删除此电话") { viewModel.removePhone(index) }
                    }
                }
            }

            // 邮箱
            FormCard(title = "邮箱", actionLabel = "添加邮箱", onAction = viewModel::addEmail) {
                if (draft.emails.isEmpty()) {
                    EmptyHint("还没有邮箱，点击右上角「添加邮箱」")
                }
                draft.emails.forEachIndexed { index, email ->
                    if (index > 0) Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        TypeSelector(
                            current = email.type.displayName,
                            options = EmailType.entries.map { it.displayName },
                            onSelect = { i -> viewModel.updateEmail(index, email.copy(type = EmailType.entries[i])) },
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        FormTextField(
                            value = email.address,
                            onValueChange = { viewModel.updateEmail(index, email.copy(address = it)) },
                            label = "邮箱地址",
                            error = editor.validation.emailError(index),
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        )
                        RemoveButton(description = "删除此邮箱") { viewModel.removeEmail(index) }
                    }
                }
            }

            // 地址
            FormCard(title = "地址", actionLabel = "添加地址", onAction = viewModel::addAddress) {
                if (draft.addresses.isEmpty()) {
                    EmptyHint("还没有地址，点击右上角「添加地址」")
                }
                draft.addresses.forEachIndexed { index, address ->
                    if (index > 0) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(palette.hairline),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TypeSelector(
                            current = address.type.displayName,
                            options = AddressType.entries.map { it.displayName },
                            onSelect = { i -> viewModel.updateAddress(index, address.copy(type = AddressType.entries[i])) },
                        )
                        Spacer(Modifier.weight(1f))
                        RemoveButton(description = "删除此地址", topPadding = false) { viewModel.removeAddress(index) }
                    }
                    Spacer(Modifier.height(4.dp))
                    FormTextField(
                        value = address.address,
                        onValueChange = { viewModel.updateAddress(index, address.copy(address = it)) },
                        label = "详细地址",
                        singleLine = false,
                        minLines = 2,
                    )
                }
            }

            // 生日与纪念日
            FormCard(title = "生日与纪念日") {
                EditorDateRow(
                    label = "生日",
                    date = draft.birthday,
                    onClick = { pickerTarget = DateField.BIRTHDAY },
                    onChange = viewModel::setBirthday,
                )
                Spacer(Modifier.height(8.dp))
                EditorDateRow(
                    label = "纪念日",
                    date = draft.anniversary,
                    onClick = { pickerTarget = DateField.ANNIVERSARY },
                    onChange = viewModel::setAnniversary,
                )
            }

            // 备注
            FormCard(title = "备注") {
                FormTextField(
                    value = draft.note,
                    onValueChange = viewModel::updateNote,
                    label = "备注",
                    singleLine = false,
                    minLines = 3,
                    error = editor.validation.noteError,
                )
            }

            editor.validation.generalError?.let { message ->
                Spacer(Modifier.height(12.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.danger,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(ContactsShapes.Pill)
                    .background(if (editor.saving) palette.accent.copy(alpha = 0.65f) else palette.accent)
                    .clickable(enabled = !editor.saving, onClick = viewModel::requestSave),
                contentAlignment = Alignment.Center,
            ) {
                if (editor.saving) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            color = palette.onAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("正在保存…", style = MaterialTheme.typography.titleSmall, color = palette.onAccent)
                    }
                } else {
                    Text("保存", style = MaterialTheme.typography.titleSmall, color = palette.onAccent)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "保存前会再次确认；联系人只保存在本机系统通讯录中。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    val target = pickerTarget
    if (target != null) {
        val initial = when (target) {
            DateField.BIRTHDAY -> draft.birthday
            DateField.ANNIVERSARY -> draft.anniversary
        }
        key(target) {
            val state = rememberDatePickerState(
                initialSelectedDateMillis = initial?.let { ContactDates.toPickerMillis(it) },
            )
            DatePickerDialog(
                onDismissRequest = { pickerTarget = null },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val picked = state.selectedDateMillis?.let { ContactDates.fromPickerMillis(it) }
                            if (picked != null) {
                                // 原来只记月日（无年份）时保持不记年份
                                val keepNoYear = initial != null && initial.year == null
                                val result = if (keepNoYear) picked.copy(year = null) else picked
                                when (target) {
                                    DateField.BIRTHDAY -> viewModel.setBirthday(result)
                                    DateField.ANNIVERSARY -> viewModel.setAnniversary(result)
                                }
                            }
                            pickerTarget = null
                        },
                    ) {
                        Text("确定", color = palette.onAccentSoft, style = MaterialTheme.typography.labelLarge)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pickerTarget = null }) {
                        Text("取消", color = palette.muted, style = MaterialTheme.typography.labelLarge)
                    }
                },
                colors = DatePickerDefaults.colors(
                    containerColor = palette.surface,
                    titleContentColor = palette.muted,
                    headlineContentColor = palette.text,
                    weekdayContentColor = palette.muted,
                    subheadContentColor = palette.muted,
                    navigationContentColor = palette.text,
                    yearContentColor = palette.text,
                    currentYearContentColor = palette.onAccentSoft,
                    selectedYearContainerColor = palette.accent,
                    selectedYearContentColor = palette.onAccent,
                    dayContentColor = palette.text,
                    selectedDayContainerColor = palette.accent,
                    selectedDayContentColor = palette.onAccent,
                    todayDateBorderColor = palette.accent,
                    todayContentColor = palette.onAccentSoft,
                    dividerColor = palette.hairline,
                ),
            ) {
                DatePicker(state = state, showModeToggle = false)
            }
        }
    }
}

@Composable
private fun FormCard(
    title: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalContactsPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(ContactsShapes.Card)
            .background(palette.surface)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        if (title != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.muted,
                    modifier = Modifier.weight(1f),
                )
                if (actionLabel != null && onAction != null) {
                    Row(
                        modifier = Modifier
                            .clip(ContactsShapes.Pill)
                            .background(palette.accentSoft)
                            .clickable(onClick = onAction)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(
                            kind = AppIconKind.Plus,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = palette.onAccentSoft,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(text = actionLabel, style = MaterialTheme.typography.labelMedium, color = palette.onAccentSoft)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        content()
    }
}

@Composable
private fun FormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val palette = LocalContactsPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { text -> { Text(text, color = palette.muted.copy(alpha = 0.7f)) } },
        isError = error != null,
        supportingText = error?.let { text -> { Text(text) } },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else minLines,
        shape = ContactsShapes.Control,
        keyboardOptions = keyboardOptions,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = palette.text,
            unfocusedTextColor = palette.text,
            errorTextColor = palette.text,
            focusedContainerColor = palette.surface,
            unfocusedContainerColor = palette.surface,
            errorContainerColor = palette.surface,
            cursorColor = palette.accent,
            errorCursorColor = palette.danger,
            focusedBorderColor = palette.accent,
            unfocusedBorderColor = palette.muted.copy(alpha = 0.45f),
            errorBorderColor = palette.danger,
            focusedLabelColor = palette.onAccentSoft,
            unfocusedLabelColor = palette.muted,
            errorLabelColor = palette.danger,
            focusedPlaceholderColor = palette.muted,
            unfocusedPlaceholderColor = palette.muted,
            errorPlaceholderColor = palette.muted,
        ),
    )
}

@Composable
private fun TypeSelector(
    current: String,
    options: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalContactsPalette.current
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            modifier = Modifier
                .height(40.dp)
                .clip(ContactsShapes.Control)
                .background(palette.surfaceAlt)
                .clickable { expanded = true }
                .padding(start = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = current,
                style = MaterialTheme.typography.labelLarge,
                color = palette.text,
                maxLines = 1,
            )
            Spacer(Modifier.width(2.dp))
            AppIcon(
                kind = AppIconKind.ChevronDown,
                contentDescription = "选择类型",
                modifier = Modifier.size(14.dp),
                tint = palette.muted,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = palette.surface,
        ) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (option == current) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (option == current) palette.onAccentSoft else palette.text,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(index)
                    },
                )
            }
        }
    }
}

@Composable
private fun RemoveButton(
    description: String,
    topPadding: Boolean = true,
    onClick: () -> Unit,
) {
    val palette = LocalContactsPalette.current
    Box(
        modifier = Modifier
            .padding(top = if (topPadding) 8.dp else 0.dp)
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(
            kind = AppIconKind.Close,
            contentDescription = description,
            modifier = Modifier.size(16.dp),
            tint = palette.muted,
        )
    }
}

@Composable
private fun EmptyHint(text: String) {
    val palette = LocalContactsPalette.current
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = palette.muted,
        modifier = Modifier.padding(vertical = 4.dp),
    )
}

@Composable
private fun EditorDateRow(
    label: String,
    date: ContactDate?,
    onClick: () -> Unit,
    onChange: (ContactDate?) -> Unit,
) {
    val palette = LocalContactsPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContactsShapes.Control)
            .background(palette.surfaceAlt)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = palette.text)
            Spacer(Modifier.width(12.dp))
            Text(
                text = date?.let { ContactDates.format(it) } ?: "未设置",
                style = MaterialTheme.typography.bodyMedium,
                color = if (date != null) palette.text else palette.muted,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            if (date != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { onChange(null) },
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        kind = AppIconKind.Close,
                        contentDescription = "清除$label",
                        modifier = Modifier.size(14.dp),
                        tint = palette.muted,
                    )
                }
            } else {
                AppIcon(
                    kind = AppIconKind.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = palette.muted,
                )
            }
        }
        if (date != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "只记录月日（不记年份）",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = date.year == null,
                    onCheckedChange = { checked ->
                        val year = if (checked) null else LocalDate.now().year
                        onChange(date.copy(year = year))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent,
                        uncheckedThumbColor = palette.muted,
                        uncheckedTrackColor = palette.surface,
                        uncheckedBorderColor = palette.muted.copy(alpha = 0.5f),
                    ),
                )
            }
        }
    }
}
