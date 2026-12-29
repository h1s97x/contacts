package com.zenkit.contacts.ui

import com.zenkit.contacts.data.ContactWriteException
import com.zenkit.contacts.data.ContactsRepository
import com.zenkit.contacts.domain.model.Contact
import com.zenkit.contacts.domain.model.ContactDraft
import com.zenkit.contacts.domain.model.ContactPhone
import com.zenkit.contacts.domain.model.ContactSummary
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
}

private class FakeContactsEnvironment : ContactsEnvironment {
    var permission = false
    var requested = false
    val documents = HashMap<String, String>()
    val avatarImages = HashMap<String, ByteArray>()
    var writeResult = true

    override fun hasReadPermission(): Boolean = permission

    override fun wasPermissionRequested(): Boolean = requested

    override fun markPermissionRequested() {
        requested = true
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

    fun put(contact: Contact) {
        contacts[contact.id] = contact
        if (contact.id >= nextId) nextId = contact.id + 1
    }

    override fun loadSummaries(): List<ContactSummary> {
        loadSummariesError?.let { throw it }
        return contacts.values.map { c ->
            ContactSummary(
                id = c.id,
                displayName = c.displayName,
                phones = c.phones.map { it.number },
                emails = c.emails.map { it.address },
                photoUri = c.photoUri,
                starred = c.starred,
            )
        }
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
)
