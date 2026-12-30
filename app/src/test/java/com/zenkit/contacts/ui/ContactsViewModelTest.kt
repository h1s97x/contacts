package com.zenkit.contacts.ui

import com.zenkit.contacts.data.ContactWriteException
import com.zenkit.contacts.data.ContactsRepository
import com.zenkit.contacts.domain.model.CallDirection
import com.zenkit.contacts.domain.model.CallLogEntry
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactEmail
import com.zenkit.contacts.domain.model.ContactIm
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.ContactRelation
import com.zenkit.contacts.domain.model.ContactSummary
import com.zenkit.contacts.domain.model.ContactWebsite
import com.zenkit.contacts.domain.model.EmergencyInfo
import com.zenkit.contacts.domain.model.ImType
import com.zenkit.contacts.domain.model.MedicalInfo
import com.zenkit.contacts.domain.model.MyCard
import com.zenkit.contacts.domain.model.RelationType
import com.zenkit.contacts.domain.model.WebsiteType
import com.zenkit.contacts.domain.vcard.VCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ContactsViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var repo: FakeContactsRepository
    private lateinit var env: FakeContactsEnvironment
    private lateinit var vm: ContactsViewModel
    private val events = ArrayList<ContactsEvent>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repo = FakeContactsRepository()
        env = FakeContactsEnvironment()
        vm = ContactsViewModel(repo, env, dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun runVm(block: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.events.collect { events += it }
        }
        block()
    }

    private fun messages(): List<String> = events.filterIsInstance<ContactsEvent.Message>().map { it.text }

    private fun TestScope.loadWith(vararg contacts: Contact) {
        contacts.forEach { repo.put(it) }
        env.permission = true
        vm.onResume()
        advanceUntilIdle()
    }

    // ---------- 权限与加载 ----------

    @Test
    fun onResumeWithoutPermissionShowsOnboardingThenDenied() = runVm {
        vm.onResume()
        assertEquals(PermissionUiState.ONBOARDING, vm.state.value.permission)

        env.requested = true
        vm.onResume()
        assertEquals(PermissionUiState.DENIED, vm.state.value.permission)
        assertTrue(vm.state.value.allContacts.isEmpty())
    }

    @Test
    fun onPermissionResultMarksRequestedAndLoadsWhenGranted() = runVm {
        repo.put(Contact(id = 1, name = "张三"))
        env.permission = true
        vm.onPermissionResult()
        assertEquals(PermissionUiState.GRANTED, vm.state.value.permission)
        assertTrue(env.requested)
        advanceUntilIdle()
        assertEquals(1, vm.state.value.totalCount)
        assertFalse(vm.state.value.loading)
    }

    @Test
    fun onPermissionResultDeniedShowsDenied() = runVm {
        vm.onPermissionResult()
        assertEquals(PermissionUiState.DENIED, vm.state.value.permission)
        assertTrue(env.requested)
        assertFalse(vm.state.value.loading)
    }

    @Test
    fun requestPermissionEmitsRequestEvent() = runVm {
        vm.requestPermission()
        assertEquals(listOf<ContactsEvent>(ContactsEvent.RequestPermission), events.toList())
    }

    @Test
    fun onResumeWithPermissionLoadsContactsAndBuildsSections() = runVm {
        repo.put(Contact(id = 1, name = "张三", phones = listOf(ContactPhone("13800138000"))))
        repo.put(Contact(id = 2, name = "李四", starred = true))
        repo.put(Contact(id = 3, name = "王五"))
        env.permission = true
        vm.onResume()
        assertEquals(PermissionUiState.GRANTED, vm.state.value.permission)
        assertTrue(vm.state.value.loading)
        advanceUntilIdle()
        val state = vm.state.value
        assertFalse(state.loading)
        assertEquals(3, state.totalCount)
        assertEquals(1, state.starredCount)
        assertEquals(listOf("L", "W", "Z"), state.sections.map { it.key })
        assertEquals(listOf("李四"), state.sections[0].contacts.map { it.displayName })
        assertEquals(3, state.visibleCount)
    }

    @Test
    fun loadFailureSetsErrorAndSecurityExceptionRevokesPermission() = runVm {
        env.permission = true
        repo.loadSummariesError = IllegalStateException("boom")
        vm.onResume()
        advanceUntilIdle()
        assertEquals("读取联系人失败，请稍后重试", vm.state.value.error)
        assertFalse(vm.state.value.loading)

        repo.loadSummariesError = SecurityException("no permission")
        vm.retryLoad()
        advanceUntilIdle()
        assertEquals(PermissionUiState.DENIED, vm.state.value.permission)
        assertFalse(vm.state.value.loading)
    }

    // ---------- 搜索与筛选 ----------

    @Test
    fun queryAndStarredFilterRefineSectionsAndPruneSelection() = runVm {
        loadWith(
            Contact(id = 1, name = "张三"),
            Contact(id = 2, name = "李四", starred = true),
            Contact(id = 3, name = "王五"),
        )
        vm.onRowLongPress(1)
        vm.toggleSelection(3)
        assertEquals(setOf(1L, 3L), vm.state.value.selection)

        vm.onQueryChange("zhangsan")
        assertEquals(1, vm.state.value.visibleCount)
        assertEquals(setOf(1L), vm.state.value.selection)
        assertTrue(vm.state.value.filtersActive)

        vm.onQueryChange("")
        vm.onStarredFilterChange(true)
        assertEquals(listOf("李四"), vm.state.value.sections.flatMap { it.contacts }.map { it.displayName })

        vm.clearFilters()
        assertEquals(3, vm.state.value.visibleCount)
        assertFalse(vm.state.value.filtersActive)
        assertFalse(vm.state.value.starredOnly)
        assertEquals("", vm.state.value.query)
    }

    // ---------- 详情 ----------

    @Test
    fun rowClickOpensDetailInNormalModeAndTogglesSelectionInSelectionMode() = runVm {
        loadWith(Contact(id = 1, name = "张三", phones = listOf(ContactPhone("13800138000"))))

        vm.onRowClick(1)
        assertEquals(ContactsScreen.DETAIL, vm.state.value.screen)
        advanceUntilIdle()
        val detail = vm.state.value.detail!!
        assertFalse(detail.loading)
        assertEquals("张三", detail.contact?.displayName)

        vm.closeDetail()
        assertEquals(ContactsScreen.LIST, vm.state.value.screen)
        assertNull(vm.state.value.detail)

        vm.onRowLongPress(1)
        assertEquals(setOf(1L), vm.state.value.selection)
        vm.onRowClick(1)
        assertTrue(vm.state.value.selection.isEmpty())
        assertEquals(ContactsScreen.LIST, vm.state.value.screen)
    }

    @Test
    fun openMissingContactShowsErrorAndReloads() = runVm {
        loadWith(Contact(id = 1, name = "张三"))
        vm.openContact(99)
        advanceUntilIdle()
        val detail = vm.state.value.detail!!
        assertEquals(99L, detail.contactId)
        assertNull(detail.contact)
        assertFalse(detail.loading)
        assertEquals("联系人不存在或已被删除", detail.error)
        assertEquals(1, vm.state.value.totalCount)
    }

    @Test
    fun toggleSelectAllAndClearSelection() = runVm {
        loadWith(
            Contact(id = 1, name = "张三"),
            Contact(id = 2, name = "李四"),
            Contact(id = 3, name = "王五"),
        )
        vm.onRowLongPress(1)
        vm.toggleSelectAll()
        assertEquals(setOf(1L, 2L, 3L), vm.state.value.selection)
        assertTrue(vm.state.value.allVisibleSelected)

        vm.toggleSelectAll()
        assertTrue(vm.state.value.selection.isEmpty())

        vm.onRowLongPress(2)
        vm.onRowLongPress(3)
        assertEquals(setOf(2L), vm.state.value.selection)
        vm.clearSelection()
        assertTrue(vm.state.value.selection.isEmpty())
    }

    // ---------- 新建 / 编辑 ----------

    @Test
    fun newContactValidationFailureKeepsEditorAndShowsMessage() = runVm {
        vm.newContact()
        assertEquals(ContactsScreen.EDITOR, vm.state.value.screen)
        vm.requestSave()
        val editor = vm.state.value.editor!!
        assertTrue(editor.showErrors)
        assertFalse(editor.validation.isValid)
        assertNotNull(editor.validation.generalError)
        assertNull(vm.state.value.confirm)
        assertTrue(messages().isNotEmpty())
        assertEquals(0, repo.createCalls)
    }

    @Test
    fun saveNewContactCreatesAfterConfirmAndReturnsToList() = runVm {
        env.permission = true
        vm.onResume()
        advanceUntilIdle()

        vm.newContact()
        vm.updateName(" 赵六 ")
        vm.addPhone()
        vm.updatePhone(1, ContactPhone("13700137000"))
        vm.requestSave()
        val dialog = vm.state.value.confirm!!
        assertEquals(ConfirmAction.SAVE_NEW, dialog.action)
        assertTrue(dialog.message.contains("赵六"))

        vm.confirmDialog()
        advanceUntilIdle()
        assertEquals(1, repo.createCalls)
        val saved = repo.contacts.values.single()
        assertEquals("赵六", saved.name)
        assertEquals(listOf("13700137000"), saved.phones.map { it.number })
        assertEquals(ContactsScreen.LIST, vm.state.value.screen)
        assertNull(vm.state.value.editor)
        assertNull(vm.state.value.confirm)
        assertEquals("已保存新联系人", messages().last())
        assertEquals(1, vm.state.value.totalCount)
    }

    @Test
    fun editContactSaveUpdatesAndReturnsToDetail() = runVm {
        loadWith(Contact(id = 1, name = "张三", phones = listOf(ContactPhone("13800138000"))))
        vm.openContact(1)
        advanceUntilIdle()

        vm.editContact()
        assertEquals(ContactsScreen.EDITOR, vm.state.value.screen)
        vm.updateCompany("极光科技")
        vm.updateJobTitle("产品经理")
        vm.requestSave()
        assertEquals(ConfirmAction.SAVE_EDIT, vm.state.value.confirm?.action)

        vm.confirmDialog()
        advanceUntilIdle()
        assertEquals("极光科技", repo.contacts.getValue(1).company)
        assertEquals("产品经理", repo.contacts.getValue(1).jobTitle)
        assertEquals(ContactsScreen.DETAIL, vm.state.value.screen)
        assertNull(vm.state.value.editor)
        val detail = vm.state.value.detail!!
        assertFalse(detail.loading)
        assertEquals("极光科技", detail.contact?.company)
        assertEquals(listOf("已保存修改"), messages())
    }

    @Test
    fun editContactExtendedFieldsValidatesAndSaves() = runVm {
        loadWith(Contact(id = 1, name = "张三", phones = listOf(ContactPhone("13800138000"))))
        vm.openContact(1)
        advanceUntilIdle()

        vm.editContact()
        vm.updateNickname(" 小张 ")
        vm.addWebsite()
        vm.addWebsite()
        vm.updateWebsite(0, ContactWebsite("https://example.com", WebsiteType.BLOG))
        vm.updateWebsite(1, ContactWebsite("not-a-url", WebsiteType.WORK))
        vm.addRelation()
        vm.updateRelation(0, ContactRelation("张大", RelationType.PARENT))
        vm.addIm()
        vm.updateIm(0, ContactIm("wx_zhangsan", ImType.WECHAT))
        assertTrue(vm.state.value.editor!!.isDirty)

        vm.requestSave()
        assertTrue(vm.state.value.editor!!.showErrors)
        assertNotNull(vm.state.value.editor!!.validation.websiteError(1))
        assertNull(vm.state.value.confirm)
        advanceUntilIdle()
        assertEquals(listOf("请检查标红的内容"), messages())

        vm.removeWebsite(1)
        vm.requestSave()
        assertEquals(ConfirmAction.SAVE_EDIT, vm.state.value.confirm?.action)
        vm.confirmDialog()
        advanceUntilIdle()

        val saved = repo.contacts.getValue(1)
        assertEquals("小张", saved.nickname)
        assertEquals(listOf(ContactWebsite("https://example.com", WebsiteType.BLOG)), saved.websites)
        assertEquals(listOf(ContactRelation("张大", RelationType.PARENT)), saved.relations)
        assertEquals(listOf(ContactIm("wx_zhangsan", ImType.WECHAT)), saved.ims)
        val detail = vm.state.value.detail!!
        assertEquals("小张", detail.contact?.nickname)
        assertEquals(listOf(ContactWebsite("https://example.com", WebsiteType.BLOG)), detail.contact?.websites)
        assertEquals(ContactsScreen.DETAIL, vm.state.value.screen)
    }

    @Test
    fun editorsCanRemoveExtendedRows() = runVm {
        loadWith(
            Contact(
                id = 1,
                name = "张三",
                nickname = "小张",
                websites = listOf(ContactWebsite("https://example.com", WebsiteType.BLOG)),
                relations = listOf(ContactRelation("张大", RelationType.PARENT)),
                ims = listOf(ContactIm("wx_zhangsan", ImType.WECHAT)),
            ),
        )
        vm.openContact(1)
        advanceUntilIdle()
        vm.editContact()
        assertEquals("小张", vm.state.value.editor!!.draft.nickname)
        vm.removeWebsite(0)
        vm.removeRelation(0)
        vm.removeIm(0)
        vm.updateNickname("")
        val draft = vm.state.value.editor!!.draft
        assertTrue(draft.websites.isEmpty())
        assertTrue(draft.relations.isEmpty())
        assertTrue(draft.ims.isEmpty())
        vm.requestSave()
        vm.confirmDialog()
        advanceUntilIdle()
        val saved = repo.contacts.getValue(1)
        assertNull(saved.nickname)
        assertTrue(saved.websites.isEmpty())
        assertTrue(saved.relations.isEmpty())
        assertTrue(saved.ims.isEmpty())
    }

    @Test
    fun searchMatchesExtendedFieldsAfterLoad() = runVm {
        loadWith(
            Contact(
                id = 1,
                name = "张三",
                nickname = "小张同学",
                websites = listOf(ContactWebsite("https://zs.example.com", WebsiteType.BLOG)),
                relations = listOf(ContactRelation("李四", RelationType.FRIEND)),
                ims = listOf(ContactIm("wx_zs", ImType.WECHAT)),
            ),
            Contact(id = 2, name = "王五"),
        )
        vm.onQueryChange("zs.example")
        advanceUntilIdle()
        assertEquals(listOf("张三"), vm.state.value.sections.flatMap { it.contacts }.map { it.displayName })
        vm.onQueryChange("wx_zs")
        advanceUntilIdle()
        assertEquals(listOf("张三"), vm.state.value.sections.flatMap { it.contacts }.map { it.displayName })
        vm.onQueryChange("小张")
        advanceUntilIdle()
        assertEquals(listOf("张三"), vm.state.value.sections.flatMap { it.contacts }.map { it.displayName })
    }

    @Test
    fun saveFailureKeepsEditorAndShowsError() = runVm {
        vm.newContact()
        vm.updateName("失败者")
        repo.failCreateNames = setOf("失败者")
        vm.requestSave()
        vm.confirmDialog()
        advanceUntilIdle()
        val editor = vm.state.value.editor
        assertNotNull(editor)
        assertFalse(editor.saving)
        assertEquals(ContactsScreen.EDITOR, vm.state.value.screen)
        assertEquals("写入失败", messages().last())
    }

    @Test
    fun requestBackFromEditorClosesCleanDraftAndAsksBeforeDiscardingDirty() = runVm {
        vm.newContact()
        vm.requestBackFromEditor()
        assertEquals(ContactsScreen.LIST, vm.state.value.screen)
        assertNull(vm.state.value.editor)

        vm.newContact()
        vm.updateName("草稿")
        vm.requestBackFromEditor()
        val dialog = vm.state.value.confirm!!
        assertEquals(ConfirmAction.DISCARD, dialog.action)
        assertTrue(dialog.destructive)
        assertEquals(ContactsScreen.EDITOR, vm.state.value.screen)

        vm.confirmDialog()
        assertEquals(ContactsScreen.LIST, vm.state.value.screen)
        assertNull(vm.state.value.editor)
        assertEquals(0, repo.createCalls)
    }

    // ---------- 详情页操作 ----------

    @Test
    fun deleteContactAfterConfirm() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"))
        vm.openContact(1)
        advanceUntilIdle()

        vm.requestDelete()
        val dialog = vm.state.value.confirm!!
        assertEquals(ConfirmAction.DELETE, dialog.action)
        assertTrue(dialog.destructive)
        assertTrue(dialog.message.contains("张三"))

        vm.confirmDialog()
        advanceUntilIdle()
        assertNull(repo.contacts[1])
        assertEquals(ContactsScreen.LIST, vm.state.value.screen)
        assertNull(vm.state.value.detail)
        assertEquals("已删除联系人", messages().last())
        assertEquals(listOf("李四"), vm.state.value.allContacts.map { it.displayName })
    }

    @Test
    fun deleteFailureKeepsDetailAndShowsError() = runVm {
        loadWith(Contact(id = 1, name = "张三"))
        repo.failDeleteIds = setOf(1L)
        vm.openContact(1)
        advanceUntilIdle()

        vm.requestDelete()
        vm.confirmDialog()
        advanceUntilIdle()
        assertEquals("删除失败", messages().last())
        assertEquals(ContactsScreen.DETAIL, vm.state.value.screen)
        assertEquals("张三", vm.state.value.detail?.contact?.displayName)
    }

    @Test
    fun starToggleUpdatesDetailAndSummaryList() = runVm {
        loadWith(Contact(id = 1, name = "张三"))
        vm.openContact(1)
        advanceUntilIdle()

        vm.requestStarToggle()
        assertEquals(ConfirmAction.STAR_ON, vm.state.value.confirm?.action)
        vm.confirmDialog()
        advanceUntilIdle()
        assertEquals(listOf(1L to true), repo.starredCalls)
        assertTrue(vm.state.value.detail!!.contact!!.starred)
        assertTrue(vm.state.value.allContacts.single().starred)
        assertEquals(1, vm.state.value.starredCount)
        assertEquals("已添加到收藏", messages().last())

        vm.requestStarToggle()
        assertEquals(ConfirmAction.STAR_OFF, vm.state.value.confirm?.action)
        vm.cancelDialog()
        assertNull(vm.state.value.confirm)

        vm.requestStarToggle()
        vm.confirmDialog()
        advanceUntilIdle()
        assertFalse(vm.state.value.detail!!.contact!!.starred)
        assertFalse(vm.state.value.allContacts.single().starred)
        assertEquals("已取消收藏", messages().last())
        assertEquals(0, vm.state.value.starredCount)
    }

    @Test
    fun starFailureShowsErrorAndKeepsState() = runVm {
        loadWith(Contact(id = 1, name = "张三"))
        repo.failStarIds = setOf(1L)
        vm.openContact(1)
        advanceUntilIdle()

        vm.requestStarToggle()
        vm.confirmDialog()
        advanceUntilIdle()
        assertEquals("收藏失败", messages().last())
        assertFalse(vm.state.value.detail!!.contact!!.starred)
        assertFalse(vm.state.value.allContacts.single().starred)
    }

    @Test
    fun listSwipeStarRequestWorksWithoutOpeningDetail() = runVm {
        loadWith(
            Contact(id = 1, name = "张三"),
            Contact(id = 2, name = "李四", starred = true),
        )
        assertEquals(null, vm.state.value.detail)

        vm.requestStarToggle(1)
        val onDialog = vm.state.value.confirm!!
        assertEquals(ConfirmAction.STAR_ON, onDialog.action)
        assertEquals(1L, onDialog.contactId)
        assertTrue(onDialog.message.contains("张三"))
        vm.confirmDialog()
        advanceUntilIdle()
        assertEquals(listOf(1L to true), repo.starredCalls)
        assertTrue(repo.contacts.getValue(1).starred)
        assertEquals("已添加到收藏", messages().last())
        assertNull(vm.state.value.detail)

        vm.requestStarToggle(2)
        val offDialog = vm.state.value.confirm!!
        assertEquals(ConfirmAction.STAR_OFF, offDialog.action)
        assertTrue(offDialog.destructive)
        vm.cancelDialog()
        assertNull(vm.state.value.confirm)
        assertTrue(repo.contacts.getValue(2).starred)

        vm.requestStarToggle(2)
        vm.confirmDialog()
        advanceUntilIdle()
        assertFalse(repo.contacts.getValue(2).starred)
        assertEquals("已取消收藏", messages().last())

        // 不存在的 id 不弹确认
        vm.requestStarToggle(99)
        assertNull(vm.state.value.confirm)
    }

    @Test
    fun listSwipeStarFailureShowsErrorAndKeepsSummary() = runVm {
        loadWith(Contact(id = 1, name = "张三"))
        repo.failStarIds = setOf(1L)
        vm.requestStarToggle(1)
        vm.confirmDialog()
        advanceUntilIdle()
        assertFalse(vm.state.value.allContacts.single().starred)
        assertFalse(repo.contacts.getValue(1).starred)
        assertEquals("收藏失败", messages().last())
    }

    // ---------- 批量操作 ----------

    @Test
    fun batchStarPartialFailureKeepsSelectionAndReloads() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"), Contact(id = 3, name = "王五"))
        repo.failStarIds = setOf(2L)
        vm.onRowLongPress(1)
        vm.toggleSelection(2)
        vm.toggleSelection(3)

        vm.requestBatchStar(true)
        val dialog = vm.state.value.confirm!!
        assertEquals(ConfirmAction.STAR_SELECTED, dialog.action)
        assertTrue(dialog.message.contains("3 位"))

        vm.confirmDialog()
        advanceUntilIdle()
        assertFalse(vm.state.value.batchBusy)
        assertEquals(setOf(1L, 2L, 3L), vm.state.value.selection)
        assertEquals("已收藏 2 位，1 位失败（收藏失败）", messages().last())
        assertTrue(vm.state.value.allContacts.first { it.id == 1L }.starred)
        assertTrue(vm.state.value.allContacts.first { it.id == 3L }.starred)
        assertFalse(vm.state.value.allContacts.first { it.id == 2L }.starred)
    }

    @Test
    fun batchStarAllSuccessClearsSelection() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"))
        vm.onRowLongPress(1)
        vm.toggleSelection(2)
        vm.requestBatchStar(true)
        vm.confirmDialog()
        advanceUntilIdle()
        assertTrue(vm.state.value.selection.isEmpty())
        assertFalse(vm.state.value.batchBusy)
        assertEquals("已收藏 2 位联系人", messages().last())
        assertEquals(2, vm.state.value.starredCount)
    }

    @Test
    fun batchDeleteSuccessRemovesContactsAndClearsSelection() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"), Contact(id = 3, name = "王五"))
        vm.onRowLongPress(1)
        vm.toggleSelection(3)
        vm.requestBatchDelete()
        assertEquals(ConfirmAction.DELETE_SELECTED, vm.state.value.confirm?.action)
        vm.confirmDialog()
        advanceUntilIdle()
        assertTrue(vm.state.value.selection.isEmpty())
        assertEquals(listOf("李四"), vm.state.value.allContacts.map { it.displayName })
        assertEquals("已删除 2 位联系人", messages().last())
    }

    @Test
    fun batchDeletePartialFailureKeepsSelectionAndReloads() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"))
        repo.failDeleteIds = setOf(2L)
        vm.onRowLongPress(1)
        vm.toggleSelection(2)
        vm.requestBatchDelete()
        vm.confirmDialog()
        advanceUntilIdle()
        // 已删除的 1 已不在列表中被剔除；失败的 2 保持选中，方便重试
        assertEquals(setOf(2L), vm.state.value.selection)
        assertEquals("已删除 1 位，1 位失败（删除失败）", messages().last())
        assertEquals(listOf("李四"), vm.state.value.allContacts.map { it.displayName })
    }

    // ---------- vCard 导入 / 导出 ----------

    @Test
    fun importVCardCreatesContactsAndReportsCount() = runVm {
        env.permission = true
        vm.onResume()
        advanceUntilIdle()
        val text = VCard.write(Contact(id = 0, name = "张三", phones = listOf(ContactPhone("13800138000")))) +
            VCard.write(Contact(id = 0, name = "李四"))
        env.documents["content://docs/a.vcf"] = text

        vm.importVCard("content://docs/a.vcf")
        assertTrue(vm.state.value.vcardBusy)
        advanceUntilIdle()
        assertFalse(vm.state.value.vcardBusy)
        assertEquals(2, repo.createCalls)
        assertEquals(listOf("张三", "李四"), repo.contacts.values.map { it.name })
        assertEquals("已导入 2 位联系人", messages().last())
        assertEquals(2, vm.state.value.totalCount)
    }

    @Test
    fun importVCardHandlesEmptyFileAndPartialFailure() = runVm {
        env.permission = true
        vm.onResume()
        advanceUntilIdle()
        env.documents["content://empty.vcf"] = "not a vcard"
        vm.importVCard("content://empty.vcf")
        advanceUntilIdle()
        assertEquals("文件中没有可导入的联系人", messages().last())
        assertEquals(0, repo.createCalls)

        repo.failCreateNames = setOf("坏名片")
        env.documents["content://partial.vcf"] = VCard.write(Contact(id = 0, name = "好名片")) +
            VCard.write(Contact(id = 0, name = "坏名片"))
        vm.importVCard("content://partial.vcf")
        advanceUntilIdle()
        assertEquals("已导入 1 位联系人，1 位失败：写入失败", messages().last())
        assertEquals(listOf("好名片"), repo.contacts.values.map { it.name })
        assertEquals(1, vm.state.value.totalCount)
    }

    @Test
    fun importVCardReportsReadAndSecurityErrors() = runVm {
        env.permission = true
        vm.onResume()
        advanceUntilIdle()

        vm.importVCard("content://missing.vcf")
        advanceUntilIdle()
        assertEquals("导入失败：无法读取所选文件", messages().last())
        assertFalse(vm.state.value.vcardBusy)

        env.documents["content://x.vcf"] = VCard.write(Contact(id = 0, name = "张三"))
        repo.createError = SecurityException("denied")
        vm.importVCard("content://x.vcf")
        advanceUntilIdle()
        assertEquals("导入失败：没有修改联系人的权限，请在系统设置中允许后重试", messages().last())
        assertTrue(repo.contacts.isEmpty())
        assertFalse(vm.state.value.vcardBusy)
    }

    @Test
    fun importVCardSkipsDuplicatesWhenOptionEnabled() = runVm {
        loadWith(
            Contact(
                id = 1,
                name = "张三",
                phones = listOf(ContactPhone("13800138000")),
                emails = listOf(ContactEmail("a@example.com")),
            ),
        )
        vm.setSkipDuplicateOnImport(true)
        env.documents["content://dedup.vcf"] =
            VCard.write(Contact(id = 0, name = "张三", phones = listOf(ContactPhone("+86 138-0013-8000")))) +
            VCard.write(Contact(id = 0, name = "李四", phones = listOf(ContactPhone("13900139000")))) +
            VCard.write(Contact(id = 0, name = "李四", phones = listOf(ContactPhone("139-0013-9000"))))
        vm.importVCard("content://dedup.vcf")
        advanceUntilIdle()
        assertEquals(1, repo.createCalls)
        assertEquals("已导入 1 位联系人，跳过 2 位重复联系人", messages().last())
        assertEquals(listOf("张三", "李四"), repo.contacts.values.map { it.name })
        assertEquals(2, vm.state.value.totalCount)

        env.documents["content://dup-only.vcf"] = VCard.write(
            Contact(id = 0, name = "张三", emails = listOf(ContactEmail("A@EXAMPLE.COM"))),
        )
        vm.importVCard("content://dup-only.vcf")
        advanceUntilIdle()
        assertEquals(1, repo.createCalls)
        assertEquals("未导入新联系人，已跳过 1 位重复联系人", messages().last())
        assertEquals(2, vm.state.value.totalCount)

        vm.setSkipDuplicateOnImport(false)
        vm.importVCard("content://dup-only.vcf")
        advanceUntilIdle()
        assertEquals(2, repo.createCalls)
        assertEquals("已导入 1 位联系人", messages().last())
        assertEquals(3, vm.state.value.totalCount)
    }

    @Test
    fun exportAllEmitsSaveRequestAndWritesVCard() = runVm {
        loadWith(
            Contact(id = 1, name = "张三", phones = listOf(ContactPhone("13800138000"))),
            Contact(id = 2, name = "李四"),
        )
        vm.exportAll()
        advanceUntilIdle()
        val request = events.filterIsInstance<ContactsEvent.RequestSaveVCard>().single()
        assertTrue(Regex("contacts-\\d{8}\\.vcf").matches(request.suggestedName))
        assertFalse(vm.state.value.vcardBusy)

        vm.saveVCardTo("content://docs/out.vcf")
        advanceUntilIdle()
        val written = env.documents.getValue("content://docs/out.vcf")
        val parsed = VCard.parse(written)
        assertEquals(listOf("张三", "李四"), parsed.map { it.name })
        assertEquals(listOf("13800138000"), parsed.first().phones.map { it.number })
        assertEquals("已导出 2 位联系人", messages().last())
    }

    @Test
    fun exportAllWithoutContactsNotifiesAndCancelExportDropsPending() = runVm {
        env.permission = true
        vm.onResume()
        advanceUntilIdle()
        vm.exportAll()
        advanceUntilIdle()
        assertEquals("暂无可导出的联系人", messages().last())
        assertTrue(events.filterIsInstance<ContactsEvent.RequestSaveVCard>().isEmpty())

        repo.put(Contact(id = 1, name = "张三"))
        vm.onResume()
        advanceUntilIdle()
        vm.exportAll()
        advanceUntilIdle()
        assertEquals(1, events.filterIsInstance<ContactsEvent.RequestSaveVCard>().size)

        vm.cancelExport()
        vm.saveVCardTo("content://docs/none.vcf")
        advanceUntilIdle()
        assertFalse(env.documents.containsKey("content://docs/none.vcf"))
    }

    @Test
    fun exportWriteFailureReportsError() = runVm {
        loadWith(Contact(id = 1, name = "张三"))
        vm.exportAll()
        advanceUntilIdle()
        env.writeResult = false
        vm.saveVCardTo("content://docs/out.vcf")
        advanceUntilIdle()
        assertEquals("导出失败，请稍后重试", messages().last())
        assertTrue(env.documents.isEmpty())
    }

    // ---------- 增量渲染 ----------

    @Test
    fun incrementalWindowLoadsMoreUntilAllRendered() = runVm {
        val many = (1..200).map { Contact(id = it.toLong(), name = "A%03d".format(it)) }
        loadWith(*many.toTypedArray())
        val initial = vm.state.value
        assertEquals(200, initial.visibleCount)
        assertEquals(ContactsUiState.PAGE_SIZE, initial.renderLimit)
        assertEquals(80, initial.displaySections.sumOf { it.contacts.size })
        assertTrue(initial.hasMore)

        vm.loadMore()
        assertEquals(160, vm.state.value.renderLimit)
        assertEquals(160, vm.state.value.displaySections.sumOf { it.contacts.size })
        assertTrue(vm.state.value.hasMore)

        vm.loadMore()
        assertEquals(200, vm.state.value.displaySections.sumOf { it.contacts.size })
        assertFalse(vm.state.value.hasMore)

        // 已无更多时再调用不再扩大窗口
        vm.loadMore()
        assertEquals(240, vm.state.value.renderLimit)
    }

    @Test
    fun expandToSectionGrowsWindowToReachTarget() = runVm {
        val names = (1..85).map { "A%03d".format(it) } + listOf("Zeta", "Zoe")
        val contacts = names.mapIndexed { index, name -> Contact(id = index + 1L, name = name) }
        loadWith(*contacts.toTypedArray())
        assertEquals(listOf("A"), vm.state.value.displaySections.map { it.key })
        assertTrue(vm.state.value.hasMore)

        // 不存在的分组不改变窗口
        vm.expandToSection("Q")
        assertEquals(ContactsUiState.PAGE_SIZE, vm.state.value.renderLimit)

        // 已渲染的分组不改变窗口
        vm.expandToSection("A")
        assertEquals(ContactsUiState.PAGE_SIZE, vm.state.value.renderLimit)

        // 目标分组 Z 在窗口之外：窗口扩大到覆盖 Z 组末尾
        vm.expandToSection("Z")
        val state = vm.state.value
        assertEquals(87, state.renderLimit)
        assertEquals(listOf("A", "Z"), state.displaySections.map { it.key })
        assertEquals(listOf("Zeta", "Zoe"), state.displaySections.last().contacts.map { it.displayName })
        assertFalse(state.hasMore)
    }

    @Test
    fun filterChangeResetsRenderLimit() = runVm {
        val many = (1..200).map { Contact(id = it.toLong(), name = "A%03d".format(it)) }
        loadWith(*many.toTypedArray())
        vm.loadMore()
        vm.loadMore()
        assertEquals(240, vm.state.value.renderLimit)

        vm.onQueryChange("A1")
        assertEquals(ContactsUiState.PAGE_SIZE, vm.state.value.renderLimit)
        assertTrue(vm.state.value.visibleCount > 0)
        assertTrue(vm.state.value.displaySections.sumOf { it.contacts.size } <= ContactsUiState.PAGE_SIZE)

        vm.loadMore()
        assertEquals(ContactsUiState.PAGE_SIZE * 2, vm.state.value.renderLimit)
        vm.clearFilters()
        assertEquals(ContactsUiState.PAGE_SIZE, vm.state.value.renderLimit)
        assertEquals(80, vm.state.value.displaySections.sumOf { it.contacts.size })
    }

    // ---------- 头像 ----------

    @Test
    fun updatePhotoWritesJpegAndRefreshesDetailAndList() = runVm {
        loadWith(Contact(id = 1, name = "张三"))
        vm.openContact(1)
        advanceUntilIdle()
        env.avatarImages["content://picker/1"] = byteArrayOf(1, 2, 3)

        vm.updatePhoto("content://picker/1")
        assertTrue(vm.state.value.photoBusy)
        advanceUntilIdle()

        assertFalse(vm.state.value.photoBusy)
        assertEquals(1L, vm.state.value.photoVersions[1L])
        assertEquals("content://avatar/1?t=3", vm.state.value.detail?.contact?.photoUri)
        assertEquals("content://avatar/1?t=3", vm.state.value.allContacts.single().photoUri)
        assertEquals("已更换头像", messages().last())
    }

    @Test
    fun updatePhotoRejectsUnreadableImage() = runVm {
        loadWith(Contact(id = 1, name = "张三"))
        vm.openContact(1)
        advanceUntilIdle()

        vm.updatePhoto("content://picker/missing")
        advanceUntilIdle()
        assertFalse(vm.state.value.photoBusy)
        assertEquals("无法读取所选图片", messages().last())
        assertNull(vm.state.value.detail?.contact?.photoUri)
        assertTrue(vm.state.value.photoVersions.isEmpty())
    }

    @Test
    fun removePhotoClearsPhotoAndBumpsVersion() = runVm {
        loadWith(Contact(id = 1, name = "张三", photoUri = "content://avatar/1"))
        vm.openContact(1)
        advanceUntilIdle()

        vm.removePhoto()
        advanceUntilIdle()
        assertFalse(vm.state.value.photoBusy)
        assertNull(vm.state.value.detail?.contact?.photoUri)
        assertNull(vm.state.value.allContacts.single().photoUri)
        assertEquals(1L, vm.state.value.photoVersions[1L])
        assertEquals("已移除头像", messages().last())
    }

    @Test
    fun photoWriteFailureKeepsStateAndReportsError() = runVm {
        loadWith(Contact(id = 1, name = "张三", photoUri = "content://avatar/1"))
        vm.openContact(1)
        advanceUntilIdle()
        env.avatarImages["content://picker/1"] = byteArrayOf(9, 9)
        repo.failPhoto = true

        vm.updatePhoto("content://picker/1")
        advanceUntilIdle()
        assertEquals("保存头像失败", messages().last())
        assertFalse(vm.state.value.photoBusy)
        assertEquals("content://avatar/1", vm.state.value.detail?.contact?.photoUri)
        assertTrue(vm.state.value.photoVersions.isEmpty())

        vm.removePhoto()
        advanceUntilIdle()
        assertEquals("移除头像失败", messages().last())
        assertFalse(vm.state.value.photoBusy)
        assertEquals("content://avatar/1", vm.state.value.detail?.contact?.photoUri)
        assertTrue(vm.state.value.photoVersions.isEmpty())
    }

    // ---------- 通话记录与拨号盘 ----------

    private fun callEntry(
        id: Long,
        number: String,
        direction: CallDirection,
        name: String? = null,
        timestamp: Long = 1_000L,
    ) = CallLogEntry(
        id = id,
        number = number,
        cachedName = name,
        direction = direction,
        timestampMillis = timestamp,
        durationSeconds = 12,
    )

    @Test
    fun callLogPermissionFlowLoadsCallsWithOperatorAndFilters() {
        val source = FakeCallLogSource().apply {
            calls = listOf(
                callEntry(1, "13800138000", CallDirection.INCOMING, name = "张三"),
                callEntry(2, "10086", CallDirection.MISSED, timestamp = 2_000L),
            )
            operator = "中国移动"
        }
        vm = ContactsViewModel(repo, env, dispatcher, source)
        runVm {
            env.permission = true
            vm.onResume()
            advanceUntilIdle()
            assertEquals(CallPermissionState.NEED_REQUEST, vm.state.value.callPermission)
            assertTrue(vm.state.value.callLog.isEmpty())

            vm.requestCallLogPermission()
            assertEquals(ContactsEvent.RequestCallLogPermission, events.last())

            // 拒绝授权：标记为已请求，转为 DENIED
            vm.onCallPermissionResult()
            advanceUntilIdle()
            assertEquals(CallPermissionState.DENIED, vm.state.value.callPermission)
            assertTrue(source.requested)
            assertTrue(vm.state.value.callLog.isEmpty())

            // 在系统设置授权后返回：GRANTED 并加载通话记录
            source.permission = true
            vm.onCallPermissionResult()
            advanceUntilIdle()
            val st = vm.state.value
            assertEquals(CallPermissionState.GRANTED, st.callPermission)
            assertTrue(st.callLogLoaded)
            assertFalse(st.callLoading)
            assertEquals(listOf(1L, 2L), st.callLog.map { it.id })
            assertEquals("中国移动", st.operatorName)
            assertEquals(2, st.callEntries.size)
            assertEquals(1, st.missedCallCount)

            vm.onCallFilterChange(CallFilter.MISSED)
            assertEquals(listOf(2L), vm.state.value.callEntries.map { it.id })
            vm.onCallFilterChange(CallFilter.ALL)
            vm.onCallQueryChange("张")
            assertEquals(listOf(1L), vm.state.value.callEntries.map { it.id })
            vm.onCallQueryChange("10086")
            assertEquals(listOf(2L), vm.state.value.callEntries.map { it.id })
            vm.onCallQueryChange("")
            assertEquals(2, vm.state.value.callEntries.size)
        }
    }

    @Test
    fun callLogLoadFailureShowsErrorAndRetryRecovers() {
        val source = FakeCallLogSource().apply {
            permission = true
            error = IllegalStateException("boom")
        }
        vm = ContactsViewModel(repo, env, dispatcher, source)
        runVm {
            vm.onResume()
            advanceUntilIdle()
            assertEquals("读取通话记录失败，请稍后重试", vm.state.value.callError)
            assertTrue(vm.state.value.callLogLoaded)
            assertFalse(vm.state.value.callLoading)

            source.error = null
            source.calls = listOf(callEntry(5, "13900139000", CallDirection.OUTGOING, timestamp = 3_000L))
            vm.retryCallLog()
            advanceUntilIdle()
            assertNull(vm.state.value.callError)
            assertEquals(listOf(5L), vm.state.value.callLog.map { it.id })
            assertFalse(vm.state.value.callLoading)
        }
    }

    @Test
    fun dialPadEditsInputAndFinishDialCloses() = runVm {
        vm.openDialPad()
        assertTrue(vm.state.value.dialPadOpen)
        vm.dialPadAppend("138")
        vm.dialPadAppend("00138000")
        vm.dialPadBackspace()
        assertEquals("1380013800", vm.state.value.dialPadInput)
        repeat(20) { vm.dialPadAppend("9") }
        assertEquals(24, vm.state.value.dialPadInput.length)

        vm.finishDial()
        assertFalse(vm.state.value.dialPadOpen)
        assertEquals("", vm.state.value.dialPadInput)

        vm.openDialPad()
        vm.dialPadAppend("*21#")
        vm.dialPadClear()
        assertEquals("", vm.state.value.dialPadInput)
        vm.closeDialPad()
        assertFalse(vm.state.value.dialPadOpen)
    }

    @Test
    fun dialPadSuggestionsMatchPhoneAndPinyinT9() = runVm {
        loadWith(
            Contact(id = 1, name = "张三", phones = listOf(ContactPhone("13800138000"))),
            Contact(id = 2, name = "李四", phones = listOf(ContactPhone("13900139000"))),
            Contact(id = 3, name = "Alice", phones = listOf(ContactPhone("13600136000"))),
        )
        vm.openDialPad()
        assertTrue(vm.state.value.dialPadMatches.isEmpty())

        vm.dialPadAppend("138")
        assertEquals(listOf("张三"), vm.state.value.dialPadMatches.map { it.displayName })

        vm.dialPadClear()
        vm.dialPadAppend("57")
        assertEquals(listOf("李四"), vm.state.value.dialPadMatches.map { it.displayName })

        vm.dialPadClear()
        vm.dialPadAppend("254")
        assertEquals(listOf("Alice"), vm.state.value.dialPadMatches.map { it.displayName })

        vm.finishDial()
        assertTrue(vm.state.value.dialPadMatches.isEmpty())
        assertEquals("", vm.state.value.dialPadInput)
    }

    @Test
    fun switchTabClearsTransientState() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"))
        vm.openGroups()
        vm.openGroup("VIP 联系人", listOf(1L), isVip = true)
        vm.openDialPad()
        assertEquals(SubPage.GROUP_MEMBERS, vm.state.value.subPage)

        vm.selectTab(MainTab.CALLS)
        val st = vm.state.value
        assertEquals(MainTab.CALLS, st.tab)
        assertEquals(SubPage.NONE, st.subPage)
        assertFalse(st.dialPadOpen)
        assertNull(st.groupTitle)
        assertTrue(st.selection.isEmpty())
        assertFalse(st.selecting)
    }

    @Test
    fun detailMarksRecentNumberFromCallLog() {
        val source = FakeCallLogSource().apply {
            permission = true
            calls = listOf(callEntry(9, "139-0013-9000", CallDirection.INCOMING))
        }
        vm = ContactsViewModel(repo, env, dispatcher, source)
        runVm {
            loadWith(
                Contact(
                    id = 1,
                    name = "张三",
                    phones = listOf(ContactPhone("13800138000"), ContactPhone("13900139000")),
                ),
            )
            vm.openContact(1)
            advanceUntilIdle()
            assertEquals("139-0013-9000", vm.state.value.detail?.recentNumber)
        }
    }

    @Test
    fun contactIdForNumberMatchesAfterCanonicalization() = runVm {
        loadWith(
            Contact(id = 1, name = "张三", phones = listOf(ContactPhone("+86 138-0013-8000"))),
            Contact(id = 2, name = "李四", phones = listOf(ContactPhone("13900139000"))),
        )
        assertEquals(1L, vm.state.value.contactIdForNumber("13800138000"))
        assertEquals(2L, vm.state.value.contactIdForNumber("139 0013 9000"))
        assertNull(vm.state.value.contactIdForNumber("10086"))
        assertNull(vm.state.value.contactIdForNumber(""))
    }

    // ---------- 我的名片 / 群组 / 设置 ----------

    @Test
    fun myCardLoadsOwnerProfileAndLocalEditsPersist() {
        repo.ownerCard = MyCard(name = "机主", phone = "10086", company = "系统", email = "owner@example.com")
        runVm {
            loadWith(Contact(id = 1, name = "张三"))
            assertEquals("机主", vm.state.value.myCard.name)
            assertEquals("10086", vm.state.value.myCard.phone)

            vm.saveMyCard(MyCard(name = " 小明 ", phone = " 13800138000 ", company = " 泽 ", email = " a@b.c ", photoUri = "content://p"))
            assertEquals("小明", vm.state.value.myCard.name)
            assertEquals("13800138000", vm.state.value.myCard.phone)
            assertEquals("已保存我的名片", messages().last())

            // 新实例从本机偏好恢复：已保存字段优先，未填写字段可由机主资料补全
            val restored = ContactsViewModel(repo, env, dispatcher)
            restored.onResume()
            advanceUntilIdle()
            val card = restored.state.value.myCard
            assertEquals("小明", card.name)
            assertEquals("13800138000", card.phone)
            assertEquals("泽", card.company)
            assertEquals("a@b.c", card.email)
            assertNull(card.photoUri)
        }

        // 本地已有内容时不被机主资料覆盖
        val freshRepo = FakeContactsRepository().apply {
            ownerCard = MyCard(name = "机主", phone = "10086", company = "系统")
        }
        val another = ContactsViewModel(freshRepo, env, dispatcher)
        val s = another.state.value
        assertEquals("小明", s.myCard.name)
        assertEquals("13800138000", s.myCard.phone)
    }

    @Test
    fun groupsNavigationAndVipMembership() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"), Contact(id = 3, name = "王五"))
        vm.openMyCard()
        assertEquals(SubPage.MY_CARD, vm.state.value.subPage)
        vm.closeSubPage()
        assertEquals(SubPage.NONE, vm.state.value.subPage)

        vm.openGroups()
        assertEquals(SubPage.GROUPS, vm.state.value.subPage)
        vm.addVip(1)
        vm.openGroup("VIP 联系人", vm.state.value.vipContacts.map { it.id }, isVip = true)
        assertEquals(SubPage.GROUP_MEMBERS, vm.state.value.subPage)
        assertTrue(vm.state.value.groupIsVip)
        assertEquals(listOf("张三"), vm.state.value.groupContacts.map { it.displayName })

        vm.addVip(3)
        vm.addVip(3)
        assertEquals(setOf(1L, 3L), vm.state.value.vipIds)
        assertEquals(listOf(1L, 3L), vm.state.value.groupMemberIds)
        assertEquals(listOf("张三", "王五"), vm.state.value.vipContacts.map { it.displayName })

        vm.removeVip(1)
        assertEquals(setOf(3L), vm.state.value.vipIds)
        assertEquals(listOf(3L), vm.state.value.groupMemberIds)

        vm.closeSubPage()
        assertEquals(SubPage.NONE, vm.state.value.subPage)
        assertTrue(vm.state.value.groupContacts.isEmpty())
        assertNull(vm.state.value.groupTitle)
        assertEquals(setOf(3L), vm.state.value.vipIds)
    }

    @Test
    fun displaySettingsFilterContactsAndPersist() = runVm {
        repo.summaryOverrides[1L] = ContactSummary(id = 1, displayName = "张三", phones = listOf("13800138000"), accountLabel = "本机")
        repo.summaryOverrides[2L] = ContactSummary(id = 2, displayName = "李四", phones = emptyList(), accountLabel = "company@example.com")
        repo.summaryOverrides[3L] = ContactSummary(id = 3, displayName = "王五", phones = listOf("13700137000"), accountLabel = "company@example.com")
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"), Contact(id = 3, name = "王五"))
        assertEquals(3, vm.state.value.visibleCount)
        assertEquals(listOf("company@example.com", "本机"), vm.state.value.accountOptions)

        vm.setShowAvatars(false)
        assertFalse(vm.state.value.showAvatars)

        vm.setOnlyWithPhone(true)
        assertEquals(2, vm.state.value.visibleCount)

        vm.setOnlyWithPhone(false)
        vm.setAccountVisible("company@example.com", false)
        assertEquals(setOf("company@example.com"), vm.state.value.hiddenAccounts)
        assertEquals(1, vm.state.value.visibleCount)
        assertEquals(listOf("张三"), vm.state.value.sections.flatMap { it.contacts }.map { it.displayName })

        vm.setAccountVisible("company@example.com", true)
        assertEquals(3, vm.state.value.visibleCount)

        vm.setDefaultSaveLocation("SIM 卡")
        assertEquals("SIM 卡", vm.state.value.defaultSaveLocation)

        vm.setSkipDuplicateOnImport(true)
        assertTrue(vm.state.value.skipDuplicateOnImport)

        val restored = ContactsViewModel(repo, env, dispatcher).state.value
        assertFalse(restored.showAvatars)
        assertFalse(restored.onlyWithPhone)
        assertEquals("SIM 卡", restored.defaultSaveLocation)
        assertTrue(restored.skipDuplicateOnImport)
        assertTrue(restored.hiddenAccounts.isEmpty())
    }

    @Test
    fun pinStarredContactsPinsStarredAndPersists() = runVm {
        loadWith(
            Contact(id = 1, name = "张三", starred = true),
            Contact(id = 2, name = "Alice", starred = false),
            Contact(id = 3, name = "李四", starred = true),
        )
        assertEquals(listOf("A", "L", "Z"), vm.state.value.sections.map { it.key })
        assertFalse(vm.state.value.pinStarredContacts)

        vm.setPinStarredContacts(true)
        assertTrue(vm.state.value.pinStarredContacts)
        val sections = vm.state.value.sections
        assertEquals(listOf("收藏", "A"), sections.map { it.key })
        assertEquals(listOf("李四", "张三"), sections.first().contacts.map { it.displayName })
        assertEquals(listOf("Alice"), sections.last().contacts.map { it.displayName })
        assertEquals(3, vm.state.value.visibleCount)

        // 收藏状态变化后置顶分组同步重建
        vm.requestStarToggle(2)
        vm.confirmDialog()
        advanceUntilIdle()
        assertEquals(listOf("收藏"), vm.state.value.sections.map { it.key })
        assertEquals(
            setOf("Alice", "李四", "张三"),
            vm.state.value.sections.single().contacts.map { it.displayName }.toSet(),
        )

        // 搜索时仍按置顶分组展示
        vm.onQueryChange("Alice")
        assertEquals(listOf("收藏"), vm.state.value.sections.map { it.key })
        assertEquals(1, vm.state.value.visibleCount)
        vm.onQueryChange("")
        assertEquals(3, vm.state.value.visibleCount)

        val restored = ContactsViewModel(repo, env, dispatcher).state.value
        assertTrue(restored.pinStarredContacts)
    }

    // ---------- 合并重复 / SIM / 紧急与医疗 ----------

    @Test
    fun mergeDuplicatesRequestsConfirmAndMergesViaRepository() = runVm {
        loadWith(
            Contact(id = 1, name = "张三", phones = listOf(ContactPhone("13800138000"))),
            Contact(id = 2, name = "张三", phones = listOf(ContactPhone("138-0013-8000"))),
            Contact(id = 3, name = "李四", phones = listOf(ContactPhone("13900139000"))),
        )
        val groups = vm.state.value.duplicateGroups
        assertEquals(1, groups.size)
        assertEquals(listOf(1L, 2L), groups.single().contacts.map { it.id })

        // 少于两位不弹确认
        vm.requestMerge("张三", listOf(1L))
        assertNull(vm.state.value.confirm)

        vm.requestMerge(groups.single().displayName, groups.single().contacts.map { it.id })
        val dialog = vm.state.value.confirm!!
        assertEquals(ConfirmAction.MERGE_DUPLICATES, dialog.action)
        assertTrue(dialog.message.contains("张三"))

        vm.cancelDialog()
        assertNull(vm.state.value.confirm)
        assertTrue(repo.mergedGroups.isEmpty())

        vm.requestMerge(groups.single().displayName, listOf(1L, 2L))
        vm.confirmDialog()
        advanceUntilIdle()
        assertNull(vm.state.value.confirm)
        assertFalse(vm.state.value.mergeBusy)
        assertEquals(listOf(listOf(1L, 2L)), repo.mergedGroups)
        assertEquals("已合并 2 位联系人", messages().last())
    }

    @Test
    fun mergeAllDuplicatesRequestsConfirmAndMergesGroups() = runVm {
        loadWith(
            Contact(id = 1, name = "张三", phones = listOf(ContactPhone("13800138000")), company = "腾讯"),
            Contact(id = 2, name = "张三", phones = listOf(ContactPhone("138-0013-8000")), company = "腾讯"),
            Contact(id = 3, name = "李四", phones = listOf(ContactPhone("13900139000")), company = "阿里"),
            Contact(id = 4, name = "李四", phones = listOf(ContactPhone("139-0013-9000")), company = "阿里"),
        )
        val groups = vm.state.value.duplicateGroups
        assertEquals(2, groups.size)

        vm.requestMergeAll()
        val dialog = vm.state.value.confirm!!
        assertEquals(ConfirmAction.MERGE_DUPLICATES, dialog.action)
        assertEquals("一键合并全部重复联系人？", dialog.title)
        assertTrue(dialog.message.contains("2 组"))
        assertTrue(dialog.message.contains("4 位"))

        vm.cancelDialog()
        assertNull(vm.state.value.confirm)
        assertTrue(repo.mergedGroups.isEmpty())

        vm.requestMergeAll()
        vm.confirmDialog()
        advanceUntilIdle()
        assertNull(vm.state.value.confirm)
        assertFalse(vm.state.value.mergeBusy)
        assertEquals(listOf(listOf(1L, 2L), listOf(3L, 4L)), repo.mergedGroups)
        assertEquals("已合并 2 组重复联系人", messages().last())
    }

    @Test
    fun mergeAllWithoutDuplicatesEmitsMessage() = runVm {
        loadWith(
            Contact(id = 1, name = "张三", phones = listOf(ContactPhone("13800138000"))),
            Contact(id = 2, name = "李四", phones = listOf(ContactPhone("13900139000"))),
        )
        assertTrue(vm.state.value.duplicateGroups.isEmpty())
        vm.requestMergeAll()
        assertNull(vm.state.value.confirm)
        assertTrue(repo.mergedGroups.isEmpty())
        assertEquals("没有发现重复联系人", messages().last())
    }

    @Test
    fun simSubPageLoadsSimContactsFromRepository() = runVm {
        repo.simContacts = listOf(ContactSummary(id = 100, displayName = "SIM 联系人", phones = listOf("13600136000")))
        loadWith(Contact(id = 1, name = "张三"))
        vm.openSubPage(SubPage.MANAGE_SIM)
        assertTrue(vm.state.value.simLoading)
        advanceUntilIdle()
        val st = vm.state.value
        assertFalse(st.simLoading)
        assertTrue(st.simLoaded)
        assertEquals(listOf("SIM 联系人"), st.simContacts.map { it.displayName })
        assertEquals(1, repo.simCalls)

        vm.refreshSimContacts()
        advanceUntilIdle()
        assertEquals(2, repo.simCalls)
        assertEquals(1, vm.state.value.simContacts.size)
    }

    @Test
    fun emergencyAndMedicalInfoSavedPerContactAndReloaded() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"))
        vm.openContact(1)
        advanceUntilIdle()
        assertTrue(vm.state.value.detail!!.emergency.isEmpty)
        assertTrue(vm.state.value.detail!!.medical.isEmpty)

        vm.saveEmergency(1, EmergencyInfo(" 王女士 ", " 母亲 ", " 13800000000 "))
        vm.saveMedical(1, MedicalInfo(bloodType = "A 型", allergies = " 青霉素 ", conditions = "高血压", medications = "降压药", note = " 备注 "))
        assertEquals("已保存紧急联系人", messages()[messages().size - 2])
        assertEquals("已保存医疗信息", messages().last())
        assertEquals("王女士", vm.state.value.detail!!.emergency.name)
        assertEquals("母亲", vm.state.value.detail!!.emergency.relation)
        assertEquals("13800000000", vm.state.value.detail!!.emergency.phone)
        assertEquals("A 型", vm.state.value.detail!!.medical.bloodType)
        assertEquals("青霉素", vm.state.value.detail!!.medical.allergies)

        vm.closeDetail()
        vm.openContact(2)
        advanceUntilIdle()
        assertTrue(vm.state.value.detail!!.emergency.isEmpty)
        assertTrue(vm.state.value.detail!!.medical.isEmpty)

        vm.closeDetail()
        vm.openContact(1)
        advanceUntilIdle()
        assertEquals("王女士", vm.state.value.detail!!.emergency.name)
        assertEquals("13800000000", vm.state.value.detail!!.emergency.phone)
        assertEquals("青霉素", vm.state.value.detail!!.medical.allergies)
        assertEquals("备注", vm.state.value.detail!!.medical.note)
    }

    // ---------- 外部应用跳转 ----------

    @Test
    fun externalLinkResolvesLookupThenFallbackId() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 3, name = "李四"))
        repo.lookupMap["0r1-ABC"] = 3L
        vm.handleExternalLink("content://com.android.contacts/contacts/lookup/0r1-ABC/1")
        advanceUntilIdle()
        assertEquals(ContactsScreen.DETAIL, vm.state.value.screen)
        assertEquals(3L, vm.state.value.detail?.contactId)
        assertEquals("李四", vm.state.value.detail?.contact?.displayName)

        vm.closeDetail()
        repo.lookupMap.clear()
        vm.handleExternalLink("content://com.android.contacts/contacts/lookup/0r1-NOPE/1")
        advanceUntilIdle()
        assertEquals(ContactsScreen.DETAIL, vm.state.value.screen)
        assertEquals(1L, vm.state.value.detail?.contactId)

        vm.closeDetail()
        vm.handleExternalLink("zenkitcontact://contact/lookup/0r1-NOPE")
        advanceUntilIdle()
        assertEquals(ContactsScreen.LIST, vm.state.value.screen)
        assertEquals("未找到对应的联系人", messages().last())
    }

    @Test
    fun externalLinkByIdOpensDetailAndMissingFallsBackHome() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"))
        vm.handleExternalLink("zenkitcontact://contact/2")
        advanceUntilIdle()
        assertEquals(ContactsScreen.DETAIL, vm.state.value.screen)
        assertEquals(2L, vm.state.value.detail?.contactId)

        vm.handleExternalLink("zenkitcontact://contact?id=99")
        advanceUntilIdle()
        assertEquals(ContactsScreen.LIST, vm.state.value.screen)
        assertEquals(MainTab.CONTACTS, vm.state.value.tab)
        assertEquals("未找到对应的联系人", messages().last())

        // 无法解析或为空：不崩溃也不提示
        val eventCount = events.size
        vm.handleExternalLink("https://example.com/contacts/1")
        vm.handleExternalLink("")
        vm.handleExternalLink(null)
        advanceUntilIdle()
        assertEquals(ContactsScreen.LIST, vm.state.value.screen)
        assertEquals(eventCount, events.size)
    }

    @Test
    fun externalLinkBeforePermissionOpensAfterGrant() = runVm {
        repo.put(Contact(id = 1, name = "张三"))
        vm.handleExternalLink("zenkitcontact://contact/1")
        assertEquals(ContactsScreen.LIST, vm.state.value.screen)

        env.permission = true
        vm.onResume()
        advanceUntilIdle()
        assertEquals(ContactsScreen.DETAIL, vm.state.value.screen)
        assertEquals(1L, vm.state.value.detail?.contactId)
        assertEquals("张三", vm.state.value.detail?.contact?.displayName)
    }

    @Test
    fun externalLinkIsConsumedOnlyOnceWhenResumeRacesWithIntent() = runVm {
        loadWith(Contact(id = 1, name = "张三"))
        repo.lookupMap["0r1-ABC"] = 1L
        repo.lookupCalls = 0
        vm.handleExternalLink("content://com.android.contacts/contacts/lookup/0r1-ABC/1")
        // 未等协程跑完就触发 onResume，模拟 onNewIntent 与 onResume 同时到达
        vm.onResume()
        advanceUntilIdle()
        assertEquals(ContactsScreen.DETAIL, vm.state.value.screen)
        assertEquals(1L, vm.state.value.detail?.contactId)
        assertEquals(1, repo.lookupCalls)
    }

    // ---------- 健壮性回归 ----------

    @Test
    fun vipIdsPersistAcrossRestartAndParseLegacySeparator() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"))
        vm.addVip(1)
        vm.addVip(2)
        vm.removeVip(2)
        assertEquals("1", env.strings["vip_contact_ids"])

        // 模拟进程重建：新实例从本机偏好恢复 VIP
        val restored = ContactsViewModel(repo, env, dispatcher)
        assertEquals(setOf(1L), restored.state.value.vipIds)

        // 兼容旧版以 \u001F 分隔写入的数据
        env.strings["vip_contact_ids"] = "1\u001F2"
        val legacy = ContactsViewModel(repo, env, dispatcher)
        assertEquals(setOf(1L, 2L), legacy.state.value.vipIds)

        // 脏数据不导致崩溃
        env.strings["vip_contact_ids"] = "1, ,abc,\u001F3"
        assertEquals(setOf(1L, 3L), ContactsViewModel(repo, env, dispatcher).state.value.vipIds)
    }

    @Test
    fun editSaveKeepsEmergencyAndMedicalInfo() = runVm {
        loadWith(Contact(id = 1, name = "张三", phones = listOf(ContactPhone("13800138000"))))
        vm.openContact(1)
        advanceUntilIdle()
        vm.saveEmergency(1, EmergencyInfo("王女士", "母亲", "13800000000"))
        vm.saveMedical(1, MedicalInfo(bloodType = "A 型", allergies = "青霉素"))

        vm.editContact()
        vm.updateCompany("极光科技")
        vm.requestSave()
        vm.confirmDialog()
        advanceUntilIdle()

        assertEquals(ContactsScreen.DETAIL, vm.state.value.screen)
        val detail = vm.state.value.detail!!
        assertFalse(detail.loading)
        assertEquals("极光科技", detail.contact?.company)
        assertEquals("王女士", detail.emergency.name)
        assertEquals("母亲", detail.emergency.relation)
        assertEquals("A 型", detail.medical.bloodType)
        assertEquals("青霉素", detail.medical.allergies)
    }

    @Test
    fun mergeFailureResetsBusyAndReportsMessage() = runVm {
        loadWith(
            Contact(id = 1, name = "张三", phones = listOf(ContactPhone("13800138000"))),
            Contact(id = 2, name = "张三", phones = listOf(ContactPhone("13800138000"))),
        )
        repo.mergeError = IllegalStateException("boom")
        vm.requestMerge("张三", listOf(1L, 2L))
        vm.confirmDialog()
        advanceUntilIdle()
        assertFalse(vm.state.value.mergeBusy)
        assertEquals("合并失败，请稍后重试", messages().last())
        assertEquals(2, vm.state.value.visibleCount)

        // 失败后可再次发起合并；可读的写入异常直接透出原因
        repo.mergeError = ContactWriteException("系统不支持合并")
        vm.requestMerge("张三", listOf(1L, 2L))
        assertNotNull(vm.state.value.confirm)
        vm.confirmDialog()
        advanceUntilIdle()
        assertFalse(vm.state.value.mergeBusy)
        assertEquals("系统不支持合并", messages().last())
    }

    @Test
    fun switchTabClearsInvisibleQueryAndCallFilters() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"))
        vm.onQueryChange("张")
        assertEquals(1, vm.state.value.visibleCount)
        vm.selectTab(MainTab.CALLS)
        assertEquals("", vm.state.value.query)
        assertFalse(vm.state.value.starredOnly)
        assertEquals(2, vm.state.value.visibleCount)
        assertEquals(2, vm.state.value.sections.sumOf { it.contacts.size })

        vm.onCallQueryChange("10086")
        vm.onCallFilterChange(CallFilter.MISSED)
        vm.selectTab(MainTab.CONTACTS)
        assertEquals("", vm.state.value.callQuery)
        assertEquals(CallFilter.ALL, vm.state.value.callFilter)
    }

    @Test
    fun simLoadFailureShowsEmptyLoadedState() = runVm {
        loadWith(Contact(id = 1, name = "张三"))
        repo.simError = IllegalStateException("无 SIM 卡")
        vm.openSubPage(SubPage.MANAGE_SIM)
        assertTrue(vm.state.value.simLoading)
        advanceUntilIdle()
        val st = vm.state.value
        assertFalse(st.simLoading)
        assertTrue(st.simLoaded)
        assertTrue(st.simContacts.isEmpty())

        // 再次刷新恢复后能读到数据
        repo.simError = null
        repo.simContacts = listOf(ContactSummary(id = 100, displayName = "SIM 联系人", phones = listOf("13600136000")))
        vm.refreshSimContacts()
        advanceUntilIdle()
        assertEquals(listOf("SIM 联系人"), vm.state.value.simContacts.map { it.displayName })
    }

    @Test
    fun ownerCardMergesBlankLocalFieldsFromProfile() {
        env.strings["my_card_name"] = "小明"
        repo.ownerCard = MyCard(
            name = "机主",
            phone = "10086",
            company = "系统",
            email = "owner@example.com",
            photoUri = "content://owner",
        )
        // 用写入本机偏好后新建的实例模拟重启
        vm = ContactsViewModel(repo, env, dispatcher)
        runVm {
            loadWith(Contact(id = 1, name = "张三"))
            val card = vm.state.value.myCard
            assertEquals("小明", card.name)
            assertEquals("10086", card.phone)
            assertEquals("系统", card.company)
            assertEquals("owner@example.com", card.email)
            assertEquals("content://owner", card.photoUri)
        }
    }

    @Test
    fun saveSecurityExceptionShowsPermissionMessage() = runVm {
        vm.newContact()
        vm.updateName("无权限")
        repo.createError = SecurityException("no write")
        vm.requestSave()
        vm.confirmDialog()
        advanceUntilIdle()
        assertNotNull(vm.state.value.editor)
        assertFalse(vm.state.value.editor!!.saving)
        assertEquals("没有修改联系人的权限，请在系统设置中允许后重试", messages().last())
    }

    @Test
    fun dialPadInputIsCappedAt24CharsAndBackspaceOnEmptyIsSafe() = runVm {
        vm.dialPadBackspace()
        assertEquals("", vm.state.value.dialPadInput)
        repeat(30) { vm.dialPadAppend("8") }
        assertEquals(24, vm.state.value.dialPadInput.length)
        assertEquals("8".repeat(24), vm.state.value.dialPadInput)
        vm.dialPadBackspace()
        assertEquals(23, vm.state.value.dialPadInput.length)
        vm.dialPadClear()
        assertEquals("", vm.state.value.dialPadInput)
    }

    @Test
    fun callLogGrantAfterDetailOpenBackfillsRecentNumber() {
        val source = FakeCallLogSource().apply {
            calls = listOf(callEntry(1, "13800138000", CallDirection.OUTGOING))
        }
        vm = ContactsViewModel(repo, env, dispatcher, source)
        runVm {
            loadWith(Contact(id = 1, name = "张三", phones = listOf(ContactPhone("13800138000"))))
            vm.openContact(1)
            advanceUntilIdle()
            assertNull(vm.state.value.detail?.recentNumber)

            source.permission = true
            vm.retryCallLog()
            advanceUntilIdle()
            assertEquals(CallPermissionState.GRANTED, vm.state.value.callPermission)
            assertEquals("13800138000", vm.state.value.detail?.recentNumber)
        }
    }

    @Test
    fun detailHasNoRecentNumberWhenCallLogUnrelated() {
        val source = FakeCallLogSource().apply {
            permission = true
            calls = listOf(callEntry(1, "10086", CallDirection.INCOMING))
        }
        vm = ContactsViewModel(repo, env, dispatcher, source)
        runVm {
            loadWith(Contact(id = 1, name = "张三", phones = listOf(ContactPhone("13800138000"))))
            vm.openContact(1)
            advanceUntilIdle()
            assertNull(vm.state.value.detail?.recentNumber)
            assertEquals(1, vm.state.value.callLog.size)
        }
    }

    @Test
    fun loadMoreIsNoopWhenEverythingRendered() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"))
        val before = vm.state.value.renderLimit
        assertFalse(vm.state.value.hasMore)
        vm.loadMore()
        assertEquals(before, vm.state.value.renderLimit)
    }

    @Test
    fun deletingContactClearsVipAndLocalEmergencyMedicalData() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"))
        vm.addVip(1)
        vm.addVip(2)
        vm.openContact(1)
        advanceUntilIdle()
        vm.saveEmergency(1, EmergencyInfo("王女士", "母亲", "13800000000"))
        vm.saveMedical(1, MedicalInfo(bloodType = "A 型"))
        assertEquals("王女士", vm.state.value.detail!!.emergency.name)

        vm.requestDelete()
        vm.confirmDialog()
        advanceUntilIdle()
        assertEquals(setOf(2L), vm.state.value.vipIds)
        assertEquals("2", env.strings["vip_contact_ids"])
        assertEquals("", env.strings["emergency_1"])
        assertEquals("", env.strings["medical_1"])

        // 重建后 VIP 仍只剩 2，已删除联系人的本地资料不再残留
        val restored = ContactsViewModel(repo, env, dispatcher)
        assertEquals(setOf(2L), restored.state.value.vipIds)
    }

    @Test
    fun batchDeleteAllSuccessClearsVipAndLocalData() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"), Contact(id = 3, name = "王五"))
        vm.addVip(1)
        vm.addVip(3)
        vm.openContact(1)
        advanceUntilIdle()
        vm.saveMedical(1, MedicalInfo(bloodType = "B 型"))
        vm.closeDetail()
        vm.onRowLongPress(1)
        vm.toggleSelection(3)
        vm.requestBatchDelete()
        vm.confirmDialog()
        advanceUntilIdle()
        assertTrue(vm.state.value.vipIds.isEmpty())
        assertEquals("", env.strings["vip_contact_ids"])
        assertEquals("", env.strings["medical_1"])
        assertEquals("", env.strings["emergency_3"])
    }

    @Test
    fun batchDeletePartialFailureKeepsLocalDataOfFailedContact() = runVm {
        loadWith(Contact(id = 1, name = "张三"), Contact(id = 2, name = "李四"))
        repo.failDeleteIds = setOf(2L)
        vm.addVip(2)
        vm.onRowLongPress(1)
        vm.toggleSelection(2)
        vm.requestBatchDelete()
        vm.confirmDialog()
        advanceUntilIdle()
        // 部分失败时无法确定成功集合，保守保留 VIP 与本地资料
        assertEquals(setOf(2L), vm.state.value.vipIds)
    }

    @Test
    fun ownerCardIsLoadedOnlyOnceAcrossResumesAndPermissionResults() = runVm {
        repo.ownerCard = MyCard(name = "机主", phone = "10086")
        loadWith(Contact(id = 1, name = "张三"))
        vm.onResume()
        vm.onPermissionResult()
        advanceUntilIdle()
        assertEquals(1, repo.ownerCardCalls)
        assertEquals("机主", vm.state.value.myCard.name)
        assertEquals("10086", vm.state.value.myCard.phone)
    }
}

