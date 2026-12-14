package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.CustomListFilter
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/** A project as the standalone-list rules see it (docs/cross-app-semantics-v1.md, section 25). */
data class StandaloneProject(
    val id: Long,
    val parentProjectId: Long? = null,
    val isArchived: Boolean = false,
)

/**
 * Standalone lists (docs/cross-app-semantics-v1.md, section 25): projects whose tasks stay out of
 * passive views unless explicitly pulled out by a due date, time block, reminder, tag, or a custom
 * list that asks for them. Port of the desktop's `src/shared/standalone-projects.ts`; both run the
 * `standaloneProjects` vectors of `test-fixtures/cross-app-semantics-v1.json`.
 */
object StandaloneProjectsRules {
    private const val STANDALONE_PROJECT_PREFIX = "standalone.project."
    private const val MAX_SAFE_INTEGER = 9007199254740991L
    private val STANDALONE_RULE_FIELDS = setOf("labels", "project", "project_id")

    // --- Keys and values (section 25.1) ---

    fun standaloneProjectKey(projectId: Long): String = "$STANDALONE_PROJECT_PREFIX$projectId"

    /** The project id of a `standalone.project.<id>` key, or null for any other key. */
    fun standaloneProjectIdOfKey(key: String): Long? {
        if (!key.startsWith(STANDALONE_PROJECT_PREFIX)) return null
        val rest = key.substring(STANDALONE_PROJECT_PREFIX.length)
        if (rest.isEmpty() || rest[0] !in '1'..'9' || !rest.all { it in '0'..'9' }) return null
        val id = rest.toLongOrNull() ?: return null
        return id.takeIf { it <= MAX_SAFE_INTEGER }
    }

    /** A project's own entry: `true` (standalone), `false` (normal), anything else is no entry. */
    fun readStandaloneProjectEntry(value: JsonElement?): Boolean? {
        val primitive = value as? JsonPrimitive ?: return null
        if (value is JsonNull || primitive.isString) return null
        return when (primitive.content) {
            "true" -> true
            "false" -> false
            else -> null
        }
    }

    /** Whether [value] may be written under [key]. */
    fun isWritableStandaloneValue(key: String, value: JsonElement?): Boolean {
        if (standaloneProjectIdOfKey(key) == null) return false
        return value == null || value is JsonNull || readStandaloneProjectEntry(value) != null
    }

    /** True for a `standalone.project.<id>` key. */
    fun isStandaloneKey(key: String): Boolean = standaloneProjectIdOfKey(key) != null

    // --- Which projects are standalone (section 25.2) ---

    /**
     * The projects that are standalone lists: a project's own entry decides, else the entry of its
     * nearest ancestor that has one, else normal (`false`). The walk ends at a parent that is not
     * given and at a loop. The Inbox is never standalone and its entry is not used, also not by its
     * subprojects.
     */
    fun standaloneProjectIds(
        projects: Iterable<StandaloneProject>,
        entryOf: (Long) -> JsonElement?,
        inboxProjectId: Long?,
    ): Set<Long> {
        val byId = LinkedHashMap<Long, StandaloneProject>()
        for (project in projects) byId[project.id] = project
        val standalone = LinkedHashSet<Long>()
        for (project in byId.values) {
            var current: StandaloneProject? = project
            val seen = HashSet<Long>()
            while (current != null && current.id !in seen) {
                seen.add(current.id)
                if (current.id != inboxProjectId) {
                    val entry = readStandaloneProjectEntry(entryOf(current.id))
                    if (entry != null) {
                        if (entry) standalone.add(project.id)
                        break
                    }
                }
                val parent = current.parentProjectId
                current = if (parent != null && parent > 0) byId[parent] else null
            }
        }
        if (inboxProjectId != null) standalone.remove(inboxProjectId)
        return standalone
    }

    /**
     * The entry to write when toggling "Standalone list" (section 25.2): null when the project
     * would already be what they want without an entry, else [want].
     */
    fun standaloneEntryToWrite(want: Boolean, parentIsStandalone: Boolean): Boolean? =
        if (want == parentIsStandalone) null else want

    // --- Section rollup (section 25.4) ---

