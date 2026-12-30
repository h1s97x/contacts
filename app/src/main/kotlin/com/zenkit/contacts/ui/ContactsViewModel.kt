package com.zenkit.contacts.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.zenkit.contacts.data.AndroidCallLogSource
import com.zenkit.contacts.data.ContactWriteException
import com.zenkit.contacts.data.ContactsRepository
import com.zenkit.contacts.domain.format.ContactDisplay
import com.zenkit.contacts.domain.format.PhoneFormatter
import com.zenkit.contacts.domain.groups.DuplicateFinder
import com.zenkit.contacts.domain.index.ContactIndex
import com.zenkit.contacts.domain.link.ExternalContactLink
import com.zenkit.contacts.domain.model.CallLogEntry
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactAddress
import com.zenkit.contacts.domain.model.ContactDate
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactIm
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.ContactRelation
import com.zenkit.contacts.domain.model.ContactSummary
import com.zenkit.contacts.domain.model.ContactWebsite
import com.zenkit.contacts.domain.model.EmergencyInfo
import com.zenkit.contacts.domain.model.MedicalInfo
import com.zenkit.contacts.domain.model.MyCard
import com.zenkit.contacts.domain.search.ContactSearch
import com.zenkit.contacts.domain.validation.ContactValidator
import com.zenkit.contacts.domain.vcard.VCard
import com.zenkit.contacts.ui.selection.BatchOutcome
import com.zenkit.contacts.ui.selection.SelectionOps
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class ContactsViewModel(
    private val repository: ContactsRepository,
    private val environment: ContactsEnvironment,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val callLogSource: CallLogSource = NoopCallLogSource,
) : ViewModel() {

    constructor(repository: ContactsRepository, appContext: Context) :
        this(repository, AndroidContactsEnvironment(appContext), Dispatchers.IO, AndroidCallLogSource(appContext))

    private val _state = MutableStateFlow(ContactsUiState())
    val state: StateFlow<ContactsUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<ContactsEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<ContactsEvent> = _events.asSharedFlow()

    private var loadJob: Job? = null
    private var detailJob: Job? = null
    private var callJob: Job? = null
    private var pendingExport: PendingExport? = null
    private var pendingMergeGroups: List<List<Long>> = emptyList()
    private var pendingExternalLink: String? = null
    private var ownerCardLoaded = false

    init {
        val localCard = MyCard(
            name = environment.getStringPref(KEY_MY_CARD_NAME),
            phone = environment.getStringPref(KEY_MY_CARD_PHONE),
            company = environment.getStringPref(KEY_MY_CARD_COMPANY),
            email = environment.getStringPref(KEY_MY_CARD_EMAIL),
        )
        val hidden = environment.getStringPref(KEY_HIDDEN_ACCOUNTS)
            .split(SEP).filter { it.isNotEmpty() }.toSet()
        _state.update {
            it.copy(
                showAvatars = environment.getBooleanPref(KEY_SHOW_AVATARS, true),
                onlyWithPhone = environment.getBooleanPref(KEY_ONLY_WITH_PHONE, false),
                pinStarredContacts = environment.getBooleanPref(KEY_PIN_STARRED_CONTACTS, false),
                skipDuplicateOnImport = environment.getBooleanPref(KEY_SKIP_DUPLICATES_ON_IMPORT, false),
                defaultSaveLocation = environment.getStringPref(KEY_SAVE_LOCATION, "本机").ifBlank { "本机" },
                myCard = localCard,
                vipIds = parseIds(environment.getStringPref(KEY_VIP_IDS)),
                hiddenAccounts = hidden,
            )
        }
    }

    /** 每次回到前台调用：同步权限状态并按需刷新列表/详情。 */
    fun onResume() {
        if (environment.hasReadPermission()) {
            val wasGranted = _state.value.permission == PermissionUiState.GRANTED
            _state.update { it.copy(permission = PermissionUiState.GRANTED) }
            if (loadJob?.isActive != true) {
                loadSummaries(showLoading = !wasGranted)
            }
            if (!ownerCardLoaded) loadOwnerCard()
            val current = _state.value
            if (current.screen == ContactsScreen.DETAIL) {
                current.detail?.let { refreshDetail(it.contactId, showLoading = false) }
            }
            if (pendingExternalLink != null) consumePendingExternalLink()
        } else {
            val requested = environment.wasPermissionRequested()
            _state.update {
                it.copy(permission = if (requested) PermissionUiState.DENIED else PermissionUiState.ONBOARDING)
            }
        }
        syncCallPermission(loadDataIfGranted = true)
    }

    fun requestPermission() {
        _events.tryEmit(ContactsEvent.RequestPermission)
    }

    /** 系统权限弹窗返回后调用（无论授权与否）。 */
    fun onPermissionResult() {
        environment.markPermissionRequested()
        if (environment.hasReadPermission()) {
            val wasGranted = _state.value.permission == PermissionUiState.GRANTED
            _state.update { it.copy(permission = PermissionUiState.GRANTED) }
            if (!wasGranted) loadSummaries(showLoading = true)
            if (!ownerCardLoaded) loadOwnerCard()
            if (pendingExternalLink != null) consumePendingExternalLink()
        } else {
            _state.update { it.copy(permission = PermissionUiState.DENIED) }
        }
    }

    fun retryLoad() {
        if (_state.value.permission == PermissionUiState.GRANTED) loadSummaries(showLoading = true)
    }

    fun onQueryChange(query: String) {
        _state.update { it.withFilter(query = query) }
    }

    fun onStarredFilterChange(starredOnly: Boolean) {
        _state.update { it.withFilter(starredOnly = starredOnly) }
    }

    fun clearFilters() {
        _state.update { it.withFilter(query = "", starredOnly = false) }
    }

    /** 列表滚动到增量窗口底部时加载下一页。 */
    fun loadMore() {
        if (!_state.value.hasMore) return
        _state.update { it.copy(renderLimit = it.renderLimit + ContactsUiState.PAGE_SIZE) }
    }

    /** 字母索引跳到尚未渲染的分组：把渲染窗口扩大到该分组末尾。 */
    fun expandToSection(key: String) {
        val st = _state.value
        if (st.displaySections.any { it.key == key }) return
        val targetIndex = st.sections.indexOfFirst { it.key == key }
        if (targetIndex < 0) return
        val needed = st.sections.take(targetIndex + 1).sumOf { it.contacts.size }
        if (needed > st.renderLimit) {
            _state.update { it.copy(renderLimit = needed) }
        }
    }

    fun notify(text: String) {
        _events.tryEmit(ContactsEvent.Message(text))
    }

    // ---------- 多选 ----------

    /** 列表行点按：多选模式下切换选中，否则进入详情。 */
    fun onRowClick(id: Long) {
        if (_state.value.selectionMode) toggleSelection(id) else openContact(id)
    }

    /** 列表行长按：进入多选并选中该联系人。 */
    fun onRowLongPress(id: Long) {
        if (_state.value.selectionMode) return
        _state.update { it.copy(selection = setOf(id)) }
    }

    fun toggleSelection(id: Long) {
        if (_state.value.batchBusy) return
        _state.update { it.copy(selection = SelectionOps.toggle(it.selection, id)) }
    }

    fun clearSelection() {
        if (_state.value.batchBusy) return
        _state.update {
            if (it.selection.isEmpty() && !it.selecting) it
            else it.copy(selection = emptySet(), selecting = false)
        }
    }

    fun toggleSelectAll() {
        if (_state.value.batchBusy) return
        _state.update { st -> st.copy(selection = SelectionOps.toggleAll(st.selection, st.visibleIds)) }
    }

    fun requestBatchStar(starred: Boolean) {
        val count = _state.value.selection.size
        if (count == 0) return
        val dialog = if (starred) {
            ConfirmDialogState(
                action = ConfirmAction.STAR_SELECTED,
                title = "收藏所选联系人？",
                message = "将把选中的 $count 位联系人添加到收藏。",
                confirmLabel = "收藏",
            )
        } else {
            ConfirmDialogState(
                action = ConfirmAction.UNSTAR_SELECTED,
                title = "取消收藏所选联系人？",
                message = "选中的 $count 位联系人将不再显示在收藏筛选中。",
                confirmLabel = "取消收藏",
                destructive = true,
            )
        }
        _state.update { it.copy(confirm = dialog) }
    }

    fun requestBatchDelete() {
        val count = _state.value.selection.size
        if (count == 0) return
        _state.update {
            it.copy(
                confirm = ConfirmDialogState(
                    action = ConfirmAction.DELETE_SELECTED,
                    title = "删除所选联系人？",
                    message = "将从系统通讯录中删除选中的 $count 位联系人，此操作无法撤销。",
                    confirmLabel = "删除",
                    destructive = true,
                ),
            )
        }
    }

    // ---------- 列表加载 ----------

    private fun loadSummaries(showLoading: Boolean) {
        loadJob?.cancel()
        val show = showLoading || _state.value.allContacts.isEmpty()
        _state.update { it.copy(loading = show, error = if (show) null else it.error) }
        loadJob = viewModelScope.launch {
            val result = io { repository.loadSummaries() }
            result.onSuccess { list ->
                _state.update { it.withContacts(list) }
            }.onFailure { e ->
                if (e is SecurityException) {
                    _state.update { it.copy(loading = false, permission = PermissionUiState.DENIED) }
                } else {
                    _state.update { st ->
                        st.copy(
                            loading = false,
                            error = if (st.allContacts.isEmpty()) "读取联系人失败，请稍后重试" else st.error,
                        )
                    }
                }
            }
        }
    }

    // ---------- 详情 ----------

    fun openContact(id: Long) {
        _state.update { st ->
            st.copy(
                screen = ContactsScreen.DETAIL,
                subPage = SubPage.NONE,
                selecting = false,
                selection = emptySet(),
                detail = detailStateFor(st, id),
            )
        }
        refreshDetail(id, showLoading = true)
    }

    private fun detailStateFor(state: ContactsUiState, id: Long): DetailUiState = DetailUiState(
        contactId = id,
        loading = true,
        emergency = loadEmergency(id),
        medical = loadMedical(id),
        recentNumber = recentNumberFor(null, state.callLog),
    )

    fun closeDetail() {
        detailJob?.cancel()
        _state.update { it.copy(screen = ContactsScreen.LIST, detail = null) }
    }

    private fun refreshDetail(id: Long, showLoading: Boolean) {
        detailJob?.cancel()
        _state.update { st ->
            val d = st.detail ?: return@update st
            if (d.contactId != id || !showLoading) st
            else st.copy(detail = d.copy(loading = true, error = null))
        }
        detailJob = viewModelScope.launch {
            val result = io { repository.loadContact(id) }
            result.onSuccess { contact ->
                _state.update { st ->
                    val d = st.detail ?: return@update st
                    if (d.contactId != id) return@update st
                    if (contact == null) {
                        st.copy(detail = d.copy(loading = false, contact = null, error = "联系人不存在或已被删除"))
                    } else {
                        st.copy(
                            detail = d.copy(
                                loading = false,
                                contact = contact,
                                error = null,
                                recentNumber = recentNumberFor(contact, st.callLog),
                            ),
                        )
                    }
                }
                if (contact == null) loadSummaries(showLoading = false)
            }.onFailure { e ->
                _state.update { st ->
                    val d = st.detail ?: return@update st
                    if (d.contactId != id) return@update st
                    val message = if (e is SecurityException) "没有读取联系人的权限" else "读取联系人失败，请稍后重试"
                    st.copy(detail = d.copy(loading = false, error = message))
                }
            }
        }
    }

    private fun recentNumberFor(contact: Contact?, calls: List<CallLogEntry>): String? {
        if (contact == null || calls.isEmpty()) return null
        val keys = contact.phones
            .map { PhoneFormatter.canonicalKey(it.number) }
            .filter { it.isNotEmpty() }
            .toSet()
        if (keys.isEmpty()) return null
        return calls.firstOrNull { PhoneFormatter.canonicalKey(it.number) in keys }?.number
    }

    // ---------- 新建 / 编辑 ----------

    fun newContact() {
        _state.update { it.copy(screen = ContactsScreen.EDITOR, editor = EditorUiState.forNew()) }
    }

    fun editContact() {
        val contact = _state.value.detail?.contact ?: return
        _state.update { it.copy(screen = ContactsScreen.EDITOR, editor = EditorUiState.forEdit(contact)) }
    }

    private fun editDraft(transform: (ContactDraft) -> ContactDraft) {
        _state.update { st ->
            val editor = st.editor ?: return@update st
            if (editor.saving) return@update st
            st.copy(editor = editor.edited(transform(editor.draft)))
        }
    }

    fun updateName(value: String) = editDraft { it.copy(name = value) }

    fun updateCompany(value: String) = editDraft { it.copy(company = value) }

    fun updateJobTitle(value: String) = editDraft { it.copy(jobTitle = value) }

    fun updateNote(value: String) = editDraft { it.copy(note = value) }

    fun updateNickname(value: String) = editDraft { it.copy(nickname = value) }

    fun addPhone() = editDraft { it.copy(phones = it.phones + ContactPhone()) }

    fun removePhone(index: Int) = editDraft {
        it.copy(phones = it.phones.filterIndexed { i, _ -> i != index })
    }

    fun updatePhone(index: Int, phone: ContactPhone) = editDraft {
        it.copy(phones = it.phones.mapIndexed { i, old -> if (i == index) phone else old })
    }

    fun addEmail() = editDraft { it.copy(emails = it.emails + ContactEmail()) }

    fun removeEmail(index: Int) = editDraft {
        it.copy(emails = it.emails.filterIndexed { i, _ -> i != index })
    }

    fun updateEmail(index: Int, email: ContactEmail) = editDraft {
        it.copy(emails = it.emails.mapIndexed { i, old -> if (i == index) email else old })
    }

    fun addAddress() = editDraft { it.copy(addresses = it.addresses + ContactAddress()) }

    fun removeAddress(index: Int) = editDraft {
        it.copy(addresses = it.addresses.filterIndexed { i, _ -> i != index })
    }

    fun updateAddress(index: Int, address: ContactAddress) = editDraft {
        it.copy(addresses = it.addresses.mapIndexed { i, old -> if (i == index) address else old })
    }

    fun addWebsite() = editDraft { it.copy(websites = it.websites + ContactWebsite()) }

    fun removeWebsite(index: Int) = editDraft {
        it.copy(websites = it.websites.filterIndexed { i, _ -> i != index })
    }

    fun updateWebsite(index: Int, website: ContactWebsite) = editDraft {
        it.copy(websites = it.websites.mapIndexed { i, old -> if (i == index) website else old })
    }

    fun addRelation() = editDraft { it.copy(relations = it.relations + ContactRelation()) }

    fun removeRelation(index: Int) = editDraft {
        it.copy(relations = it.relations.filterIndexed { i, _ -> i != index })
    }

    fun updateRelation(index: Int, relation: ContactRelation) = editDraft {
        it.copy(relations = it.relations.mapIndexed { i, old -> if (i == index) relation else old })
    }

    fun addIm() = editDraft { it.copy(ims = it.ims + ContactIm()) }

    fun removeIm(index: Int) = editDraft {
        it.copy(ims = it.ims.filterIndexed { i, _ -> i != index })
    }

    fun updateIm(index: Int, im: ContactIm) = editDraft {
        it.copy(ims = it.ims.mapIndexed { i, old -> if (i == index) im else old })
    }

    fun setBirthday(date: ContactDate?) = editDraft { it.copy(birthday = date) }

    fun setAnniversary(date: ContactDate?) = editDraft { it.copy(anniversary = date) }

    /** 校验表单；通过后弹出二次确认，不通过则展示行内错误。 */
    fun requestSave() {
        val editor = _state.value.editor ?: return
        if (editor.saving) return
        val validation = ContactValidator.validate(editor.draft)
        if (!validation.isValid) {
            _state.update { st ->
                val cur = st.editor ?: return@update st
                st.copy(editor = cur.copy(validation = validation, showErrors = true))
            }
            _events.tryEmit(ContactsEvent.Message(validation.generalError ?: "请检查标红的内容"))
            return
        }
        val clean = ContactValidator.clean(editor.draft)
        val name = draftDisplayName(clean)
        val dialog = if (editor.isNew) {
            ConfirmDialogState(
                action = ConfirmAction.SAVE_NEW,
                title = "保存新联系人？",
                message = "将把「$name」写入系统通讯录。",
                confirmLabel = "保存",
            )
        } else {
            ConfirmDialogState(
                action = ConfirmAction.SAVE_EDIT,
                title = "保存修改？",
                message = "将更新系统通讯录中「$name」的资料。",
                confirmLabel = "保存",
            )
        }
        _state.update { it.copy(confirm = dialog) }
    }

    fun requestBackFromEditor() {
        val editor = _state.value.editor ?: return
        if (editor.saving) return
        if (editor.isDirty) {
            _state.update {
                it.copy(
                    confirm = ConfirmDialogState(
                        action = ConfirmAction.DISCARD,
                        title = "放弃修改？",
                        message = "当前修改尚未保存，返回后将丢失。",
                        confirmLabel = "放弃",
                        destructive = true,
                    ),
                )
            }
        } else {
            closeEditor()
        }
    }

    private fun closeEditor() {
        _state.update { st ->
            val detail = st.detail
            if (detail?.contact != null) {
                st.copy(screen = ContactsScreen.DETAIL, editor = null)
            } else {
                st.copy(screen = ContactsScreen.LIST, editor = null, detail = null)
            }
        }
        val current = _state.value
        if (current.screen == ContactsScreen.DETAIL) {
            current.detail?.let { refreshDetail(it.contactId, showLoading = false) }
        }
    }

    // ---------- 详情页操作 ----------

    fun requestDelete() {
        val contact = _state.value.detail?.contact ?: return
        _state.update {
            it.copy(
                confirm = ConfirmDialogState(
                    action = ConfirmAction.DELETE,
                    title = "删除联系人？",
                    message = "将从系统通讯录中删除「${contact.displayName}」，此操作无法撤销。",
                    confirmLabel = "删除",
                    destructive = true,
                ),
            )
        }
    }

    fun requestStarToggle() {
        val contact = _state.value.detail?.contact ?: return
        requestStarToggle(contact.id)
    }

    /** 列表滑动收藏 / 取消收藏：按联系人 id 发起二次确认，不要求详情页已打开。 */
    fun requestStarToggle(contactId: Long) {
        val target = _state.value.allContacts.firstOrNull { it.id == contactId } ?: return
        val nextStarred = !target.starred
        val dialog = if (nextStarred) {
            ConfirmDialogState(
                action = ConfirmAction.STAR_ON,
                title = "添加到收藏？",
                message = "收藏后可在列表「收藏」筛选中快速找到「${target.displayName}」。",
                confirmLabel = "收藏",
                contactId = contactId,
            )
        } else {
            ConfirmDialogState(
                action = ConfirmAction.STAR_OFF,
                title = "取消收藏？",
                message = "「${target.displayName}」将不再显示在收藏筛选中。",
                confirmLabel = "取消收藏",
                destructive = true,
                contactId = contactId,
            )
        }
        _state.update { it.copy(confirm = dialog) }
    }

    // ---------- 二次确认 ----------

    fun cancelDialog() {
        _state.update { it.copy(confirm = null) }
    }

    fun confirmDialog() {
        val dialog = _state.value.confirm ?: return
        when (dialog.action) {
            ConfirmAction.DISCARD -> {
                _state.update { it.copy(confirm = null) }
                closeEditor()
            }
            ConfirmAction.SAVE_NEW, ConfirmAction.SAVE_EDIT -> saveContact(dialog.action)
            ConfirmAction.DELETE -> deleteContact()
            ConfirmAction.STAR_ON -> toggleStar(true, dialog.contactId)
            ConfirmAction.STAR_OFF -> toggleStar(false, dialog.contactId)
            ConfirmAction.STAR_SELECTED -> batchStar(true)
            ConfirmAction.UNSTAR_SELECTED -> batchStar(false)
            ConfirmAction.DELETE_SELECTED -> batchDelete()
            ConfirmAction.MERGE_DUPLICATES -> mergePending()
        }
    }

    private fun saveContact(action: ConfirmAction) {
        val editor = _state.value.editor ?: return
        if (editor.saving) return
        val clean = ContactValidator.clean(editor.draft)
        _state.update { it.copy(confirm = null, editor = editor.copy(saving = true)) }
        viewModelScope.launch {
            val result = io {
                if (action == ConfirmAction.SAVE_NEW) {
                    repository.createContact(clean)
                } else {
                    repository.updateContact(clean)
                    clean.id ?: 0L
                }
            }
            result.onSuccess { savedId ->
                if (action == ConfirmAction.SAVE_NEW) {
                    _state.update { it.copy(editor = null, screen = ContactsScreen.LIST, detail = null) }
                    _events.tryEmit(ContactsEvent.Message("已保存新联系人"))
                    loadSummaries(showLoading = false)
                } else {
                    val id = clean.id ?: savedId
                    _state.update {
                        it.copy(
                            editor = null,
                            screen = ContactsScreen.DETAIL,
                            detail = detailStateFor(it, id),
                        )
                    }
                    _events.tryEmit(ContactsEvent.Message("已保存修改"))
                    loadSummaries(showLoading = false)
                    refreshDetail(id, showLoading = true)
                }
            }.onFailure { e ->
                _state.update { st ->
                    val cur = st.editor ?: return@update st
                    st.copy(editor = cur.copy(saving = false))
                }
                _events.tryEmit(ContactsEvent.Message(errorMessage(e, "保存失败，请稍后重试")))
            }
        }
    }

    private fun deleteContact() {
        val contact = _state.value.detail?.contact ?: return
        _state.update { it.copy(confirm = null) }
        viewModelScope.launch {
            val result = io { repository.deleteContact(contact.id) }
            result.onSuccess {
                detailJob?.cancel()
                clearLocalDataForDeleted(listOf(contact.id))
                _state.update { it.copy(screen = ContactsScreen.LIST, detail = null, editor = null) }
                _events.tryEmit(ContactsEvent.Message("已删除联系人"))
                loadSummaries(showLoading = false)
            }.onFailure { e ->
                _events.tryEmit(ContactsEvent.Message(errorMessage(e, "删除失败，请稍后重试")))
                refreshDetail(contact.id, showLoading = false)
                loadSummaries(showLoading = false)
            }
        }
    }

    private fun toggleStar(target: Boolean, contactId: Long? = null) {
        val id = contactId ?: _state.value.detail?.contact?.id ?: return
        _state.update { it.copy(confirm = null) }
        viewModelScope.launch {
            val result = io { repository.setStarred(id, target) }
            result.onSuccess {
                _state.update { st ->
                    val detail = st.detail
                    val updatedDetail = if (detail != null && detail.contact?.id == id) {
                        detail.copy(contact = detail.contact.copy(starred = target))
                    } else {
                        detail
                    }
                    val updatedList = st.allContacts.map { if (it.id == id) it.copy(starred = target) else it }
                    st.copy(detail = updatedDetail).withContacts(updatedList)
                }
                _events.tryEmit(ContactsEvent.Message(if (target) "已添加到收藏" else "已取消收藏"))
            }.onFailure { e ->
                _events.tryEmit(ContactsEvent.Message(errorMessage(e, "操作失败，请稍后重试")))
            }
        }
    }

    // ---------- 批量操作 ----------

    /** 逐位调用仓库；部分失败时保留失败项的多选状态并给出汇总提示。 */
    private fun batchStar(target: Boolean) {
        val ids = _state.value.selection.toList()
        if (ids.isEmpty()) {
            _state.update { it.copy(confirm = null) }
            return
        }
        _state.update { it.copy(confirm = null, batchBusy = true) }
        viewModelScope.launch {
            val outcome = io {
                runBatch("收藏", ids) { id -> repository.setStarred(id, target) }
            }
            outcome.onSuccess { result ->
                val idSet = ids.toSet()
                _state.update { st ->
                    val updated = st.allContacts.map { if (it.id in idSet) it.copy(starred = target) else it }
                    val next = st.copy(
                        batchBusy = false,
                        selection = if (result.allSucceeded) emptySet() else st.selection,
                    ).withContacts(updated)
                    next
                }
                _events.tryEmit(ContactsEvent.Message(result.message()))
                if (!result.allSucceeded) loadSummaries(showLoading = false)
            }.onFailure { e ->
                _state.update { it.copy(batchBusy = false) }
                _events.tryEmit(ContactsEvent.Message(errorMessage(e, "操作失败，请稍后重试")))
            }
        }
    }

    private fun batchDelete() {
        val ids = _state.value.selection.toList()
        if (ids.isEmpty()) {
            _state.update { it.copy(confirm = null) }
            return
        }
        _state.update { it.copy(confirm = null, batchBusy = true) }
        viewModelScope.launch {
            val outcome = io {
                runBatch("删除", ids) { id -> repository.deleteContact(id) }
            }
            outcome.onSuccess { result ->
                val idSet = ids.toSet()
                if (result.allSucceeded) clearLocalDataForDeleted(idSet)
                _state.update { st ->
                    val remaining = if (result.allSucceeded) {
                        st.allContacts.filterNot { it.id in idSet }
                    } else {
                        st.allContacts
                    }
                    st.copy(
                        batchBusy = false,
                        selection = if (result.allSucceeded) emptySet() else st.selection,
                    ).withContacts(remaining)
                }
                _events.tryEmit(ContactsEvent.Message(result.message()))
                // 无论全部成功还是部分失败都重新读取系统通讯录，保证列表与系统一致
                loadSummaries(showLoading = false)
            }.onFailure { e ->
                _state.update { it.copy(batchBusy = false) }
                _events.tryEmit(ContactsEvent.Message(errorMessage(e, "操作失败，请稍后重试")))
            }
        }
    }

    private inline fun runBatch(
        action: String,
        ids: List<Long>,
        crossinline write: (Long) -> Unit,
    ): BatchOutcome {
        var succeeded = 0
        var failure: String? = null
        for (id in ids) {
            val result = try {
                Result.success(write(id))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            val error = result.exceptionOrNull()
            if (error == null) {
                succeeded += 1
            } else if (failure == null) {
                failure = errorMessage(error, "请稍后重试")
            }
        }
        return BatchOutcome(action = action, total = ids.size, succeeded = succeeded, failure = failure)
    }

    /** 联系人被系统删除后清理仅绑定该联系人的本机数据（VIP、紧急联系人、医疗信息），避免 ID 复用时串号。 */
    private fun clearLocalDataForDeleted(ids: Collection<Long>) {
        val removed = ids.toSet()
        if (removed.isEmpty()) return
        val currentVip = _state.value.vipIds
        val nextVip = currentVip - removed
        if (nextVip.size != currentVip.size) {
            environment.putStringPref(KEY_VIP_IDS, nextVip.joinToString(","))
            _state.update { it.copy(vipIds = nextVip) }
        }
        removed.forEach { id ->
            environment.putStringPref("${KEY_EMERGENCY_PREFIX}$id", "")
            environment.putStringPref("${KEY_MEDICAL_PREFIX}$id", "")
        }
    }

    // ---------- vCard 导入 / 导出 ----------

    /** 从用户所选文档导入 vCard（支持一个文件里多张名片）。 */
    fun importVCard(uri: String) {
        if (_state.value.vcardBusy) return
        val skipDuplicates = _state.value.skipDuplicateOnImport
        val existing = _state.value.allContacts
        _state.update { it.copy(vcardBusy = true) }
        viewModelScope.launch {
            val result = io {
                val parsed = VCard.parse(environment.readText(uri))
                val (drafts, skipped) = if (skipDuplicates) {
                    DuplicateFinder.partitionNewDrafts(parsed, existing)
                } else {
                    parsed to 0
                }
                var succeeded = 0
                var failure: String? = null
                for (draft in drafts) {
                    try {
                        repository.createContact(draft)
                        succeeded += 1
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (failure == null) failure = errorMessage(e, "请稍后重试")
                    }
                }
                ImportOutcome(
                    total = parsed.size,
                    succeeded = succeeded,
                    failure = failure,
                    skipped = skipped,
                )
            }
            result.onSuccess { outcome ->
                _state.update { it.copy(vcardBusy = false) }
                val failed = outcome.total - outcome.skipped - outcome.succeeded
                val message = when {
                    outcome.total == 0 -> "文件中没有可导入的联系人"
                    outcome.succeeded == 0 && failed == 0 && outcome.skipped > 0 ->
                        "未导入新联系人，已跳过 ${outcome.skipped} 位重复联系人"
                    outcome.skipped > 0 && failed == 0 ->
                        "已导入 ${outcome.succeeded} 位联系人，跳过 ${outcome.skipped} 位重复联系人"
                    outcome.skipped > 0 ->
                        "已导入 ${outcome.succeeded} 位联系人，跳过 ${outcome.skipped} 位重复，$failed 位失败：${outcome.failure.orEmpty()}"
                    outcome.succeeded == outcome.total -> "已导入 ${outcome.succeeded} 位联系人"
                    outcome.succeeded == 0 -> "导入失败：${outcome.failure ?: "请稍后重试"}"
                    else -> "已导入 ${outcome.succeeded} 位联系人，${outcome.total - outcome.succeeded} 位失败：${outcome.failure.orEmpty()}"
                }
                _events.tryEmit(ContactsEvent.Message(message))
                if (outcome.succeeded > 0) loadSummaries(showLoading = false)
            }.onFailure { e ->
                _state.update { it.copy(vcardBusy = false) }
                _events.tryEmit(ContactsEvent.Message("导入失败：${errorMessage(e, "无法读取所选文件")}"))
            }
        }
    }

    /** 导出全部联系人：数据读齐后请界面弹出保存位置选择（RequestSaveVCard）。 */
    fun exportAll() {
        if (_state.value.vcardBusy) return
        val ids = _state.value.allContacts.map { it.id }
        if (ids.isEmpty()) {
            _events.tryEmit(ContactsEvent.Message("暂无可导出的联系人"))
            return
        }
        _state.update { it.copy(vcardBusy = true) }
        viewModelScope.launch {
            val result = io {
                val contacts = ids.mapNotNull { repository.loadContact(it) }
                contacts.size to VCard.writeAll(contacts)
            }
            result.onSuccess { (count, text) ->
                _state.update { it.copy(vcardBusy = false) }
                if (count == 0) {
                    _events.tryEmit(ContactsEvent.Message("暂无可导出的联系人"))
                } else {
                    pendingExport = PendingExport(count, text)
                    val name = "contacts-${LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)}.vcf"
                    _events.tryEmit(ContactsEvent.RequestSaveVCard(name))
                }
            }.onFailure { e ->
                _state.update { it.copy(vcardBusy = false) }
                _events.tryEmit(ContactsEvent.Message(if (e is SecurityException) "没有读取联系人的权限" else "导出失败，请稍后重试"))
            }
        }
    }

    /** 用户在系统保存对话框选好位置后调用。 */
    fun saveVCardTo(uri: String) {
        val pending = pendingExport ?: return
        viewModelScope.launch {
            val result = io { environment.writeText(uri, pending.text) }
            result.onSuccess { written ->
                if (written) {
                    pendingExport = null
                    _events.tryEmit(ContactsEvent.Message("已导出 ${pending.count} 位联系人"))
                } else {
                    _events.tryEmit(ContactsEvent.Message("导出失败，请稍后重试"))
                }
            }.onFailure {
                _events.tryEmit(ContactsEvent.Message("导出失败，请稍后重试"))
            }
        }
    }

    /** 用户取消选择保存位置。 */
    fun cancelExport() {
        pendingExport = null
    }

    // ---------- 头像 ----------

    /** 用用户所选图片更换当前详情联系人的头像（缩放压缩为 JPEG 后写入系统通讯录）。 */
    fun updatePhoto(uri: String) {
        val contact = _state.value.detail?.contact ?: return
        if (_state.value.photoBusy) return
        _state.update { it.copy(photoBusy = true) }
        viewModelScope.launch {
            val result = io {
                val jpeg = try {
                    environment.loadAvatarJpeg(uri)
                } catch (e: java.io.IOException) {
                    throw ContactWriteException("无法读取所选图片", e)
                }
                repository.setPhoto(contact.id, jpeg)
            }
            result.onSuccess {
                _state.update {
                    it.copy(photoBusy = false).withPhotoChanged(contact.id)
                }
                _events.tryEmit(ContactsEvent.Message("已更换头像"))
                loadSummaries(showLoading = false)
                refreshDetail(contact.id, showLoading = false)
            }.onFailure { e ->
                _state.update { it.copy(photoBusy = false) }
                _events.tryEmit(ContactsEvent.Message(errorMessage(e, "保存头像失败，请稍后重试")))
            }
        }
    }

    /** 移除当前详情联系人的头像。 */
    fun removePhoto() {
        val contact = _state.value.detail?.contact ?: return
        if (_state.value.photoBusy) return
        _state.update { it.copy(photoBusy = true) }
        viewModelScope.launch {
            val result = io { repository.clearPhoto(contact.id) }
            result.onSuccess {
                _state.update {
                    it.copy(photoBusy = false).withPhotoChanged(contact.id)
                }
                _events.tryEmit(ContactsEvent.Message("已移除头像"))
                loadSummaries(showLoading = false)
                refreshDetail(contact.id, showLoading = false)
            }.onFailure { e ->
                _state.update { it.copy(photoBusy = false) }
                _events.tryEmit(ContactsEvent.Message(errorMessage(e, "移除头像失败，请稍后重试")))
            }
        }
    }

    private fun ContactsUiState.withPhotoChanged(contactId: Long): ContactsUiState {
        val next = (photoVersions[contactId] ?: 0L) + 1L
        return copy(photoVersions = photoVersions + (contactId to next))
    }

    // ---------- 工具 ----------

    private fun mergePending() {
        val groups = pendingMergeGroups.filter { it.size >= 2 }
        pendingMergeGroups = emptyList()
        if (groups.isEmpty()) {
            _state.update { it.copy(confirm = null) }
            return
        }
        _state.update { it.copy(confirm = null, mergeBusy = true) }
        viewModelScope.launch {
            val result = io { repository.mergeContacts(groups) }
            result.onSuccess { merged ->
                _state.update { it.copy(mergeBusy = false) }
                val message = when {
                    merged <= 0 -> "没有可合并的重复联系人"
                    groups.size == 1 -> "已合并 ${groups.single().size} 位联系人"
                    else -> "已合并 $merged 组重复联系人"
                }
                _events.tryEmit(ContactsEvent.Message(message))
                if (merged > 0) loadSummaries(showLoading = false)
            }.onFailure { e ->
                _state.update { it.copy(mergeBusy = false) }
                _events.tryEmit(ContactsEvent.Message(errorMessage(e, "合并失败，请稍后重试")))
            }
        }
    }

    // ---------- 底部 Tab / 子页面 ----------

    fun selectTab(tab: MainTab) {
        if (_state.value.batchBusy) return
        _state.update {
            val reset = it.copy(
                tab = tab,
                subPage = SubPage.NONE,
                selecting = false,
                selection = emptySet(),
                dialPadOpen = false,
                callQuery = "",
                callFilter = CallFilter.ALL,
                groupTitle = null,
                groupMemberIds = emptyList(),
                groupIsVip = false,
                screen = if (it.screen == ContactsScreen.EDITOR) it.screen else ContactsScreen.LIST,
            )
            // 切换 Tab 时清掉上一页残留的搜索/筛选，并同步重建分组，避免被不可见的条件继续过滤
            if (reset.query.isBlank() && !reset.starredOnly) reset else reset.withFilter(query = "", starredOnly = false)
        }
        if (tab == MainTab.CALLS) syncCallPermission(loadDataIfGranted = true)
    }

    fun openSubPage(page: SubPage) {
        _state.update {
            it.copy(
                subPage = page,
                selecting = false,
                selection = emptySet(),
                dialPadOpen = false,
                groupTitle = if (page == SubPage.GROUP_MEMBERS) it.groupTitle else null,
            )
        }
        if (page == SubPage.MANAGE_SIM && !_state.value.simLoaded) loadSimContacts()
    }

    fun closeSubPage() {
        _state.update {
            it.copy(
                subPage = SubPage.NONE,
                groupTitle = null,
                groupMemberIds = emptyList(),
                groupIsVip = false,
            )
        }
    }

    fun openMyCard() {
        openSubPage(SubPage.MY_CARD)
    }

    fun openGroups() {
        openSubPage(SubPage.GROUPS)
    }

    // ---------- 首页菜单与多选 ----------

    fun enterSelectingMode() {
        if (_state.value.batchBusy) return
        _state.update { it.copy(selecting = true, selection = emptySet(), tab = MainTab.CONTACTS, subPage = SubPage.NONE) }
    }

    // ---------- 我的名片 ----------

    private fun loadOwnerCard() {
        // 先置位再发起，避免 onResume 与 onPermissionResult 同时触发重复读取；无权限时等待授权后再读
        if (ownerCardLoaded || !environment.hasReadPermission()) return
        ownerCardLoaded = true
        viewModelScope.launch {
            val profile = io { repository.loadOwnerCard() }.getOrNull()
            if (profile != null) {
                _state.update { st ->
                    val local = st.myCard
                    val merged = if (local.isEmpty) profile else MyCard(
                        name = local.name.ifBlank { profile.name },
                        phone = local.phone.ifBlank { profile.phone },
                        company = local.company.ifBlank { profile.company },
                        email = local.email.ifBlank { profile.email },
                        photoUri = local.photoUri ?: profile.photoUri,
                    )
                    st.copy(myCard = merged)
                }
            }
        }
    }

    fun saveMyCard(card: MyCard) {
        val clean = MyCard(
            name = card.name.trim(),
            phone = card.phone.trim(),
            company = card.company.trim(),
            email = card.email.trim(),
            photoUri = card.photoUri,
        )
        environment.putStringPref(KEY_MY_CARD_NAME, clean.name)
        environment.putStringPref(KEY_MY_CARD_PHONE, clean.phone)
        environment.putStringPref(KEY_MY_CARD_COMPANY, clean.company)
        environment.putStringPref(KEY_MY_CARD_EMAIL, clean.email)
        _state.update { it.copy(myCard = clean) }
        _events.tryEmit(ContactsEvent.Message("已保存我的名片"))
    }

    // ---------- 我的群组 ----------

    fun openGroup(title: String, memberIds: List<Long>, isVip: Boolean = false) {
        _state.update {
            it.copy(
                subPage = SubPage.GROUP_MEMBERS,
                groupTitle = title,
                groupMemberIds = memberIds,
                groupIsVip = isVip,
            )
        }
    }

    fun addVip(id: Long) {
        if (id in _state.value.vipIds) return
        val next = _state.value.vipIds + id
        environment.putStringPref(KEY_VIP_IDS, next.joinToString(","))
        _state.update { st ->
            st.copy(
                vipIds = next,
                groupMemberIds = if (st.subPage == SubPage.GROUP_MEMBERS && st.groupIsVip) st.groupMemberIds + id else st.groupMemberIds,
            )
        }
    }

    fun removeVip(id: Long) {
        val next = _state.value.vipIds - id
        environment.putStringPref(KEY_VIP_IDS, next.joinToString(","))
        _state.update { st ->
            st.copy(
                vipIds = next,
                groupMemberIds = if (st.groupIsVip) st.groupMemberIds - id else st.groupMemberIds,
            )
        }
    }

    // ---------- 设置 ----------

    fun setShowAvatars(value: Boolean) {
        environment.putBooleanPref(KEY_SHOW_AVATARS, value)
        _state.update { it.copy(showAvatars = value) }
    }

    fun setOnlyWithPhone(value: Boolean) {
        environment.putBooleanPref(KEY_ONLY_WITH_PHONE, value)
        _state.update { st ->
            st.copy(onlyWithPhone = value).withFilter(query = st.query, starredOnly = st.starredOnly)
        }
    }

    fun setPinStarredContacts(value: Boolean) {
        environment.putBooleanPref(KEY_PIN_STARRED_CONTACTS, value)
        _state.update { st ->
            st.copy(pinStarredContacts = value).withFilter(query = st.query, starredOnly = st.starredOnly)
        }
    }

    fun setDefaultSaveLocation(value: String) {
        environment.putStringPref(KEY_SAVE_LOCATION, value)
        _state.update { it.copy(defaultSaveLocation = value) }
    }

    fun setSkipDuplicateOnImport(value: Boolean) {
        environment.putBooleanPref(KEY_SKIP_DUPLICATES_ON_IMPORT, value)
        _state.update { it.copy(skipDuplicateOnImport = value) }
    }

    fun setAccountVisible(account: String, visible: Boolean) {
        val next = if (visible) _state.value.hiddenAccounts - account else _state.value.hiddenAccounts + account
        environment.putStringPref(KEY_HIDDEN_ACCOUNTS, next.joinToString(SEP))
        _state.update { st ->
            st.copy(hiddenAccounts = next).withFilter(query = st.query, starredOnly = st.starredOnly)
        }
    }

    // ---------- 通话记录 ----------

    private fun syncCallPermission(loadDataIfGranted: Boolean) {
        val perm = when {
            callLogSource.hasReadPermission() -> CallPermissionState.GRANTED
            callLogSource.wasPermissionRequested() -> CallPermissionState.DENIED
            else -> CallPermissionState.NEED_REQUEST
        }
        _state.update { it.copy(callPermission = perm) }
        if (perm == CallPermissionState.GRANTED && loadDataIfGranted) {
            loadCallLog(showLoading = !_state.value.callLogLoaded)
        }
    }

    private fun loadCallLog(showLoading: Boolean) {
        callJob?.cancel()
        if (!callLogSource.hasReadPermission()) return
        if (showLoading) _state.update { it.copy(callLoading = true, callError = null) }
        callJob = viewModelScope.launch {
            val result = io { callLogSource.loadCalls() to callLogSource.networkOperatorName() }
            result.onSuccess { (calls, operator) ->
                _state.update { st ->
                    st.copy(
                        callLog = calls,
                        callLogLoaded = true,
                        callLoading = false,
                        callError = null,
                        operatorName = operator ?: st.operatorName,
                        detail = st.detail?.let { d ->
                            d.copy(recentNumber = recentNumberFor(d.contact, calls))
                        },
                    )
                }
            }.onFailure {
                _state.update {
                    it.copy(
                        callLoading = false,
                        callLogLoaded = true,
                        callError = "读取通话记录失败，请稍后重试",
                    )
                }
            }
        }
    }

    fun requestCallLogPermission() {
        _events.tryEmit(ContactsEvent.RequestCallLogPermission)
    }

    fun onCallPermissionResult() {
        callLogSource.markPermissionRequested()
        syncCallPermission(loadDataIfGranted = true)
    }

    fun retryCallLog() {
        // 统一走权限同步：授权后补加载，未授权则落到需求/被拒状态引导
        syncCallPermission(loadDataIfGranted = true)
    }

    fun onCallFilterChange(filter: CallFilter) {
        _state.update { it.copy(callFilter = filter) }
    }

    fun onCallQueryChange(query: String) {
        _state.update { it.copy(callQuery = query) }
    }

    fun openDialPad() {
        _state.update { it.copy(dialPadOpen = true) }
    }

    fun closeDialPad() {
        _state.update { it.copy(dialPadOpen = false) }
    }

    fun dialPadAppend(text: String) {
        _state.update { st ->
            if (st.dialPadInput.length >= 24) st else st.copy(dialPadInput = st.dialPadInput + text)
        }
    }

    fun dialPadBackspace() {
        _state.update { st ->
            st.copy(dialPadInput = st.dialPadInput.dropLast(1))
        }
    }

    fun dialPadClear() {
        _state.update { it.copy(dialPadInput = "") }
    }

    /** 拨号盘 / 通话记录拨号后收起拨号盘（实际跳转由界面通过 ACTION_DIAL 完成）。 */
    fun finishDial() {
        _state.update { it.copy(dialPadOpen = false, dialPadInput = "") }
    }

    // ---------- SIM 联系人 / 合并重复 / 紧急与医疗信息 ----------

    private fun loadSimContacts() {
        _state.update { it.copy(simLoading = true, simLoaded = false) }
        viewModelScope.launch {
            val result = io { repository.loadSimContacts() }
            result.onSuccess { list ->
                _state.update { it.copy(simContacts = list, simLoading = false, simLoaded = true) }
            }.onFailure {
                _state.update { it.copy(simContacts = emptyList(), simLoading = false, simLoaded = true) }
            }
        }
    }

    fun refreshSimContacts() {
        loadSimContacts()
    }

    fun requestMerge(groupDisplayName: String, ids: List<Long>) {
        if (ids.size < 2 || _state.value.mergeBusy) return
        pendingMergeGroups = listOf(ids)
        _state.update {
            it.copy(
                confirm = ConfirmDialogState(
                    action = ConfirmAction.MERGE_DUPLICATES,
                    title = "合并重复联系人？",
                    message = "将把「$groupDisplayName」的 ${ids.size} 位重复联系人合并为一位，合并后可在系统通讯录中查看完整资料。",
                    confirmLabel = "合并",
                ),
            )
        }
    }

    /** 一键合并当前检测到的全部重复分组（各组分别聚合）。 */
    fun requestMergeAll() {
        if (_state.value.mergeBusy) return
        val groups = _state.value.duplicateGroups
        if (groups.isEmpty()) {
            _events.tryEmit(ContactsEvent.Message("没有发现重复联系人"))
            return
        }
        val pending = groups.map { group -> group.contacts.map { it.id } }
        pendingMergeGroups = pending
        val totalContacts = pending.sumOf { it.size }
        _state.update {
            it.copy(
                confirm = ConfirmDialogState(
                    action = ConfirmAction.MERGE_DUPLICATES,
                    title = "一键合并全部重复联系人？",
                    message = "将把 ${groups.size} 组共 $totalContacts 位重复联系人按组分别合并为 ${groups.size} 位，合并后可在系统通讯录中查看完整资料。",
                    confirmLabel = "全部合并",
                ),
            )
        }
    }

    fun saveEmergency(contactId: Long, info: EmergencyInfo) {
        val clean = EmergencyInfo(info.name.trim(), info.relation.trim(), info.phone.trim())
        environment.putStringPref("${KEY_EMERGENCY_PREFIX}$contactId", encodeFields(clean.name, clean.relation, clean.phone))
        _state.update { st ->
            st.copy(
                detail = st.detail?.let { d -> if (d.contactId == contactId) d.copy(emergency = clean) else d },
            )
        }
        _events.tryEmit(ContactsEvent.Message("已保存紧急联系人"))
    }

    fun saveMedical(contactId: Long, info: MedicalInfo) {
        val clean = MedicalInfo(
            bloodType = info.bloodType.trim(),
            allergies = info.allergies.trim(),
            conditions = info.conditions.trim(),
            medications = info.medications.trim(),
            note = info.note.trim(),
        )
        environment.putStringPref(
            "${KEY_MEDICAL_PREFIX}$contactId",
            encodeFields(clean.bloodType, clean.allergies, clean.conditions, clean.medications, clean.note),
        )
        _state.update { st ->
            st.copy(
                detail = st.detail?.let { d -> if (d.contactId == contactId) d.copy(medical = clean) else d },
            )
        }
        _events.tryEmit(ContactsEvent.Message("已保存医疗信息"))
    }

    private fun loadEmergency(contactId: Long): EmergencyInfo {
        val raw = environment.getStringPref("${KEY_EMERGENCY_PREFIX}$contactId")
        if (raw.isEmpty()) return EmergencyInfo()
        val parts = decodeFields(raw, 3)
        return EmergencyInfo(parts[0], parts[1], parts[2])
    }

    private fun loadMedical(contactId: Long): MedicalInfo {
        val raw = environment.getStringPref("${KEY_MEDICAL_PREFIX}$contactId")
        if (raw.isEmpty()) return MedicalInfo()
        val parts = decodeFields(raw, 5)
        return MedicalInfo(parts[0], parts[1], parts[2], parts[3], parts[4])
    }

    // ---------- 外部应用跳转（电话 → 联系人详情） ----------

    fun handleExternalLink(uri: String?) {
        if (uri.isNullOrBlank()) return
        pendingExternalLink = uri
        if (!environment.hasReadPermission()) return
        consumePendingExternalLink()
    }

    private fun consumePendingExternalLink() {
        // 先同步取走再解析，避免 onNewIntent 与 onResume 同时进入时重复解析 / 重复打开
        val raw = pendingExternalLink ?: return
        pendingExternalLink = null
        val link = ExternalContactLink.parse(raw) ?: return
        viewModelScope.launch {
            val found = io {
                val id = when (link) {
                    is ExternalContactLink.ById -> link.id
                    is ExternalContactLink.ByLookup ->
                        repository.findContactIdByLookup(link.lookupKey) ?: link.fallbackId
                }
                if (id != null) repository.loadContact(id)?.id else null
            }.getOrNull()
            if (found != null) {
                _state.update {
                    it.copy(
                        tab = MainTab.CONTACTS,
                        subPage = SubPage.NONE,
                        selecting = false,
                        selection = emptySet(),
                        dialPadOpen = false,
                    )
                }
                openContact(found)
            } else {
                _state.update { it.copy(tab = MainTab.CONTACTS, subPage = SubPage.NONE, screen = ContactsScreen.LIST) }
                _events.tryEmit(ContactsEvent.Message("未找到对应的联系人"))
            }
        }
    }

    // ---------- 工具 ----------

    private fun ContactsUiState.withContacts(list: List<ContactSummary>): ContactsUiState {
        val visible = list.filter { contact ->
            (contact.accountLabel == null || contact.accountLabel !in hiddenAccounts) &&
                (!onlyWithPhone || contact.phones.isNotEmpty())
        }
        val filtered = ContactSearch.filter(visible, query, starredOnly)
        val nextSections = ContactIndex.buildSections(filtered, pinStarred = pinStarredContacts)
        val visibleIds = nextSections.flatMapTo(HashSet()) { section -> section.contacts.map { it.id } }
        return copy(
            allContacts = list,
            sections = nextSections,
            loading = false,
            error = null,
            selection = SelectionOps.prune(selection, visibleIds),
        )
    }

    private fun ContactsUiState.withFilter(
        query: String = this.query,
        starredOnly: Boolean = this.starredOnly,
    ): ContactsUiState {
        val base = allContacts.filter { contact ->
            (contact.accountLabel == null || contact.accountLabel !in hiddenAccounts) &&
                (!onlyWithPhone || contact.phones.isNotEmpty())
        }
        val filtered = ContactSearch.filter(base, query, starredOnly)
        val nextSections = ContactIndex.buildSections(filtered, pinStarred = pinStarredContacts)
        val visible = nextSections.flatMapTo(HashSet()) { section -> section.contacts.map { it.id } }
        return copy(
            query = query,
            starredOnly = starredOnly,
            sections = nextSections,
            selection = SelectionOps.prune(selection, visible),
            renderLimit = ContactsUiState.PAGE_SIZE,
        )
    }

    private fun draftDisplayName(draft: ContactDraft): String = ContactDisplay.displayName(
        Contact(
            id = draft.id ?: 0L,
            name = draft.name,
            company = draft.company,
            jobTitle = draft.jobTitle,
            phones = draft.phones,
            emails = draft.emails,
        ),
    )

    private fun errorMessage(error: Throwable, fallback: String): String = when (error) {
        is ContactWriteException -> error.message ?: fallback
        is SecurityException -> "没有修改联系人的权限，请在系统设置中允许后重试"
        else -> fallback
    }

    private suspend fun <T> io(block: () -> T): Result<T> = withContext(ioDispatcher) {
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private const val KEY_SHOW_AVATARS = "setting_show_avatars"
        private const val KEY_ONLY_WITH_PHONE = "setting_only_with_phone"
        private const val KEY_PIN_STARRED_CONTACTS = "setting_pin_starred_contacts"
        private const val KEY_SKIP_DUPLICATES_ON_IMPORT = "setting_skip_duplicates_on_import"
        private const val KEY_SAVE_LOCATION = "setting_save_location"
        private const val KEY_HIDDEN_ACCOUNTS = "setting_hidden_accounts"
        private const val KEY_MY_CARD_NAME = "my_card_name"
        private const val KEY_MY_CARD_PHONE = "my_card_phone"
        private const val KEY_MY_CARD_COMPANY = "my_card_company"
        private const val KEY_MY_CARD_EMAIL = "my_card_email"
        private const val KEY_VIP_IDS = "vip_contact_ids"
        private const val KEY_EMERGENCY_PREFIX = "emergency_"
        private const val KEY_MEDICAL_PREFIX = "medical_"

        fun factory(repository: ContactsRepository, appContext: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ContactsViewModel(repository, appContext.applicationContext)
            }
        }
    }
}

private const val SEP = "\u001F"

private fun parseIds(raw: String): Set<Long> =
    raw.split(',', '\u001F').mapNotNull { it.trim().toLongOrNull() }.toSet()

private fun encodeFields(vararg fields: String): String =
    fields.joinToString(SEP) { it.replace(SEP, " ").replace("\n", " ") }

private fun decodeFields(raw: String, count: Int): List<String> {
    val parts = raw.split(SEP)
    return List(count) { parts.getOrElse(it) { "" } }
}

private data class ImportOutcome(val total: Int, val succeeded: Int, val failure: String?, val skipped: Int = 0)

private data class PendingExport(val count: Int, val text: String)
