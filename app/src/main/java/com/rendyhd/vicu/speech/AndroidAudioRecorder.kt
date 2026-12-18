package com.rendyhd.vicu.speech

import android.annotation.SuppressLint
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioRecordingConfiguration
import android.media.AudioRouting
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import com.rendyhd.vicu.util.Logger
import com.rendyhd.vicu.voice.AndroidAudioDiagnostics
import com.rendyhd.vicu.voice.AndroidSpeechInput
import com.rendyhd.vicu.voice.AssistantDiagnostics
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import com.rendyhd.vicu.R

/**
 * The microphone for local speech: `AudioRecord` from the voice-recognition source (no automatic
 * gain or noise effects that would change what the model hears), 16 kHz mono 16-bit, read in
 * 100 ms pieces on its own thread and handed on as samples in [-1, 1]. The permission is the one
 * holding + already asks for, through [permission]'s prompt.
 */
class AndroidAudioRecorder(private val permission: AndroidSpeechInput) : AudioRecorder {
    private val lock = Any()
    private var session: Session? = null

    override fun access(): MicrophoneAccess = permission.microphoneAccess()

    override fun requestAccess(onResult: (Boolean) -> Unit) = permission.requestPermission(onResult)

    @SuppressLint("MissingPermission") // access() is checked first; a refusal in between throws and is caught.
    override fun start(onSamples: (FloatArray) -> Unit, onError: (String) -> Unit): Boolean = synchronized(lock) {
        if (session != null) return false
        if (access() != MicrophoneAccess.GRANTED) return false
        val minBytes = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBytes <= 0) return false
        val bufferBytes = maxOf(minBytes, CHUNK_SAMPLES * 2 * 4)
        val audio = permission.context.getSystemService(AudioManager::class.java)
        val btRoute = detectBluetoothVoiceRoute(audio)
        val primarySource = if (btRoute.useVoiceCommunication) {
            MediaRecorder.AudioSource.VOICE_COMMUNICATION
        } else {
            MediaRecorder.AudioSource.VOICE_RECOGNITION
        }
        val opened = openAndStartRecord(primarySource, bufferBytes, btRoute.preferredInput)
            ?: if (primarySource == MediaRecorder.AudioSource.VOICE_COMMUNICATION) {
                AssistantDiagnostics.note("recorder voice_comm_fallback")
                openAndStartRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, bufferBytes, null)
            } else {
                null
            }
            ?: return false
        val (record, usedSource, preferredOk) = opened
        val routed = record.routedDevice?.type?.let(AndroidAudioDiagnostics::deviceTypeName) ?: "none"
        AssistantDiagnostics.note(
            "recorder source=${sourceName(usedSource)} pref=${btRoute.preferredInput?.type?.let(AndroidAudioDiagnostics::deviceTypeName) ?: "none"}(ok=$preferredOk) routed=$routed",
        )
        val started = Session(record, onSamples, onError)
        session = started
        started.start()
        true
    }

    private data class BluetoothVoiceRoute(
        val useVoiceCommunication: Boolean,
        val preferredInput: AudioDeviceInfo?,
    )

    private data class OpenedRecord(
        val record: AudioRecord,
        val source: Int,
        val preferredOk: Boolean?,
    )

    private fun detectBluetoothVoiceRoute(audio: AudioManager?): BluetoothVoiceRoute {
        if (audio == null) return BluetoothVoiceRoute(false, null)
        val requestedType: Int?
        val requestedAddress: String?
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val active = runCatching { audio.communicationDevice }.getOrNull()
                ?.takeIf { it.type in AndroidAudioDiagnostics.VOICE_LINK_TYPES }
            // On Android 13+ with lazy SCO, communicationDevice may wait for an active
            // VOICE_COMMUNICATION stream; detect the requested BT device while in comm mode.
            val target = active ?: if (audio.mode == AudioManager.MODE_IN_COMMUNICATION) {
                runCatching { audio.availableCommunicationDevices }.getOrNull()
                    ?.firstOrNull { it.type in AndroidAudioDiagnostics.VOICE_LINK_TYPES }
            } else {
                null
            }
            if (target == null) return BluetoothVoiceRoute(false, null)
            requestedType = target.type
            requestedAddress = target.address
        } else {
            @Suppress("DEPRECATION")
            val scoActive = audio.isBluetoothScoOn || audio.mode == AudioManager.MODE_IN_COMMUNICATION
            if (!scoActive) return BluetoothVoiceRoute(false, null)
            val inputs = audio.getDevices(AudioManager.GET_DEVICES_INPUTS)
            if (inputs.none { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO }) {
                return BluetoothVoiceRoute(false, null)
            }
            requestedType = AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            requestedAddress = null
        }
        val inputs = runCatching { audio.getDevices(AudioManager.GET_DEVICES_INPUTS).toList() }.getOrDefault(emptyList())
        val candidates = inputs.map { dev ->
            val addr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) dev.address else null
            AndroidAudioDiagnostics.InputCandidate(dev.id, dev.type, addr)
        }
        val pickedId = AndroidAudioDiagnostics.pickBluetoothInputId(requestedType, requestedAddress, candidates)
        val preferred = pickedId?.let { id -> inputs.firstOrNull { it.id == id } }
        return BluetoothVoiceRoute(useVoiceCommunication = true, preferredInput = preferred)
    }

    @SuppressLint("MissingPermission")
    private fun openAndStartRecord(source: Int, bufferBytes: Int, preferredInput: AudioDeviceInfo?): OpenedRecord? {
        val record = try {
            AudioRecord(
                source,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes,
            )
        } catch (e: IllegalArgumentException) {
            Logger.w(TAG, "No recorder: ${e.message}")
            return null
        } catch (e: SecurityException) {
            Logger.w(TAG, "Microphone not allowed: ${e.message}")
            return null
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return null
        }
        val preferredOk = preferredInput?.let { runCatching { record.setPreferredDevice(it) }.getOrDefault(false) }
        try {
            record.startRecording()
        } catch (e: IllegalStateException) {
            Logger.w(TAG, "Could not start recording: ${e.message}")
            record.release()
            return null
        }
        // Another app holding the microphone leaves the recorder stopped.
        if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            record.release()
            return null
        }
        return OpenedRecord(record, source, preferredOk)
    }

    private fun sourceName(source: Int): String = when (source) {
        MediaRecorder.AudioSource.VOICE_COMMUNICATION -> "VOICE_COMMUNICATION"
        MediaRecorder.AudioSource.VOICE_RECOGNITION -> "VOICE_RECOGNITION"
        else -> "SOURCE($source)"
    }

    override fun stop() {
        val current = synchronized(lock) { session.also { session = null } } ?: return
        current.finish()
    }

    /** One recording: its thread reads until [finish], then stops and releases the recorder. */
    private inner class Session(
        private val record: AudioRecord,
        private val onSamples: (FloatArray) -> Unit,
        private val onError: (String) -> Unit,
    ) {
        @Volatile
        private var running = true

        private val failed = AtomicBoolean(false)

        private val thread = Thread(::readLoop, "vicu-audio-recorder").apply { isDaemon = true }
        private var silencedWatch: Any? = null
        private var routingWatch: AudioRouting.OnRoutingChangedListener? = null
        private var lastRoutedType: Int? = record.routedDevice?.type

        fun start() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) silencedWatch = watchSilenced()
            routingWatch = watchRouting()
            thread.start()
        }

        /** Returns once no more samples will be delivered (unless called from that delivery itself). */
        fun finish() {
            running = false
            if (Thread.currentThread() !== thread) {
                try {
                    thread.join(JOIN_MILLIS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }

        private fun readLoop() {
            val pcm = ShortArray(CHUNK_SAMPLES)
            try {
                while (running) {
                    val read = record.read(pcm, 0, pcm.size)
                    if (read < 0) {
                        fail(permission.context.getString(R.string.mic_stopped_code, read))
                        break
                    }
                    if (read == 0 || !running) continue
                    val samples = FloatArray(read) { pcm[it] / 32768f }
                    onSamples(samples)
                }
            } catch (e: RuntimeException) {
                fail(permission.context.getString(R.string.mic_stopped_reason, e.message.orEmpty()))
            } finally {
                unwatchRouting()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) unwatchSilenced()
                try {
                    record.stop()
                } catch (_: IllegalStateException) {
                }
                record.release()
                synchronized(lock) { if (session === this) session = null }
            }
        }

        private fun fail(message: String) {
            if (!failed.compareAndSet(false, true)) return
            running = false
            Logger.w(TAG, message)
            onError(message)
        }

        /** Logs dynamic input route switches (e.g. BUILTIN_MIC -> BT_SCO) for diagnostics. */
        private fun watchRouting(): AudioRouting.OnRoutingChangedListener {
            val listener = AudioRouting.OnRoutingChangedListener { router ->
                val routedType = router?.routedDevice?.type
                if (routedType != lastRoutedType) {
                    lastRoutedType = routedType
                    val name = routedType?.let(AndroidAudioDiagnostics::deviceTypeName) ?: "none"
                    AssistantDiagnostics.note("routing_changed routed=$name")
                }
            }
            runCatching { record.addOnRoutingChangedListener(listener, mainHandler) }
            return listener
        }

        private fun unwatchRouting() {
            val listener = routingWatch ?: return
            routingWatch = null
            runCatching { record.removeOnRoutingChangedListener(listener) }
        }

        /** Android 10 and later silence a recording when another app (a call) takes the microphone. */
        @RequiresApi(Build.VERSION_CODES.Q)
        private fun watchSilenced(): Any {
            var lastConfigKey: String? = null
            val callback = object : AudioManager.AudioRecordingCallback() {
                override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>) {
                    val mine = configs.firstOrNull { it.clientAudioSessionId == record.audioSessionId } ?: return
                    val dev = mine.audioDevice?.type?.let(AndroidAudioDiagnostics::deviceTypeName) ?: "none"
                    val key = "$dev:${mine.isClientSilenced}"
                    if (key != lastConfigKey) {
                        lastConfigKey = key
                        AssistantDiagnostics.note("rec_config device=$dev silenced=${mine.isClientSilenced}")
                    }
                    if (mine.isClientSilenced && running) fail(permission.context.getString(R.string.mic_in_use))
                }
            }
            record.registerAudioRecordingCallback(callbackExecutor, callback)
            return callback
        }

        @RequiresApi(Build.VERSION_CODES.Q)
        private fun unwatchSilenced() {
            val callback = silencedWatch as? AudioManager.AudioRecordingCallback ?: return
            try {
                record.unregisterAudioRecordingCallback(callback)
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    private companion object {
        const val TAG = "AudioRecorder"
        const val SAMPLE_RATE = 16_000
        const val CHUNK_SAMPLES = SAMPLE_RATE / 10
        const val JOIN_MILLIS = 2_000L
        val mainHandler by lazy { Handler(Looper.getMainLooper()) }
        val callbackExecutor by lazy {
            Executors.newSingleThreadExecutor { Thread(it, "vicu-audio-watch").apply { isDaemon = true } }
        }
    }
}
