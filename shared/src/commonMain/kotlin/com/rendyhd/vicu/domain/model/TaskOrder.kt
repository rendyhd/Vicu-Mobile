package com.rendyhd.vicu.domain.model

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

/**
 * How the tasks of a project are ordered: in the project screen, the Inbox, and the widgets that
 * show them (docs/cross-app-semantics-v1.md, section 12). Chosen for every project in Settings and
 * overridden per project from its screen; a project without its own choice follows its nearest
 * parent that has one, then the global choice. Synced with the other devices and the desktop
 * ([key] is the synced form, never rename one).
 */
enum class TaskOrder(val key: String) {
    /** Dated tasks first by due date, then the rest in their manual order: the desktop's order. */
    DUE_DATE_FIRST("due_date_first"),

    /** Dated tasks first by due date, then the rest by priority (highest first), then manual. */
    DUE_DATE_THEN_PRIORITY("due_date_priority"),

    /** Every task in its manual order, dated or not; every row can be dragged. */
    MANUAL("manual"),

    /** Highest priority first, then by due date, then in manual order. */
    PRIORITY("priority"),

    /** By title, A to Z. */
    TITLE("title"),

    /** The most recently created first. */
    NEWEST("newest"),

    /** The longest-standing first. */
    OLDEST("oldest"),
    ;

    companion object {
        val DEFAULT = DUE_DATE_FIRST

        fun fromKey(key: String?): TaskOrder? = entries.firstOrNull { it.key == key }
    }
}

/**
 * The global order and the projects that have their own. [orderFor] resolves the order a project
 * actually uses.
 */
data class TaskOrderSettings(
    val global: TaskOrder = TaskOrder.DEFAULT,
    val projectOverrides: Map<Long, TaskOrder> = emptyMap(),
) {
    companion object {
        /**
         * The orders the synced settings hold (section 11.3): `task_order` and the
         * `task_order.project.<id>` entries. A null entry is no entry; a value this version does
         * not know (a newer app's order) acts as the default order.
         */
        fun fromEntries(entries: Map<String, JsonElement?>): TaskOrderSettings {
            fun orderOf(value: JsonElement): TaskOrder =
                (value as? JsonPrimitive)?.takeIf { it.isString }?.content?.let(TaskOrder::fromKey) ?: TaskOrder.DEFAULT
            val global = entries[SyncedPrefKeys.TASK_ORDER]?.takeUnless { it is JsonNull }?.let(::orderOf) ?: TaskOrder.DEFAULT
            val overrides = entries.mapNotNull { (key, value) ->
                val projectId = SyncedPrefKeys.taskOrderProject(key) ?: return@mapNotNull null
                if (value == null || value is JsonNull) null else projectId to orderOf(value)
            }.toMap()
            return TaskOrderSettings(global, overrides)
        }
    }

    /**
     * The order [projectId] uses: its own, else that of its nearest parent with one, else the
     * global one. [projects] gives the parents; a cycle in old parent data ends the walk.
     */
    fun orderFor(projectId: Long, projects: List<Project>): TaskOrder =
        orderFor(projectId, projects.associate { it.id to it.parentProjectId })

    /** [orderFor] with the parents given as a map from project id to parent id (0 for none). */
    fun orderFor(projectId: Long, parentOf: Map<Long, Long>): TaskOrder =
        projectOverrides[projectId] ?: inheritedOrderFor(projectId, parentOf)

    /** The order [projectId] would use without its own choice: what "Default" means for it. */
    fun inheritedOrderFor(projectId: Long, projects: List<Project>): TaskOrder =
        inheritedOrderFor(projectId, projects.associate { it.id to it.parentProjectId })

    /** [inheritedOrderFor] with the parents given as a map from project id to parent id (0 for none). */
    fun inheritedOrderFor(projectId: Long, parentOf: Map<Long, Long>): TaskOrder {
        if (projectOverrides.isEmpty()) return global
        val visited = mutableSetOf(projectId)
        var current = parentOf[projectId] ?: 0L
        while (current != 0L && visited.add(current)) {
            projectOverrides[current]?.let { return it }
            current = parentOf[current] ?: 0L
        }
        return global
    }
}
