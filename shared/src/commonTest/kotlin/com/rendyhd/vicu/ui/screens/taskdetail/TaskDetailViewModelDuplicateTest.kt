package com.rendyhd.vicu.ui.screens.taskdetail

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.editor_duplicated
import com.rendyhd.vicu.resources.common_undo
import com.rendyhd.vicu.resources.selection_duplicated_one
import com.rendyhd.vicu.auth.AuthManager
import com.rendyhd.vicu.auth.FakeNetworkMonitor
import com.rendyhd.vicu.auth.InMemoryTokenStorage
import com.rendyhd.vicu.auth.RecordingAuthHooks
import com.rendyhd.vicu.data.local.BehaviorPrefsStore
import com.rendyhd.vicu.data.local.NlpPrefsStore
import com.rendyhd.vicu.data.local.TempIdGenerator
import com.rendyhd.vicu.data.repository.InMemoryPreferencesDataStore
import com.rendyhd.vicu.data.repository.TaskDuplicator
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.ui.FakeAttachmentRepository
import com.rendyhd.vicu.ui.FakeCollaborationRepository
import com.rendyhd.vicu.ui.FakeLabelRepository
import com.rendyhd.vicu.ui.FakeProjectRepository
import com.rendyhd.vicu.ui.FakeTaskRepository
import com.rendyhd.vicu.util.AppMessages
import com.rendyhd.vicu.util.DayClock
import com.rendyhd.vicu.util.FakePlatformFiles
import com.rendyhd.vicu.util.NetworkResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Duplicate in the editor's menu (issue 97): the editor shows the copy, and Undo takes it back. */
@OptIn(ExperimentalCoroutinesApi::class)
class TaskDetailViewModelDuplicateTest {

    @BeforeTest
    fun setMain() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterTest
    fun resetMain() {
        Dispatchers.resetMain()
    }

    private class Rig {
        val tasks = FakeTaskRepository()
        val messages = AppMessages()
        val tempIds = TempIdGenerator(InMemoryPreferencesDataStore())
        private val scope = CoroutineScope(SupervisorJob())
        private val auth = AuthManager(
            platformAuthHooks = RecordingAuthHooks(),
            tokenStorage = InMemoryTokenStorage(),
            apiServiceProvider = { error("no network in this test") },
            appScope = scope,
            networkMonitor = FakeNetworkMonitor(),
        )
        private val labels = FakeLabelRepository()

        fun close() = scope.cancel()

        fun viewModel() = TaskDetailViewModel(
            taskRepository = tasks,
            labelRepository = labels,
            attachmentRepository = FakeAttachmentRepository(),
            projectRepository = FakeProjectRepository(listOf(Project(id = 1, title = "Inbox"))),
            authManager = auth,
            behaviorPrefsStore = BehaviorPrefsStore(InMemoryPreferencesDataStore()),
            nlpPrefsStore = NlpPrefsStore(InMemoryPreferencesDataStore()),
            platformFiles = FakePlatformFiles(),
            appMessages = messages,
            dayClock = DayClock(scope, ticking = false),
            tempIds = tempIds,
            taskDuplicator = TaskDuplicator(tasks, labels, FakeCollaborationRepository()),
        )
    }

    /** An editor open on task 42, whose duplicate gets [copyId]. */
    private fun TestScope.openEditor(rig: Rig, copyId: Long = 100): TaskDetailViewModel {
        rig.tasks.put(Task(id = 42, title = "Call the plumber", projectId = 1))
        rig.tasks.createHandler = { NetworkResult.Success(it.copy(id = copyId).also { copy -> rig.tasks.put(copy) }) }
        val vm = rig.viewModel()
        vm.editorOpen = true
        vm.loadTask(42)
        runCurrent()
        return vm
    }

    /** What the screen does with a switch: the host opens the task, which loads it. */
    private fun TestScope.followSwitch(vm: TaskDetailViewModel, expected: Long) {
        assertEquals(expected, vm.uiState.value.switchToTaskId)
        vm.loadTask(expected)
        runCurrent()
        assertNull(vm.uiState.value.switchToTaskId)
        assertEquals(expected, vm.uiState.value.task?.id)
    }

    @Test
    fun `undo deletes the copy and goes back to the original`() = runTest {
        val rig = Rig()
        val vm = openEditor(rig)

        vm.duplicateTask()
        advanceUntilIdle()
        followSwitch(vm, 100)

        val message = rig.messages.messages.first()
        assertEquals(UiText.Res(Res.string.editor_duplicated), message.content)
        assertEquals(UiText.Res(Res.string.common_undo), message.action)
        assertNull(message.openTaskId)
        assertNotNull(message.onAction).invoke()
        advanceUntilIdle()

        assertEquals(listOf(100L), rig.tasks.deleted)
        followSwitch(vm, 42)
        rig.close()
    }

    @Test
    fun `undo after the editor was closed leaves it closed`() = runTest {
        val rig = Rig()
        val vm = openEditor(rig)
        vm.duplicateTask()
        advanceUntilIdle()
        followSwitch(vm, 100)

        vm.editorOpen = false
        assertNotNull(rig.messages.messages.first().onAction).invoke()
        advanceUntilIdle()

        assertEquals(listOf(100L), rig.tasks.deleted)
        assertNull(vm.uiState.value.switchToTaskId)
        rig.close()
    }

    @Test
    fun `a copy that is ready after the editor was closed offers Open`() = runTest {
        val rig = Rig()
        val vm = openEditor(rig)
        vm.duplicateTask()
        vm.editorOpen = false
        advanceUntilIdle()

        assertNull(vm.uiState.value.switchToTaskId)
        val message = rig.messages.messages.first()
        assertEquals(UiText.Res(Res.string.selection_duplicated_one, "Call the plumber"), message.content)
        assertEquals(100L, message.openTaskId)
        rig.close()
    }

    @Test
    fun `a copy that is ready after another task was opened leaves that task open`() = runTest {
        val rig = Rig()
        rig.tasks.put(Task(id = 7, title = "Buy paint", projectId = 1))
        val vm = openEditor(rig)
        vm.duplicateTask()
        vm.loadTask(7)
        advanceUntilIdle()

        assertNull(vm.uiState.value.switchToTaskId)
        assertEquals(7L, vm.uiState.value.task?.id)
        assertEquals(100L, rig.messages.messages.first().openTaskId)
        rig.close()
    }

    @Test
    fun `undo goes back to the original when the copy got its server id meanwhile`() = runTest {
        val rig = Rig()
        val vm = openEditor(rig, copyId = -1)
        vm.duplicateTask()
        advanceUntilIdle()
        followSwitch(vm, -1)

        // The queued create went through and the editor is on the server's id.
        rig.tempIds.rememberRealId(-1, 100)
        rig.tasks.put(Task(id = 100, title = "Call the plumber", projectId = 1))
        vm.loadTask(100)
        runCurrent()
        assertNotNull(rig.messages.messages.first().onAction).invoke()
        advanceUntilIdle()

        followSwitch(vm, 42)
        rig.close()
    }
}
