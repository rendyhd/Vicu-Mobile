package com.rendyhd.vicu.voice

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.rendyhd.vicu.speech.MicrophoneAccess
import com.rendyhd.vicu.ui.screens.settings.AssistantButtonPlatform
import com.rendyhd.vicu.ui.screens.settings.AssistantButtonStatus

/**
 * Settings' view of Vicu as the digital assistant app. The role is Android's own
 * (`android.app.role.ASSISTANT`, chosen only in the system's Default apps screen): Vicu qualifies
 * with [AssistantActivity]'s `ACTION_ASSIST`. A headset's voice button is a separate choice:
 * the Bluetooth stack starts `ACTION_VOICE_COMMAND`, which the phone answers with the app picked
 * "Always" the first time (it cannot ask over the lock screen).
 */
class AndroidAssistantButton(
    context: Context,
    private val speech: SelectingSpeechInput,
) : AssistantButtonPlatform {
    private val app = context.applicationContext

    override suspend fun status(): AssistantButtonStatus {
        val pm = app.packageManager
        val vicuIsAssistant = isAssistant(app)
        val holder = if (vicuIsAssistant) app.packageName else assistantPackage()
        val headset = pm.resolveActivity(Intent(Intent.ACTION_VOICE_COMMAND), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
        // The system's chooser ("android" / intentresolver) answers while no app was picked Always.
        val headsetPackage = headset?.packageName?.takeIf { pkg ->
            pkg != "android" && !pkg.endsWith(".intentresolver") &&
                !headset.name.endsWith("ResolverActivity") && !headset.name.endsWith("ChooserActivity")
        }
        val mic = speech.microphoneAccess()
        return AssistantButtonStatus(
            assistantApp = holder?.let { labelOf(it) },
            vicuIsAssistant = vicuIsAssistant,
            headsetApp = headsetPackage?.let { labelOf(it) },
            headsetPackage = headsetPackage,
            vicuAnswersHeadset = headsetPackage == app.packageName,
            localSpeechAvailable = speech.localSpeechAvailable,
            localModel = speech.hasLocalModel(),
            micGranted = mic == MicrophoneAccess.GRANTED,
            micDenied = mic == MicrophoneAccess.DENIED,
        )
    }

    override fun openDefaultApps() {
        val screens = listOf(
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (screen in screens) {
            try {
                app.startActivity(screen.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {
                // The next one.
            }
        }
    }

    override fun setUpHeadset() {
        try {
            app.startActivity(Intent(Intent.ACTION_VOICE_COMMAND).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            // No app answers it at all; Settings keeps saying so.
        }
    }

    override fun openAppInfo(packageName: String) {
        val info = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            app.startActivity(info)
        } catch (_: ActivityNotFoundException) {
            openDefaultApps()
        }
    }

    override fun requestMicrophone(onResult: (Boolean) -> Unit) = speech.requestPermission(onResult)

    override fun openMicrophoneSettings() = speech.openSettings()

    /** The package of the assistant when another app holds the role, read where the system keeps it. */
    private fun assistantPackage(): String? {
        val keys = listOf("assistant", "voice_interaction_service") // i18n-ignore: system setting names
        for (key in keys) {
            val value = runCatching { Settings.Secure.getString(app.contentResolver, key) }.getOrNull()
            ComponentName.unflattenFromString(value.orEmpty())?.let { return it.packageName }
        }
        return null
    }

    private fun labelOf(packageName: String): String = runCatching {
        val pm = app.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
    }.getOrDefault(packageName)

    companion object {
        /** Vicu holds the digital assistant role. */
        fun isAssistant(context: Context): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
        } else {
            runCatching { Settings.Secure.getString(context.contentResolver, "assistant") }.getOrNull() // i18n-ignore: system setting name
                ?.let { ComponentName.unflattenFromString(it)?.packageName } == context.packageName
        }
    }
}
