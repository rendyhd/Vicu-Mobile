package com.rendyhd.vicu.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReleaseNotesTest {
    private val sample = """
        # Vicu 3.0.2 for Android and iOS

        Vicu 3.0.2 adds a Simplified Chinese translation and
        fixes for **recurring** notifications.

        ### Languages

        - **Simplified Chinese (`zh-CN`).** Choose it in **Settings, General, Language**. Thanks to [@SomeBottle](https://github.com/SomeBottle). ([#122](https://github.com/rendyhd/Vicu-Mobile/pull/122))

        ### Vicu Pro

        Pro adds two layers.

        - **Promises.** Track what you said you'd do,
          wrapped onto a second line.
          - A nested point.
        - A bullet without a title ([#120](https://x/120), [#113](https://x/113))

        ### Issues and pull requests closed

        - [#118](https://github.com/rendyhd/Vicu-Mobile/pull/118) Add optional project grouping

        Thanks to [@SomeBottle](https://github.com/SomeBottle) for the pull requests.

        **Full changelog:** https://github.com/rendyhd/Vicu-Mobile/compare/v3.0.1...v3.0.2

        ### Get it

        - **iPhone and iPad**: [App Store](https://apps.apple.com/)
    """.trimIndent()

    @Test
    fun readsVersionIntroAndSections() {
        val notes = ReleaseNotes.parse(sample)
        assertEquals("3.0.2", notes.version)
        assertEquals("Vicu 3.0.2 adds a Simplified Chinese translation and fixes for recurring notifications.", notes.intro)
        assertEquals(listOf("Languages", "Vicu Pro"), notes.sections.map { it.heading })
        assertEquals("Pro adds two layers.", notes.sections[1].text)
    }

    @Test
    fun boldOpeningsAreTheHighlights() {
        val notes = ReleaseNotes.parse(sample)
        assertEquals(
            listOf("Simplified Chinese (zh-CN)", "Promises", "A bullet without a title"),
            notes.highlights,
        )
    }

    @Test
    fun itemBodiesLoseMarkdownAndReferences() {
        val items = ReleaseNotes.parse(sample).items
        assertEquals("Choose it in Settings, General, Language. Thanks to @SomeBottle.", items[0].body)
        assertEquals("Track what you said you'd do, wrapped onto a second line.\nA nested point.", items[1].body)
        assertEquals("", items[2].title)
        assertEquals("A bullet without a title", items[2].body)
    }

    @Test
    fun releasePageSectionsAreLeftOut() {
        val notes = ReleaseNotes.parse(sample)
        val all = notes.sections.joinToString { it.heading + it.text + it.items }
        assertFalse("project grouping" in all)
        assertFalse("Full changelog" in all)
        assertFalse("App Store" in all)
        assertTrue(ReleaseNotes.isLeftOut("Issues and pull requests closed"))
        assertTrue(ReleaseNotes.isLeftOut("Support Vicu"))
        assertTrue(ReleaseNotes.isLeftOut("## Changelog".removePrefix("## ")))
        assertFalse(ReleaseNotes.isLeftOut("Fixes"))
    }

    @Test
    fun emptyAndPlainTextAreRead() {
        assertTrue(ReleaseNotes.parse("").isEmpty)
        val plain = ReleaseNotes.parse("Just a line of text.")
        assertEquals("Just a line of text.", plain.intro)
        assertEquals("", plain.version)
    }

    /** The notes the build carries (docs/releases, through :shared:generateReleaseNotes) read cleanly. */
    @Test
    fun theCarriedNotesRead() {
        val notes = ReleaseNotes.parse(ReleaseNotesSource.markdown)
        assertEquals(ReleaseNotesSource.VERSION, notes.version)
        assertTrue(notes.highlights.isNotEmpty())
        assertTrue(notes.highlights.none { "](" in it || "**" in it })
        assertTrue(notes.sections.none { ReleaseNotes.isLeftOut(it.heading) })
    }

    @Test
    fun crlfLineEndingsAreRead() {
        val notes = ReleaseNotes.parse(sample.replace("\n", "\r\n"))
        assertEquals(3, notes.items.size)
    }
}

class AppVersionTest {
    @Test
    fun numbersCompareAsNumbers() {
        assertTrue(AppVersion.isNewer("3.9.0", "3.10.0"))
        assertTrue(AppVersion.isNewer("3.0.2", "3.0.3"))
        assertFalse(AppVersion.isNewer("3.0.2", "3.0.2"))
        assertFalse(AppVersion.isNewer("3.0.3", "3.0.2"))
        assertTrue(AppVersion.isNewer("3.0", "3.0.1"))
        assertEquals(0, AppVersion.compare("v3.0.2", "3.0.2"))
    }

    @Test
    fun suffixesComeBeforeTheRelease() {
        assertTrue(AppVersion.isNewer("3.1.0-beta.1", "3.1.0"))
        assertTrue(AppVersion.isNewer("3.1.0-beta.1", "3.1.0-beta.2"))
        assertTrue(AppVersion.isNewer("3.1.0-beta.9", "3.1.0-beta.10"))
        assertTrue(AppVersion.isNewer("3.1.0-1", "3.1.0-alpha"))
        assertEquals(0, AppVersion.compare("3.1.0+build.5", "3.1.0"))
    }

    @Test
    fun testBuilds() {
        assertTrue(AppVersion.isTestBuild("3.0.0-pro.12"))
        assertTrue(AppVersion.isTestBuild("3.0.2-debug"))
        assertFalse(AppVersion.isTestBuild("3.0.2"))
        assertFalse(AppVersion.isTestBuild("3.0.2+build-5"))
    }

    @Test
    fun installSource() {
        assertEquals(InstallSource.GOOGLE_PLAY, InstallSource.ofAndroidInstaller("com.android.vending"))
        assertEquals(InstallSource.GITHUB, InstallSource.ofAndroidInstaller(null))
        assertEquals(InstallSource.GITHUB, InstallSource.ofAndroidInstaller("com.google.android.packageinstaller"))
        assertEquals(InstallSource.TEST_BUILD, InstallSource.of(InstallSource.GOOGLE_PLAY, isDebug = false, versionName = "3.0.0-pro.4"))
        assertEquals(InstallSource.TEST_BUILD, InstallSource.of(InstallSource.GITHUB, isDebug = true, versionName = "3.0.2"))
        assertEquals(InstallSource.APP_STORE, InstallSource.of(InstallSource.APP_STORE, isDebug = false, versionName = "3.0.2"))
    }
}
