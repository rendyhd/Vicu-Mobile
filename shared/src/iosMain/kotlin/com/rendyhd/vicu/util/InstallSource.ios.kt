package com.rendyhd.vicu.util

import com.rendyhd.vicu.data.local.PlatformContext
import platform.Foundation.NSBundle
import platform.UIKit.UIDevice

/** TestFlight builds carry a sandbox receipt; App Store builds a production one. */
actual fun platformInstallSource(context: PlatformContext): InstallSource =
    if (NSBundle.mainBundle.appStoreReceiptURL?.lastPathComponent == "sandboxReceipt") {
        InstallSource.TESTFLIGHT
    } else {
        InstallSource.APP_STORE
    }

actual fun operatingSystemDescription(): String =
    "${UIDevice.currentDevice.systemName} ${UIDevice.currentDevice.systemVersion}"
