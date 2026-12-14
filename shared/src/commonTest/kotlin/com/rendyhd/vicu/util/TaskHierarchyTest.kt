package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskHierarchyTest {
    @Test
    fun `child is nested when its parent is in the same result`() {
        val parentReference = Task(id = 1, title = "Parent")
        val child = Task(
            id = 2,
            title = "Child",
            relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(parentReference)),
        )
        val parent = parentReference.copy(
            relatedTasks = mapOf(RelationKind.SUBTASK to listOf(child)),
        )

        assertEquals(listOf(parent), listOf(parent, child).withoutNestedSubtasks())
    }

    @Test
    fun `child remains visible when a filter omits its parent`() {
        val child = Task(
            id = 2,
            title = "Matching child",
            relatedTasks = mapOf(
                RelationKind.PARENTTASK to listOf(Task(id = 1, title = "Parent")),
            ),
        )

        assertEquals(listOf(child), listOf(child).withoutNestedSubtasks())
    }

    @Test
    fun `child stays nested when its completed parent is omitted`() {
        val child = Task(
            id = 2,
            title = "Child",
            relatedTasks = mapOf(
                RelationKind.PARENTTASK to listOf(Task(id = 1, title = "Parent", done = true)),
            ),
        )

        assertEquals(emptyList(), listOf(child).withoutNestedSubtasks())
    }

    @Test
    fun `a view that filters first can show a child of a completed parent`() {
        val child = Task(
            id = 2,
            title = "Matching child",
            relatedTasks = mapOf(
                RelationKind.PARENTTASK to listOf(Task(id = 1, title = "Parent", done = true)),
            ),
        )

        assertEquals(
            listOf(child),
            listOf(child).withoutNestedSubtasks(hideChildrenOfCompletedParents = false),
        )
    }

    @Test
    fun `a child is still nested under a parent that is in the filtered list`() {
        val parent = Task(id = 1, title = "Parent", done = true)
        val child = Task(
            id = 2,
            title = "Child",
            relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(parent)),
        )

        assertEquals(
            listOf(parent),
            listOf(parent, child).withoutNestedSubtasks(hideChildrenOfCompletedParents = false),
        )
    }

    @Test
    fun `descendant helpers traverse multiple levels once`() {
        val grandchild = Task(id = 3, title = "Grandchild")
        val child = Task(
            id = 2,
            title = "Child",
            done = true,
            relatedTasks = mapOf(RelationKind.SUBTASK to listOf(grandchild)),
        )
        val parent = Task(
            id = 1,
            title = "Parent",
            relatedTasks = mapOf(RelationKind.SUBTASK to listOf(child)),
        )

        assertEquals(listOf(child, grandchild), parent.descendantsDepthFirst())
        assertEquals(listOf(grandchild), parent.unfinishedDescendants())
        assertEquals(1 to 2, parent.subtaskProgress())
    }

    @Test
    fun `withoutSubtasksOfOpenParents hides done subtasks whose parent is open and keeps those with a done parent`() {
        val openParent = Task(id = 1, title = "Open parent", done = false)
        val doneParent = Task(id = 2, title = "Done parent", done = true)
        val childOfOpen = Task(
            id = 3,
            title = "Done child of open",
            done = true,
            relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(openParent)),
        )
        val childOfDone = Task(
            id = 4,
            title = "Done child of done",
            done = true,
            relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(doneParent)),
        )
        val standalone = Task(id = 5, title = "Standalone done", done = true)

        val kept = listOf(doneParent, childOfOpen, childOfDone, standalone)
            .withoutSubtasksOfOpenParents(openTaskIds = setOf(openParent.id))
        assertEquals(listOf(2L, 4L, 5L), kept.map { it.id })
    }

    @Test
    fun `withoutSubtasksOfOpenParents falls back to parenttask snapshot when parent is not cached`() {
        val childOfOpen = Task(
            id = 3,
            title = "Done child of open",
            done = true,
            relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(Task(id = 1, title = "Open", done = false))),
        )
        val childOfDone = Task(
            id = 4,
            title = "Done child of done",
            done = true,
            relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(Task(id = 2, title = "Done", done = true))),
        )

        val kept = listOf(childOfOpen, childOfDone).withoutSubtasksOfOpenParents()
        assertEquals(listOf(4L), kept.map { it.id })
    }

    @Test
    fun `withoutSubtasksOfOpenParents respects live open and done state over stale parenttask snapshots`() {
        // Parent 1 was reopened locally, so its cached child still has a stale done=true snapshot.
        val childOfReopened = Task(
            id = 10,
            title = "Child of reopened",
            done = true,
            relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(Task(id = 1, title = "Parent 1", done = true))),
        )
        // Parent 2 was completed locally, so its cached child still has a stale done=false snapshot.
        val newlyDoneParent = Task(id = 2, title = "Parent 2", done = true)
        val childOfNewlyDone = Task(
            id = 20,
            title = "Child of newly done",
            done = true,
            relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(Task(id = 2, title = "Parent 2", done = false))),
        )

        val kept = listOf(childOfReopened, newlyDoneParent, childOfNewlyDone)
            .withoutSubtasksOfOpenParents(openTaskIds = setOf(1L))
        assertEquals(listOf(2L, 20L), kept.map { it.id })
    }

    @Test
    fun `withoutSubtasksOfOpenParents hides children of held parents and descendants of open grandparents`() {
        val heldParent = Task(id = 1, title = "Held parent", done = true)
        val childOfHeld = Task(
            id = 2,
            title = "Child of held",
            done = true,
            relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(heldParent)),
        )
        val doneMiddle = Task(
            id = 4,
            title = "Done middle",
            done = true,
            relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(Task(id = 3, title = "Open grandparent", done = false))),
        )
        val doneGrandchild = Task(
            id = 5,
            title = "Done grandchild",
            done = true,
            relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(doneMiddle)),
        )

        val kept = listOf(heldParent, childOfHeld, doneMiddle, doneGrandchild)
            .withoutSubtasksOfOpenParents(openTaskIds = setOf(3L), heldParentIds = setOf(1L))
        assertEquals(listOf(1L), kept.map { it.id })
    }

    @Test
    fun `withoutSubtasksOfOpenParents handles cycles without looping`() {
        val a = Task(
            id = 1,
            title = "A",
            done = true,
            relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(Task(id = 2, title = "B", done = true))),
        )
        val b = Task(
            id = 2,
            title = "B",
            done = true,
            relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(Task(id = 1, title = "A", done = true))),
        )

        assertEquals(listOf(1L, 2L), listOf(a, b).withoutSubtasksOfOpenParents().map { it.id })
    }
}
