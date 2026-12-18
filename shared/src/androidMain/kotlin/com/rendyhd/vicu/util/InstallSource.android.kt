package com.rendyhd.vicu.util

import android.os.Build
import com.rendyhd.vicu.data.local.PlatformContext

actual fun platformInstallSource(context: PlatformContext): InstallSource {
    val app = context.context
    val installer = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            app.packageManager.getInstallSourceInfo(app.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            app.packageManager.getInstallerPackageName(app.packageName)
        }
    }.getOrNull()
    return InstallSource.ofAndroidInstaller(installer)
}

actual fun operatingSystemDescription(): String {
    // Nullable: the JVM tests' android.jar stubs leave the field null.
    val release: String? = Build.VERSION.RELEASE
    // i18n-ignore: a bug-report detail
    return if (release.isNullOrBlank()) "Android" else "Android $release"
}
