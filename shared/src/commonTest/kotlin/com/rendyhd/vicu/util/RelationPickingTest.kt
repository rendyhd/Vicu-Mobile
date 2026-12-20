package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Adding relations in the editor (contract section 3.10, "Editing"). */
class RelationPickingTest {
    private fun t(id: Long) = Task(id = id, title = "Task $id")

    private val workbench = Task(
        id = 1,
        title = "Build workbench",
        relatedTasks = mapOf(
            RelationKind.BLOCKED to listOf(t(2), t(5)),
            RelationKind.BLOCKING to listOf(t(9)),
            RelationKind.RELATED to listOf(t(7)),
        ),
    )

    @Test
    fun blockedByIsTheFirstKind() {
        assertEquals(RelationKind.BLOCKED, RelationPicking.KINDS.first())
        assertEquals(listOf(RelationKind.BLOCKED, RelationKind.BLOCKING, RelationKind.RELATED), RelationPicking.KINDS.take(3))
    }

    @Test
    fun aTaskThatAlreadyHasTheRelationOrWouldCloseALoopIsRefused() {
        assertEquals(RelationPicking.Refusal.SELF, RelationPicking.refusal(workbench, 1, RelationKind.RELATED))
        assertEquals(RelationPicking.Refusal.ALREADY, RelationPicking.refusal(workbench, 2, RelationKind.BLOCKED))
        // 9 waits on the workbench: it cannot block it as well.
        assertEquals(RelationPicking.Refusal.LOOP, RelationPicking.refusal(workbench, 9, RelationKind.BLOCKED))
        // The workbench waits on 2: 2 cannot wait on it as well.
        assertEquals(RelationPicking.Refusal.LOOP, RelationPicking.refusal(workbench, 2, RelationKind.BLOCKING))
        // Another kind to a blocker is fine.
        assertNull(RelationPicking.refusal(workbench, 2, RelationKind.RELATED))
        assertNull(RelationPicking.refusal(workbench, 6, RelationKind.BLOCKED))
    }

    @Test
    fun blockingIsWrittenAsBlockedByOnTheOtherTask() {
        assertEquals(RelationPicking.Write(6, RelationKind.BLOCKED, 1), RelationPicking.write(1, RelationKind.BLOCKING, 6))
        assertEquals(RelationPicking.Write(1, RelationKind.BLOCKED, 6), RelationPicking.write(1, RelationKind.BLOCKED, 6))
        assertEquals(RelationPicking.Write(1, RelationKind.PRECEDES, 6), RelationPicking.write(1, RelationKind.PRECEDES, 6))
    }

    @Test
    fun theEditorListsBlockedByBlockingAndRelatedFirst() {
        val relations = mapOf(
            RelationKind.PARENTTASK to listOf(t(30)),
            RelationKind.RELATED to listOf(t(7)),
            RelationKind.FOLLOWS to emptyList(),
            RelationKind.BLOCKING to listOf(t(9)),
            RelationKind.BLOCKED to listOf(t(2), t(5)),
        )
        assertEquals(
            listOf(RelationKind.BLOCKED, RelationKind.BLOCKING, RelationKind.RELATED, RelationKind.PARENTTASK),
            RelationPicking.groups(relations).map { it.first },
        )
        // Pro's After holds the Blocked by tasks.
        assertEquals(
            listOf(RelationKind.BLOCKING, RelationKind.RELATED, RelationKind.PARENTTASK),
            RelationPicking.groups(relations, leaveOut = setOf(RelationKind.BLOCKED)).map { it.first },
        )
    }
}
