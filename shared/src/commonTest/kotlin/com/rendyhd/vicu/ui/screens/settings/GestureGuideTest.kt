package com.rendyhd.vicu.ui.screens.settings

import com.rendyhd.vicu.data.local.SwipeAction
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_complete
import com.rendyhd.vicu.resources.task_swipe_description_delete
import com.rendyhd.vicu.resources.task_swipe_word_schedule
import com.rendyhd.vicu.resources.task_swipe_word_urgent
import com.rendyhd.vicu.ui.components.task.SwipeActions
import kotlin.test.Test
import kotlin.test.assertEquals

class GestureGuideTest {

    @Test
    fun `every swipe action has its own name and text`() {
        val names = SwipeAction.entries.map { SwipeActions.name(it) }
        val texts = SwipeAction.entries.map { SwipeActions.description(it) }
        assertEquals(SwipeAction.entries.size, names.toSet().size)
        assertEquals(SwipeAction.entries.size, texts.toSet().size)
    }

    @Test
    fun `every action but nothing has a word behind the row`() {
        for (action in SwipeAction.entries) {
            assertEquals(action == SwipeAction.NONE, SwipeActions.word(action) == UiText.Raw(""), action.name)
        }
        // The words the swipe showed before the actions could be chosen.
        assertEquals(UiText.Res(Res.string.common_complete), SwipeActions.word(SwipeAction.COMPLETE))
        assertEquals(UiText.Res(Res.string.task_swipe_word_schedule), SwipeActions.word(SwipeAction.CHOOSE_WHEN))
        assertEquals(UiText.Res(Res.string.task_swipe_word_urgent), SwipeActions.word(SwipeAction.URGENT))
    }

    @Test
    fun `the delete text says when it asks first`() {
        // The wording is in the catalog: "Confirm before deleting" and "subtasks".
        assertEquals(UiText.Res(Res.string.task_swipe_description_delete), SwipeActions.description(SwipeAction.DELETE))
    }
}
