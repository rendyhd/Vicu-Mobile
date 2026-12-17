package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.util.pro.RepeatRules
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The repeating tasks completed lately, for Undo. Shared by the repository (a completion sent at
 * once) and the sync engine (one sent from the queue), because the server's answer says nothing
 * about how the task was before.
 */
class CompletedRepeats {

    /** A repeating task as it was before its completion, as it came back, and what that did to Pro's rule. */
    class Entry(val before: Task, val after: Task, val rule: RepeatRuleStore.RuleUndo?) {
        /**
         * The repeat was turned off because it reached its end (contract 21.13): the task is done and
         * Undo reopens it with its repeat. Otherwise it came back open with its dates moved on.
         */
        val ended: Boolean get() = after.done && RepeatRules.repeats(before) && !RepeatRules.repeats(after)
    }

    private val mutex = Mutex()
    private val entries = LinkedHashMap<Long, Entry>()

    /** Remembers a completion that moved the task on, changed its rule or ended its repeat; any other is forgotten. */
    suspend fun note(before: Task, after: Task, rule: RepeatRuleStore.RuleUndo?) = mutex.withLock {
        // The repeat went off in an earlier attempt, so the task was read without it just now.
        val earlier = entries.remove(before.id)?.takeIf { it.ended && !RepeatRules.repeats(before) }
        val entry = Entry(earlier?.before ?: before, after, rule)
        val moved = !after.done && !sameDates(before, after)
        if (!moved && rule == null && !entry.ended) return@withLock
        entries[before.id] = entry
        while (entries.size > MAX_REMEMBERED) entries.remove(entries.keys.first())
    }

    suspend fun of(taskId: Long): Entry? = mutex.withLock { entries[taskId] }

    suspend fun forget(taskId: Long) {
        mutex.withLock { entries.remove(taskId) }
    }

    companion object {
        /** How many are remembered; an Undo comes seconds later. */
        private const val MAX_REMEMBERED = 32

        /** The fields a completion moves are the same. */
        fun sameDates(a: Task, b: Task): Boolean =
            a.dueDate == b.dueDate && a.startDate == b.startDate && a.endDate == b.endDate && a.reminders == b.reminders
    }
}
