package com.rendyhd.vicu.speech

import android.os.Build
import com.rendyhd.vicu.util.Logger
import java.io.File
import java.io.IOException

/**
 * The JNI entry points of `libvicu_speech.so` (`native/speech/vicu_speech_jni.cpp`). The native
 * names follow this class and method names, so R8 keeps both (`proguard-rules.pro`).
 */
internal object VicuSpeechJni {
    @JvmStatic external fun version(): String?
    @JvmStatic external fun vadOpen(path: String, threads: Int): Long
    @JvmStatic external fun vadFeed(vad: Long, samples: FloatArray, count: Int, outProbs: FloatArray): Int
    @JvmStatic external fun vadReset(vad: Long)
    @JvmStatic external fun vadClose(vad: Long)
    @JvmStatic external fun modelOpen(path: String, engine: Int, useGpu: Boolean): Long
    @JvmStatic external fun transcribe(
        model: Long,
        samples: FloatArray,
        count: Int,
        language: String?,
        prompt: String?,
        threads: Int,
    ): String?
    @JvmStatic external fun abort(model: Long)
    @JvmStatic external fun modelClose(model: Long)
}

/**
 * [SpeechEngineNative] over JNI. The library is built for arm64-v8a, armeabi-v7a and x86_64; on
 * any other processor (32-bit x86) it is missing, [isLoaded] is false and every call answers
 * "nothing" (0, -1 or null) instead of throwing. Loading happens on first use, not when Koin
 * builds this. The arm64 build uses ARMv8.2's dot-product and half-precision instructions
 * (`native/speech/CMakeLists.txt`), so an older 64-bit processor gets no local speech instead of a
 * crash.
 */
class AndroidSpeechEngineNative : SpeechEngineNative {

    override val isLoaded: Boolean by lazy {
        if (!processorFits()) {
            Logger.w(TAG, "No local speech: the processor lacks the dot-product or half-precision instructions")
            return@lazy false
        }
        try {
            System.loadLibrary(LIBRARY)
            true
        } catch (e: UnsatisfiedLinkError) {
            Logger.w(TAG, "No speech library for this device: ${e.message}")
            false
        } catch (e: SecurityException) {
            Logger.w(TAG, "Speech library not allowed: ${e.message}")
            false
        }
    }

    override fun version(): String? = if (isLoaded) VicuSpeechJni.version() else null

    override fun vadOpen(path: String, threads: Int): Long =
        if (isLoaded) VicuSpeechJni.vadOpen(path, threads) else 0L

    override fun vadFeed(vad: Long, samples: FloatArray, count: Int, outProbs: FloatArray): Int {
        if (!isLoaded || vad == 0L || count < 0 || count > samples.size) return -1
        return VicuSpeechJni.vadFeed(vad, samples, count, outProbs)
    }

    override fun vadReset(vad: Long) {
        if (isLoaded && vad != 0L) VicuSpeechJni.vadReset(vad)
    }

    override fun vadClose(vad: Long) {
        if (isLoaded && vad != 0L) VicuSpeechJni.vadClose(vad)
    }

    override fun modelOpen(path: String, engine: Int, useGpu: Boolean): Long =
        if (isLoaded) VicuSpeechJni.modelOpen(path, engine, useGpu) else 0L

    override fun transcribe(
        model: Long,
        samples: FloatArray,
        count: Int,
        language: String?,
        prompt: String?,
        threads: Int,
    ): String? {
        if (!isLoaded || model == 0L || count <= 0 || count > samples.size) return null
        return VicuSpeechJni.transcribe(model, samples, count, language, prompt, threads)
    }

    override fun abort(model: Long) {
        if (isLoaded && model != 0L) VicuSpeechJni.abort(model)
    }

    override fun modelClose(model: Long) {
        if (isLoaded && model != 0L) VicuSpeechJni.modelClose(model)
    }

    /** Off arm64 the build needs nothing extra; on arm64 the kernel lists `asimddp` and `asimdhp`. */
    private fun processorFits(): Boolean = processorFits(
        primaryAbi = Build.SUPPORTED_ABIS?.firstOrNull(),
        readCpuFeatures = ::readProcCpuFeatures,
        sdkInt = Build.VERSION.SDK_INT,
    )

    private fun readProcCpuFeatures(): String? = try {
        File("/proc/cpuinfo").useLines { lines ->
            lines.firstOrNull { line ->
                val trimmed = line.trimStart()
                trimmed.startsWith(FEATURES_PREFIX, ignoreCase = true) &&
                    trimmed.length > FEATURES_PREFIX.length &&
                    (trimmed[FEATURES_PREFIX.length] == ':' || trimmed[FEATURES_PREFIX.length].isWhitespace())
            }
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    internal companion object {
        const val TAG = "SpeechEngine"
        const val LIBRARY = "vicu_speech"
        private const val FEATURES_PREFIX = "Features"
        private val WHITESPACE = Regex("\\s+")

        /**
         * Checks whether an arm64 processor supports the ARMv8.2 dot-product and half-precision
         * instructions `libvicu_speech.so` is compiled with. If `/proc/cpuinfo` is unreadable or
         * redacted on a hardened system, Android 12+ arm64 devices fall back to trying to load the
         * library instead of silently disabling local speech.
         */
        internal fun processorFits(
            primaryAbi: String?,
            readCpuFeatures: () -> String?,
            sdkInt: Int,
        ): Boolean {
            // Null in JVM tests, where Android's classes are stubs.
            if (primaryAbi != "arm64-v8a") return true
            val features = readCpuFeatures() ?: return sdkInt >= Build.VERSION_CODES.S
            val rawFlags = features.substringAfter(':', "").trim()
            if (rawFlags.isEmpty()) return sdkInt >= Build.VERSION_CODES.S
            val flags = rawFlags.split(WHITESPACE).toSet()
            return "asimddp" in flags && "asimdhp" in flags
        }
    }
}
