package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.auth.AuthManager
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.SyncedPrefKeys
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.repository.PlatformRepositoryHooks
import com.rendyhd.vicu.domain.repository.ProjectRepository
import com.rendyhd.vicu.util.StandaloneProject
import com.rendyhd.vicu.util.StandaloneProjectsRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * Standalone lists (docs/cross-app-semantics-v1.md, section 25) as the app reads and writes them:
 * which projects are standalone (synced `standalone.project.<id>`, inherited by subprojects), and
 * toggling or clearing a project's entry.
 */
class StandaloneProjectsSource(
    private val synced: SyncedEntries,
    private val projectRepository: ProjectRepository,
    private val authManager: AuthManager,
    /** Redraws widgets that hide standalone tasks (Anytime, Custom lists); none in tests. */
    private val hooks: PlatformRepositoryHooks? = null,
) {
    private val standaloneEntries: Flow<Map<String, JsonElement?>> =
        synced.entries.map { all -> all.filterKeys(StandaloneProjectsRules::isStandaloneKey) }.distinctUntilChanged()

    /** The ids of all standalone projects right now (including inherited descendants). */
    val standaloneIds: Flow<Set<Long>> = combine(
        standaloneEntries,
        projectRepository.getAllIncludingArchived(),
        authManager.inboxProjectId,
    ) { entries, projects, inboxId ->
        StandaloneProjectsRules.standaloneProjectIds(
            projects.map { StandaloneProject(it.id, it.parentProjectId.takeIf { p -> p > 0 }, it.isArchived) },
            { id -> entries[SyncedPrefKeys.standaloneProjectOf(id)] },
            inboxId?.takeIf { it > 0 },
        )
    }.distinctUntilChanged()

    /** Snapshot of the standalone project ids right now. */
    suspend fun currentIds(): Set<Long> = standaloneIds.first()

    /** Whether [projectId] is currently a standalone list (own entry or inherited). */
    fun isStandalone(projectId: Long): Flow<Boolean> =
        standaloneIds.map { projectId in it }.distinctUntilChanged()

    /**
     * Toggles [project] to [want] standalone state, writing the minimal synced entry (section 25.2):
     * `null` when it matches the parent's resolved state, else `true` or `false`. No-op for Inbox.
     */
    suspend fun setStandalone(project: Project, want: Boolean) {
        val inboxId = authManager.getInboxProjectId()?.takeIf { it > 0 }
        if (project.id == inboxId) return
        val current = currentIds()
        val parentId = project.parentProjectId.takeIf { it > 0 && it != inboxId }
        val parentIsStandalone = parentId != null && parentId in current
        val entry = StandaloneProjectsRules.standaloneEntryToWrite(want, parentIsStandalone)
        synced.set(SyncedPrefKeys.standaloneProjectOf(project.id), entry?.let { JsonPrimitive(it) })
        hooks?.updateWidgets()
    }

    /** Clears a deleted project's standalone entry (section 25.1). */
    suspend fun clearProject(projectId: Long) {
        synced.set(SyncedPrefKeys.standaloneProjectOf(projectId), null)
    }
}

/** Standalone project ids, or empty when tests omit [StandaloneProjectsSource]. */
fun StandaloneProjectsSource?.idsOrEmpty(): Flow<Set<Long>> =
    this?.standaloneIds ?: flowOf(emptySet())

/** Filters standalone projects' tasks out of a list flow (section 25.3). */
fun Flow<List<Task>>.withoutStandalone(
    source: StandaloneProjectsSource?,
    parentOf: ((Task) -> Long?)? = null,
): Flow<List<Task>> =
    if (source == null) {
        this
    } else {
        combine(this, source.standaloneIds) { tasks, ids ->
            StandaloneProjectsRules.filterOutStandalone(tasks, ids, { it.id }, { it.projectId }, parentOf)
        }
    }
