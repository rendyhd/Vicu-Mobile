package com.rendyhd.vicu.ui.screens.taskdetail

import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.picker_priority_do_now
import com.rendyhd.vicu.resources.picker_priority_high
import com.rendyhd.vicu.resources.picker_priority_low
import com.rendyhd.vicu.resources.picker_priority_medium
import com.rendyhd.vicu.resources.picker_priority_urgent
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.StringResource

/** The name of a priority level, or null for none (0) and for numbers outside Vikunja's range. */
fun priorityNameRes(priority: Int): StringResource? = when (priority) {
    1 -> Res.string.picker_priority_low
    2 -> Res.string.picker_priority_medium
    3 -> Res.string.picker_priority_high
    4 -> Res.string.picker_priority_urgent
    5 -> Res.string.picker_priority_do_now
    else -> null
}

/** [priorityNameRes] in the language in use. */
@Composable
fun priorityName(priority: Int): String? = priorityNameRes(priority)?.let { stringResource(it) }

private val LINE_BREAK = Regex("\r\n|\r|\n")

/** A title is one line: every line break (typed or pasted) becomes a space. */
fun String.withoutLineBreaks(): String = if ('\n' in this || '\r' in this) replace(LINE_BREAK, " ") else this