private class FakeContactsEnvironment : ContactsEnvironment {
    var permission = false
    var requested = false
    val documents = HashMap<String, String>()
    val avatarImages = HashMap<String, ByteArray>()
    var writeResult = true
    val booleans = HashMap<String, Boolean>()
    val strings = HashMap<String, String>()

    override fun hasReadPermission(): Boolean = permission

    override fun wasPermissionRequested(): Boolean = requested

    override fun markPermissionRequested() {
        requested = true
    }

    override fun getBooleanPref(key: String, defaultValue: Boolean): Boolean =
        booleans[key] ?: defaultValue

    override fun putBooleanPref(key: String, value: Boolean) {
        booleans[key] = value
    }

    override fun getStringPref(key: String, defaultValue: String): String =
        strings[key] ?: defaultValue

    override fun putStringPref(key: String, value: String) {
        strings[key] = value
    }

    override fun readText(uri: String): String =
        documents[uri] ?: throw java.io.IOException("无法打开所选文件")

    override fun writeText(uri: String, text: String): Boolean {
        if (!writeResult) return false
        documents[uri] = text
        return true
    }

    override fun loadAvatarJpeg(uri: String): ByteArray =
        avatarImages[uri] ?: throw java.io.IOException("无法读取所选图片")
}

private class FakeCallLogSource : CallLogSource {
    var permission = false
    var requested = false
    var calls: List<CallLogEntry> = emptyList()
    var operator: String? = null
    var error: Throwable? = null

