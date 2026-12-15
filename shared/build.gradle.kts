plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

kotlin {
    compilerOptions {
        // The expect/actual classes (Logger, Base64Decoder, PlatformContext, ...) are in Beta.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    // The AGP 9 library plugin for Kotlin Multiplatform (the old com.android.library plugin is not
    // compatible with the Kotlin Multiplatform plugin from AGP 9).
    androidLibrary {
        namespace = "com.rendyhd.vicu.shared"
        compileSdk = 36
        minSdk = 26

        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11)
        }

        // The strings in src/commonMain/composeResources reach the APK as Android assets; this
        // library plugin packages none unless asked.
        androidResources {
            enable = true
        }

        // The unit tests of this module (androidHostTest and commonTest) run on the JVM.
        withHostTest {
            // Shared code logs through android.util.Log; unit tests must not crash on it.
            isReturnDefaultValues = true
        }
    }

    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "shared"
            isStatic = true
        }

        // Local speech: native/speech (whisper.cpp) as one static library per SDK, built by
        // iosApp/scripts/build-speech.sh before this target's cinterop. Only iOS tasks reach it, so
        // the Android build and the common metadata compile never need CMake.
        val sdk = if (iosTarget.name == "iosArm64") "iphoneos" else "iphonesimulator"
        val speechDir = layout.buildDirectory.dir("speech-ios/$sdk")
        val buildSpeech = tasks.register<Exec>("buildSpeech${iosTarget.name.replaceFirstChar { it.uppercase() }}") {
            group = "build"
            description = "Builds libvicu_speech_all.a (native/speech) for $sdk."
            val script = rootProject.file("iosApp/scripts/build-speech.sh")
            inputs.files(script, rootProject.fileTree("native/speech") { include("CMakeLists.txt", "*.cpp", "*.h") })
            inputs.property("whisperSource", providers.environmentVariable("VICU_WHISPER_SOURCE_DIR").orElse(""))
            outputs.dir(speechDir.map { it.dir("lib") })
            commandLine(script.absolutePath, sdk, speechDir.get().asFile.absolutePath)
        }
        iosTarget.compilations.getByName("main").cinterops.create("vicuSpeech") {
            definitionFile.set(project.file("src/nativeInterop/cinterop/vicuSpeech.def"))
            includeDirs(rootProject.file("native/speech"))
            extraOpts("-libraryPath", speechDir.get().dir("lib").asFile.absolutePath)
            tasks.named(interopProcessingTaskName).configure { dependsOn(buildSpeech) }
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.components.resources)
            implementation(libs.navigationevent.compose)
            implementation(libs.compose.material.icons.extended)
            implementation(libs.cascade.editor)

            implementation(libs.kotlinx.datetime)
            implementation(libs.kotlinx.serialization.json)

            implementation(libs.room.runtime)
            implementation(libs.sqlite.bundled)
            implementation(libs.datastore.preferences)

            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.kotlinx.json)
            implementation(libs.ktor.client.logging)

            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)

            implementation(libs.androidx.navigation.compose)
            implementation(libs.reorderable)
            implementation(libs.coil.compose)
            implementation(libs.coil.network.core)
        }

        androidMain.dependencies {
            implementation(libs.androidx.core.ktx)
            implementation(libs.tink.android)
            implementation(libs.ktor.client.okhttp)
            // Scanning pages of notes (docs/ai-assistant-v1.md, 4.9): Play services' document scanner.
            implementation(libs.play.services.mlkit.document.scanner)
        }

        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.coil.network.ktor3)
        }

        // The platform.* bindings (Foundation, UIKit, Security) are marked experimental. Every iOS
        // source set opts in, since a source set must use the opt-ins of the ones it depends on.
        matching { it.name.startsWith("ios") }.configureEach {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("kotlinx.cinterop.BetaInteropApi")
        }

        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.sqlite.jdbc)
            implementation(libs.icu4j)
        }

        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
        }

        iosTest.dependencies {
            implementation(libs.koin.test)
        }
    }
}

