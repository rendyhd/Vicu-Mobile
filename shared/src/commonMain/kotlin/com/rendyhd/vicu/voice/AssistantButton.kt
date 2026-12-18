package com.rendyhd.vicu.voice

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.assistant_read_back
import com.rendyhd.vicu.resources.assistant_read_back_due
import com.rendyhd.vicu.resources.assistant_unlock_local_unavailable
import com.rendyhd.vicu.resources.assistant_unlock_needs_mic
import com.rendyhd.vicu.resources.assistant_unlock_needs_model
import com.rendyhd.vicu.resources.nav_inbox
import com.rendyhd.vicu.resources.voice_could_not_listen
import com.rendyhd.vicu.speech.SpeechRecording
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What a press of the assistant button does while the phone is unlocked (locked, it always adds a task). */
enum class AssistantPress(val key: String) {
    ADD_TASK("add_task"),
    TALK_TO_ASK("talk_to_ask"),
    ;

    companion object {
        fun of(key: String?): AssistantPress = entries.firstOrNull { it.key == key } ?: ADD_TASK
    }
}

/**
 * Vicu as the phone's digital assistant app (Android; Settings, Input, Assistant button), per device:
 * what a press does, whether it works over the lock screen, the tones, the buzz and the read-back.
 */
data class AssistantButtonPrefs(
    val press: AssistantPress = AssistantPress.ADD_TASK,
    val overLockScreen: Boolean = true,
    val tones: Boolean = true,
    val vibrate: Boolean = true,
    /** "Added: Call the dentist, tomorrow 9:00" read aloud, and only through headphones. */
    val readBack: Boolean = false,
)

/** How a press of the assistant button starts. */
enum class AssistantStart {
    /** The card listens with the local speech model (over the lock screen too). */
    LISTEN,

    /** The system speech screen hears the task (unlocked, no local model). */
    SYSTEM_SPEECH,

    /** Ask opens with the microphone on (unlocked only). */
    TALK_TO_ASK,

    /** Locked, and it cannot listen there: the phone asks for an unlock and the press starts again. */
    UNLOCK_FIRST,
}

/**
 * Why a press over the lock screen had to ask for an unlock first while [AssistantButtonPrefs.overLockScreen]
 * is on. Shown after the unlock so the person knows what is missing rather than seeing a silent PIN prompt.
 */
enum class AssistantUnlockReason {
    /** On-device speech cannot run on this device. */
    LOCAL_UNAVAILABLE,

    /** No local speech model is downloaded and selected. */
    NEEDS_MODEL,

    /** The microphone permission is not granted (or a one-time grant expired). */
    NEEDS_MIC,
}

object AssistantButton {
    /**
     * Over the lock screen only a task can be added, and only with the local model and the
     * microphone already allowed: the system speech screen and the permission prompt cannot open
     * there. Unlocked, [AssistantButtonPrefs.press] decides; without a local model the system speech
     * screen hears the task.
     */
    fun start(locked: Boolean, prefs: AssistantButtonPrefs, localModel: Boolean, micGranted: Boolean): AssistantStart = when {
        locked -> if (prefs.overLockScreen && localModel && micGranted) AssistantStart.LISTEN else AssistantStart.UNLOCK_FIRST
        prefs.press == AssistantPress.TALK_TO_ASK -> AssistantStart.TALK_TO_ASK
        localModel -> AssistantStart.LISTEN
        else -> AssistantStart.SYSTEM_SPEECH
    }

    /**
     * Explains why a locked press could not listen over the lock screen, or null when lock-screen
     * use is turned off or every requirement is met.
     */
    fun unlockReason(
        prefs: AssistantButtonPrefs,
        localSpeechAvailable: Boolean,
        localModel: Boolean,
        micGranted: Boolean,
    ): AssistantUnlockReason? = when {
        !prefs.overLockScreen -> null
        !localSpeechAvailable -> AssistantUnlockReason.LOCAL_UNAVAILABLE
        !localModel -> AssistantUnlockReason.NEEDS_MODEL
        !micGranted -> AssistantUnlockReason.NEEDS_MIC
        else -> null
    }

