package com.rendyhd.vicu.ui.screens.taskdetail

import com.rendyhd.vicu.i18n.CatalogEnglish
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.editor_attachment_delete_failed
import com.rendyhd.vicu.resources.editor_attached
import com.rendyhd.vicu.auth.AuthManager
import com.rendyhd.vicu.auth.FakeNetworkMonitor
import com.rendyhd.vicu.auth.InMemoryTokenStorage
import com.rendyhd.vicu.auth.RecordingAuthHooks
import com.rendyhd.vicu.data.local.BehaviorPrefsStore
import com.rendyhd.vicu.data.local.NlpPrefsStore
import com.rendyhd.vicu.data.repository.InMemoryPreferencesDataStore
import com.rendyhd.vicu.domain.model.Attachment
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.WaitingUpload
import com.rendyhd.vicu.ui.FakeAttachmentRepository
import com.rendyhd.vicu.ui.FakeLabelRepository
import com.rendyhd.vicu.ui.FakeProjectRepository
import com.rendyhd.vicu.ui.FakeTaskRepository
import com.rendyhd.vicu.util.AppMessages
import com.rendyhd.vicu.util.DayClock
import com.rendyhd.vicu.util.FakePlatformFiles
import com.rendyhd.vicu.util.NetworkResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import com.rendyhd.vicu.resources.attachment_download_failed

/** Uploading, opening, sharing and deleting attachments from the task editor. */
@OptIn(ExperimentalCoroutinesApi::class)
class TaskDetailViewModelAttachmentsTest {

    @BeforeTest
    fun setMain() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterTest
    fun resetMain() {
        Dispatchers.resetMain()
    }

    private val pdf = Attachment(id = 9, taskId = 42, fileName = "plan.pdf", mimeType = "application/pdf", fileSize = 2_000)

    private class Rig(scope: TestScope) {
        val attachments = FakeAttachmentRepository()
        val files = FakePlatformFiles()
        val received = mutableListOf<String>()
        val contents = mutableListOf<UiText>()
        private val authScope = CoroutineScope(SupervisorJob())
        private val messages = AppMessages()

        init {
            scope.backgroundScope.launch { messages.messages.collect {
                    received += it.text
                    contents += it.content
                } }
        }

        fun close() = authScope.cancel()

        val viewModel = TaskDetailViewModel(
            taskRepository = FakeTaskRepository().apply { put(Task(id = 42, title = "Plan", projectId = 1)) },
            labelRepository = FakeLabelRepository(),
            attachmentRepository = attachments,
            projectRepository = FakeProjectRepository(listOf(Project(id = 1, title = "Inbox"))),
            authManager = AuthManager(
                platformAuthHooks = RecordingAuthHooks(),
                tokenStorage = InMemoryTokenStorage(),
                apiServiceProvider = { error("no network in this test") },
                appScope = authScope,
                networkMonitor = FakeNetworkMonitor(),
            ),
            behaviorPrefsStore = BehaviorPrefsStore(InMemoryPreferencesDataStore()),
            nlpPrefsStore = NlpPrefsStore(InMemoryPreferencesDataStore()),
            platformFiles = files,
            appMessages = messages,
            dayClock = DayClock(authScope, ticking = false),
        )
    }

    private suspend fun TestScope.opened(): Rig {
        val rig = Rig(this)
        rig.attachments.attachments.value = listOf(pdf)
        rig.viewModel.loadTask(42)
        runCurrent()
        assertEquals(listOf(pdf), rig.viewModel.uiState.value.attachments)
        return rig
    }

    // ---- delete ------------------------------------------------------------------------------

    @Test
    fun `a deleted attachment is hidden while the server is asked and gone once it agrees`() = runTest {
        val rig = opened()
        rig.attachments.deleteGate = CompletableDeferred()

        rig.viewModel.deleteAttachment(9)
        runCurrent()
        assertEquals(setOf(9L), rig.viewModel.uiState.value.deletingAttachmentIds)

        rig.attachments.deleteGate!!.complete(Unit)
        runCurrent()

        assertEquals(emptySet<Long>(), rig.viewModel.uiState.value.deletingAttachmentIds)
        assertEquals(emptyList<Attachment>(), rig.viewModel.uiState.value.attachments)
        assertEquals(listOf(42L to 9L), rig.attachments.deletes)
        assertTrue(rig.received.isEmpty())
        rig.close()
    }