// The app's text (docs/translating.md): src/commonMain/composeResources/values/strings.xml is the
// English source and values-<language>/strings.xml a translation. The plugin generates
// com.rendyhd.vicu.resources.Res with one typed accessor per string, so a key that does not exist
// does not compile; :app reads it too (notifications, widgets).
compose.resources {
    publicResClass = true
    packageOfResClass = "com.rendyhd.vicu.resources"
    generateResClass = always
}

ksp {
    // Where Room exports the schema of each database version (the migration tests read these).
    // Set here rather than through the Room Gradle plugin, which does not configure the target
    // of the AGP 9 Kotlin Multiplatform library plugin and would export nothing.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspIosArm64", libs.room.compiler)
    add("kspIosSimulatorArm64", libs.room.compiler)
}

// TranslationsTest reads the language lists outside this module, so a change in one runs it again.
tasks.withType<Test>().configureEach {
    inputs.files(
        rootProject.files("app/src/main/res/xml/locales_config.xml", "iosApp/project.yml", "iosApp/Vicu/Info.plist"),
    ).withPropertyName("languageLists").withPathSensitivity(PathSensitivity.RELATIVE)
}

// The iOS tests read test-fixtures/ from this repository (the simulator runs on this Mac and can
// read its files), at the path written into a generated constant.
val generateIosTestPaths by tasks.registering {
    val outputDir = layout.buildDirectory.dir("generated/iosTestPaths/kotlin")
    val repoRoot = rootDir.absolutePath
    inputs.property("repoRoot", repoRoot)
    outputs.dir(outputDir)
    doLast {
        val file = outputDir.get().file("com/rendyhd/vicu/util/TestPaths.kt").asFile
        file.parentFile.mkdirs()
        val escaped = repoRoot.replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")
        file.writeText(
            "package com.rendyhd.vicu.util\n\n" +
                "internal object TestPaths {\n    const val REPO_ROOT = \"$escaped\"\n}\n",
        )
    }
}
kotlin.sourceSets.matching { it.name == "iosTest" }.configureEach { kotlin.srcDir(generateIosTestPaths) }

// The AI assistant sends the prompts, schemas and tools of test-fixtures/ai-tools-v1.json exactly
// (docs/ai-assistant-v1.md): the app carries the fixture's text, written into a generated constant
// (in pieces, since one class-file string holds at most 65,535 bytes).
val generateAiContract by tasks.registering {
    val fixture = rootProject.layout.projectDirectory.file("test-fixtures/ai-tools-v1.json")
    val outputDir = layout.buildDirectory.dir("generated/aiContract/kotlin")
    inputs.file(fixture)
    outputs.dir(outputDir)
    doLast {
        val text = fixture.asFile.readText(Charsets.UTF_8).replace("\r\n", "\n")
        fun literal(s: String): String = buildString {
            append('"')
            for (c in s) {
                when {
                    c == '\\' -> append("\\\\")
                    c == '"' -> append("\\\"")
                    c == '$' -> append("\\$")
                    c == '\n' -> append("\\n")
                    c.code < 0x20 || c.code > 0x7e -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
                    else -> append(c)
                }
            }
            append('"')
        }
        val pieces = text.chunked(8_000).joinToString(",\n        ") { literal(it) }
        val file = outputDir.get().file("com/rendyhd/vicu/ai/AiContractSource.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            "package com.rendyhd.vicu.ai\n\n" +
                "/** Generated from test-fixtures/ai-tools-v1.json by :shared:generateAiContract. Do not edit. */\n" +
                "internal object AiContractSource {\n" +
                "    val json: String get() = PIECES.joinToString(\"\")\n\n" +
                "    private val PIECES = arrayOf(\n        $pieces,\n    )\n}\n",
        )
    }
}
kotlin.sourceSets.matching { it.name == "commonMain" }.configureEach { kotlin.srcDir(generateAiContract) }

