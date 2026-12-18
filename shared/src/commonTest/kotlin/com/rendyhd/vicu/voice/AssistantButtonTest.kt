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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class Recording(private val startSucceeds: Boolean = true) : SpeechRecording {
    override val state = MutableStateFlow(LocalSpeechState())
    private val channel = Channel<LocalSpeechEvent>(Channel.UNLIMITED)
    override val events = channel.receiveAsFlow()
    val transcript = CompletableDeferred<String>()
    var cancelled = false

    override suspend fun start(): Boolean = startSucceeds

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

    override fun stopSpeech() {
        heard += "stopSpeech"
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
    fun unlockReasonExplainsWhatIsMissingWhenOverLockScreenIsOn() {
        assertNull(AssistantButton.unlockReason(prefs, localSpeechAvailable = true, localModel = true, micGranted = true))
        assertEquals(
            AssistantUnlockReason.LOCAL_UNAVAILABLE,
            AssistantButton.unlockReason(prefs, localSpeechAvailable = false, localModel = false, micGranted = false),
        )
        assertEquals(
            AssistantUnlockReason.NEEDS_MODEL,
            AssistantButton.unlockReason(prefs, localSpeechAvailable = true, localModel = false, micGranted = false),
        )
        assertEquals(
            AssistantUnlockReason.NEEDS_MIC,
            AssistantButton.unlockReason(prefs, localSpeechAvailable = true, localModel = true, micGranted = false),
        )
        val off = prefs.copy(overLockScreen = false)
        assertNull(AssistantButton.unlockReason(off, localSpeechAvailable = false, localModel = false, micGranted = false))
        assertNull(AssistantButton.unlockReason(off, localSpeechAvailable = true, localModel = false, micGranted = true))
        assertNull(AssistantButton.unlockReason(off, localSpeechAvailable = true, localModel = true, micGranted = false))
    }

    @Test
    fun unlockReasonTextsAreDistinctResources() {
        val texts = AssistantUnlockReason.entries.map { AssistantTexts.unlockReason(it) }
        assertEquals(AssistantUnlockReason.entries.size, texts.distinct().size)
        texts.forEach { assertIs<UiText.Res>(it) }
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
        assertEquals(listOf("stopSpeech", "listening"), cues.heard)

        recording.said("Call the dentist tomorrow at nine")
        runCurrent()
        assertEquals(listOf("Call the dentist tomorrow at nine"), added)
        val card = assertIs<AssistantCardState.Added>(capture.state.value)
        assertEquals("Tomorrow 9:00", card.due)
        assertEquals(listOf("stopSpeech", "listening", "added:Added: Call the dentist tomorrow at nine"), cues.heard)

        advanceTimeBy(AssistantButton.ADDED_CLOSE_MS - 1)
        runCurrent()
        assertIs<AssistantCardState.Added>(capture.state.value)
        advanceTimeBy(2)
        runCurrent()
        assertNull(capture.state.value)
        // Natural auto-close releases the audio route without cutting off a read-back mid-sentence.
        assertEquals(listOf("stopSpeech", "listening", "added:Added: Call the dentist tomorrow at nine", "release"), cues.heard)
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
        assertEquals(listOf("stopSpeech", "listening", "nothing"), cues.heard)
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
    fun undoTakesTheTaskAwayStopsReadBackAndClosesTheCard() = runTest {
        val recording = Recording()
        val cues = Cues()
        val capture = capture(recording, cues)
        recording.said("Buy milk")
        runCurrent()
        capture.undo()
        runCurrent()
        assertEquals(1, undone)
        assertNull(capture.state.value)
        assertTrue(capture.isEnded)
        assertEquals(listOf("stopSpeech", "release"), cues.heard.takeLast(2))
        capture.undo()
        runCurrent()
        assertEquals(1, undone, "once")
    }

    @Test
    fun cancelWhileListeningAddsNothingAndStopsReadBack() = runTest {
        val recording = Recording()
        val cues = Cues()
        val capture = capture(recording, cues)
        assertTrue(capture.listening)
        capture.cancel()
        runCurrent()
        assertTrue(recording.cancelled)
        assertTrue(added.isEmpty())
        assertNull(capture.state.value)
        assertEquals(listOf("stopSpeech", "release"), cues.heard.takeLast(2))
    }

    @Test
    fun startAfterCloseDoesNotResurrectAClosedCapture() = runTest {
        var creations = 0
        val cues = Cues()
        val capture = AssistantCapture(
            scope = backgroundScope,
            newRecording = { creations++; Recording() },
            add = { AssistantAdd.Failed(UiText.Raw("x")) },
            cues = cues,
            micFailed = UiText.Raw("m"),
        )
        capture.close()
        assertTrue(capture.isEnded)
        capture.start()
        runCurrent()
        assertEquals(0, creations)
        assertNull(capture.state.value)
    }

    @Test
    fun failedRecordingStartClearsSessionAndAllowsRetry() = runTest {
        var next = Recording(startSucceeds = false)
        val cues = Cues()
        val capture = AssistantCapture(
            scope = backgroundScope,
            newRecording = { next },
            add = { text -> AssistantAdd.Added(text, UiText.Raw("Inbox"), null, 1, null, undo = {}) },
            cues = cues,
            micFailed = UiText.Raw("Could not listen."),
        )
        capture.start()
        runCurrent()
        assertEquals(AssistantCardState.Failed(UiText.Raw("Could not listen.")), capture.state.value)
        assertEquals(false, capture.listening)

        next = Recording(startSucceeds = true)
        capture.start()
        runCurrent()
        assertIs<AssistantCardState.Listening>(capture.state.value)
        next.said("Buy bread")
        runCurrent()
        assertIs<AssistantCardState.Added>(capture.state.value)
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

    @Test
    fun closeWhileListeningCancelsTheActiveRecording() = runTest {
        val recording = Recording()
        val cues = Cues()
        val capture = capture(recording, cues)
        assertTrue(capture.listening)
        capture.close()
        runCurrent()
        assertTrue(recording.cancelled)
        assertNull(capture.state.value)
        assertTrue(capture.isEnded)
        assertEquals("release", cues.heard.last())
    }

    @Test
    fun cancelWhilePreparingBeforeListenPreventsRecordingFromStarting() = runTest {
        val headsetReady = CompletableDeferred<Unit>()
        var recordingsCreated = 0
        val cues = Cues()
        val capture = AssistantCapture(
            scope = backgroundScope,
            newRecording = { recordingsCreated++; Recording() },
            add = { AssistantAdd.Failed(UiText.Raw("x")) },
            cues = cues,
            micFailed = UiText.Raw("m"),
            beforeListen = { headsetReady.await() },
        )
        capture.start()
        runCurrent()
        assertTrue(capture.isStarting)
        assertFalse(capture.listening)

        capture.cancel()
        assertFalse(capture.isStarting)
        assertTrue(capture.isEnded)
        headsetReady.complete(Unit)
        runCurrent()

        assertEquals(0, recordingsCreated)
        assertNull(capture.state.value)
        assertFalse("listening" in cues.heard)
    }

    @Test
    fun repeatedStartDuringBeforeListenStartsOnlyOnce() = runTest {
        val firstGate = CompletableDeferred<Unit>()
        val secondGate = CompletableDeferred<Unit>()
        var attempts = 0
        var recordingsCreated = 0
        val cues = Cues()
        val capture = AssistantCapture(
            scope = backgroundScope,
            newRecording = { recordingsCreated++; Recording() },
            add = { AssistantAdd.Failed(UiText.Raw("x")) },
            cues = cues,
            micFailed = UiText.Raw("m"),
            beforeListen = {
                if (++attempts == 1) firstGate.await() else secondGate.await()
            },
        )
        capture.start()
        runCurrent()
        assertTrue(capture.isStarting)

        capture.start()
        runCurrent()
        assertTrue(capture.isStarting, "cancelling the first attempt must not clear isStarting for the second")

        firstGate.complete(Unit)
        secondGate.complete(Unit)
        runCurrent()

        assertFalse(capture.isStarting)
        assertTrue(capture.listening)
        assertEquals(1, recordingsCreated)
        assertEquals(1, cues.heard.count { it == "listening" })
    }

    @Test
    fun listeningCueWaitsUntilRecordingActuallyStartsAndSkipsOnFailure() = runTest {
        val startGate = CompletableDeferred<Boolean>()
        val gated = object : SpeechRecording {
            override val state = MutableStateFlow(LocalSpeechState())
            private val channel = Channel<LocalSpeechEvent>(Channel.UNLIMITED)
            override val events = channel.receiveAsFlow()
            override suspend fun start(): Boolean = startGate.await()
            override suspend fun finish(): String = ""
            override fun cancel() {
                channel.close()
            }
        }
        val cues = Cues()
        val capture = AssistantCapture(
            scope = backgroundScope,
            newRecording = { gated },
            add = { AssistantAdd.Failed(UiText.Raw("x")) },
            cues = cues,
            micFailed = UiText.Raw("m"),
        )
        capture.start()
        runCurrent()
        assertTrue(capture.isStarting, "stays starting until recording.start() succeeds")
        assertNull(capture.state.value, "card does not claim Listening before mic opens")
        assertFalse("listening" in cues.heard, "tone and buzz do not fire before mic opens")

        startGate.complete(true)
        runCurrent()
        assertFalse(capture.isStarting)
        assertIs<AssistantCardState.Listening>(capture.state.value)
        assertEquals(listOf("stopSpeech", "listening"), cues.heard)
        capture.close()

        val failedCues = Cues()
        val failingCapture = AssistantCapture(
            scope = backgroundScope,
            newRecording = { Recording(startSucceeds = false) },
            add = { AssistantAdd.Failed(UiText.Raw("x")) },
            cues = failedCues,
            micFailed = UiText.Raw("Could not listen."),
        )
        failingCapture.start()
        runCurrent()
        assertFalse("listening" in failedCues.heard, "a failed start must not play the rising listening cue")
        assertEquals(listOf("stopSpeech", "nothing"), failedCues.heard)
    }
}
