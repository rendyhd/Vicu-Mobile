package com.rendyhd.vicu.voice

import android.Manifest
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.text.format.DateFormat
import android.view.WindowManager
import android.widget.Toast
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
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    private val assistantButton: AndroidAssistantButton by inject()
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
        var prefs = AssistantButtonPrefs()

        /** The press was handled (listening, a prompt or the speech screen started); a recreated activity waits. */
        var begun = false

        /** True when unlocked without a local model (or mic denied): Try again reopens the system speech screen. */
        var usesSystemSpeech = false

        /** True while waiting for the microphone prompt or the system speech screen to return a result. */
        var waitingForResult = false

        /** True while the lock screen's unlock prompt is up (in-memory only: its callback dies with the process). */
        var waitingForUnlock = false

        /** Why the lock screen asked for an unlock, shown once unlocked while Over the lock screen is on. */
        var unlockReason: AssistantUnlockReason? = null

        /** True right after an unlock caused by missing microphone access: re-try the system prompt once. */
        var recheckMicAfterUnlock = false

        /** The card was on screen: when it goes, the activity goes. */
        var shown = false

        override fun onCleared() {
            capture.value?.close()
        }
    }

    private val held: Held by lazy { ViewModelProvider(this)[Held::class.java] }
    private val keyguard: KeyguardManager by lazy { getSystemService(KeyguardManager::class.java) }

    private val systemSpeech = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        held.waitingForResult = false
        if (result.resultCode != RESULT_OK) {
            finish()
            return@registerForActivityResult
        }
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
        lifecycleScope.launch {
            val capture = held.capture.value ?: run {
                held.prefs = behaviorPrefsStore.getPrefs().first().assistantButton
                newCapture()
            }
            capture.addWords(text)
        }
    }

    private val microphone = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        lifecycleScope.launch {
            held.prefs = behaviorPrefsStore.getPrefs().first().assistantButton
            held.waitingForResult = false
            platformSpeech.recordPermissionResult(granted)
            AssistantDiagnostics.note("mic_prompt granted=$granted")
            if (granted) listenOrAskBluetooth() else openSystemSpeech()
        }
    }

    private val bluetooth = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        lifecycleScope.launch {
            held.prefs = behaviorPrefsStore.getPrefs().first().assistantButton
            held.waitingForResult = false
            assistantButton.recordBluetoothPermissionResult(granted)
            AssistantDiagnostics.note("bt_prompt granted=$granted")
            listen(locked = false)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        when {
            !held.begun && savedInstanceState?.getBoolean(KEY_BEGUN) != true -> {
                held.begun = true
                lifecycleScope.launch { begin() }
            }
            !held.begun -> {
                // Process death: keep waiting only if the system speech screen or permission prompt
                // is returning a result; otherwise close so the translucent activity cannot hang.
                held.usesSystemSpeech = savedInstanceState?.getBoolean(KEY_USES_SYSTEM_SPEECH) == true
                if (savedInstanceState?.getBoolean(KEY_WAITING_FOR_RESULT) == true) {
                    held.begun = true
                    held.waitingForResult = true
                } else {
                    finish()
                    return
                }
            }
            keyguard.isKeyguardLocked -> {
                // Recreated over the lock screen (a rotation while listening there).
                showOverLockScreen()
            }
        }
        setContent {
            val capture by held.capture.collectAsState()
            val current = capture ?: return@setContent
            val state by current.state.collectAsState()
            val themeMode by themePrefsStore.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.System)
            val useDeviceColors by themePrefsStore.useDeviceColors.collectAsStateWithLifecycle(initialValue = false)
            val pureBlack by themePrefsStore.pureBlack.collectAsStateWithLifecycle(initialValue = false)
            LaunchedEffect(current, state == null) {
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
                        onTryAgain = ::retry,
                    )
                }
            }
        }
    }

    /** Another press while the card is up: Done while listening, else a new task. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val capture = held.capture.value
        if (capture == null || capture.isEnded) {
            if (!held.waitingForResult && !held.waitingForUnlock) {
                held.shown = false
                lifecycleScope.launch { begin() }
            }
            return
        }
        when {
            capture.listening -> capture.done()
            capture.isStarting || capture.state.value is AssistantCardState.Listening -> Unit
            else -> retry()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_BEGUN, held.begun)
        outState.putBoolean(KEY_USES_SYSTEM_SPEECH, held.usesSystemSpeech)
        outState.putBoolean(KEY_WAITING_FOR_RESULT, held.waitingForResult)
    }

    override fun onStop() {
        super.onStop()
        // Gone from the screen while listening (the power button, Home): nothing half-said is added.
        // Words still being turned into text after Done or a pause are added all the same.
        if (isChangingConfigurations) return
        val capture = held.capture.value ?: return
        if (capture.isStarting || capture.listening) {
            AssistantDiagnostics.note("onStop starting=${capture.isStarting} listening=${capture.listening}")
            capture.cancel()
            finish()
        }
    }

    private suspend fun begin(afterUnlock: Boolean = false) {
        val prefs = behaviorPrefsStore.getPrefs().first().assistantButton
        held.prefs = prefs
        val locked = keyguard.isKeyguardLocked
        val localSpeechAvailable = speech.localSpeechAvailable
        val modelId = speech.chosenLocalModelId()
        val localModel = modelId != null
        val mic = speech.microphoneAccess()
        val bt = assistantButton.bluetoothAccess()
        val recheckMic = held.recheckMicAfterUnlock
        held.recheckMicAfterUnlock = false
        val start = AssistantButton.start(locked, prefs, localModel, mic == MicrophoneAccess.GRANTED)
        val action = intent?.action?.substringAfterLast('.') ?: "none"
        if (!afterUnlock) {
            AssistantDiagnostics.beginRun(
                startedAtLabel = runCatching { LocalDateTime.now().format(DIAG_TIME) }.getOrDefault(""),
                firstEvent = "trigger action=$action locked=$locked localSpeech=$localSpeechAvailable model=${modelId ?: "none"} mic=$mic btPerm=$bt overLock=${prefs.overLockScreen} start=$start",
            )
        } else {
            AssistantDiagnostics.note("after_unlock locked=$locked model=${modelId ?: "none"} mic=$mic btPerm=$bt start=$start")
        }
        when (start) {
            AssistantStart.LISTEN -> when {
                locked -> listen(locked = true)
                mic == MicrophoneAccess.GRANTED -> listenOrAskBluetooth()
                mic == MicrophoneAccess.NOT_ASKED || recheckMic -> {
                    platformSpeech.markAsked()
                    held.waitingForResult = true
                    AssistantDiagnostics.note("mic_prompt launch recheck=$recheckMic")
                    microphone.launch(Manifest.permission.RECORD_AUDIO)
                }
                else -> openSystemSpeech()
            }
            AssistantStart.SYSTEM_SPEECH -> openSystemSpeech()
            AssistantStart.TALK_TO_ASK -> {
                AssistantDiagnostics.endRun("outcome=talk_to_ask")
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_TALK_TO_ASK, true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                )
                finish()
            }
            AssistantStart.UNLOCK_FIRST -> askForUnlock(
                prefs = prefs,
                reason = AssistantButton.unlockReason(prefs, localSpeechAvailable, localModel, mic == MicrophoneAccess.GRANTED),
            )
        }
    }

    /**
     * Over the lock screen it cannot listen: the phone asks for the unlock (the person does it, never
     * the app) and the press starts again unlocked. With "Over the lock screen" on, the low tone says
     * that it is not listening, for a press from a pocket, and once unlocked a toast explains what is
     * missing so the PIN prompt does not look like a system block.
     */
    private fun askForUnlock(prefs: AssistantButtonPrefs, reason: AssistantUnlockReason?) {
        if (held.waitingForUnlock) return
        held.waitingForUnlock = true
        held.unlockReason = reason
        AssistantDiagnostics.note("ask_unlock reason=${reason ?: "setting_off"}")
        if (prefs.overLockScreen) AndroidAssistantCues(this, prefs, speechOutput).nothing()
        showOverLockScreen()
        keyguard.requestDismissKeyguard(
            this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() {
                    held.waitingForUnlock = false
                    val pendingReason = held.unlockReason
                    held.unlockReason = null
                    held.recheckMicAfterUnlock = pendingReason == AssistantUnlockReason.NEEDS_MIC
                    lifecycleScope.launch {
                        pendingReason?.let {
                            Toast.makeText(applicationContext, AssistantTexts.unlockReason(it).load(), Toast.LENGTH_LONG).show()
                        }
                        begin(afterUnlock = true)
                    }
                }

                override fun onDismissCancelled() {
                    held.waitingForUnlock = false
                    held.unlockReason = null
                    held.recheckMicAfterUnlock = false
                    AssistantDiagnostics.endRun("outcome=unlock_cancelled")
                    finish()
                }

                override fun onDismissError() {
                    held.waitingForUnlock = false
                    held.unlockReason = null
                    held.recheckMicAfterUnlock = false
                    AssistantDiagnostics.endRun("outcome=unlock_error")
                    finish()
                }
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
        // Capture only application-scoped values and singletons so Held (ViewModel) never retains an Activity.
        val appContext = applicationContext
        val prefs = held.prefs
        val debugWords = scriptedWords()
        val speechInput = speech
        val scope = appScope
        val taskCreator = creator
        val tasks = taskRepository
        val projects = projectRepository
        val auth = authManager
        val clock = dayClock
        val cues = AndroidAssistantCues(appContext, prefs, speechOutput)
        val capture = AssistantCapture(
            scope = scope,
            newRecording = { debugWords?.let { ScriptedRecording(it, scope) } ?: speechInput.localRecording(VoiceAddSession.END_OF_TASK_MS) },
            add = { text -> addAssistantTask(appContext, prefs, text, taskCreator, auth, projects, tasks, clock) },
            cues = cues,
            micFailed = AssistantTexts.couldNotListen,
            beforeListen = cues::useHeadset,
        )
        held.capture.value = capture
        return capture
    }

    /**
     * Unlocked with microphone allowed: ask once for Nearby devices (Android 12+) when triggered by
     * a headset button or while Bluetooth audio is connected, then listen either way. Never asks
     * over the lock screen or when no Bluetooth headset is involved.
     */
    private fun listenOrAskBluetooth() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            assistantButton.bluetoothAccess() == BluetoothAccess.NOT_ASKED &&
            (intent?.action == Intent.ACTION_VOICE_COMMAND || AndroidAudioDiagnostics.hasBluetoothAudio(getSystemService(AudioManager::class.java)))
        ) {
            assistantButton.markBluetoothAsked()
            held.waitingForResult = true
            AssistantDiagnostics.note("bt_prompt launch")
            bluetooth.launch(Manifest.permission.BLUETOOTH_CONNECT)
            return
        }
        listen(locked = false)
    }

    private fun listen(locked: Boolean) {
        held.usesSystemSpeech = false
        if (locked) showOverLockScreen()
        // The screen stays on while the card is up, also over the lock screen.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        newCapture().start()
    }

    /** Try again, or a second press after Added / NotCaught / Failed: reuse the same input path. */
    private fun retry() {
        if (held.usesSystemSpeech) {
            openSystemSpeech()
            return
        }
        val capture = held.capture.value
        if (capture == null || capture.isEnded) {
            held.shown = false
            lifecycleScope.launch { begin() }
        } else {
            capture.start()
        }
    }

    /** Unlocked without a local model: the system speech screen hears the task, the card says what was added. */
    private fun openSystemSpeech() {
        AssistantDiagnostics.endRun("outcome=system_speech")
        held.usesSystemSpeech = true
        val previous = held.capture.value
        // Reset shown before replacing/closing the prior capture so LaunchedEffect does not finish while the speech screen opens.
        held.shown = false
        newCapture()
        previous?.close()
        val listen = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        try {
            held.waitingForResult = true
            systemSpeech.launch(listen)
        } catch (_: ActivityNotFoundException) {
            held.waitingForResult = false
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

    /**
     * Debug builds only: words handed in with the intent stand in for the microphone, which records
     * silence on an emulator (`scripts/ui-verify` presses the button with them). Release builds ignore it.
     */
    private fun scriptedWords(): String? =
        if (BuildInfo.isDebug) intent?.getStringExtra(EXTRA_DEBUG_WORDS)?.takeIf { it.isNotBlank() } else null

    private companion object {
        const val KEY_BEGUN = "begun"
        const val KEY_USES_SYSTEM_SPEECH = "uses_system_speech"
        const val KEY_WAITING_FOR_RESULT = "waiting_for_result"
        const val EXTRA_DEBUG_WORDS = "vicu.debug_words" // i18n-ignore: an intent extra
        val DIAG_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss", Locale.US)
    }
}

/** Adds the words like quick add, and says where the task went and when it is due. */
private suspend fun addAssistantTask(
    appContext: android.content.Context,
    prefs: AssistantButtonPrefs,
    text: String,
    creator: TextTaskCreator,
    authManager: AuthManager,
    projectRepository: ProjectRepository,
    taskRepository: TaskRepository,
    dayClock: DayClock,
): AssistantAdd {
    val format = DateDisplayFormat.system(DateFormat.is24HourFormat(appContext))
    return when (val result = creator.create(text, format)) {
        is TextTaskCreator.Result.Failed -> AssistantAdd.Failed(result.message)
        is TextTaskCreator.Result.Created -> {
            val task = result.task
            val inbox = authManager.getInboxProjectId()
            val projectName = if (task.projectId == inbox) null else projectRepository.getById(task.projectId).first()?.title
            val (chip, spoken) = whenOf(task, format, dayClock)
            val readBack = if (prefs.readBack) AssistantTexts.readBack(task.title, spoken).load() else null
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
private fun whenOf(task: Task, format: DateDisplayFormat, dayClock: DayClock): Pair<String?, String?> {
    val day = dayClock.day.value
    val block = TimeBlocks.blockOf(task, day.zone)
    val chip = if (block != null) {
        DateDisplay.formatBlockRow(block.start.toLocalDateTime(day.zone), block.end.toLocalDateTime(day.zone), day.date, format)
    } else {
        DateDisplay.formatDue(DateContext.CHIP, task.dueDate, day.date, day.zone, format)
    }
    if (chip.isBlank()) return null to null
    return chip to DateDisplay.midSentence(chip, format.words)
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
