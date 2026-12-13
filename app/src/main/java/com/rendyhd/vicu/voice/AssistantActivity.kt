package com.rendyhd.vicu.voice

import android.Manifest
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.text.format.DateFormat
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.rendyhd.vicu.MainActivity
import com.rendyhd.vicu.data.local.BehaviorPrefsStore
import com.rendyhd.vicu.data.local.ThemeMode
import com.rendyhd.vicu.data.local.ThemePrefsStore
import com.rendyhd.vicu.domain.repository.ProjectRepository
import com.rendyhd.vicu.domain.repository.TaskRepository
import com.rendyhd.vicu.auth.AuthManager
import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.i18n.load
import com.rendyhd.vicu.speech.MicrophoneAccess
import com.rendyhd.vicu.speech.SpeechOutput
import com.rendyhd.vicu.ui.components.fab.AssistantCard
import com.rendyhd.vicu.ui.theme.VicuTheme
import com.rendyhd.vicu.util.DateContext
import com.rendyhd.vicu.util.DateDisplay
import com.rendyhd.vicu.util.DateDisplayFormat
import com.rendyhd.vicu.util.DayClock
import com.rendyhd.vicu.util.TextTaskCreator
import com.rendyhd.vicu.util.TimeBlocks
import com.rendyhd.vicu.speech.LocalSpeechEvent
import com.rendyhd.vicu.speech.LocalSpeechState
import com.rendyhd.vicu.speech.SpeechRecording
import com.rendyhd.vicu.util.BuildInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.toLocalDateTime
import org.koin.android.ext.android.inject

/**
 * Vicu as the phone's digital assistant app: the assistant gesture (`ACTION_ASSIST`, when Vicu holds
 * the role) and a headset's voice button (`ACTION_VOICE_COMMAND`, the hands-free search of a wired
 * headset's long press) add a task by voice, with a tone and a buzz at the start and the end.
 *
 * Over the lock screen it shows only the card: the words as they are heard, then what was added and
 * where, with Undo. It never dismisses the keyguard; when it cannot listen there (no local speech
 * model, the microphone not allowed yet, or "Over the lock screen" off) it asks the phone for an
 * unlock and starts again once unlocked. Unlocked, "Talk to Ask" opens Ask with the microphone on,
 * and without a local model the system speech screen hears the task.
 */
class AssistantActivity : ComponentActivity() {
    private val creator: TextTaskCreator by inject()
    private val speech: SelectingSpeechInput by inject()
    private val platformSpeech: AndroidSpeechInput by inject()
    private val themePrefsStore: ThemePrefsStore by inject()
    private val behaviorPrefsStore: BehaviorPrefsStore by inject()
    private val taskRepository: TaskRepository by inject()
    private val projectRepository: ProjectRepository by inject()
    private val authManager: AuthManager by inject()
    private val dayClock: DayClock by inject()
    private val speechOutput: SpeechOutput by inject()
    private val appScope: CoroutineScope by inject()

    /** Keeps the press through a rotation. */
    class Held : ViewModel() {
        val capture = MutableStateFlow<AssistantCapture?>(null)
        var cues: AndroidAssistantCues? = null
        var prefs = AssistantButtonPrefs()

        /** The press was handled (listening, a prompt or the speech screen started); a recreated activity waits. */
        var begun = false

        /** The card was on screen: when it goes, the activity goes. */
        var shown = false

        override fun onCleared() {
            capture.value?.close()
        }
    }

    private val held: Held by lazy { ViewModelProvider(this)[Held::class.java] }
    private val keyguard: KeyguardManager by lazy { getSystemService(KeyguardManager::class.java) }