    /**
     * [projectId] together with every active (non-archived) descendant reachable by following
     * `parentProjectId` down from [projectId], cycle-safe, sorted ascending.
     */
    fun activeProjectTreeIds(
        projectId: Long,
        projects: Iterable<StandaloneProject>,
    ): List<Long> {
        val childrenByParent = HashMap<Long, MutableList<StandaloneProject>>()
        for (project in projects) {
            if (project.isArchived) continue
            val parent = project.parentProjectId ?: 0L
            if (parent > 0L) {
                childrenByParent.getOrPut(parent) { mutableListOf() }.add(project)
            }
        }
        val seen = LinkedHashSet<Long>()
        seen.add(projectId)
        val queue = ArrayDeque<Long>()
        queue.add(projectId)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for (child in childrenByParent[current].orEmpty()) {
                if (seen.add(child.id)) queue.add(child.id)
            }
        }
        return seen.sorted()
    }

    // --- Server clauses (section 25.3) ---

    /** Server clause excluding [standaloneIds], or null when empty. */
    fun excludeStandaloneClause(standaloneIds: Set<Long>): String? {
        if (standaloneIds.isEmpty()) return null
        return "project not in ${standaloneIds.sorted().joinToString(", ")}"
    }

    /** Combines an optional Work and Personal server clause with the standalone exclusion clause. */
    fun combineLogbookClauses(workClause: String?, standaloneIds: Set<Long>): String? {
        val standalone = excludeStandaloneClause(standaloneIds)
        val work = workClause?.takeIf { it.isNotBlank() }
        return when {
            work == null -> standalone
            standalone == null -> work
            else -> "($work) && $standalone"
        }
    }

    // --- Custom list opt-in rule (section 25.3) ---

    /**
     * Whether [projectId] is in [targetIds], or (when [includeSubprojects] is true) has an active
     * (non-archived) ancestor in [targetIds] reachable by walking `parentProjectId` through active
     * projects (cycle-safe, section 3.2).
     */
    fun matchesProjectSelection(
        projectId: Long,
        targetIds: Collection<Long>,
        includeSubprojects: Boolean,
        projects: Collection<StandaloneProject> = emptyList(),
    ): Boolean {
        if (projectId in targetIds) return true
        if (!includeSubprojects || projects.isEmpty()) return false
        val active = HashMap<Long, StandaloneProject>(projects.size)
        for (project in projects) {
            if (!project.isArchived) active[project.id] = project
        }
        val start = active[projectId] ?: return false
        val seen = HashSet<Long>()
        seen.add(projectId)
        var current = start.parentProjectId ?: 0L
        while (current > 0L) {
            val node = active[current] ?: break
            if (!seen.add(current)) break
            if (current in targetIds) return true
            current = node.parentProjectId ?: 0L
        }
        return false
    }

    /**
     * Whether a task in [projectId] is allowed through the standalone-list rule for [filter].
     * Normal projects always pass; a standalone project passes only when the list explicitly
     * includes it by project (or an active ancestor when `includeSubprojects` is true), filters by
     * a label, or carries a valid rule with a positive term (`=` or `in`) on `labels`, `project`,
     * or `project_id`.
     */
    fun customListAllowsStandalone(
        projectId: Long,
        filter: CustomListFilter,
        standaloneIds: Set<Long>,
        projects: Collection<StandaloneProject> = emptyList(),
    ): Boolean {
        if (standaloneIds.isEmpty() || projectId !in standaloneIds) return true
        if (
            filter.projectIds.isNotEmpty() &&
            filter.projectFilterMode != "exclude" &&
            matchesProjectSelection(projectId, filter.projectIds, filter.includeSubprojects, projects)
        ) {
            return true
        }
        if (filter.labelIds.isNotEmpty()) return true
        if (CustomListRule.hasPositiveField(filter.ruleText, STANDALONE_RULE_FIELDS)) return true
        return false
    }

    // --- List filtering (section 25.3) ---

    /**
     * Removes tasks belonging to [standaloneIds] from [tasks]. When [parentOf] is supplied (for
     * lists that nest subtasks under their parent), a subtask whose parent is kept stays shown.
     */
    fun <T> filterOutStandalone(
        tasks: List<T>,
        standaloneIds: Set<Long>,
        idOf: (T) -> Long,
        projectOf: (T) -> Long?,
        parentOf: ((T) -> Long?)? = null,
    ): List<T> {
        if (standaloneIds.isEmpty()) return tasks
        if (parentOf == null) {
            return tasks.filter { projectOf(it)?.let { id -> id !in standaloneIds } ?: true }
        }
        val byId = HashMap<Long, T>(tasks.size)
        for (task in tasks) byId[idOf(task)] = task
        val kept = HashMap<Long, Boolean>(tasks.size)
        fun isKept(task: T, stack: MutableSet<Long>): Boolean {
            val id = idOf(task)
            kept[id]?.let { return it }
            if (!stack.add(id)) return false
            val own = projectOf(task)?.let { it !in standaloneIds } ?: true
            if (own) {
                kept[id] = true
                return true
            }
            val parent = parentOf(task)?.let { byId[it] }
            val result = parent != null && isKept(parent, stack)
            kept[id] = result
            return result
        }
        return tasks.filter { isKept(it, HashSet()) }
    }
}
