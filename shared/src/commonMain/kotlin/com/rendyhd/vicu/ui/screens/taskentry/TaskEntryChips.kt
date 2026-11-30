package com.rendyhd.vicu.ui.screens.taskentry

import com.rendyhd.vicu.location.PlaceMatch
import com.rendyhd.vicu.util.parser.ParseResult
import com.rendyhd.vicu.util.parser.TokenType
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.entry_chip_labels_count
import com.rendyhd.vicu.resources.entry_chip_no_such_project
import com.rendyhd.vicu.resources.picker_priority_high
import com.rendyhd.vicu.resources.picker_priority_low
import com.rendyhd.vicu.resources.picker_priority_medium
import com.rendyhd.vicu.resources.picker_priority_urgent

// The words on the chips of the new-task sheet (design review 3.6): a chip shows the value in
// words, whether it came from the typed text or from the chip's own picker. The date phrase is
// DateDisplay's chip context and is built where the zone and the clock are known (the sheet).

/** "Low", "Medium", "High" or "Urgent"; null for no priority. */
internal fun entryPriorityName(priority: Int): UiText? = when (priority) {
    0 -> null
    1 -> UiText.Res(Res.string.picker_priority_low)
    2 -> UiText.Res(Res.string.picker_priority_medium)
    3 -> UiText.Res(Res.string.picker_priority_high)
    4 -> UiText.Res(Res.string.picker_priority_urgent)
    else -> UiText.Raw("P$priority") // i18n-ignore: Vikunja's own priority number
}

/**
 * The project chip: the project that will get the task. A project the text names that does not
 * exist says so once the word is finished; while the caret is still in it ("#Per" at the end of
 * the text) the name may be unfinished, so the chip shows the project the task will go to.
 */
internal fun entryProjectChipLabel(
    fields: EntryFields,
    projectTitle: String,
    title: String,
    parsed: ParseResult?,
): UiText {
    val name = fields.parsedProjectName
    if (!fields.projectNotFound || name == null) return UiText.Raw(projectTitle)
    val token = parsed?.tokens?.firstOrNull { it.type == TokenType.PROJECT }
    val open = token != null && title.substring(token.end.coerceIn(0, title.length)).isEmpty()
    return if (open) UiText.Raw(name) else UiText.Res(Res.string.entry_chip_no_such_project, name)
}

/**
 * The labels chip: the labels picked by hand and the ones the text names (each once, in that order),
 * in words. Null when there are none (the chip then says "Labels"). One or two names are listed,
 * more are counted.
 */
internal fun entryLabelsWords(pickedTitles: List<String>, parsedNames: List<String>): UiText? {
    val seen = HashSet<String>()
    val all = (pickedTitles + parsedNames).filter { seen.add(it.lowercase()) }
    return when {
        all.isEmpty() -> null
        all.size <= 2 -> UiText.Raw(all.joinToString(", "))
        else -> UiText.Plural(Res.plurals.entry_chip_labels_count, all.size)
    }
}

/** The place chip: "Arrive: Home" or "Leave: Work", as the reminder shows everywhere else. */
internal fun entryPlaceChipLabel(match: PlaceMatch): UiText = entryPlaceLabel(match.place.name, match.trigger)