    /** The card closes this long after "Added to Inbox". */
    const val ADDED_CLOSE_MS = 3_000L

    /** "Didn't catch that" and a failure stay a little longer, so Try again can be reached. */
    const val NOTICE_CLOSE_MS = 4_000L
}

/** What the assistant's card shows. */
sealed interface AssistantCardState {
    data class Listening(val voice: VoiceAddState) : AssistantCardState

    /** [place] is "Inbox" or the project's name; [due] the chip's date text, null without one. */
    data class Added(val title: String, val place: UiText, val due: String?, val taskId: Long) : AssistantCardState

    /** Nothing was heard: no task was added. */
    data object NotCaught : AssistantCardState

    /** The task could not be added (not signed in, no Inbox) or the microphone did not start. */
    data class Failed(val message: UiText) : AssistantCardState
}

/** The tones, the buzz and the read-back; each one checks its own setting. */
interface AssistantCues {
    /** A short rising tone and one buzz: listening. */
    fun listening()

    /** A falling two-note tone and two buzzes, then [readBack] read aloud when it plays privately. */
    fun added(readBack: String?)

    /** One low tone: nothing was added. */
    fun nothing()

    /** Stops any pending or playing read-back (Undo, Cancel, or listening again). */
    fun stopSpeech() {}

    /** The card is gone: stop what still plays and give the audio route back. */
    fun release()
}

/** The outcome of adding the words. */
sealed interface AssistantAdd {
    data class Added(
        val title: String,
        val place: UiText,
        val due: String?,
        val taskId: Long,
        /** Said through headphones when the read-back is on. */
        val readBack: String?,
        val undo: suspend () -> Unit,
    ) : AssistantAdd

    data class Failed(val message: UiText) : AssistantAdd
}

/**
 * One press of the assistant button: listening ([start], with a [VoiceAddSession]) or words from the
 * system speech screen ([addWords]), then the result on the card with its tone, and the card closing
 * by itself. [state] null means the card is gone. Every call on the main thread.
 */
