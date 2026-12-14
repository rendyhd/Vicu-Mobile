package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.CustomListFilter
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Task
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Contract vectors for Standalone lists (docs/cross-app-semantics-v1.md, section 25), from
 * `test-fixtures/cross-app-semantics-v1.json` (identical in the desktop repo).
 */
class StandaloneProjectsFixtureTest {

    @Serializable
    private data class Root(val standaloneProjects: Block)

    @Serializable
    private data class ProjectEntry(val id: Long, val title: String = "", val parent: Long = 0, val archived: Boolean = false)

    @Serializable
    private data class KeyVector(val key: String, val expect: Long? = null)

    @Serializable
    private data class WritableVector(val key: String, val value: JsonElement? = null, val expect: Boolean)

    @Serializable
    private data class ResolveVector(val name: String, val entries: Map<String, JsonElement?>, val expect: List<Long>)

    @Serializable
    private data class MarkVector(val parentIsStandalone: Boolean, val want: Boolean, val expect: Boolean? = null)

    @Serializable
    private data class DescendantVector(val name: String, val projectId: Long, val expect: List<Long>)

    @Serializable
    private data class LogbookClauseVector(val name: String, val standalone: List<Long>, val workClause: String? = null, val expect: String? = null)

    @Serializable
    private data class FilterJson(
        @SerialName("project_ids") val projectIds: List<Long> = emptyList(),
        @SerialName("project_filter_mode") val projectFilterMode: String = "include",
        @SerialName("include_subprojects") val includeSubprojects: Boolean = false,
        @SerialName("category_ids") val categoryIds: List<String> = emptyList(),
        @SerialName("category_filter_mode") val categoryFilterMode: String = "include",
        @SerialName("label_ids") val labelIds: List<Long> = emptyList(),
        @SerialName("priority_filter") val priorityFilter: List<Int> = emptyList(),
        val rule: String = "",
    ) {
        fun toFilter() = CustomListFilter(
            projectIds = projectIds,
            projectFilterMode = projectFilterMode,
            includeSubprojects = includeSubprojects,
            categoryIds = categoryIds,
            categoryFilterMode = categoryFilterMode,
            labelIds = labelIds,
            priorityFilter = priorityFilter,
            rule = rule.ifEmpty { null },
        )
    }

    @Serializable
    private data class CustomListAllowsVector(
        val name: String,
        val standalone: List<Long>,
        val projectId: Long,
        val filter: FilterJson,
        val expect: Boolean,
    )

    @Serializable
    private data class Block(
        val inboxProjectId: Long,
        val projects: List<ProjectEntry>,
        val keys: List<KeyVector>,
        val writable: List<WritableVector>,
        val resolve: List<ResolveVector>,
        val mark: List<MarkVector>,
        val descendants: List<DescendantVector>,
        val logbookClause: List<LogbookClauseVector>,
        val customListAllows: List<CustomListAllowsVector>,
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val block: Block by lazy {
        json.decodeFromString(Root.serializer(), CrossAppFixture.readTestFixture("cross-app-semantics-v1.json")).standaloneProjects
    }
    private val projects: List<StandaloneProject> by lazy {
        block.projects.map { StandaloneProject(it.id, it.parent.takeIf { p -> p > 0 }, it.archived) }
    }

    @Test
    fun keys() {
        for (v in block.keys) {
            assertEquals(v.expect, StandaloneProjectsRules.standaloneProjectIdOfKey(v.key), v.key)
        }
    }

    @Test
    fun writable() {
        for (v in block.writable) {
            assertEquals(v.expect, StandaloneProjectsRules.isWritableStandaloneValue(v.key, v.value), "${v.key}=${v.value}")
        }
    }

    @Test
    fun resolve() {
        for (v in block.resolve) {
            val actual = StandaloneProjectsRules.standaloneProjectIds(
                projects,
                { id -> v.entries[StandaloneProjectsRules.standaloneProjectKey(id)] },
                block.inboxProjectId,
            ).sorted()
            assertEquals(v.expect, actual, v.name)
        }
    }

    @Test
    fun mark() {
        for (v in block.mark) {
            assertEquals(v.expect, StandaloneProjectsRules.standaloneEntryToWrite(v.want, v.parentIsStandalone))
        }
    }

    @Test
    fun descendants() {
        for (v in block.descendants) {
            assertEquals(v.expect, StandaloneProjectsRules.activeProjectTreeIds(v.projectId, projects), v.name)
        }
    }

    @Test
    fun logbookClause() {
        for (v in block.logbookClause) {
            assertEquals(v.expect, StandaloneProjectsRules.combineLogbookClauses(v.workClause, v.standalone.toSet()), v.name)
        }
    }

    @Test
    fun customListAllows() {
        for (v in block.customListAllows) {
            assertEquals(
                v.expect,
                StandaloneProjectsRules.customListAllowsStandalone(v.projectId, v.filter.toFilter(), v.standalone.toSet(), projects),
                v.name,
            )
        }
    }

    @Test
    fun customListFilterBuilderHonorsStandaloneContext() {
        val standalone = setOf(3L)
        val task = Task(id = 10, title = "Passport", projectId = 3, done = false, labels = listOf(Label(id = 7, title = "Travel")))
        val today = LocalDate(2026, 10, 6)
        val zone = TimeZone.UTC
        val ctx = CustomListContext(standaloneProjectIds = standalone)
        assertEquals(false, CustomListFilterBuilder.matches(task, CustomListFilter(), today, zone, ctx))
        assertEquals(true, CustomListFilterBuilder.matches(task, CustomListFilter(labelIds = listOf(7)), today, zone, ctx))
        assertEquals(true, CustomListFilterBuilder.matches(task, CustomListFilter(projectIds = listOf(3)), today, zone, ctx))
        assertEquals(true, CustomListFilterBuilder.matches(task, CustomListFilter(rule = "labels = 7"), today, zone, ctx))
        assertEquals(false, CustomListFilterBuilder.matches(task, CustomListFilter(rule = "project != 9"), today, zone, ctx))
    }
}
