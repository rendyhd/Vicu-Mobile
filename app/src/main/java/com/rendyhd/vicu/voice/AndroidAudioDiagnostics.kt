package com.rendyhd.vicu.voice

import android.annotation.SuppressLint
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

/**
 * Privacy-safe audio routing helpers and diagnostic formatting for Android: only device type names
 * and audio modes are ever formatted (never Bluetooth device names or MAC addresses).
 */
internal object AndroidAudioDiagnostics {
    @SuppressLint("InlinedApi")
    val VOICE_LINK_TYPES: Set<Int> = setOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
    )

    @SuppressLint("InlinedApi")
    val BLUETOOTH_AUDIO_TYPES: Set<Int> = setOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    )

    /** True when any Bluetooth audio headset or output is currently connected. */
    fun hasBluetoothAudio(audio: AudioManager?): Boolean {
        if (audio == null) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val hasComm = runCatching {
                audio.availableCommunicationDevices.any { it.type in VOICE_LINK_TYPES }
            }.getOrDefault(false)
            if (hasComm) return true
        }
        val hasInput = runCatching {
            audio.getDevices(AudioManager.GET_DEVICES_INPUTS).any { it.type in BLUETOOTH_AUDIO_TYPES }
        }.getOrDefault(false)
        if (hasInput) return true
        return runCatching {
            audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in BLUETOOTH_AUDIO_TYPES }
        }.getOrDefault(false)
    }

    data class InputCandidate(val id: Int, val type: Int, val address: String?)

    /**
     * Picks the best input device id for a Bluetooth voice link: prefers an input matching both
     * the communication device's type and hardware address, then its type, then any Bluetooth
     * voice-link input.
     */
    fun pickBluetoothInputId(
        requestedType: Int?,
        requestedAddress: String?,
        inputs: List<InputCandidate>,
    ): Int? {
        if (requestedType != null) {
            if (!requestedAddress.isNullOrEmpty()) {
                inputs.firstOrNull { it.type == requestedType && it.address == requestedAddress }?.let { return it.id }
            }
            inputs.firstOrNull { it.type == requestedType }?.let { return it.id }
        }
        return inputs.firstOrNull { it.type in VOICE_LINK_TYPES }?.id
    }

    @SuppressLint("InlinedApi")
    fun deviceTypeName(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "EARPIECE"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "SPEAKER"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "WIRED_HEADSET"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "WIRED_HEADPHONES"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "BT_SCO"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "BT_A2DP"
        AudioDeviceInfo.TYPE_USB_DEVICE -> "USB_DEVICE"
        AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB_ACCESSORY"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB_HEADSET"
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> "BUILTIN_MIC"
        AudioDeviceInfo.TYPE_HEARING_AID -> "HEARING_AID"
        AudioDeviceInfo.TYPE_BLE_HEADSET -> "BLE_HEADSET"
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> "BLE_SPEAKER"
        AudioDeviceInfo.TYPE_BLE_BROADCAST -> "BLE_BROADCAST"
        AudioDeviceInfo.TYPE_TELEPHONY -> "TELEPHONY"
        AudioDeviceInfo.TYPE_REMOTE_SUBMIX -> "REMOTE_SUBMIX"
        else -> "TYPE($type)"
    }

    @SuppressLint("InlinedApi")
    fun audioModeName(mode: Int): String = when (mode) {
        AudioManager.MODE_NORMAL -> "NORMAL"
        AudioManager.MODE_RINGTONE -> "RINGTONE"
        AudioManager.MODE_IN_CALL -> "IN_CALL"
        AudioManager.MODE_IN_COMMUNICATION -> "IN_COMMUNICATION"
        AudioManager.MODE_CALL_SCREENING -> "CALL_SCREENING"
        AudioManager.MODE_CALL_REDIRECT -> "CALL_REDIRECT"
        AudioManager.MODE_COMMUNICATION_REDIRECT -> "COMM_REDIRECT"
        else -> "MODE($mode)"
    }

    fun snapshot(audio: AudioManager?, includeOutputs: Boolean = false): String {
        if (audio == null) return "audio=unavailable"
        val mode = audioModeName(audio.mode)
        val comm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { audio.communicationDevice?.type?.let(::deviceTypeName) ?: "none" }.getOrElse { it::class.simpleName }
        } else {
            @Suppress("DEPRECATION")
            if (audio.isBluetoothScoOn) "BT_SCO(legacy)" else "none"
        }
        val availComm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                audio.availableCommunicationDevices.map { deviceTypeName(it.type) }.distinct().joinToString(",")
            }.getOrElse { it::class.simpleName }
        } else {
            "n/a"
        }
        val inputs = runCatching {
            audio.getDevices(AudioManager.GET_DEVICES_INPUTS).map { deviceTypeName(it.type) }.distinct().joinToString(",")
        }.getOrElse { it::class.simpleName }
        return buildString {
            append("mode=").append(mode)
            append(" comm=").append(comm)
            append(" availComm=[").append(availComm).append(']')
            append(" inputs=[").append(inputs).append(']')
            if (includeOutputs) {
                val outputs = runCatching {
                    audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { deviceTypeName(it.type) }.distinct().joinToString(",")
                }.getOrElse { it::class.simpleName }
                append(" outputs=[").append(outputs).append(']')
            }
        }
    }
}
