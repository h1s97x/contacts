package com.zenkit.contacts.ui

import com.zenkit.contacts.domain.index.ContactIndex
import com.zenkit.contacts.domain.index.ContactSection
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.ContactSummary
import com.zenkit.contacts.domain.validation.ContactValidation
import com.zenkit.contacts.domain.validation.ContactValidator

enum class PermissionUiState {
    /** 尚未检查权限（启动瞬间）。 */
    CHECKING,

    /** 首次进入：展示用途说明与授权按钮。 */
    ONBOARDING,

    /** 用户拒绝过权限：展示引导与重新授权 / 去设置入口。 */
    DENIED,

    /** 已获得 READ_CONTACTS。 */
    GRANTED,
}

enum class ContactsScreen { LIST, DETAIL, EDITOR }

data class ContactsUiState(
    val permission: PermissionUiState = PermissionUiState.CHECKING,
    val loading: Boolean = false,
    val allContacts: List<ContactSummary> = emptyList(),
    val sections: List<ContactSection> = emptyList(),
    val query: String = "",
    val starredOnly: Boolean = false,
    val error: String? = null,
    val screen: ContactsScreen = ContactsScreen.LIST,
    val detail: DetailUiState? = null,
    val editor: EditorUiState? = null,
    val confirm: ConfirmDialogState? = null,
    val selection: Set<Long> = emptySet(),
    val batchBusy: Boolean = false,
    val vcardBusy: Boolean = false,
    val photoBusy: Boolean = false,
    val renderLimit: Int = PAGE_SIZE,
    /** 各联系人头像的本地版本号：头像写入 / 移除后递增，用于绕过图片缓存重新解码。 */
    val photoVersions: Map<Long, Long> = emptyMap(),
) {
    val totalCount: Int get() = allContacts.size
    val starredCount: Int get() = allContacts.count { it.starred }
    val visibleCount: Int get() = sections.sumOf { it.contacts.size }
    val filtersActive: Boolean get() = query.isNotBlank() || starredOnly

    /** 实际交给列表渲染的增量窗口，避免超大通讯录一次组合全部行。 */
    val displaySections: List<ContactSection>
        get() = ContactIndex.window(sections, renderLimit)

    /** 是否还有尚未进入渲染窗口的联系人。 */
    val hasMore: Boolean get() = displaySections.sumOf { it.contacts.size } < visibleCount

    /** 多选模式：选中至少一位联系人即进入。 */
    val selectionMode: Boolean get() = selection.isNotEmpty()
    val selectedCount: Int get() = selection.size
    val visibleIds: Set<Long> get() = sections.flatMapTo(HashSet()) { section -> section.contacts.map { it.id } }
    val allVisibleSelected: Boolean get() = visibleIds.isNotEmpty() && visibleIds.all { it in selection }

    companion object {
        const val PAGE_SIZE = 80
    }
}

data class DetailUiState(
    val contactId: Long,
    val loading: Boolean = true,
    val contact: Contact? = null,
    val error: String? = null,
)

data class EditorUiState(
    val contactId: Long? = null,
    val original: ContactDraft = NEW_DRAFT,
    val draft: ContactDraft = NEW_DRAFT,
    val validation: ContactValidation = ContactValidation.NONE,
    val showErrors: Boolean = false,
    val saving: Boolean = false,
) {
    val isNew: Boolean get() = contactId == null

    /** 用清洗后的内容比较，避免仅增删空白行也被视为“有修改”。 */
    val isDirty: Boolean get() = ContactValidator.clean(draft) != ContactValidator.clean(original)

    fun edited(draft: ContactDraft): EditorUiState = copy(
        draft = draft,
        validation = if (showErrors) ContactValidator.validate(draft) else validation,
    )

    companion object {
        val NEW_DRAFT: ContactDraft = ContactDraft(
            phones = listOf(ContactPhone()),
            emails = listOf(ContactEmail()),
        )

        fun forNew(): EditorUiState =
            EditorUiState(contactId = null, original = NEW_DRAFT, draft = NEW_DRAFT)

        fun forEdit(contact: Contact): EditorUiState {
            val draft = ContactDraft.from(contact)
            return EditorUiState(contactId = contact.id, original = draft, draft = draft)
        }
    }
}

enum class ConfirmAction {
    SAVE_NEW,
    SAVE_EDIT,
    DELETE,
    STAR_ON,
    STAR_OFF,
    DISCARD,
    STAR_SELECTED,
    UNSTAR_SELECTED,
    DELETE_SELECTED,
}

data class ConfirmDialogState(
    val action: ConfirmAction,
    val title: String,
    val message: String,
    val confirmLabel: String,
    val destructive: Boolean = false,
)

sealed interface ContactsEvent {
    data class Message(val text: String) : ContactsEvent
    data object RequestPermission : ContactsEvent

    /** 请界面用系统保存对话框让用户选择导出位置（文件建议名）。 */
    data class RequestSaveVCard(val suggestedName: String) : ContactsEvent
}
