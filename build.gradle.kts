// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kotlin.multiplatform.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
}

// The languages the app is translated into are the values-<language> folders of
// shared/src/commonMain/composeResources (docs/translating.md). Android and iOS each want them
// listed, so their settings can offer a language for Vicu: res/xml/locales_config.xml and
// CFBundleLocalizations in iosApp/project.yml. XcodeGen writes the iOS Info.plist anew from
// project.yml on every iosApp/scripts/generate.sh, so a list in Info.plist alone never reaches a
// build; the checked-in Info.plist gets the same list so that generating changes nothing. This task
// writes the lists from the folders; TranslationsTest fails while they are out of step.
tasks.register("syncLanguages") {
    group = "vicu"
    description = "Lists the translated languages for Android (locales_config.xml) and iOS (project.yml, Info.plist)."
    val resources = layout.projectDirectory.dir("shared/src/commonMain/composeResources").asFile
    val localesConfig = layout.projectDirectory.file("app/src/main/res/xml/locales_config.xml").asFile
    val projectYml = layout.projectDirectory.file("iosApp/project.yml").asFile
    val infoPlist = layout.projectDirectory.file("iosApp/Vicu/Info.plist").asFile
    doLast {
        // values-nl is "nl", values-pt-rBR is "pt-BR"; English is the unqualified values folder.
        val translated = resources.listFiles().orEmpty()
            .filter { it.isDirectory && it.name.startsWith("values-") && it.resolve("strings.xml").isFile }
            .map { it.name.removePrefix("values-").replace("-r", "-") }
            .sorted()
        val tags = listOf("en") + translated

        localesConfig.writeText(
            listOf(
                "<?xml version=\"1.0\" encoding=\"utf-8\"?>",
                "<!-- The languages Android offers for Vicu (Settings, Apps, Vicu, Language). Written by ./gradlew syncLanguages. -->",
                "<locale-config xmlns:android=\"http://schemas.android.com/apk/res/android\">",
                *tags.map { "    <locale android:name=\"$it\" />" }.toTypedArray(),
                "</locale-config>",
                "",
            ).joinToString("\n"),
        )

        // Quoted, because YAML reads a bare no (Norwegian) as false.
        val yml = projectYml.readText().replace("\r\n", "\n")
        val ymlPresent = Regex("""( +)CFBundleLocalizations:\n(?:\1  - [^\n]*\n)+""")
        check(ymlPresent.findAll(yml).count() == 1) { "iosApp/project.yml: expected one CFBundleLocalizations list" }
        projectYml.writeText(
            ymlPresent.replace(yml) { match ->
                val indent = match.groupValues[1]
                "${indent}CFBundleLocalizations:\n" + tags.joinToString("") { "$indent  - \"$it\"\n" }
            },
        )

        val tab = "\t"
        val entry = listOf(
            "$tab<key>CFBundleLocalizations</key>",
            "$tab<array>",
            *tags.map { "$tab$tab<string>$it</string>" }.toTypedArray(),
            "$tab</array>",
            "",
        ).joinToString("\n")
        val plist = infoPlist.readText().replace("\r\n", "\n")
        val present = Regex("""\t<key>CFBundleLocalizations</key>\n\t<array>\n(?:\t\t<string>[^<]*</string>\n)*\t</array>\n""")
        val next = "$tab<key>CFBundleName</key>\n"
        val updated = when {
            present.containsMatchIn(plist) -> present.replace(plist) { entry }
            next in plist -> plist.replace(next, entry + next)
            else -> error("iosApp/Vicu/Info.plist: no CFBundleLocalizations and no CFBundleName to put it before")
        }
        infoPlist.writeText(updated)
        println("Languages: ${tags.joinToString(", ")}")
    }
}

// Strings that were merged or renamed (scripts/i18n-moves.txt): "old = new" lines, # comments.
fun readStringMoves(file: File): Map<String, String> =
    file.readLines().map { it.substringBefore('#').trim() }.filter { it.isNotEmpty() }
        .associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }

