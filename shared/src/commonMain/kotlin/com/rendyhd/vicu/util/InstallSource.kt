package com.rendyhd.vicu.util

import com.rendyhd.vicu.data.local.PlatformContext

/**
 * Where this copy of the app came from, which decides how Settings, About handles updates: an APK
 * from GitHub (or any installer other than Google Play) checks GitHub's latest release; Google Play,
 * the App Store and TestFlight update the app themselves, so About only links to the store; a test
 * build (debug, or a version with a suffix such as the Pro builds' 3.0.0-pro.N) checks nothing.
 * The GitHub APK and the Play app are the same build with the same key, so only the installer
 * Android reports tells them apart.
 */
enum class InstallSource {
    GITHUB,
    GOOGLE_PLAY,
    APP_STORE,
    TESTFLIGHT,
    TEST_BUILD,
    ;

    /** Whether the app looks for new versions on GitHub itself. */
    val checksGitHub: Boolean get() = this == GITHUB

    companion object {
        const val GOOGLE_PLAY_PACKAGE = "com.android.vending"

        /** The source from the platform's answer, with test builds taken out first. */
        fun of(platform: InstallSource, isDebug: Boolean, versionName: String): InstallSource =
            if (isDebug || AppVersion.isTestBuild(versionName)) TEST_BUILD else platform

        /** Android: the package name of the installer, null when Android does not know it (adb, some file managers). */
        fun ofAndroidInstaller(installer: String?): InstallSource =
            if (installer == GOOGLE_PLAY_PACKAGE) GOOGLE_PLAY else GITHUB
    }
}

/** What the platform says about the installer, before [InstallSource.of] looks at test builds. */
expect fun platformInstallSource(context: PlatformContext): InstallSource

/** The operating system and its version, for a bug report: "Android 16", "iOS 26.1". */
expect fun operatingSystemDescription(): String