    @Test
    fun `a delete the server refuses brings the attachment back and says why`() = runTest {
        val rig = opened()
        rig.attachments.deleteResult = NetworkResult.Error("boom")

        rig.viewModel.deleteAttachment(9)
        runCurrent()

        assertEquals(emptySet<Long>(), rig.viewModel.uiState.value.deletingAttachmentIds, "no longer hidden")
        assertEquals(listOf(pdf), rig.viewModel.uiState.value.attachments, "still attached")
        assertEquals(listOf<UiText>(UiText.Res(Res.string.editor_attachment_delete_failed, UiText.Raw("boom"))), rig.contents)
        rig.close()
    }

    @Test
    fun `a second tap on delete while one is running does not send it twice`() = runTest {
        val rig = opened()
        rig.attachments.deleteGate = CompletableDeferred()

        rig.viewModel.deleteAttachment(9)
        rig.viewModel.deleteAttachment(9)
        runCurrent()
        rig.attachments.deleteGate!!.complete(Unit)
        runCurrent()

        assertEquals(1, rig.attachments.deletes.size)
        rig.close()
    }

    // ---- open and share ----------------------------------------------------------------------

    @Test
    fun `opening an attachment downloads it to the cache and opens that file`() = runTest {
        val rig = opened()

        rig.viewModel.openAttachment(pdf)
        runCurrent()

        assertEquals(listOf(9L), rig.attachments.downloads)
        assertEquals(listOf<Pair<String, String?>>("/cache/attachments/9/plan.pdf" to "application/pdf"), rig.files.openedPaths)
        assertEquals(emptySet<Long>(), rig.viewModel.uiState.value.downloadingAttachmentIds)
        assertTrue(rig.received.isEmpty())
        rig.close()
    }

    @Test
    fun `sharing an attachment downloads it and offers the cached file`() = runTest {
        val rig = opened()

        rig.viewModel.shareAttachment(pdf)
        runCurrent()

        assertEquals(listOf<Pair<String, String?>>("/cache/attachments/9/plan.pdf" to "application/pdf"), rig.files.sharedPaths)
        assertTrue(rig.files.openedPaths.isEmpty())
        rig.close()
    }

    @Test
    fun `saving an attachment downloads it and saves a copy under its own name`() = runTest {
        val rig = opened()
        rig.files.saveMessage = UiText.Raw("Saved \"plan.pdf\" to Downloads")

        rig.viewModel.saveAttachment(pdf)
        runCurrent()

        assertEquals(listOf("/cache/attachments/9/plan.pdf" to "plan.pdf"), rig.files.savedCopies)
        assertEquals(listOf("Saved \"plan.pdf\" to Downloads"), rig.received)
        assertEquals(emptySet<Long>(), rig.viewModel.uiState.value.downloadingAttachmentIds)
        rig.close()
    }

    @Test
    fun `a failed download is reported and nothing is opened`() = runTest {
        val rig = opened()
        rig.attachments.downloadResult = { NetworkResult.Error("offline") }

        rig.viewModel.openAttachment(pdf)
        runCurrent()

        assertEquals(listOf<UiText>(UiText.Res(Res.string.attachment_download_failed, "plan.pdf", UiText.Raw("offline"))), rig.contents)
        assertTrue(rig.files.openedPaths.isEmpty())
        assertEquals(emptySet<Long>(), rig.viewModel.uiState.value.downloadingAttachmentIds)
        rig.close()
    }

    @Test
    fun `when no app can open the file the user is told`() = runTest {
        val rig = opened()
        rig.files.presentMessage = UiText.Raw("No app on this device can open this kind of file.")

        rig.viewModel.openAttachment(pdf)
        runCurrent()

        assertEquals(listOf("No app on this device can open this kind of file."), rig.received)
        rig.close()
    }

    @Test
    fun `tapping an attachment that is being downloaded does not start a second download`() = runTest {
        val rig = opened()

        rig.viewModel.openAttachment(pdf)
        rig.viewModel.openAttachment(pdf)
        runCurrent()

        assertEquals(1, rig.attachments.downloads.size)
        rig.close()
    }

    // ---- upload ------------------------------------------------------------------------------

    @Test
    fun `a refused upload is reported in the app-wide snackbar`() = runTest {
        val rig = opened()
        rig.attachments.uploadResult = { _, _ -> NetworkResult.Error("\"big.bin\" is 25 MB, but the server accepts files up to 20 MB") }

        rig.viewModel.uploadAttachment("content://pick/1")
        runCurrent()

        assertEquals(listOf(42L to "content://pick/1"), rig.attachments.uploads)
        assertEquals(listOf("\"big.bin\" is 25 MB, but the server accepts files up to 20 MB"), rig.received)
        assertTrue(rig.viewModel.uiState.value.uploadingFiles.isEmpty(), "its uploading row is gone")
        rig.close()
    }

