package com.rendyhd.vicu.speech

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpeechEngineHostTest {
    @Test
    fun vadDoesNotBlockWhileModelIsLoading() = runBlocking {
        val modelStarted = CompletableDeferred<Unit>()
        val releaseModel = CompletableDeferred<Unit>()
        val native = object : SpeechEngineNative {
            override val isLoaded = true
            override fun version() = "test"
            override fun vadOpen(path: String, threads: Int) = 11L
            override fun vadFeed(vad: Long, samples: FloatArray, count: Int, outProbs: FloatArray) = 0
            override fun vadReset(vad: Long) = Unit
            override fun vadClose(vad: Long) = Unit
            override fun modelOpen(path: String, engine: Int, useGpu: Boolean): Long {
                modelStarted.complete(Unit)
                runBlocking { releaseModel.await() }
                return 22L
            }
            override fun transcribe(model: Long, samples: FloatArray, count: Int, language: String?, prompt: String?, threads: Int) = null
            override fun abort(model: Long) = Unit
            override fun modelClose(model: Long) = Unit
        }
        val storage = object : SpeechStorage {
            override fun modelsDirectory() = "/tmp"
            override suspend fun vadModelPath() = "/tmp/vad.bin"
            override fun totalMemoryBytes() = 0L
            override fun isUnmeteredNetwork() = true
            override fun freeBytes() = 0L
        }
        val host = SpeechEngineHost(native, storage, Dispatchers.Default)

        val modelJob = async(Dispatchers.Default) { host.model("/tmp/model.bin", SpeechEngineNative.ENGINE_WHISPER) }
        modelStarted.await()

        // Must complete without waiting for modelOpen() to finish.
        assertEquals(11L, host.vad())

        releaseModel.complete(Unit)
        assertEquals(22L, modelJob.await())
    }

    @Test
    fun localSpeechCompletesAndClosesEventsWhenMicFailsOrCancelledEarly() = runBlocking {
        val native = object : SpeechEngineNative {
            override val isLoaded = true
            override fun version() = "test"
            override fun vadOpen(path: String, threads: Int) = 11L
            override fun vadFeed(vad: Long, samples: FloatArray, count: Int, outProbs: FloatArray) = 0
            override fun vadReset(vad: Long) = Unit
            override fun vadClose(vad: Long) = Unit
            override fun modelOpen(path: String, engine: Int, useGpu: Boolean) = 22L
            override fun transcribe(model: Long, samples: FloatArray, count: Int, language: String?, prompt: String?, threads: Int) = null
            override fun abort(model: Long) = Unit
            override fun modelClose(model: Long) = Unit
        }
        val storage = object : SpeechStorage {
            override fun modelsDirectory() = "/tmp"
            override suspend fun vadModelPath() = "/tmp/vad.bin"
            override fun totalMemoryBytes() = 0L
            override fun isUnmeteredNetwork() = true
            override fun freeBytes() = 0L
        }
        val host = SpeechEngineHost(native, storage, Dispatchers.Default)
        val spec = SpeechModelSpec.catalog.first()

        // 1. Microphone fails to start: finish() and events must complete without hanging.
        val failingRecorder = object : AudioRecorder {
            override fun access() = MicrophoneAccess.GRANTED
            override fun requestAccess(onResult: (Boolean) -> Unit) = onResult(true)
            override fun start(onSamples: (FloatArray) -> Unit, onError: (String) -> Unit) = false
            override fun stop() = Unit
        }
        val failedSession = LocalSpeechSession(host, failingRecorder, this, "/tmp/m.bin", spec, "auto", null, endOfTurnMs = 500L)
        assertFalse(failedSession.start())
        withTimeout(2_000) {
            assertEquals("", failedSession.finish())
            assertEquals(emptyList(), failedSession.events.toList())
        }

        // 2. Cancelled before start() reaches recorder.start(): finish() and events must complete.
        val okRecorder = object : AudioRecorder {
            override fun access() = MicrophoneAccess.GRANTED
            override fun requestAccess(onResult: (Boolean) -> Unit) = onResult(true)
            override fun start(onSamples: (FloatArray) -> Unit, onError: (String) -> Unit) = true
            override fun stop() = Unit
        }
        val cancelledSession = LocalSpeechSession(host, okRecorder, this, "/tmp/m.bin", spec, "auto", null, endOfTurnMs = 500L)
        cancelledSession.cancel()
        assertTrue(cancelledSession.start())
        withTimeout(2_000) {
            assertEquals("", cancelledSession.finish())
            assertEquals(emptyList(), cancelledSession.events.toList())
        }
    }
}