    override fun hasReadPermission(): Boolean = permission

    override fun wasPermissionRequested(): Boolean = requested

    override fun markPermissionRequested() {
        requested = true
    }

    override fun loadCalls(limit: Int): List<CallLogEntry> {
        error?.let { throw it }
        return calls.take(limit)
    }

    override fun networkOperatorName(): String? = operator
}

private class FakeContactsRepository : ContactsRepository {
    val contacts = LinkedHashMap<Long, Contact>()
    private var nextId = 1L
    var loadSummariesError: Throwable? = null
    var createError: Throwable? = null
    var failCreateNames: Set<String> = emptySet()
    var failDeleteIds: Set<Long> = emptySet()
    var failStarIds: Set<Long> = emptySet()
    var createCalls = 0
    val starredCalls = ArrayList<Pair<Long, Boolean>>()
    val summaryOverrides = HashMap<Long, ContactSummary>()
    var ownerCard: MyCard? = null
    var ownerCardCalls = 0
    var simContacts: List<ContactSummary> = emptyList()
    var simError: Throwable? = null
    var simCalls = 0
    var mergeError: Throwable? = null
    val mergedGroups = ArrayList<List<Long>>()
    val lookupMap = HashMap<String, Long>()
    var lookupCalls = 0

    fun put(contact: Contact) {
        contacts[contact.id] = contact
        if (contact.id >= nextId) nextId = contact.id + 1
    }

