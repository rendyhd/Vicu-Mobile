package com.rendyhd.vicu.voice

import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidAudioDiagnosticsTest {
    @Test
    fun pickBluetoothInputPrefersExactTypeAndAddressThenTypeThenAnyVoiceLink() {
        val builtin = AndroidAudioDiagnostics.InputCandidate(id = 1, type = AudioDeviceInfo.TYPE_BUILTIN_MIC, address = "")
        val scoA = AndroidAudioDiagnostics.InputCandidate(id = 2, type = AudioDeviceInfo.TYPE_BLUETOOTH_SCO, address = "AA:BB")
        val scoB = AndroidAudioDiagnostics.InputCandidate(id = 3, type = AudioDeviceInfo.TYPE_BLUETOOTH_SCO, address = "CC:DD")
        val ble = AndroidAudioDiagnostics.InputCandidate(id = 4, type = AudioDeviceInfo.TYPE_BLE_HEADSET, address = "EE:FF")
        val a2dp = AndroidAudioDiagnostics.InputCandidate(id = 5, type = AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, address = "AA:BB")

        assertEquals(
            3,
            AndroidAudioDiagnostics.pickBluetoothInputId(
                requestedType = AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                requestedAddress = "CC:DD",
                inputs = listOf(builtin, scoA, scoB, ble, a2dp),
            ),
        )
        assertEquals(
            4,
            AndroidAudioDiagnostics.pickBluetoothInputId(
                requestedType = AudioDeviceInfo.TYPE_BLE_HEADSET,
                requestedAddress = "99:99",
                inputs = listOf(builtin, scoA, ble),
            ),
        )
        assertEquals(
            2,
            AndroidAudioDiagnostics.pickBluetoothInputId(
                requestedType = AudioDeviceInfo.TYPE_BLE_HEADSET,
                requestedAddress = null,
                inputs = listOf(builtin, scoA, a2dp),
            ),
        )
        assertNull(
            AndroidAudioDiagnostics.pickBluetoothInputId(
                requestedType = AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                requestedAddress = "AA:BB",
                inputs = listOf(builtin, a2dp),
            ),
        )
    }

    @Test
    fun deviceAndModeNamesFormatReadableTokens() {
        assertEquals("BT_SCO", AndroidAudioDiagnostics.deviceTypeName(AudioDeviceInfo.TYPE_BLUETOOTH_SCO))
        assertEquals("BLE_HEADSET", AndroidAudioDiagnostics.deviceTypeName(AudioDeviceInfo.TYPE_BLE_HEADSET))
        assertEquals("BUILTIN_MIC", AndroidAudioDiagnostics.deviceTypeName(AudioDeviceInfo.TYPE_BUILTIN_MIC))
        assertEquals("IN_COMMUNICATION", AndroidAudioDiagnostics.audioModeName(AudioManager.MODE_IN_COMMUNICATION))
        assertEquals("NORMAL", AndroidAudioDiagnostics.audioModeName(AudioManager.MODE_NORMAL))
    }

    @Test
    fun bluetoothAccessHandlesApiLevelsAndClearsStaleAskedOnGrant() {
        assertEquals(
            BluetoothAccess.NOT_REQUIRED,
            AndroidAssistantButton.bluetoothAccess(sdkInt = Build.VERSION_CODES.R, granted = false, asked = true),
        )
        assertEquals(
            BluetoothAccess.NOT_ASKED,
            AndroidAssistantButton.bluetoothAccess(sdkInt = Build.VERSION_CODES.S, granted = false, asked = false),
        )
        assertEquals(
            BluetoothAccess.DENIED,
            AndroidAssistantButton.bluetoothAccess(sdkInt = Build.VERSION_CODES.S, granted = false, asked = true),
        )
        var cleared = false
        assertEquals(
            BluetoothAccess.GRANTED,
            AndroidAssistantButton.bluetoothAccess(
                sdkInt = Build.VERSION_CODES.S,
                granted = true,
                asked = true,
                clearAsked = { cleared = true },
            ),
        )
        assertTrue(cleared)
        var clearedWhenNotAsked = false
        assertEquals(
            BluetoothAccess.GRANTED,
            AndroidAssistantButton.bluetoothAccess(
                sdkInt = Build.VERSION_CODES.S,
                granted = true,
                asked = false,
                clearAsked = { clearedWhenNotAsked = true },
            ),
        )
        assertFalse(clearedWhenNotAsked)
    }
}
