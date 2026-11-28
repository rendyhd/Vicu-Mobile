package com.rendyhd.vicu.ui.components.collab

import androidx.compose.runtime.Composable
import com.rendyhd.vicu.domain.model.User
import com.rendyhd.vicu.domain.model.toCollabUser
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.collab_assigned_list
import com.rendyhd.vicu.resources.collab_assigned_to
import com.rendyhd.vicu.resources.collab_visible_to_many
import com.rendyhd.vicu.resources.collab_visible_to_one
import com.rendyhd.vicu.resources.collab_you
import com.rendyhd.vicu.resources.collab_you_in_sentence
import com.rendyhd.vicu.resources.editor_assign
import com.rendyhd.vicu.util.Collaboration
import org.jetbrains.compose.resources.stringResource

// The words about people on screen. The contract's English is in util/Collaboration.kt
// (nameList, assignedLabel, assignChipLabel, visibleToText), pinned by the collaboration vectors;
// these say the same in the reader's language. Names are listed with ", " as the desktop does.

@Composable
private fun names(people: List<User>, me: Long?, you: String): String =
    Collaboration.namesOf(people.map { it.toCollabUser() }, me, you).joinToString(", ")

/** "You, Maya": the names, you first. */
@Composable
fun collabNameList(people: List<User>, me: Long?): String = names(people, me, stringResource(Res.string.collab_you))

/** The accessible name of a row's avatars: "Assigned to you, Maya"; empty when nobody is assigned. */
@Composable
fun assignedText(people: List<User>, me: Long?): String =
    if (people.isEmpty()) "" else stringResource(Res.string.collab_assigned_to, names(people, me, stringResource(Res.string.collab_you_in_sentence)))

/** The accessible name of the Assign chip: "Assigned: You, Maya", or "Assign" when nobody is assigned. */
@Composable
fun assignChipText(people: List<User>, me: Long?): String =
    if (people.isEmpty()) stringResource(Res.string.editor_assign) else stringResource(Res.string.collab_assigned_list, collabNameList(people, me))

/** "Visible to you, Maya and Sam"; empty when there is nobody. */
@Composable
fun visibleToText(people: List<User>, me: Long?): String {
    val names = Collaboration.namesOf(people.map { it.toCollabUser() }, me, stringResource(Res.string.collab_you_in_sentence))
    return when (names.size) {
        0 -> ""
        1 -> stringResource(Res.string.collab_visible_to_one, names[0])
        else -> stringResource(
            Res.string.collab_visible_to_many,
            names.dropLast(1).joinToString(", "),
            names.last(),
        )
    }
}
