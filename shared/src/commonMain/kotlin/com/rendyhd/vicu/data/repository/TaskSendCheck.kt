package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.data.remote.api.TaskDto
import com.rendyhd.vicu.data.remote.api.VikunjaApiService
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskReminder
import com.rendyhd.vicu.util.NotesMerge
import com.rendyhd.vicu.util.RepeatCompletion
import com.rendyhd.vicu.util.RepeatPattern
import com.rendyhd.vicu.util.RepeatPatterns
import com.rendyhd.vicu.util.SystemTimeSource
import com.rendyhd.vicu.util.TimeSource
import com.rendyhd.vicu.util.isRetriableNetworkError
import com.rendyhd.vicu.util.pro.RepeatRule
import com.rendyhd.vicu.util.pro.RepeatRules
import com.rendyhd.vicu.util.pro.RuleChange
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * The read some changes of an existing task need before they are sent, at once or from the queue:
 * the completion of a repeating task (cross-app semantics 7.5, [RepeatCompletion]), which a repeat
 * pattern turns into the next dates (27.4, [RepeatPatterns]) and which Pro's repeat rule may end
 * (21.13, [RepeatRules]), and a notes edit that knows the notes it started from (description format, "Notes changed in two places",
 * [NotesMerge]). When a change needs both, the task is read once.
 */
object TaskSendCheck {

    /**
     * What to send after the read. An empty [patch] sends nothing: the task as [server] holds it is
     * the result ([server] is then never null).
     */
    class Plan(
        val patch: JsonObject,
        /** The task as just read, when it was. */
        val server: TaskDto?,
        /** Another device completed this occurrence already: the completion was taken out. */
        val completionSkipped: Boolean,
        /** The notes were merged: the app says so once ([NotesMerge.MERGED_MESSAGE]). */
        val notesMerged: Boolean,
        /** The task the completion completes: as read, with the fields of the patch over it. Null without a read. */
        val completed: Task? = null,
        /** The repeat has reached its end (21.13): it is turned off first ([RepeatRules.REPEAT_OFF]), then [patch] goes. */
        val turnsRepeatOff: Boolean = false,
        /** What becomes of Pro's repeat rule once the server has the completion. */
        val rule: RuleChange = RuleChange.Unchanged,
        /** After that, [RepeatRules.catchUpPatch] on the task the server returns. */
        val catchUp: Boolean = false,
    ) {
        val sendsNothing: Boolean get() = patch.isEmpty()
    }

