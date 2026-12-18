package com.rendyhd.vicu.voice

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.rendyhd.vicu.speech.SpeechOutput
import com.rendyhd.vicu.util.Logger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * The assistant button's tones and buzzes ([AssistantCues]), with [prefs] read when the press came.
 *
 * With a Bluetooth headset connected, [useHeadset] opens its voice link (the communication device),
 * so the words are recorded from the headset's microphone, as for a call, and the tones play in the
 * headset; [release] closes it again. With wired or other headphones the tones go to them.
 */
class AndroidAssistantCues(
    context: Context,
    private val prefs: AssistantButtonPrefs,
    private val speechOutput: SpeechOutput,
) : AssistantCues {
    private val app = context.applicationContext
    private val audio = app.getSystemService(AudioManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var track: AudioTrack? = null
    private var headsetLink = false
    private var legacySco = false
    private var previousAudioMode: Int? = null
    private var readBackTask: Runnable? = null
    private var readBackSpoken = false
    private var releaseTask: Runnable? = null

    /**
     * Opens a Bluetooth headset's voice link when one is connected, and waits for it (at most
     * [LINK_WAIT_MS]) so the first words come from the headset. Nothing happens without one.
     */
    suspend fun useHeadset() {
        releaseTask?.let(main::removeCallbacks)
        releaseTask = null
        if (headsetLink || legacySco) return
        val audio = audio ?: run {
            AssistantDiagnostics.note("headset audio=null")
            return
        }
        AssistantDiagnostics.note("audio_before ${AndroidAudioDiagnostics.snapshot(audio)}")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val device = runCatching { audio.availableCommunicationDevices }.getOrNull()
                ?.firstOrNull { it.type in VOICE_LINKS }
            if (device == null) {
                AssistantDiagnostics.note("headset none_available")
                return
            }
            val modeErr = enterCommunicationMode(audio)
            val setResult = runCatching { audio.setCommunicationDevice(device) }
            val accepted = setResult.getOrDefault(false)
            val setErr = setResult.exceptionOrNull()?.let { it::class.simpleName }
            AssistantDiagnostics.note(
                "headset picked=${AndroidAudioDiagnostics.deviceTypeName(device.type)} mode=${AndroidAudioDiagnostics.audioModeName(audio.mode)}" +
                    (modeErr?.let { " modeErr=$it" }.orEmpty()) +
                    " setComm=${setErr ?: accepted}",
            )
            if (!accepted) {
                restoreAudioMode(audio)
                return
            }
            headsetLink = true
            val waitStart = System.nanoTime()
            var matched = runCatching { audio.communicationDevice?.id == device.id }.getOrDefault(false)
            if (!matched) {
                val ready = CompletableDeferred<Boolean>()
                val listener = AudioManager.OnCommunicationDeviceChangedListener { changed ->
                    if (changed?.id == device.id) ready.complete(true)
                }
                val registered = runCatching {
                    audio.addOnCommunicationDeviceChangedListener(app.mainExecutor, listener)
                    true
                }.getOrDefault(false)
                try {
                    if (runCatching { audio.communicationDevice?.id == device.id }.getOrDefault(false)) {
                        matched = true
                    } else if (registered) {
                        matched = withTimeoutOrNull(LINK_WAIT_MS) { ready.await() } == true
                    } else {
                        matched = withTimeoutOrNull(LINK_WAIT_MS) {
                            while (audio.communicationDevice?.id != device.id) delay(50)
                            true
                        } == true
                    }
                } finally {
                    if (registered) runCatching { audio.removeOnCommunicationDeviceChangedListener(listener) }
                }
            }
            val waitMs = (System.nanoTime() - waitStart) / 1_000_000L
            val commNow = runCatching { audio.communicationDevice?.type?.let(AndroidAudioDiagnostics::deviceTypeName) ?: "none" }.getOrDefault("err")
            AssistantDiagnostics.note("headset_wait ms=$waitMs matched=$matched comm=$commNow")
        } else {
            @Suppress("DEPRECATION")
            if (!audio.isBluetoothScoAvailableOffCall) {
                AssistantDiagnostics.note("headset legacy_sco_unavailable")
                return
            }
            if (audio.getDevices(AudioManager.GET_DEVICES_INPUTS).none { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }) {
                AssistantDiagnostics.note("headset legacy_no_sco_input")
                return
            }
            val modeErr = enterCommunicationMode(audio)
            val connected = CompletableDeferred<Boolean>()
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    when (intent?.getIntExtra(AudioManager.EXTRA_SCO_AUDIO_STATE, AudioManager.SCO_AUDIO_STATE_ERROR)) {
                        AudioManager.SCO_AUDIO_STATE_CONNECTED -> connected.complete(true)
                        AudioManager.SCO_AUDIO_STATE_ERROR -> connected.complete(false)
                    }
                }
            }
            runCatching { app.registerReceiver(receiver, IntentFilter(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)) }
            try {
                @Suppress("DEPRECATION")
                val startResult = runCatching {
                    audio.startBluetoothSco()
                    audio.isBluetoothScoOn = true
                    legacySco = true
                    true
                }
                val started = startResult.getOrDefault(false)
                AssistantDiagnostics.note(
                    "headset legacy mode=${AndroidAudioDiagnostics.audioModeName(audio.mode)}" +
                        (modeErr?.let { " modeErr=$it" }.orEmpty()) +
                        " startSco=${startResult.exceptionOrNull()?.let { it::class.simpleName } ?: started}",
                )
                if (!started) {
                    restoreAudioMode(audio)
                    return
                }
                val waitStart = System.nanoTime()
                val ok = withTimeoutOrNull(LINK_WAIT_MS) { connected.await() } == true
                val waitMs = (System.nanoTime() - waitStart) / 1_000_000L
                AssistantDiagnostics.note("headset_wait legacy ms=$waitMs connected=$ok")
            } finally {
                runCatching { app.unregisterReceiver(receiver) }
            }
        }
    }

    override fun listening() {
        stopSpeech()
        if (prefs.tones) play(Tones.rising())
        if (prefs.vibrate) buzz(longArrayOf(0, BUZZ_MS))
    }

    override fun added(readBack: String?) {
        val tone = Tones.falling()
        if (prefs.tones) play(tone)
        if (prefs.vibrate) buzz(longArrayOf(0, BUZZ_MS, BUZZ_GAP_MS, BUZZ_MS))
        if (readBack == null || !prefs.readBack) return
        // Read aloud only where nobody else hears it. The voice link is let go first, so the voice
        // plays in the headset's own (better) sound, after the tone.
        readBackTask?.let(main::removeCallbacks)
        val task = Runnable {
            readBackTask = null
            val hadVoiceLink = headsetLink || legacySco
            closeHeadset()
            if (hadVoiceLink) {
                // Give a Bluetooth headset a moment to switch from HFP back to A2DP so the start isn't clipped.
                val speakTask = Runnable {
                    readBackTask = null
                    speakPrivately(readBack)
                }
                readBackTask = speakTask
                main.postDelayed(speakTask, HEADSET_SWITCH_MS)
            } else {
                speakPrivately(readBack)
            }
        }
        readBackTask = task
        main.postDelayed(task, if (prefs.tones) Tones.lengthMs(tone) + 80 else 0)
    }

    private fun speakPrivately(readBack: String) {
        if (speechOutput.isAvailable && speechOutput.playsPrivately) {
            readBackSpoken = true
            speechOutput.speak(readBack, null) { readBackSpoken = false }
        }
    }

    override fun nothing() {
        if (prefs.tones) play(Tones.low())
        if (prefs.vibrate) buzz(longArrayOf(0, LONG_BUZZ_MS))
    }

    override fun stopSpeech() {
        readBackTask?.let(main::removeCallbacks)
        readBackTask = null
        if (readBackSpoken) {
            readBackSpoken = false
            speechOutput.stop()
        }
    }

    override fun release() {
        // A tone still playing (the falling one as the card closes) ends by itself.
        releaseTask?.let(main::removeCallbacks)
        val task = Runnable {
            releaseTask = null
            closeHeadset()
        }
        releaseTask = task
        main.postDelayed(task, RELEASE_DELAY_MS)
    }

    private fun enterCommunicationMode(audio: AudioManager): String? {
        if (previousAudioMode == null) previousAudioMode = audio.mode
        return runCatching { audio.mode = AudioManager.MODE_IN_COMMUNICATION }.exceptionOrNull()?.let { it::class.simpleName }
    }

    private fun restoreAudioMode(audio: AudioManager) {
        val mode = previousAudioMode ?: return
        previousAudioMode = null
        runCatching { audio.mode = mode }
    }

    private fun closeHeadset() {
        val audio = audio ?: return
        if (headsetLink && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { audio.clearCommunicationDevice() }
            headsetLink = false
        }
        if (legacySco) {
            @Suppress("DEPRECATION")
            runCatching {
                audio.isBluetoothScoOn = false
                audio.stopBluetoothSco()
            }
            legacySco = false
        }
        restoreAudioMode(audio)
    }

    private fun play(samples: ShortArray) {
        track?.release()
        val voiceLink = headsetLink || legacySco
        val attributes = AudioAttributes.Builder()
            // Over a headset's voice link only call audio reaches it; otherwise the assistant's own volume.
            .setUsage(if (voiceLink) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val created = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(Tones.SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
        }.getOrElse {
            Logger.w(TAG, "No tone: ${it.message}")
            return
        }
        headphones()?.let { created.setPreferredDevice(it) }
        created.write(samples, 0, samples.size)
        runCatching { created.play() }
        track = created
        // Released once it has played (static tracks stop by themselves).
        main.postDelayed({ if (track === created) track = null; created.release() }, Tones.lengthMs(samples) + 200)
    }

    /** The headset or headphones the tones go to; null plays them where the phone plays sound now. */
    private fun headphones(): AudioDeviceInfo? {
        val audio = audio ?: return null
        val outputs = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        if (headsetLink || legacySco) outputs.firstOrNull { it.type in VOICE_LINKS }?.let { return it }
        return outputs.firstOrNull { it.type in HEADPHONES }
    }

    private fun buzz(pattern: LongArray) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            app.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            app.getSystemService(Vibrator::class.java)
        } ?: return
        if (!vibrator.hasVibrator()) return
        runCatching { vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1)) }
    }

    /** The three cues, made as sine notes with soft edges: no sound files to ship. */
    internal object Tones {
        const val SAMPLE_RATE = 24_000

        /** Listening: a short rising tone. */
        fun rising(): ShortArray = sweep(660.0, 990.0, 150)

        /** Added: a falling two-note tone. */
        fun falling(): ShortArray = note(988.0, 110) + silence(30) + note(740.0, 170)

        /** Nothing added: one low tone. */
        fun low(): ShortArray = note(330.0, 260)

        fun lengthMs(samples: ShortArray): Long = samples.size * 1000L / SAMPLE_RATE

        private fun note(hz: Double, ms: Int): ShortArray = sweep(hz, hz, ms)

        private fun silence(ms: Int) = ShortArray(SAMPLE_RATE * ms / 1000)

        private fun sweep(fromHz: Double, toHz: Double, ms: Int): ShortArray {
            val count = SAMPLE_RATE * ms / 1000
            val edge = SAMPLE_RATE * EDGE_MS / 1000
            var phase = 0.0
            return ShortArray(count) { i ->
                val hz = fromHz + (toHz - fromHz) * i / count
                phase += 2 * PI * hz / SAMPLE_RATE
                val envelope = min(1.0, min(i.toDouble(), (count - 1 - i).toDouble()) / edge)
                (sin(phase) * envelope * LOUDNESS * Short.MAX_VALUE).toInt().toShort()
            }
        }

        private const val EDGE_MS = 12
        private const val LOUDNESS = 0.35
    }

    private companion object {
        const val TAG = "AssistantCues"
        const val BUZZ_MS = 40L
        const val BUZZ_GAP_MS = 90L
        const val LONG_BUZZ_MS = 120L
        const val LINK_WAIT_MS = 1_000L
        const val HEADSET_SWITCH_MS = 350L
        const val RELEASE_DELAY_MS = 600L

        /** A headset's voice link: the microphone and speaker of a call. */
        // TYPE_BLE_HEADSET is a compile-time int constant; safe to compare on API 26+.
        @SuppressLint("InlinedApi")
        val VOICE_LINKS = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET)

        @SuppressLint("InlinedApi")
        val HEADPHONES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
        )
    }
}
