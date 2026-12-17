package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.util.RepeatPattern
import com.rendyhd.vicu.util.RepeatPatterns
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * The repeat pattern of each task (docs/cross-app-semantics-v1.md, sections 11.3 and 27), by task id.
 * A task made offline keeps its pattern on this device under its temporary id until it has its real
 * one ([SyncedPreferences.adoptPendingPattern]).
 */
class RepeatPatternPreferences(private val synced: SyncedEntries) {

    /** Every stored pattern; whether one counts is up to the task's own repeat ([RepeatPatterns.of]). */
    val patterns: Flow<Map<Long, RepeatPattern>> = synced.entries
        .map { entries ->
            buildMap {
                for ((key, value) in entries) {
                    if (!key.startsWith(RepeatPatterns.KEY_PREFIX)) continue
                    val taskId = RepeatPatterns.taskIdOf(key) ?: continue
                    RepeatPatterns.read(value)?.let { put(taskId, it) }
                }
            }
        }
        .distinctUntilChanged()

    /** The pattern stored for a task, to be held against the task itself. */
    suspend fun stored(taskId: Long): RepeatPattern? = RepeatPatterns.read(synced.entries.first()[RepeatPatterns.keyOf(taskId)])

    /** The pattern that counts for [task]. */
    suspend fun of(task: Task): RepeatPattern? = RepeatPatterns.of(stored(task.id), task)

    /** Keeps the set days of a task's repeat; null (a plain repeat, or none) resets an entry that is there. */
    suspend fun set(taskId: Long, pattern: RepeatPattern?) {
        synced.set(RepeatPatterns.keyOf(taskId), pattern?.let(RepeatPatterns::stored)?.let(RepeatPatterns::write))
    }
}