    override fun loadSummaries(): List<ContactSummary> {
        loadSummariesError?.let { throw it }
        return contacts.values.map { c ->
            summaryOverrides[c.id] ?: ContactSummary(
                id = c.id,
                displayName = c.displayName,
                phones = c.phones.map { it.number },
                emails = c.emails.map { it.address },
                photoUri = c.photoUri,
                starred = c.starred,
                nickname = c.nickname,
                websites = c.websites.map { it.url },
                relations = c.relations.map { it.name },
                ims = c.ims.map { it.handle },
            )
        }
    }

    override fun loadOwnerCard(): MyCard? {
        ownerCardCalls += 1
        return ownerCard
    }

    override fun loadSimContacts(): List<ContactSummary> {
        simCalls += 1
        simError?.let { throw it }
        return simContacts
    }

    override fun mergeContacts(groups: List<List<Long>>): Int {
        mergeError?.let { throw it }
        groups.forEach { mergedGroups += it }
        return groups.size
    }

    override fun findContactIdByLookup(lookupKey: String): Long? {
        lookupCalls += 1
        return lookupMap[lookupKey]
    }

    override fun loadContact(id: Long): Contact? = contacts[id]

    override fun createContact(draft: ContactDraft): Long {
        createCalls += 1
        createError?.let { throw it }
        if (draft.name in failCreateNames) throw ContactWriteException("写入失败")
        val id = nextId++
        contacts[id] = draft.toContact(id)
        return id
    }