    /**
     * Plans the send of [patch] (never holding the queue's own keys) to task [taskId]. [completedDue]
     * is the due date a completion of a repeating task holds, [notesBase] the notes a notes edit
     * started from, [pattern] the repeat pattern stored for the task (it counts only while it applies to
     * the task as read), [rule] Pro's repeat rule while Pro is on; with none of them nothing is read.
     * [unanswered]: this completion was sent before and may have arrived, so an occurrence completed
     * already was completed here, and the rule follows it all the same.
     *
     * A read that fails because the server cannot be reached throws, so the change waits in the
     * queue. Any other failed read throws when a completion needs it (the send's caller refuses or
     * keeps it, as before) and otherwise sends the notes as they are.
     */
    suspend fun plan(
        api: VikunjaApiService,
        taskId: Long,
        patch: JsonObject,
        completedDue: String?,
        notesBase: String?,
        pattern: RepeatPattern? = null,
        rule: RepeatRule? = null,
        unanswered: Boolean = false,
        time: TimeSource = SystemTimeSource,
    ): Plan {
        val checksNotes = notesBase != null && "description" in patch
        val countsDays = (pattern != null || rule != null) && completes(patch)
        if (completedDue == null && !checksNotes && !countsDays) return Plan(patch, null, completionSkipped = false, notesMerged = false)
        val server = try {
            api.getTask(taskId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (completedDue != null || countsDays || isRetriableNetworkError(e)) throw e
            return Plan(patch, null, completionSkipped = false, notesMerged = false)
        }
        var out = patch
        val skipped = completedDue != null &&
            RepeatCompletion.decide(completedDue, server) == RepeatCompletion.Decision.SKIP
        if (skipped) out = RepeatCompletion.withoutCompletion(out)
        var completed: Task? = null
        var turnsRepeatOff = false
        var change: RuleChange = RuleChange.Unchanged
        var catchUp = false
        if (completes(out)) {
            // Counted from the task as it is, with what this patch changes over it (section 27.4).
            val task = taskWith(server, out).also { completed = it }
            // A task already done is not completed again, so its rule stays as it is.
            val plan = rule?.takeUnless { server.done }?.let { RepeatRules.completionPlan(task, it, time.now(), time.zone(), pattern) }
            if (plan != null) {
                turnsRepeatOff = plan.rule == RuleChange.Removed
                // The repeat is gone already (turned off by an earlier attempt, or elsewhere): so is its end.
                change = if (RepeatRules.repeats(task)) plan.rule else RuleChange.Removed
                catchUp = plan.catchUp
            }
            if (turnsRepeatOff) {
                out = JsonObject(out - RepeatRules.REPEAT_OFF.keys)
            } else if (!server.done) {
                RepeatPatterns.completion(task, pattern, time.now(), time.zone())?.let { dates ->
                    out = JsonObject(RepeatCompletion.withoutCompletion(out) + dates)
                }
            }
        } else if (skipped && unanswered && rule != null) {
            val task = taskWith(server, JsonObject(patch + ("due_date" to JsonPrimitive(completedDue)))).also { completed = it }
            val plan = RepeatRules.completionPlan(task, rule, time.now(), time.zone(), pattern)
            change = if (RepeatRules.repeats(task)) plan.rule as? RuleChange.Set ?: RuleChange.Unchanged else RuleChange.Removed
            catchUp = plan.catchUp
        }
        var merged = false
        if (checksNotes) {
            val decision = NotesMerge.decideNotesSave(notesBase, descriptionOf(out), server.description)
            out = NotesMerge.applyTo(out, decision)
            merged = decision is NotesMerge.Decision.Merge
        }
        return Plan(out, server, skipped, merged, completed, turnsRepeatOff, change, catchUp)
    }

    /** Whether [patch] completes its task. */
    fun completes(patch: JsonObject): Boolean = (patch["done"] as? JsonPrimitive)?.booleanOrNull == true

    /** The dates and the repeat of [server] with the fields of [patch] over them. */
    private fun taskWith(server: TaskDto, patch: JsonObject): Task {
        fun text(key: String, value: String) = if (key in patch) (patch[key] as? JsonPrimitive)?.contentOrNull.orEmpty() else value
        return Task(
            id = server.id,
            title = server.title,
            dueDate = text("due_date", server.dueDate),
            startDate = text("start_date", server.startDate),
            endDate = text("end_date", server.endDate),
            repeatAfter = (patch["repeat_after"] as? JsonPrimitive)?.longOrNull ?: server.repeatAfter,
            repeatMode = (patch["repeat_mode"] as? JsonPrimitive)?.intOrNull ?: server.repeatMode,
            reminders = (patch["reminders"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.map {
                TaskReminder(
                    reminder = (it["reminder"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                    relativePeriod = (it["relative_period"] as? JsonPrimitive)?.longOrNull ?: 0,
                    relativeTo = (it["relative_to"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                )
            } ?: server.reminders.orEmpty().map { TaskReminder(it.reminder.orEmpty(), it.relativePeriod, it.relativeTo.orEmpty()) },
        )
    }

    private fun descriptionOf(patch: JsonObject): String? {
        val value = patch["description"] ?: return null
        if (value is JsonNull) return null
        return (value as? JsonPrimitive)?.content
    }
}
