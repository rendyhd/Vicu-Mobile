package com.rendyhd.vicu.voice

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.speech.LocalSpeechEvent
import com.rendyhd.vicu.speech.LocalSpeechState
import com.rendyhd.vicu.speech.SpeechRecording
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class Recording : SpeechRecording {
    override val state = MutableStateFlow(LocalSpeechState())
    private val channel = Channel<LocalSpeechEvent>(Channel.UNLIMITED)
    override val events = channel.receiveAsFlow()
    val transcript = CompletableDeferred<String>()
    var cancelled = false

    override suspend fun start(): Boolean = true

    override suspend fun finish(): String {
        channel.close()
        return transcript.await()
    }

    override fun cancel() {
        cancelled = true
        channel.close()
        if (!transcript.isCompleted) transcript.complete("")
    }

    fun said(text: String) {
        channel.trySend(LocalSpeechEvent.SpeechStarted)
        state.update { it.copy(text = text) }
        channel.trySend(LocalSpeechEvent.Paused)
        transcript.complete(text)
    }
}

private class Cues : AssistantCues {
    val heard = mutableListOf<String>()

    override fun listening() {
        heard += "listening"
    }

    override fun added(readBack: String?) {
        heard += "added:${readBack.orEmpty()}"
    }

    override fun nothing() {
        heard += "nothing"
    }

    override fun release() {
        heard += "release"
    }
}

/** The assistant button: how a press starts, locked or not, and what the card and the tones do. */
@OptIn(ExperimentalCoroutinesApi::class)
class AssistantButtonTest {
    private val prefs = AssistantButtonPrefs()

    @Test
    fun lockedItListensOnlyWithALocalModelAndTheMicrophone() {
        assertEquals(AssistantStart.LISTEN, AssistantButton.start(locked = true, prefs, localModel = true, micGranted = true))
        assertEquals(AssistantStart.UNLOCK_FIRST, AssistantButton.start(locked = true, prefs, localModel = false, micGranted = true))
        assertEquals(AssistantStart.UNLOCK_FIRST, AssistantButton.start(locked = true, prefs, localModel = true, micGranted = false))
        val off = prefs.copy(overLockScreen = false)
        assertEquals(AssistantStart.UNLOCK_FIRST, AssistantButton.start(locked = true, off, localModel = true, micGranted = true))
    }

    @Test
    fun lockedAPressAlwaysAddsATaskEvenWhenSetToTalkToAsk() {
        val talk = prefs.copy(press = AssistantPress.TALK_TO_ASK)
        assertEquals(AssistantStart.LISTEN, AssistantButton.start(locked = true, talk, localModel = true, micGranted = true))
        assertEquals(AssistantStart.TALK_TO_ASK, AssistantButton.start(locked = false, talk, localModel = true, micGranted = true))
    }

    @Test
    fun unlockedWithoutALocalModelTheSystemSpeechScreenHearsIt() {
        assertEquals(AssistantStart.SYSTEM_SPEECH, AssistantButton.start(locked = false, prefs, localModel = false, micGranted = false))
        // The microphone is asked for on the way (unlocked only).
        assertEquals(AssistantStart.LISTEN, AssistantButton.start(locked = false, prefs, localModel = true, micGranted = false))
    }

    @Test
    fun unknownPressValuesReadAsAddATask() {
        assertEquals(AssistantPress.ADD_TASK, AssistantPress.of(null))
        assertEquals(AssistantPress.ADD_TASK, AssistantPress.of("hotword"))
        assertEquals(AssistantPress.TALK_TO_ASK, AssistantPress.of("talk_to_ask"))
    }

    private val added = mutableListOf<String>()
    private var undone = 0