class AssistantCapture(
    private val scope: CoroutineScope,
    private val newRecording: suspend () -> SpeechRecording?,
    private val add: suspend (String) -> AssistantAdd,
    private val cues: AssistantCues,
    private val micFailed: UiText,
    /** Runs before opening the microphone on each listen (e.g. a Bluetooth headset's voice link). */
    private val beforeListen: suspend () -> Unit = {},
) {
    private val _state = MutableStateFlow<AssistantCardState?>(null)
    val state: StateFlow<AssistantCardState?> = _state.asStateFlow()

    private var session: VoiceAddSession? = null
    private var watch: Job? = null
    private var closing: Job? = null
    private var undo: (suspend () -> Unit)? = null
    private var ended = false
    private var startSeq = 0
    private var startingToken = 0

    /** Listens with a new recording (the first press, and Try again); the tone plays as the card opens. */
    fun start() {
        if (ended) return
        closing?.cancel()
        undo = null
        session?.cancel()
        session = null
        watch?.cancel()
        val token = ++startSeq
        startingToken = token
        cues.stopSpeech()
        watch = scope.launch {
            try {
                beforeListen()
                if (ended) return@launch
                val recording = newRecording()
                if (ended) {
                    recording?.cancel()
                    return@launch
                }
                if (recording == null) {
                    if (startingToken == token) startingToken = 0
                    show(AssistantCardState.Failed(micFailed))
                    return@launch
                }
                var voice: VoiceAddSession? = null
                var micReady = false
                val created = VoiceAddSession(
                    recording = recording,
                    scope = scope,
                    onWords = ::addWords,
                    onListening = {
                        if (session === voice && !ended) {
                            micReady = true
                            if (startingToken == token) startingToken = 0
                            _state.value = AssistantCardState.Listening(voice?.state?.value ?: VoiceAddState())
                            AssistantDiagnostics.note("listening_cue")
                            cues.listening()
                        }
                    },
                    onFailed = {
                        if (session === voice) session = null
                        if (startingToken == token) startingToken = 0
                        AssistantDiagnostics.endRun("outcome=failed_start")
                        show(AssistantCardState.Failed(micFailed))
                    },
                )
                voice = created
                session = created
                created.start()
                created.state.collect { heard ->
                    if (micReady && heard != null && session === created) _state.value = AssistantCardState.Listening(heard)
                }
            } finally {
                if (startingToken == token && (ended || session == null)) startingToken = 0
            }
        }
    }

    /** The words heard: blank is "Didn't catch that", otherwise the task is added. */
    suspend fun addWords(text: String) {
        session = null
        if (ended) return
        if (text.isBlank()) {
            AssistantDiagnostics.endRun("outcome=not_caught")
            show(AssistantCardState.NotCaught)
            return
        }
        when (val result = add(text)) {
            is AssistantAdd.Added -> {
                if (ended) return
                undo = result.undo
                _state.value = AssistantCardState.Added(result.title, result.place, result.due, result.taskId)
                AssistantDiagnostics.endRun("outcome=added")
                cues.added(result.readBack)
                closeAfter(AssistantButton.ADDED_CLOSE_MS)
            }
            is AssistantAdd.Failed -> {
                AssistantDiagnostics.endRun("outcome=failed_add")
                show(AssistantCardState.Failed(result.message))
            }
        }
    }

    /** Done on the card: stops listening and adds what was heard. */
    fun done() {
        session?.done()
    }

    /** Takes the task just added away and closes the card. */
    fun undo() {
        val take = undo ?: return
        undo = null
        closing?.cancel()
        cues.stopSpeech()
        scope.launch { take() }
        close()
    }

    /** Cancel, a tap beside the card, or the screen gone: nothing half-said is added. */
    fun cancel() {
        AssistantDiagnostics.endRun("outcome=cancelled")
        cues.stopSpeech()
        close()
    }

    /** Preparing to listen (waiting for a headset link or opening the microphone). */
    val isStarting: Boolean get() = startingToken != 0

    /** The card is listening (the screen going off cancels it then). */
    val listening: Boolean get() = _state.value is AssistantCardState.Listening && session?.state?.value?.phase == VoicePhase.LISTENING

    /** True once [close] has ended this capture; a new press must create a fresh one. */
    val isEnded: Boolean get() = ended

    fun close() {
        ended = true
        startingToken = 0
        session?.cancel()
        session = null
        watch?.cancel()
        closing?.cancel()
        _state.value = null
        cues.release()
    }

    /** "Didn't catch that" or a failure: one low tone, and nothing was added. */
    private fun show(card: AssistantCardState) {
        if (ended) return
        _state.value = card
        cues.nothing()
        closeAfter(AssistantButton.NOTICE_CLOSE_MS)
    }

    private fun closeAfter(ms: Long) {
        closing?.cancel()
        closing = scope.launch {
            delay(ms)
            close()
        }
    }
}

/** The catalog's texts for the assistant button's Android side, which reads no resources itself. */
object AssistantTexts {
    val inbox: UiText get() = UiText.Res(Res.string.nav_inbox)
    val couldNotListen: UiText get() = UiText.Res(Res.string.voice_could_not_listen)

    /** "Added: Call the dentist, tomorrow 9:00", read aloud through headphones; [due] mid-sentence, null without a date. */
    fun readBack(title: String, due: String?): UiText =
        if (due == null) UiText.Res(Res.string.assistant_read_back, listOf(title)) else UiText.Res(Res.string.assistant_read_back_due, listOf(title, due))

    /** Shown after unlocking when Over the lock screen was on but a prerequisite was missing. */
    fun unlockReason(reason: AssistantUnlockReason): UiText = when (reason) {
        AssistantUnlockReason.LOCAL_UNAVAILABLE -> UiText.Res(Res.string.assistant_unlock_local_unavailable)
        AssistantUnlockReason.NEEDS_MODEL -> UiText.Res(Res.string.assistant_unlock_needs_model)
        AssistantUnlockReason.NEEDS_MIC -> UiText.Res(Res.string.assistant_unlock_needs_mic)
    }
}
