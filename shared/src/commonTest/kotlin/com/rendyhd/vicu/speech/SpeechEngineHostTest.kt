package com.rendyhd.vicu.speech

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