    override fun updateContact(draft: ContactDraft) {
        val id = draft.id ?: throw ContactWriteException("联系人不存在或已被删除")
        if (contacts[id] == null) throw ContactWriteException("联系人不存在或已被删除")
        contacts[id] = draft.toContact(id)
    }

    override fun deleteContact(id: Long) {
        if (id in failDeleteIds) throw ContactWriteException("删除失败")
        if (contacts.remove(id) == null) throw ContactWriteException("联系人不存在或已被删除")
    }

    override fun setStarred(id: Long, starred: Boolean) {
        if (id in failStarIds) throw ContactWriteException("收藏失败")
        val current = contacts[id] ?: throw ContactWriteException("联系人不存在或已被删除")
        contacts[id] = current.copy(starred = starred)
        starredCalls += id to starred
    }

    var failPhoto = false

    override fun setPhoto(id: Long, jpeg: ByteArray) {
        if (failPhoto) throw ContactWriteException("保存头像失败")
        val current = contacts[id] ?: throw ContactWriteException("联系人不存在或已被删除")
        contacts[id] = current.copy(photoUri = "content://avatar/$id?t=${jpeg.size}")
    }

    override fun clearPhoto(id: Long) {
        if (failPhoto) throw ContactWriteException("移除头像失败")
        val current = contacts[id] ?: throw ContactWriteException("联系人不存在或已被删除")
        contacts[id] = current.copy(photoUri = null)
    }
}

private fun ContactDraft.toContact(id: Long): Contact = Contact(
    id = id,
    name = name.ifBlank { null },
    company = company.ifBlank { null },
    jobTitle = jobTitle.ifBlank { null },
    phones = phones,
    emails = emails,
    addresses = addresses,
    birthday = birthday,
    anniversary = anniversary,
    note = note.ifBlank { null },
    starred = false,
    nickname = nickname.ifBlank { null },
    websites = websites,
    relations = relations,
    ims = ims,
)
