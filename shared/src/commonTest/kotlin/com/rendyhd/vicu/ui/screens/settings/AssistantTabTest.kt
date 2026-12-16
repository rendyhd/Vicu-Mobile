package com.rendyhd.vicu.ui.screens.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class AssistantTabTest {
    @Test
    fun hearingItemIndexMatchesVisibleItemsBeforeSpeechHeader() {
        assertEquals(
            4,
            assistantHearingItemIndex(hasProvider = false, separateAsk = false, dictationOn = false, talkOn = false),
        )
        assertEquals(
            4,
            assistantHearingItemIndex(hasProvider = false, separateAsk = true, dictationOn = true, talkOn = true),
        )
        assertEquals(
            17,
            assistantHearingItemIndex(hasProvider = true, separateAsk = false, dictationOn = false, talkOn = false),
        )
        assertEquals(
            18,
            assistantHearingItemIndex(hasProvider = true, separateAsk = true, dictationOn = false, talkOn = false),
        )
        assertEquals(
            19,
            assistantHearingItemIndex(hasProvider = true, separateAsk = true, dictationOn = true, talkOn = false),
        )
        assertEquals(
            20,
            assistantHearingItemIndex(hasProvider = true, separateAsk = true, dictationOn = true, talkOn = true),
        )
    }
}
