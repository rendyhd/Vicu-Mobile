package com.rendyhd.vicu.ui.screens.taskdetail

import com.rendyhd.vicu.data.repository.ProCapture
import com.rendyhd.vicu.domain.model.Label
import com.rendyhd.vicu.domain.model.Project
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.util.DueDates
import com.rendyhd.vicu.util.RecurrenceValue
import com.rendyhd.vicu.util.RepeatPatterns
import com.rendyhd.vicu.util.TimeBlocks
import com.rendyhd.vicu.util.parser.ParseResult
import com.rendyhd.vicu.util.parser.TokenType
import com.rendyhd.vicu.util.parser.recurrenceToVikunja
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.JsonObject

internal data class TaskEditShortcutResult(
    val task: Task,
    val labelNames: List<String>,
    val proPromise: JsonObject? = null,
    val proEstimate: Int? = null,
    /** The repeat the text names, with its set days (contract section 27); null when it names none. */
    val repeat: RecurrenceValue? = null,
)

/**
 * Applies title shortcuts to an existing task while leaving manually edited fields alone. A parsed
 * date is stored date-only unless the text named a time; [zone] is the device's current zone.
 * With Pro on ([pro]), `starts monday` sets a lone start date (not over a block), `!flag` flags
 * the task, `~30m` records an estimate and `Jan:` adds that person's label and promise; with Pro
 * off nothing of it is read.
 */
internal fun applyTaskEditShortcuts(
    task: Task,
    parseResult: ParseResult,
    projects: List<Project>,
    zone: TimeZone,
    manuallyEditedTypes: Set<TokenType> = emptySet(),
    pro: ProCapture = ProCapture.OFF,
    knownLabels: List<Label> = emptyList(),
): TaskEditShortcutResult {
    var updated = task.copy(title = parseResult.title)

    if (TokenType.DATE !in manuallyEditedTypes) {
        parseResult.dueDate?.let { dueDate ->
            updated = updated.copy(
                dueDate = DueDates.fromParsed(dueDate, parseResult.dueDateHasTime, zone).toString(),
            )
        }
        // "at 4pm for 30m" makes a time block, which holds the time.
        parseResult.block?.let { block ->
            updated = updated.copy(
                startDate = block.start.toInstant(zone).toString(),
                endDate = block.end.toInstant(zone).toString(),
            )
        }
    }

    if (TokenType.PRIORITY !in manuallyEditedTypes) {
        parseResult.priority?.let { priority ->
            updated = updated.copy(priority = priority)
        }
    }

    if (TokenType.PROJECT !in manuallyEditedTypes) {
        parseResult.project?.let { projectName ->
            projects.firstOrNull { it.title.equals(projectName, ignoreCase = true) }
                ?.let { project -> updated = updated.copy(projectId = project.id) }
        }
    }

    val repeat = parseResult.recurrence?.takeIf { TokenType.RECURRENCE !in manuallyEditedTypes }?.let { recurrence ->
        recurrenceToVikunja(recurrence).let {
            RecurrenceValue(it.repeatAfter, it.repeatMode, recurrence.pattern?.let(RepeatPatterns::stored))
        }
    }
    if (repeat != null) updated = updated.copy(repeatAfter = repeat.repeatAfter, repeatMode = repeat.repeatMode)

    if (TokenType.START !in manuallyEditedTypes) {
        // A block holds the start already (decision 17): a start date never goes over one.
        pro.startDateOf(parseResult, zone)?.let { start ->
            if (!TimeBlocks.isBlock(updated.startDate, updated.endDate, zone)) updated = updated.copy(startDate = start)
        }
    }
    if (TokenType.FLAG !in manuallyEditedTypes && pro.flagOf(parseResult)) {
        updated = updated.copy(isFavorite = true)
    }
    val person = if (TokenType.PERSON !in manuallyEditedTypes) {
        pro.personLabelOf(parseResult)?.let { id -> pro.people.firstOrNull { it.id == id }?.title }
    } else {
        null
    }

    val labelNames = if (TokenType.LABEL in manuallyEditedTypes) {
        emptyList()
    } else {
        parseResult.labels.distinctBy { it.lowercase() }
    }
    val combinedLabels =
        if (person != null && labelNames.none { it.equals(person, ignoreCase = true) }) labelNames + person else labelNames

    val labelIdsForPromise = buildSet {
        task.labels.forEach { add(it.id) }
        pro.personLabelOf(parseResult)?.takeIf { TokenType.PERSON !in manuallyEditedTypes }?.let { add(it) }
        labelNames.forEach { name ->
            knownLabels.firstOrNull { it.title.equals(name, ignoreCase = true) }?.id?.let { add(it) }
        }
    }
    val proPromise = if (TokenType.PERSON !in manuallyEditedTypes) {
        pro.promiseOf(parseResult, labelIds = labelIdsForPromise)
    } else {
        null
    }
    val proEstimate = if (TokenType.ESTIMATE !in manuallyEditedTypes) {
        pro.estimateOf(parseResult)
    } else {
        null
    }

    return TaskEditShortcutResult(
        task = updated,
        labelNames = combinedLabels,
        proPromise = proPromise,
        proEstimate = proEstimate,
        repeat = repeat,
    )
}