// Settings, About shows the installed version's release notes, read from docs/releases/vX.Y.Z.md:
// the file every release already has (the GitHub release is made from it), so nothing is written
// twice. A version without a file of its own (a Pro test build, a version bumped before its notes
// are written) carries the newest file at or before it. :app's checkReleaseNotes and the iOS
// TestFlight script stop a release build whose file is missing.
val generateReleaseNotes by tasks.registering {
    val versionFile = rootProject.layout.projectDirectory.file("version.properties")
    val releasesDir = rootProject.layout.projectDirectory.dir("docs/releases")
    val outputDir = layout.buildDirectory.dir("generated/releaseNotes/kotlin")
    inputs.file(versionFile)
    inputs.dir(releasesDir)
    outputs.dir(outputDir)
    doLast {
        val versionName = versionFile.asFile.readLines()
            .firstOrNull { it.trim().startsWith("versionName=") }?.substringAfter('=')?.trim().orEmpty()
        fun numbers(version: String): List<Int> =
            version.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }.let { it + List(maxOf(0, 3 - it.size)) { 0 } }
        fun compare(a: List<Int>, b: List<Int>): Int =
            a.zip(b).map { (x, y) -> x.compareTo(y) }.firstOrNull { it != 0 } ?: 0
        val files = releasesDir.asFile.listFiles { f -> f.isFile && Regex("""v\d+\.\d+\.\d+\.md""").matches(f.name) }
            .orEmpty().associateBy { it.name.removePrefix("v").removeSuffix(".md") }
        val current = numbers(versionName)
        val picked = files[versionName]?.let { versionName to it }
            ?: files.entries.filter { compare(numbers(it.key), current) <= 0 }
                .maxWithOrNull { a, b -> compare(numbers(a.key), numbers(b.key)) }?.toPair()
        val notesVersion = picked?.first.orEmpty()
        val text = picked?.second?.readText(Charsets.UTF_8)?.replace("\r\n", "\n").orEmpty()
        fun literal(s: String): String = buildString {
            append('"')
            for (c in s) {
                when {
                    c == '\\' -> append("\\\\")
                    c == '"' -> append("\\\"")
                    c == '$' -> append("\\$")
                    c == '\n' -> append("\\n")
                    c.code < 0x20 || c.code > 0x7e -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
                    else -> append(c)
                }
            }
            append('"')
        }
        val pieces = text.chunked(8_000).ifEmpty { listOf("") }.joinToString(",\n        ") { literal(it) }
        val file = outputDir.get().file("com/rendyhd/vicu/util/ReleaseNotesSource.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            "package com.rendyhd.vicu.util\n\n" +
                "/** Generated from docs/releases/ by :shared:generateReleaseNotes. Do not edit. */\n" +
                "internal object ReleaseNotesSource {\n" +
                "    /** The version of the notes carried, which can be older than the app's own. */\n" +
                "    const val VERSION: String = ${literal(notesVersion)}\n\n" +
                "    val markdown: String get() = PIECES.joinToString(\"\")\n\n" +
                "    private val PIECES = arrayOf(\n        $pieces,\n    )\n}\n",
        )
    }
}
kotlin.sourceSets.matching { it.name == "commonMain" }.configureEach { kotlin.srcDir(generateReleaseNotes) }

// `-Pi18nBaseline` makes HardcodedTextTest write its baseline again instead of comparing with it
// (after text moved into composeResources; docs/translating.md, CLAUDE.md "Translations").
tasks.withType<Test>().configureEach {
    systemProperty("vicu.i18n.updateBaseline", providers.gradleProperty("i18nBaseline").isPresent.toString())
}

// The Kotlin Multiplatform library plugin has no `test` task (only testAndroidHostTest and
// allTests, which also lists the iOS targets), so `./gradlew test` would skip this module's tests.
tasks.register("test") {
    group = "verification"
    description = "Runs the JVM unit tests of this module (commonTest and androidHostTest)."
    dependsOn("testAndroidHostTest")
}
