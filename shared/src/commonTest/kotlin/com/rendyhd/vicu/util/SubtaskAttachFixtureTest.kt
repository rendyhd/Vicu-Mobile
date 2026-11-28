package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Runs the `subtaskAttach` vectors of `test-fixtures/cross-app-semantics-v1.json` (contract section 24). */
class SubtaskAttachFixtureTest {
    @Serializable
    private data class WorldJson(val parents: Map<String, List<Long>>, val projects: Map<String, Long>)

    @Serializable
    private data class PlanExpect(
        val add: Long? = null,
        val remove: List<Long> = emptyList(),
        val project: Long? = null,
        val refusal: String? = null,
    )

    @Serializable
    private data class PlanVector(val name: String, val world: WorldJson? = null, val task: Long, val parent: Long, val expect: PlanExpect)

    @Serializable
    private data class PlanJson(val task: Long, val add: Long? = null, val remove: List<Long> = emptyList(), val project: Long? = null)

    @Serializable
    private data class RefusedJson(val task: Long, val refusal: String)

    @Serializable
    private data class ManyExpect(val plans: List<PlanJson>, val kept: List<Long>, val refused: List<RefusedJson>)

    @Serializable
    private data class SelectionVector(val name: String, val world: WorldJson? = null, val tasks: List<Long>, val parent: Long, val expect: ManyExpect)

    @Serializable
    private data class UndoExpect(val remove: Long? = null, val add: List<Long> = emptyList(), val project: Long? = null)

    @Serializable
    private data class UndoVector(val name: String, val plan: PlanJson, val fromProject: Long, val expect: UndoExpect)

    @Serializable
    private data class CandidateJson(val id: Long, val title: String, val project: Long, val done: Boolean = false, val hidden: Boolean = false)

    @Serializable
    private data class CandidateVector(val name: String, val world: WorldJson? = null, val attaching: List<Long>, val search: String, val expect: List<Long>)

    @Serializable
    private data class ChildVector(val name: String, val parent: Long, val search: String, val expect: List<Long>)

    @Serializable
    private data class Candidates(
        val tasks: List<CandidateJson>,
        val writable: List<Long>,
        val vectors: List<CandidateVector>,
        val children: List<ChildVector>,
    )

    @Serializable
    private data class Block(
        val world: WorldJson,
        val plan: List<PlanVector>,
        val selection: List<SelectionVector>,
        val undo: List<UndoVector>,
        val candidates: Candidates,
    )

    @Serializable
    private data class Root(val subtaskAttach: Block)

    private val block = Json { ignoreUnknownKeys = true }
        .decodeFromString<Root>(CrossAppFixture.readTestFixture("cross-app-semantics-v1.json"))
        .subtaskAttach

    private fun worldOf(world: WorldJson? = null): SubtaskAttach.World {
        val source = world ?: block.world
        return SubtaskAttach.world(
            parents = source.parents.mapKeys { it.key.toLong() },
            projects = source.projects.mapKeys { it.key.toLong() },
        )
    }

    private fun PlanJson.toPlan() = SubtaskAttach.Plan(task, add, remove, project)

    private fun refusalOf(wire: String) = SubtaskAttach.Refusal.entries.single { it.wire == wire }

    @Test
    fun plan() {
        assertTrue(block.plan.size >= 10)
        for (vector in block.plan) {
            val outcome = SubtaskAttach.planAttach(worldOf(vector.world), vector.task, vector.parent)
            val expected = vector.expect.refusal?.let { SubtaskAttach.Refused(vector.task, refusalOf(it)) }
                ?: SubtaskAttach.Plan(vector.task, vector.expect.add, vector.expect.remove, vector.expect.project)
            assertEquals(expected, outcome, vector.name)
        }
    }

    @Test
    fun selection() {
        assertTrue(block.selection.size >= 4)
        for (vector in block.selection) {
            val expected = SubtaskAttach.ManyPlan(
                plans = vector.expect.plans.map { it.toPlan() },
                kept = vector.expect.kept,
                refused = vector.expect.refused.map { SubtaskAttach.Refused(it.task, refusalOf(it.refusal)) },
            )
            assertEquals(expected, SubtaskAttach.planAttachMany(worldOf(vector.world), vector.tasks, vector.parent), vector.name)
        }
    }

    @Test
    fun undo() {
        assertTrue(block.undo.size >= 2)
        for (vector in block.undo) {
            val expected = SubtaskAttach.UndoPlan(vector.plan.task, vector.expect.remove, vector.expect.add, vector.expect.project)
            assertEquals(expected, SubtaskAttach.undoAttach(vector.plan.toPlan(), vector.fromProject), vector.name)
        }
    }

    @Test
    fun candidates() {
        val writable = block.candidates.writable.toSet()
        val tasks = block.candidates.tasks.map { SubtaskAttach.Candidate(it.id, it.title, it.project, it.done, it.hidden) }
        assertTrue(block.candidates.vectors.size >= 6)
        for (vector in block.candidates.vectors) {
            val offered = SubtaskAttach.parentCandidates(worldOf(vector.world), tasks, vector.attaching, writable, vector.search) { it }
            assertEquals(vector.expect, offered.map { it.id }, vector.name)
        }
        assertTrue(block.candidates.children.size >= 4)
        for (vector in block.candidates.children) {
            val offered = SubtaskAttach.childCandidates(worldOf(), tasks, vector.parent, writable, vector.search) { it }
            assertEquals(vector.expect, offered.map { it.id }, "Add existing task: ${vector.name}")
        }
    }

    @Test
    fun theWorldReadsTheRelationFromEitherSide() {
        val world = SubtaskAttach.worldOf(
            listOf(
                Task(id = 1, title = "A", projectId = 10, relatedTasks = mapOf(RelationKind.SUBTASK to listOf(Task(id = 2, title = "B")))),
                Task(id = 3, title = "C", projectId = 20, relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(Task(id = 1, title = "A")))),
                Task(id = 2, title = "B", projectId = 10, relatedTasks = mapOf(RelationKind.PARENTTASK to listOf(Task(id = 1, title = "A")))),
            ),
        )
        assertEquals(listOf(1L), world.parentsOf(2))
        assertEquals(listOf(1L), world.parentsOf(3))
        assertEquals(emptyList(), world.parentsOf(1))
        assertEquals(20L, world.projectOf(3))
        assertNull(world.projectOf(9))
    }
}
