package com.zenkit.contacts.ui

import com.zenkit.contacts.domain.calls.CallLogFormatter
import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.groups.ContactGroup
import com.zenkit.contacts.domain.groups.DuplicateFinder
import com.zenkit.contacts.domain.groups.DuplicateGroup
import com.zenkit.contacts.domain.groups.SmartGroups
import com.zenkit.contacts.domain.index.ContactIndex
import com.zenkit.contacts.domain.index.ContactSection
import com.zenkit.contacts.domain.model.CallDirection
import com.zenkit.contacts.domain.model.CallLogEntry
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.ContactSummary
import com.zenkit.contacts.domain.model.EmergencyInfo
import com.zenkit.contacts.domain.model.MedicalInfo
import com.zenkit.contacts.domain.model.MyCard
import com.zenkit.contacts.domain.search.DialPadMatcher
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

enum class MainTab { CALLS, CONTACTS, MANAGE }

enum class SubPage {
    NONE,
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

enum class CallFilter { ALL, MISSED }

enum class CallPermissionState { NEED_REQUEST, DENIED, GRANTED }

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
    /** 首页「编辑」进入多选但尚未选中任何联系人。 */
    val selecting: Boolean = false,
    val batchBusy: Boolean = false,
    val vcardBusy: Boolean = false,
    val photoBusy: Boolean = false,
    val renderLimit: Int = PAGE_SIZE,
    /** 各联系人头像的本地版本号：头像写入 / 移除后递增，用于绕过图片缓存重新解码。 */
    val photoVersions: Map<Long, Long> = emptyMap(),
    // ---- 底部导航与子页面 ----
    val tab: MainTab = MainTab.CONTACTS,
    val subPage: SubPage = SubPage.NONE,
    // ---- 本机设置与本地信息 ----
    val showAvatars: Boolean = true,
    val onlyWithPhone: Boolean = false,
    val pinStarredContacts: Boolean = false,
    val skipDuplicateOnImport: Boolean = false,
    val defaultSaveLocation: String = "本机",
    val hiddenAccounts: Set<String> = emptySet(),
    val myCard: MyCard = MyCard(),
    val vipIds: Set<Long> = emptySet(),
    val groupTitle: String? = null,
    val groupMemberIds: List<Long> = emptyList(),
    val groupIsVip: Boolean = false,
    // ---- 通话 Tab ----
    val callPermission: CallPermissionState = CallPermissionState.NEED_REQUEST,
    val callLog: List<CallLogEntry> = emptyList(),
    val callLogLoaded: Boolean = false,
    val callLoading: Boolean = false,
    val callError: String? = null,
    val callFilter: CallFilter = CallFilter.ALL,
    val callQuery: String = "",
    val operatorName: String? = null,
    val dialPadOpen: Boolean = false,
    val dialPadInput: String = "",
    // ---- 联系人管理子页 ----
    val simContacts: List<ContactSummary> = emptyList(),
    val simLoading: Boolean = false,
    val simLoaded: Boolean = false,
    val mergeBusy: Boolean = false,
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

    /** 多选模式：点「编辑」进入或选中至少一位联系人。 */
    val selectionMode: Boolean get() = selecting || selection.isNotEmpty()
    val selectedCount: Int get() = selection.size
    val visibleIds: Set<Long> get() = sections.flatMapTo(HashSet()) { section -> section.contacts.map { it.id } }
    val allVisibleSelected: Boolean get() = visibleIds.isNotEmpty() && visibleIds.all { it in selection }

    // ---- 通话记录派生 ----
    val callEntries: List<CallLogEntry>
        get() = callLog.filter { entry ->
            (callFilter == CallFilter.ALL || entry.direction == CallDirection.MISSED) &&
                CallLogFormatter.matches(entry, callQuery)
        }

    val missedCallCount: Int get() = callLog.count { it.direction == CallDirection.MISSED }

    /** 拨号盘实时联想：按号码片段与姓名拼音首字母 T9 匹配可见联系人。 */
    val dialPadMatches: List<ContactSummary>
        get() = DialPadMatcher.match(visibleContacts, dialPadInput)

    /** 分组与重复联系人基于「要显示的联系人」过滤后的可见联系人集合。 */
    val visibleContacts: List<ContactSummary>
        get() = allContacts.filter { contact ->
            (contact.accountLabel == null || contact.accountLabel !in hiddenAccounts) &&
                (!onlyWithPhone || contact.phones.isNotEmpty())
        }

    // ---- 分组与重复联系人派生 ----
    val vipContacts: List<ContactSummary>
        get() {
            val byId = allContacts.associateBy { it.id }
            return vipIds.mapNotNull { byId[it] }
        }

    val groupContacts: List<ContactSummary>
        get() {
            val byId = allContacts.associateBy { it.id }
            return groupMemberIds.mapNotNull { byId[it] }
        }

    val companyGroups: List<ContactGroup> get() = SmartGroups.byCompany(visibleContacts)
    val cityGroups: List<ContactGroup> get() = SmartGroups.byCity(visibleContacts)
    val businessCardGroup: ContactGroup get() = SmartGroups.businessCards(visibleContacts)
    val accountGroups: List<ContactGroup> get() = SmartGroups.byAccount(visibleContacts)
    val duplicateGroups: List<DuplicateGroup> get() = DuplicateFinder.find(visibleContacts)

    /** 通讯录中出现过的账号 / 本机 / SIM 标签（供「要显示的联系人」选择）。 */
    val accountOptions: List<String>
        get() = allContacts.mapNotNull { it.accountLabel }.distinct().sorted()

    /** 按号码（规范化后）在所有联系人中定位；找不到返回 null。 */
    fun contactIdForNumber(number: String): Long? {
        val key = PhoneFormatter.canonicalKey(number)
        if (key.isEmpty()) return null
        val direct = allContacts.firstOrNull { contact ->
            contact.phones.any { PhoneFormatter.canonicalKey(it) == key }
        }
        if (direct != null) return direct.id
        // 号码可能带分机或格式差异：退一步用后 7 位数字包含匹配（仅手机号长度足够时）
        if (key.length >= 7) {
            val tail = key.takeLast(7)
            val match = allContacts.filter { contact ->
                contact.phones.any { PhoneFormatter.canonicalKey(it).endsWith(tail) }
            }
            if (match.size == 1) return match.first().id
        }
        return null
    }

    companion object {
        const val PAGE_SIZE = 80
    }
}

data class DetailUiState(
    val contactId: Long,
    val loading: Boolean = true,
    val contact: Contact? = null,
    val error: String? = null,
    val emergency: EmergencyInfo = EmergencyInfo(),
    val medical: MedicalInfo = MedicalInfo(),
    /** 最近一次通话记录中与该联系人号码匹配的号码，用于详情页「最近」角标。 */
    val recentNumber: String? = null,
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
    MERGE_DUPLICATES,
}

data class ConfirmDialogState(
    val action: ConfirmAction,
    val title: String,
    val message: String,
    val confirmLabel: String,
    val destructive: Boolean = false,
    val contactId: Long? = null,
)

sealed interface ContactsEvent {
    data class Message(val text: String) : ContactsEvent
    data object RequestPermission : ContactsEvent
    data object RequestCallLogPermission : ContactsEvent

    /** 请界面用系统保存对话框让用户选择导出位置（文件建议名）。 */
    data class RequestSaveVCard(val suggestedName: String) : ContactsEvent
}
