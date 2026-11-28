package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.task_attach_already
import com.rendyhd.vicu.resources.task_attach_moved
import com.rendyhd.vicu.resources.task_attach_moved_to_project
import com.rendyhd.vicu.resources.task_attach_removed
import com.rendyhd.vicu.ui.FakeProjectRepository
import com.rendyhd.vicu.ui.FakeTaskRepository
import com.rendyhd.vicu.util.AppMessages
import com.rendyhd.vicu.util.NetworkResult
import com.rendyhd.vicu.util.RelationKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What "Make subtask of..." and "Remove from parent" send, in which order, and what Undo sends (contract 24). */
class SubtaskAttacherTest {

    /** The repository calls in order; everything else is the plain fake. */
    private class Recording(private val base: FakeTaskRepository = FakeTaskRepository()) : TaskRepository by base {
        val calls = mutableListOf<String>()
        var refuse: String? = null

        fun put(task: Task) = base.put(task)

        private fun answer(call: String): NetworkResult<Unit> {
            calls += call
            return if (call == refuse) NetworkResult.Error("refused") else NetworkResult.Success(Unit)
        }

        override suspend fun createRelation(taskId: Long, otherTaskId: Long, relationKind: String) =
            answer("add $taskId $relationKind $otherTaskId")

        override suspend fun deleteRelation(taskId: Long, relationKind: String, otherTaskId: Long) =
            answer("remove $taskId $relationKind $otherTaskId")

        override suspend fun moveToProject(taskId: Long, newProjectId: Long) = answer("move $taskId $newProjectId")
    }

    private fun parent(id: Long) = Task(id = id, title = "Parent $id")

    private fun TestScope.setUp(): Triple<Recording, AppMessages, SubtaskAttacher> {
        val tasks = Recording()
        tasks.put(Task(id = 1, title = "Plan trip", projectId = 10))
        tasks.put(Task(id = 4, title = "Trip budget", projectId = 20, relatedTasks = mapOf(RelationKind.SUBTASK to listOf(Task(id = 5, title = "Flights refund")))))
        tasks.put(Task(id = 5, title = "Flights refund", projectId = 20, relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(parent(4)))))
        tasks.put(Task(id = 6, title = "Pack", projectId = 10))
        val projects = FakeProjectRepository(listOf(Project(id = 10, title = "Travel"), Project(id = 20, title = "Money")))
        val messages = AppMessages()
        return Triple(tasks, messages, SubtaskAttacher(tasks, projects, messages, this))
    }

    @Test
    fun `a new parent is added first, then the old one goes, then the task moves, and Undo goes back`() = runTest {
        val (tasks, messages, attacher) = setUp()

        attacher.attach(listOf(5), parentId = 1)

        assertEquals(listOf("add 1 subtask 5", "remove 4 subtask 5", "move 5 10"), tasks.calls)
        val message = messages.messages.first()
        assertEquals(UiText.Plural(Res.plurals.task_attach_moved_to_project, 1, listOf(1, "Plan trip", "Travel")), message.content)

        tasks.calls.clear()
        message.onAction!!.invoke()
        advanceUntilIdle()
        assertEquals(listOf("remove 1 subtask 5", "add 4 subtask 5", "move 5 20"), tasks.calls)
    }

    @Test
    fun `a task of the same project only gets the relation`() = runTest {
        val (tasks, messages, attacher) = setUp()

        attacher.attach(listOf(6), parentId = 1)

        assertEquals(listOf("add 1 subtask 6"), tasks.calls)
        assertEquals(UiText.Plural(Res.plurals.task_attach_moved, 1, listOf(1, "Plan trip")), messages.messages.first().content)
    }

    @Test
    fun `a refusal sends nothing and says why`() = runTest {
        val (tasks, messages, attacher) = setUp()

        attacher.attach(listOf(5), parentId = 4)

        assertTrue(tasks.calls.isEmpty())
        assertEquals(UiText.Res(Res.string.task_attach_already, "Trip budget"), messages.messages.first().content)
    }

    @Test
    fun `when adding the parent is refused nothing else is sent`() = runTest {
        val (tasks, _, attacher) = setUp()
        tasks.refuse = "add 1 subtask 5"

        attacher.attach(listOf(5), parentId = 1)

        assertEquals(listOf("add 1 subtask 5"), tasks.calls)
    }

    @Test
    fun `remove from parent deletes the relation on the parent and Undo adds it back`() = runTest {
        val (tasks, messages, attacher) = setUp()

        attacher.detach(5, parentId = 4)

        assertEquals(listOf("remove 4 subtask 5"), tasks.calls)
        val message = messages.messages.first()
        assertEquals(UiText.Res(Res.string.task_attach_removed, "Flights refund"), message.content)
        tasks.calls.clear()
        message.onAction!!.invoke()
        advanceUntilIdle()
        assertEquals(listOf("add 4 subtask 5"), tasks.calls)
    }

    @Test
    fun `the picker offers the task's project with nothing typed and names other projects in a search`() = runTest {
        val (_, _, attacher) = setUp()

        assertEquals(listOf(1L), attacher.parentChoices(listOf(6), "").map { it.task.id })
        val found = attacher.parentChoices(listOf(6), "trip")
        assertEquals(listOf(1L, 4L), found.map { it.task.id })
        assertEquals(listOf(null, "Money"), found.map { it.otherProject })
    }
}