tasks.register("moveStrings") {
    group = "vicu"
    description = "Moves the texts of every strings.xml to the names scripts/i18n-moves.txt gives them now."
    val resources = layout.projectDirectory.dir("shared/src/commonMain/composeResources").asFile
    val movesFile = layout.projectDirectory.file("scripts/i18n-moves.txt").asFile
    doLast {
        val moves = readStringMoves(movesFile)
        val files = resources.listFiles().orEmpty()
            .filter { it.isDirectory && it.name.startsWith("values") && it.resolve("strings.xml").isFile }
            .map { it.resolve("strings.xml") }
            .sortedBy { it.parentFile.name }
        for (file in files) {
            var text = file.readText()
            var moved = 0
            for ((from, to) in moves) {
                val element = Regex("""(?m)^[ \t]*<(string|plurals) name="${Regex.escape(from)}"[^>]*>[\s\S]*?</\1>[ \t]*\r?\n?""")
                val found = element.find(text) ?: continue
                moved++
                val targetThere = Regex("""<(string|plurals) name="${Regex.escape(to)}"""").containsMatchIn(text)
                // The new name keeps its own text; else the old text moves to the new name.
                text = if (targetThere) text.removeRange(found.range)
                else text.replaceRange(found.range, found.value.replaceFirst("name=\"$from\"", "name=\"$to\""))
            }
            if (moved > 0) file.writeText(text)
            println("${file.parentFile.name}/strings.xml: $moved moved")
        }
    }
}

tasks.register("fillStrings") {
    group = "vicu"
    description = "Fills the strings a translation lacks from strings with the same English that it words one way, " +
        "and lists English it words more than one way: ./gradlew fillStrings -Plang=nl (add -PdryRun to only list)."
    val resources = layout.projectDirectory.dir("shared/src/commonMain/composeResources").asFile
    val lang = providers.gradleProperty("lang")
    val dryRun = providers.gradleProperty("dryRun")
    doLast {
        val tag = lang.orNull ?: error("Name the language: ./gradlew fillStrings -Plang=nl")
        val folder = "values-" + tag.replace(Regex("^([a-z]{2,3})-([A-Z]{2})$"), "$1-r$2")
        val file = resources.resolve("$folder/strings.xml")
        check(file.isFile) { "There is no $folder/strings.xml" }
        val string = Regex("""<string name="([^"]+)"([^>]*)>([\s\S]*?)</string>""")
        fun read(text: String) = string.findAll(text)
            .filterNot { "translatable=\"false\"" in it.groupValues[2] }
            .associate { it.groupValues[1] to it.groupValues[3] }
        val english = read(resources.resolve("values/strings.xml").readText())
        var text = file.readText()
        val translated = read(text)
        val filled = mutableListOf<String>()
        val differ = mutableListOf<String>()
        for ((source, names) in english.keys.groupBy { english.getValue(it) }) {
            if (names.size < 2) continue
            val wordings = names.mapNotNull { translated[it] }.distinct()
            if (wordings.size > 1) {
                differ += "\n\"$source\"\n" + names.filter { it in translated }.joinToString("\n") { "  $it: ${translated[it]}" }
                continue
            }
            val wording = wordings.singleOrNull() ?: continue
            for (name in names.filterNot { it in translated }) {
                filled += name
                text = text.replace(Regex("""(\r?\n)?</resources>"""), { m -> "${m.groupValues[1]}    <string name=\"$name\">$wording</string>${m.groupValues[1].ifEmpty { "\n" }}</resources>" })
            }
        }
        val write = filled.isNotEmpty() && !dryRun.isPresent
        if (write) file.writeText(text)
        filled.forEach { println("filled $it") }
        println("${filled.size} strings ${if (write || filled.isEmpty()) "were" else "can be"} filled from strings with the same English.")
        if (differ.isNotEmpty()) {
            println("\n${differ.size} English texts are worded more than one way in $folder. That is right when the meaning differs; otherwise use one wording:")
            differ.forEach(::println)
        }
    }
}
