package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.data.mapper.TaskMapper
import com.rendyhd.vicu.data.remote.api.TaskDto
import com.rendyhd.vicu.data.remote.api.VikunjaApiService
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.util.Logger
import com.rendyhd.vicu.util.SystemTimeSource
import com.rendyhd.vicu.util.TimeSource
import com.rendyhd.vicu.util.isRetriableNetworkError
import com.rendyhd.vicu.util.mayHaveReachedServer
import com.rendyhd.vicu.util.pro.RepeatRules
import com.rendyhd.vicu.util.pro.RuleChange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Sends a change that may complete a repeating task, at once ([TaskRepositoryImpl]) or from the
 * queue (the sync engine), with everything around it: the read and the two-device rule (contract
 * 7.5), the next dates of set days (27.4) and Pro's repeat rule (21.13), whose count goes down when
 * the server has the completion and never when it is queued, so it goes down once.
 */
class CompletionSender(
    private val api: VikunjaApiService,
    private val taskMapper: TaskMapper,
    private val repeatRules: RepeatRuleStore?,
    private val repeatPatterns: RepeatPatternPreferences?,
    private val completed: CompletedRepeats,
    private val time: TimeSource = SystemTimeSource,
) {
    /**
     * What is known about the earlier sends of one completion. [unanswered]: one may have reached the
     * server without an answer, so the rule still has to follow it. A queued change keeps it
     * (`RepeatCompletion.UNANSWERED_KEY`); [send] updates it, also when it throws.
     */
    class Attempt(var unanswered: Boolean = false)

    class Sent(
        /** The task as the server holds it now. */
        val task: TaskDto,
        /** Another device completed this occurrence already: the completion was not sent. */
        val skipped: Boolean,
        val notesMerged: Boolean,
        /** Catching up could not be sent now: [task] shows it already and the caller queues it. */
        val unsent: JsonObject?,
    )

    /**
     * Sends [patch] to [taskId]. [before] is the task as the app held it, for Undo; without it the
     * task as read counts. Throws as the request does, so the caller queues or refuses.
     */
    suspend fun send(
        taskId: Long,
        patch: JsonObject,
        completedDue: String?,
        notesBase: String?,
        attempt: Attempt,
        before: Task? = null,
    ): Sent {
        val completes = TaskSendCheck.completes(patch)
        val pattern = if (completes) repeatPatterns?.stored(taskId) else null
        val rule = if (completes) repeatRules?.of(taskId) else null
        val plan = TaskSendCheck.plan(api, taskId, patch, completedDue, notesBase, pattern, rule, attempt.unanswered, time)
        // Whether it repeats is the server's word: a repeat removed elsewhere must not come back with Undo.
        val start = plan.completed?.let { read ->
            before?.copy(repeatAfter = read.repeatAfter, repeatMode = read.repeatMode) ?: read
        } ?: before
        if (plan.turnsRepeatOff) {
            api.updateTask(taskId, RepeatRules.REPEAT_OFF)
            // From here on the server no longer knows the repeat, also when the completion has to wait.
            start?.let { completed.note(it, it.copy(done = true, repeatAfter = 0, repeatMode = 0), rule = null) }
        }
        val answer = try {
            if (plan.sendsNothing && plan.server != null) plan.server else api.updateTask(taskId, plan.patch)
        } catch (e: Exception) {
            if (rule != null && (e is CancellationException || mayHaveReachedServer(e))) attempt.unanswered = true
            if (plan.turnsRepeatOff && e !is CancellationException && !isRetriableNetworkError(e)) turnRepeatOn(taskId, plan.completed)
            throw e
        }
        if (!completes) return Sent(answer, plan.completionSkipped, plan.notesMerged, unsent = null)
        // The completion is on the server: what follows it is not to be left half done.
        return withContext(NonCancellable) {
            val undo = if (rule != null) repeatRules?.apply(taskId, rule, plan.rule) else null
            attempt.unanswered = false
            var task = answer
            var unsent: JsonObject? = null
            if (plan.catchUp && rule != null) {
                val zone = time.zone()
                val today = time.now().toLocalDateTime(zone).date
                val moves = answer.takeUnless { it.done }?.let { RepeatRules.catchUpPatch(it.toTask(), today, rule.until, zone, pattern) }
                if (moves != null) {
                    try {
                        task = api.updateTask(taskId, moves)
                    } catch (e: Exception) {
                        if (isRetriableNetworkError(e)) {
                            unsent = moves
                            task = answer.withDates(moves)
                        } else {
                            Logger.w(TAG, "Task $taskId: could not move it to the next day to come: ${e.message}")
                        }
                    }
                }
            }
            // A skipped completion that was not this device's changed nothing Undo could put back.
            if (start != null && (!plan.completionSkipped || undo != null)) completed.note(start, task.toTask(), undo)
            Sent(task, plan.completionSkipped, plan.notesMerged, unsent)
        }
    }

    /** The server refused the completion after the repeat went off: the task is to stay as it was. */
    private suspend fun turnRepeatOn(taskId: Long, task: Task?) {
        if (task == null) return
        try {
            api.updateTask(
                taskId,
                JsonObject(mapOf("repeat_after" to JsonPrimitive(task.repeatAfter), "repeat_mode" to JsonPrimitive(task.repeatMode))),
            )
            completed.forget(taskId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(TAG, "Task $taskId: could not turn its repeat on again: ${e.message}")
        }
    }

    private fun TaskDto.toTask(): Task = with(taskMapper) { toEntity().toDomain() }

    /** The task with the dates of a catching-up patch that waits. */
    private fun TaskDto.withDates(patch: JsonObject): TaskDto = copy(
        dueDate = patch.text("due_date") ?: dueDate,
        startDate = patch.text("start_date") ?: startDate,
        endDate = patch.text("end_date") ?: endDate,
    )

    private fun JsonObject.text(key: String): String? = (get(key) as? JsonPrimitive)?.content

    private companion object {
        const val TAG = "CompletionSender"
    }
}