    private val systemSpeech = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val capture = held.capture.value
        if (result.resultCode != RESULT_OK || capture == null) {
            finish()
            return@registerForActivityResult
        }
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
        lifecycleScope.launch { capture.addWords(text) }
    }

    private val microphone = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listen(locked = false) else openSystemSpeech()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (!held.begun && savedInstanceState?.getBoolean(KEY_BEGUN) != true) {
            held.begun = true
            lifecycleScope.launch { begin() }
        } else if (keyguard.isKeyguardLocked) {
            // Recreated over the lock screen (a rotation while listening there).
            showOverLockScreen()
        }
        setContent {
            val capture by held.capture.collectAsState()
            val current = capture ?: return@setContent
            val state by current.state.collectAsState()
            val themeMode by themePrefsStore.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.System)
            val useDeviceColors by themePrefsStore.useDeviceColors.collectAsStateWithLifecycle(initialValue = false)
            val pureBlack by themePrefsStore.pureBlack.collectAsStateWithLifecycle(initialValue = false)
            LaunchedEffect(state == null) {
                if (state != null) held.shown = true else if (held.shown) finish()
            }
            VicuTheme(themeMode = themeMode, dynamicColor = useDeviceColors, pureBlack = pureBlack) {
                state?.let { card ->
                    AssistantCard(
                        state = card,
                        unlocked = !keyguard.isKeyguardLocked,
                        onDone = current::done,
                        onCancel = current::cancel,
                        onUndo = current::undo,
                        onOpen = { openTask(card) },
                        onTryAgain = current::start,
                    )
                }
            }
        }
    }

    /** Another press while the card is up: Done while listening, else a new task. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val capture = held.capture.value ?: return
        when {
            capture.listening -> capture.done()
            capture.state.value is AssistantCardState.Listening -> Unit
            else -> capture.start()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_BEGUN, held.begun)
    }

    override fun onStop() {
        super.onStop()
        // Gone from the screen while listening (the power button, Home): nothing half-said is added.
        // Words still being turned into text after Done or a pause are added all the same.
        if (isChangingConfigurations) return
        val capture = held.capture.value ?: return
        if (capture.listening) {
            capture.cancel()
            finish()
        }
    }

    private suspend fun begin() {
        val prefs = behaviorPrefsStore.getPrefs().first().assistantButton
        held.prefs = prefs
        val locked = keyguard.isKeyguardLocked
        val localModel = speech.hasLocalModel()
        val mic = speech.microphoneAccess()
        when (AssistantButton.start(locked, prefs, localModel, mic == MicrophoneAccess.GRANTED)) {
            AssistantStart.LISTEN -> when {
                locked || mic == MicrophoneAccess.GRANTED -> listen(locked)
                mic == MicrophoneAccess.NOT_ASKED -> {
                    platformSpeech.markAsked()
                    microphone.launch(Manifest.permission.RECORD_AUDIO)
                }
                else -> openSystemSpeech()
            }
            AssistantStart.SYSTEM_SPEECH -> openSystemSpeech()
            AssistantStart.TALK_TO_ASK -> {
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_TALK_TO_ASK, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                )
                finish()
            }
            AssistantStart.UNLOCK_FIRST -> askForUnlock(prefs)
        }
    }

    /**
     * Over the lock screen it cannot listen: the phone asks for the unlock (the person does it, never
     * the app) and the press starts again unlocked. With "Over the lock screen" on, the low tone says
     * that it is not listening, for a press from a pocket.
     */
    private fun askForUnlock(prefs: AssistantButtonPrefs) {
        if (prefs.overLockScreen) AndroidAssistantCues(this, prefs, speechOutput).nothing()
        showOverLockScreen()
        keyguard.requestDismissKeyguard(
            this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() {
                    lifecycleScope.launch { begin() }
                }

                override fun onDismissCancelled() = finish()

                override fun onDismissError() = finish()
            },
        )
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
    }

    private fun newCapture(): AssistantCapture {
        val cues = AndroidAssistantCues(this, held.prefs, speechOutput)
        held.cues = cues
        val capture = AssistantCapture(
            scope = appScope,
            newRecording = { scriptedWords()?.let { ScriptedRecording(it, appScope) } ?: speech.localRecording(VoiceAddSession.END_OF_TASK_MS) },
            add = ::add,
            cues = cues,
            micFailed = AssistantTexts.couldNotListen,
        )
        held.capture.value = capture
        return capture
    }

    private fun listen(locked: Boolean) {
        if (locked) showOverLockScreen()
        // The screen stays on while the card is up, also over the lock screen.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val capture = newCapture()
        val cues = held.cues
        appScope.launch {
            cues?.useHeadset()
            capture.start()
        }
    }

    /** Unlocked without a local model: the system speech screen hears the task, the card says what was added. */
    private fun openSystemSpeech() {
        newCapture()
        val listen = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        try {
            systemSpeech.launch(listen)
        } catch (_: ActivityNotFoundException) {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .putExtra(MainActivity.EXTRA_SHOW_TASK_ENTRY, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            )
            finish()
        }
    }

    private fun openTask(card: AssistantCardState) {
        val added = card as? AssistantCardState.Added ?: return
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra("task_id", added.taskId) // i18n-ignore: the intent extra MainActivity reads
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
        held.capture.value?.close()
    }

    /** Adds the words like quick add, and says where the task went and when it is due. */
    private suspend fun add(text: String): AssistantAdd {
        val format = DateDisplayFormat.system(DateFormat.is24HourFormat(applicationContext))
        return when (val result = creator.create(text, format)) {
            is TextTaskCreator.Result.Failed -> AssistantAdd.Failed(UiText.Raw(result.message))
            is TextTaskCreator.Result.Created -> {
                val task = result.task
                val inbox = authManager.getInboxProjectId()
                val projectName = if (task.projectId == inbox) null else projectRepository.getById(task.projectId).first()?.title
                val (chip, spoken) = whenOf(task, format)
                val readBack = if (held.prefs.readBack) AssistantTexts.readBack(task.title, spoken).load() else null
                AssistantAdd.Added(
                    title = task.title,
                    place = projectName?.let { UiText.Raw(it) } ?: AssistantTexts.inbox,
                    due = chip,
                    taskId = task.id,
                    readBack = readBack,
                    undo = { taskRepository.delete(task.id) },
                )
            }
        }
    }

    /** The chip's date ("Tomorrow 9:00", a time block's times) and the same in a sentence ("tomorrow 9:00"). */
    private fun whenOf(task: Task, format: DateDisplayFormat): Pair<String?, String?> {
        val day = dayClock.day.value
        val block = TimeBlocks.blockOf(task, day.zone)
        val chip = if (block != null) {
            DateDisplay.formatBlockRow(block.start.toLocalDateTime(day.zone), block.end.toLocalDateTime(day.zone), day.date, format)
        } else {
            DateDisplay.formatDue(DateContext.CHIP, task.dueDate, day.date, day.zone, format)
        }
        if (chip.isBlank()) return null to null
        return chip to DateDisplay.midSentence(chip)
    }

    /**
     * Debug builds only: words handed in with the intent stand in for the microphone, which records
     * silence on an emulator (`scripts/ui-verify` presses the button with them). Release builds ignore it.
     */
    private fun scriptedWords(): String? =
        if (BuildInfo.isDebug) intent?.getStringExtra(EXTRA_DEBUG_WORDS)?.takeIf { it.isNotBlank() } else null

    private companion object {
        const val KEY_BEGUN = "begun"
        const val EXTRA_DEBUG_WORDS = "vicu.debug_words" // i18n-ignore: an intent extra
    }
}

/** A recording that "hears" [words] after a moment and then pauses: the debug stand-in of [scriptedWords]. */
private class ScriptedRecording(private val words: String, private val scope: CoroutineScope) : SpeechRecording {
    override val state = MutableStateFlow(LocalSpeechState())
    private val channel = Channel<LocalSpeechEvent>(Channel.UNLIMITED)
    override val events = channel.receiveAsFlow()

    override suspend fun start(): Boolean {
        scope.launch {
            delay(600)
            channel.trySend(LocalSpeechEvent.SpeechStarted)
            val parts = words.split(' ')
            for (i in parts.indices) {
                state.value = LocalSpeechState(text = parts.take(i + 1).joinToString(" "), level = 0.6f)
                delay(250)
            }
            delay(1_500)
            channel.trySend(LocalSpeechEvent.Paused)
        }
        return true
    }

    override suspend fun finish(): String {
        channel.close()
        return words
    }

    override fun cancel() {
        channel.close()
    }
}