    private fun TestScope.capture(recording: Recording, cues: Cues, fails: Boolean = false) = AssistantCapture(
        scope = backgroundScope,
        newRecording = { recording },
        add = { text ->
            added += text
            if (fails) {
                AssistantAdd.Failed(UiText.Raw("Sign in to Vicu first."))
            } else {
                AssistantAdd.Added(text, UiText.Raw("Inbox"), "Tomorrow 9:00", 7, "Added: $text", undo = { undone++ })
            }
        },
        cues = cues,
        micFailed = UiText.Raw("Could not listen."),
    ).also {
        it.start()
        runCurrent()
    }

    @Test
    fun aTaskSaidIsAddedWithBothTonesAndTheCardClosesAfterThreeSeconds() = runTest {
        val recording = Recording()
        val cues = Cues()
        val capture = capture(recording, cues)
        assertIs<AssistantCardState.Listening>(capture.state.value)
        assertEquals(listOf("listening"), cues.heard)

        recording.said("Call the dentist tomorrow at nine")
        runCurrent()
        assertEquals(listOf("Call the dentist tomorrow at nine"), added)
        val card = assertIs<AssistantCardState.Added>(capture.state.value)
        assertEquals("Tomorrow 9:00", card.due)
        assertEquals(listOf("listening", "added:Added: Call the dentist tomorrow at nine"), cues.heard)

        advanceTimeBy(AssistantButton.ADDED_CLOSE_MS - 1)
        runCurrent()
        assertIs<AssistantCardState.Added>(capture.state.value)
        advanceTimeBy(2)
        runCurrent()
        assertNull(capture.state.value)
        assertEquals("release", cues.heard.last())
    }

    @Test
    fun nothingHeardAddsNothingWithTheLowTone() = runTest {
        val recording = Recording()
        val cues = Cues()
        val capture = capture(recording, cues)
        capture.done()
        recording.transcript.complete("  ")
        runCurrent()
        assertTrue(added.isEmpty())
        assertEquals(AssistantCardState.NotCaught, capture.state.value)
        assertEquals(listOf("listening", "nothing"), cues.heard)
    }

    @Test
    fun tryAgainListensOnceMore() = runTest {
        val first = Recording()
        val cues = Cues()
        var next = first
        val capture = AssistantCapture(backgroundScope, { next }, { AssistantAdd.Failed(UiText.Raw("x")) }, cues, UiText.Raw("m"))
        capture.start()
        runCurrent()
        capture.done()
        first.transcript.complete("")
        runCurrent()
        assertEquals(AssistantCardState.NotCaught, capture.state.value)
        next = Recording()
        capture.start()
        runCurrent()
        assertIs<AssistantCardState.Listening>(capture.state.value)
        // The earlier "Didn't catch that" no longer closes the card.
        advanceTimeBy(AssistantButton.NOTICE_CLOSE_MS + 1)
        runCurrent()
        assertIs<AssistantCardState.Listening>(capture.state.value)
    }

    @Test
    fun undoTakesTheTaskAwayAndClosesTheCard() = runTest {
        val recording = Recording()
        val capture = capture(recording, Cues())
        recording.said("Buy milk")
        runCurrent()
        capture.undo()
        runCurrent()
        assertEquals(1, undone)
        assertNull(capture.state.value)
        capture.undo()
        runCurrent()
        assertEquals(1, undone, "once")
    }

    @Test
    fun cancelWhileListeningAddsNothing() = runTest {
        val recording = Recording()
        val capture = capture(recording, Cues())
        assertTrue(capture.listening)
        capture.cancel()
        runCurrent()
        assertTrue(recording.cancelled)
        assertTrue(added.isEmpty())
        assertNull(capture.state.value)
    }

    @Test
    fun aFailedAddSaysWhyWithTheLowTone() = runTest {
        val recording = Recording()
        val cues = Cues()
        val capture = capture(recording, cues, fails = true)
        recording.said("Buy milk")
        runCurrent()
        assertEquals(AssistantCardState.Failed(UiText.Raw("Sign in to Vicu first.")), capture.state.value)
        assertEquals("nothing", cues.heard.last())
    }
}