    @Test
    fun `offline a picked file waits for the server and shows in the list and the snackbar says so`() = runTest {
        val rig = opened()
        rig.attachments.offline = true

        rig.viewModel.uploadAttachment("content://pick/IMG_2031.jpg")
        runCurrent()

        assertEquals(listOf(Triple(42L, "content://pick/IMG_2031.jpg", false)), rig.attachments.queued)
        assertEquals(listOf("IMG_2031.jpg uploads when you're back online"), rig.contents.map(CatalogEnglish::render))

        rig.attachments.waiting.value = listOf(WaitingUpload(id = 7, taskId = 42, fileName = "IMG_2031.jpg", fileSize = 4, intoNotes = false, localPath = null))
        runCurrent()
        assertEquals(listOf(7L), rig.viewModel.uiState.value.waitingUploads.map { it.id })

        rig.viewModel.removeWaitingUpload(7)
        runCurrent()
        assertEquals(listOf(7L), rig.attachments.removedWaiting)
        assertTrue(rig.viewModel.uiState.value.waitingUploads.isEmpty())
        rig.close()
    }

    @Test
    fun `a file shows as uploading while it is sent and its attachment takes its place`() = runTest {
        val rig = opened()
        val gate = CompletableDeferred<Unit>()
        val made = Attachment(id = 10, taskId = 42, fileName = "report.pdf", fileSize = 2_400_000)
        rig.attachments.duringUpload = { gate.await() }
        rig.attachments.uploadResult = { _, _ -> NetworkResult.Success(made) }

        rig.viewModel.uploadAttachment("content://pick/report.pdf")
        runCurrent()
        val uploading = rig.viewModel.uiState.value.uploadingFiles.single()
        assertEquals("report.pdf", uploading.fileName)
        assertEquals(2_400_000, uploading.fileSize)
        assertEquals("content://pick/report.pdf", uploading.previewUri)
        assertEquals(listOf(pdf), rig.viewModel.uiState.value.attachments)

        // The upload stored its row before the call returned (it still reads the list): one row, not two.
        rig.attachments.attachments.value = listOf(pdf, made)
        runCurrent()
        assertTrue(rig.viewModel.uiState.value.uploadingFiles.isEmpty())
        assertEquals(listOf(pdf, made), rig.viewModel.uiState.value.attachments)

        gate.complete(Unit)
        runCurrent()
        assertTrue(rig.viewModel.uiState.value.uploadingFiles.isEmpty())
        assertEquals(UiText.Res(Res.string.editor_attached, "report.pdf"), rig.viewModel.uiState.value.uploadNotice)
        assertTrue(rig.received.isEmpty(), "no snackbar for a file that went through")

        advanceTimeBy(TaskDetailViewModel.UPLOAD_NOTICE_MS + 1)
        assertEquals(null, rig.viewModel.uiState.value.uploadNotice)
        rig.close()
    }

    @Test
    fun `an upload that answers before its attachment is listed leaves no uploading row behind`() = runTest {
        val rig = opened()
        val made = Attachment(id = 10, taskId = 42, fileName = "plan.pdf", fileSize = 3_000)
        rig.attachments.uploadResult = { _, _ -> NetworkResult.Success(made) }

        rig.viewModel.uploadAttachment("content://pick/plan.pdf")
        runCurrent()
        assertTrue(rig.viewModel.uiState.value.uploadingFiles.isEmpty(), "the answer named the attachment")

        // A file of the same name that was there before does not count: the new id does.
        rig.attachments.attachments.value = listOf(pdf, made)
        runCurrent()
        assertTrue(rig.viewModel.uiState.value.uploadingFiles.isEmpty())
        assertEquals(listOf(pdf, made), rig.viewModel.uiState.value.attachments)
        rig.close()
    }

    @Test
    fun `a refused upload shows as uploading until the server answers and then the snackbar says why`() = runTest {
        val rig = opened()
        val gate = CompletableDeferred<Unit>()
        rig.attachments.duringUpload = { gate.await() }
        rig.attachments.uploadResult = { _, _ -> NetworkResult.Error("The file is too big.") }

        rig.viewModel.uploadAttachment("content://pick/big.bin")
        runCurrent()
        assertEquals(listOf("big.bin"), rig.viewModel.uiState.value.uploadingFiles.map { it.fileName })

        gate.complete(Unit)
        runCurrent()
        assertTrue(rig.viewModel.uiState.value.uploadingFiles.isEmpty())
        assertEquals(listOf("The file is too big."), rig.received)
        assertEquals(null, rig.viewModel.uiState.value.uploadNotice)
        rig.close()
    }
}
