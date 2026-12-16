package com.rendyhd.vicu.speech

import android.os.Build
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidSpeechEngineNativeTest {
    @Test
    fun nonArm64AbisAlwaysFit() {
        assertTrue(AndroidSpeechEngineNative.processorFits("armeabi-v7a", { null }, Build.VERSION_CODES.O))
        assertTrue(AndroidSpeechEngineNative.processorFits("x86_64", { null }, Build.VERSION_CODES.O))
        assertTrue(AndroidSpeechEngineNative.processorFits(null, { null }, Build.VERSION_CODES.O))
    }

    @Test
    fun arm64WithDotprodAndFp16FitsIncludingTabsAndExtraSpaces() {
        assertTrue(
            AndroidSpeechEngineNative.processorFits(
                primaryAbi = "arm64-v8a",
                readCpuFeatures = { "Features\t: fp asimd  asimdhp\tasimddp crc32" },
                sdkInt = Build.VERSION_CODES.O,
            ),
        )
    }

    @Test
    fun arm64WithoutDotprodOrFp16IsRejectedEvenOnNewAndroid() {
        assertFalse(
            AndroidSpeechEngineNative.processorFits(
                primaryAbi = "arm64-v8a",
                readCpuFeatures = { "Features\t: fp asimd evtstrm aes pmull sha1 sha2 crc32" },
                sdkInt = Build.VERSION_CODES.S + 5,
            ),
        )
        assertFalse(
            AndroidSpeechEngineNative.processorFits(
                primaryAbi = "arm64-v8a",
                readCpuFeatures = { "Features\t: fp asimd asimdhp" },
                sdkInt = Build.VERSION_CODES.S + 5,
            ),
        )
        assertFalse(
            AndroidSpeechEngineNative.processorFits(
                primaryAbi = "arm64-v8a",
                readCpuFeatures = { "Features\t: fp asimd asimddp" },
                sdkInt = Build.VERSION_CODES.S + 5,
            ),
        )
    }

    @Test
    fun unreadableOrRedactedCpuInfoFallsBackToAndroid12PlusOnArm64() {
        assertTrue(AndroidSpeechEngineNative.processorFits("arm64-v8a", { null }, Build.VERSION_CODES.S))
        assertTrue(AndroidSpeechEngineNative.processorFits("arm64-v8a", { "Features\t:   " }, Build.VERSION_CODES.S))
        assertFalse(AndroidSpeechEngineNative.processorFits("arm64-v8a", { null }, Build.VERSION_CODES.R))
        assertFalse(AndroidSpeechEngineNative.processorFits("arm64-v8a", { "Features\t: " }, Build.VERSION_CODES.R))
    }
}
