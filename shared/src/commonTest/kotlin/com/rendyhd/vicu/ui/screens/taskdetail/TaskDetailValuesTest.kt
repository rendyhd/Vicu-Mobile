package com.rendyhd.vicu.ui.screens.taskdetail

import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.picker_priority_do_now
import com.rendyhd.vicu.resources.picker_priority_high
import com.rendyhd.vicu.resources.picker_priority_low
import com.rendyhd.vicu.resources.picker_priority_medium
import com.rendyhd.vicu.resources.picker_priority_urgent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The detail screen's small text helpers. */
class TaskDetailValuesTest {

    @Test
    fun `priority names cover the whole range and nothing else`() {
        assertNull(priorityNameRes(0))
        assertEquals(Res.string.picker_priority_low, priorityNameRes(1))
        assertEquals(Res.string.picker_priority_medium, priorityNameRes(2))
        assertEquals(Res.string.picker_priority_high, priorityNameRes(3))
        assertEquals(Res.string.picker_priority_urgent, priorityNameRes(4))
        assertEquals(Res.string.picker_priority_do_now, priorityNameRes(5))
        assertNull(priorityNameRes(6))
    }

    @Test
    fun `line breaks in a title become spaces`() {
        assertEquals("Buy milk", "Buy\nmilk".withoutLineBreaks())
        assertEquals("Buy milk", "Buy\r\nmilk".withoutLineBreaks())
        assertEquals("Buy milk", "Buy\rmilk".withoutLineBreaks())
        assertEquals("one two three ", "one\ntwo\r\nthree\n".withoutLineBreaks())
        assertEquals("unchanged", "unchanged".withoutLineBreaks())
    }
}
