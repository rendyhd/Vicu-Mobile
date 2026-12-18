package com.rendyhd.vicu.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Text a person reads belongs in `composeResources/values/strings.xml` and reaches the screen
 * through `stringResource` or [UiText] (CLAUDE.md "Translations"). A baseline records how many
 * hardcoded texts each file still has; a file may only go down.
 *
 * The scan reads every string literal of the production code and counts one when it is handed
 * to `Text(...)`, to a named argument that holds text (`label = "..."`, `contentDescription =
 * "..."`) or to `post("...")`, or when it reads like a sentence or a label anywhere (a capital
 * word followed by a lower-case word, as `looksLikeProse` of the desktop's `scripts/i18n.mjs`).
 * It leaves alone what is not for a person: a comparison (`== "..."`, `"..." ->`, `"..." to`),
 * a log call, `require`, `check`, `error`, an exception's message, a `Regex`, an annotation, an
 * English sentence written beside its catalog text (`text = UiText...` on its line or the two
 * after it, as the next argument, or `failureOf(...)`), and
 * every line with `i18n-ignore` in a comment, on it or on the line above, or between
 * `// i18n-ignore-start: why` and `// i18n-ignore-end`.
 *
 * After moving text into the catalog, write the baseline again:
 * `./gradlew :shared:testAndroidHostTest --tests "*HardcodedTextTest" -Pi18nBaseline`
 */
class HardcodedTextTest {

    private val root: File = TranslationsTest.repoRoot()
    private val baselineFile = File(root, "shared/src/androidHostTest/resources/i18n/hardcoded-text-baseline.txt")

    /** Where text for a person is written: the shared code and each platform's own. */
    private val scanned = listOf(
        "shared/src/commonMain/kotlin",
        "shared/src/androidMain/kotlin",
        "shared/src/iosMain/kotlin",
        "app/src/main/java",
    )

    private fun scan(): Map<String, Int> {
        val counts = sortedMapOf<String, Int>()
        for (dir in scanned) {
            File(root, dir).walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
                val count = hardcodedIn(file.readText()).size
                if (count > 0) counts[file.relativeTo(root).invariantSeparatorsPath] = count
            }
        }
        return counts
    }

    private fun readBaseline(): Map<String, Int> =
        if (!baselineFile.isFile) {
            emptyMap()
        } else {
            baselineFile.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.associate { line ->
                val (count, path) = line.split('\t', limit = 2)
                path to count.toInt()
            }
        }

    @Test
    fun `hardcoded text does not grow and the baseline is current`() {
        val now = scan()
        if (System.getProperty("vicu.i18n.updateBaseline") == "true") {
            baselineFile.parentFile.mkdirs()
            baselineFile.writeText(
                "# Hardcoded texts per file (HardcodedTextTest). Written with -Pi18nBaseline; a file may only go down.\n" +
                    now.entries.joinToString("") { "${it.value}\t${it.key}\n" },
            )
            return
        }
        val before = readBaseline()
        val grown = now.filter { (file, count) -> count > (before[file] ?: 0) }
            .map { (file, count) ->
                "$file: $count hardcoded texts, the baseline allows ${before[file] ?: 0}\n" +
                    hardcodedIn(File(root, file).readText()).joinToString("\n") { "    \"$it\"" }
            }
        assertTrue(
            "New text goes into composeResources/values/strings.xml and is shown with stringResource or UiText " +
                "(CLAUDE.md \"Translations\"):\n" + grown.joinToString("\n"),
            grown.isEmpty(),
        )
        val shrunk = before.filter { (file, count) -> (now[file] ?: 0) < count }
            .map { (file, count) -> "$file: ${now[file] ?: 0} hardcoded texts, the baseline still says $count" }
        assertTrue(
            "Text moved into the catalog; keep the gain by writing the baseline again " +
                "(./gradlew :shared:testAndroidHostTest --tests \"*HardcodedTextTest\" -Pi18nBaseline):\n" + shrunk.joinToString("\n"),
            shrunk.isEmpty(),
        )
    }

    @Test
    fun `the scan finds text and leaves the rest alone`() {
        fun find(code: String) = hardcodedIn(code)
        assertEquals(listOf("Week starts on"), find("""Text(text = "Week starts on", style = x)"""))
        assertEquals(listOf("Inbox"), find("""SmartListItem(label = "Inbox", icon = i)"""))
        assertEquals(listOf("Review"), find("""label = { Text("Review") },"""))
        assertEquals(listOf("Close"), find("""Icon(Icons.Default.Close, contentDescription = "Close")"""))
        assertEquals(listOf("Could not reopen {} of {}"), find("""messages.post("Could not reopen ${'$'}failed of ${'$'}{ids.size}")"""))
        // A sentence anywhere: a return value, a constant, a result's message.
        assertEquals(listOf("Choose an Inbox first."), find("""return Result.Failed("Choose an Inbox first.")"""))
        assertEquals(listOf("Task added"), find("""const val ADDED = "Task added""""))
        assertEquals(listOf("{} uploads when you're back online"), find("""fun queued(name: String) = "${'$'}name uploads when you're back online""""))
        // From the catalog, an id, a symbol, a route: not hardcoded text.
        assertEquals(emptyList<String>(), find("""Text(stringResource(Res.string.nav_inbox))"""))
        assertEquals(emptyList<String>(), find("""item(key = "week_start") { Text("·") }"""))
        assertEquals(emptyList<String>(), find("""selected = currentRoute == "InboxRoute","""))
        assertEquals(emptyList<String>(), find("""Text("Vicu") // i18n-ignore: the name"""))
        // Not for a person: logs, checks, comparisons, patterns, beside its catalog text, ignored.
        assertEquals(emptyList<String>(), find("""Logger.w(TAG, "Could not plan the day: ${'$'}{e.message}")"""))
        assertEquals(emptyList<String>(), find("Logger.w(\n    TAG,\n    \"Could not plan the day\",\n)".replace("\\n", "\n")))
        assertEquals(emptyList<String>(), find("""require(version == 1) { "Pro ledger version mismatch" }"""))
        assertEquals(emptyList<String>(), find("""throw IllegalStateException("Upload succeeded but nothing came back")"""))
        assertEquals(emptyList<String>(), find("""if (message == "Invalid username or password") return"""))
        assertEquals(emptyList<String>(), find(""""No authorization code received" to Res.string.sentence_oidc_no_code,"""))
        assertEquals(emptyList<String>(), find("""NetworkResult.Error("Routine not found", text = UiText.Res(Res.string.error_routine_not_found))"""))
        assertEquals(emptyList<String>(), find("// i18n-ignore: sent to the server\nval title = \"Confirm with Jan\"".replace("\\n", "\n")))
        assertEquals(
            emptyList<String>(),
            find("// i18n-ignore-start: the rule's English\nval a = \"Not yet\"\nval b = \"New date\"\n// i18n-ignore-end".replace("\\n", "\n")),
        )
        assertEquals(listOf("Not yet"), find("// i18n-ignore-start: x\n// i18n-ignore-end\nval a = \"Not yet\"".replace("\\n", "\n")))
        // Code, addresses and queries are not prose.
        assertEquals(emptyList<String>(), find("""val q = "SELECT id FROM task WHERE done = 0""""))
        assertEquals(emptyList<String>(), find("""val url = "https://example.com/a b""""))
        assertEquals(emptyList<String>(), find("""val raw = ${'"'}""{"a": 1}""${'"'}"""))
    }

    private companion object {
        /** Named arguments that hold text for a person in this code base. */
        const val TEXT_ARGUMENTS =
            "text|label|title|subtitle|description|contentDescription|stateDescription|onClickLabel|placeholder|" +
                "supportingText|message|hint|note|actionLabel|confirmLabel|confirmText|dismissLabel|dismissText|emptyText"

        /** A literal in one of these places is text for a person, a single word too. */
        val PLACES = listOf(
            Regex("""\bText\(\s*(?:text\s*=\s*)?$"""),
            Regex("""\b(?:$TEXT_ARGUMENTS)\s*=\s*$"""),
            Regex("""\bpost(?:IfRefused|OpeningList)?\(\s*$"""),
        )

        /** Two letters in a row: text, not a symbol or a number. */
        val HAS_WORD = Regex("""\p{L}{2,}""")

        /** A capital word, then a lower-case word, a value or a number: "Could not save", "Added {}". */
        val PROSE_CAPITAL = Regex("""^[“"'(]*[A-Z][A-Za-z’']*[,:]? (?:[a-z“"'(]|\{\}|\d)""")

        /** A value, then two words: "{} uploads when". */
        val PROSE_AFTER_VALUE = Regex("""^[“"'(]*\{\}[”"')]*[,:]? [a-z’']{2,} [a-z’']{2,}""")

        /** Code, a query, an address or an HTTP header, not prose. */
        val NOT_PROSE = Regex("""[<>;\\=]|\(\)|://|^(?:SELECT|INSERT|UPDATE|DELETE|CREATE|GET|POST|PUT|PATCH|Bearer|Basic) """)

        /** What comes right before a literal that is not for a person (on its line, or the line above when it starts a line). */
        val QUIET_BEFORE = Regex(
            listOf(
                """(?:==|!=)\s*$""",
                """\b(?:Log\.[a-z]|Logger\.[a-z]+|println|print|NSLog|error|require|check|requireNotNull|checkNotNull|TODO|assert|""" +
                    """Exception|IllegalStateException|IllegalArgumentException|UnsupportedOperationException|SerializationException|IOException|""" +
                    """Regex|toRegex|startsWith|endsWith|contains|equals|indexOf|lastIndexOf|matches|replace|split|removePrefix|removeSuffix|""" +
                    """substringBefore|substringAfter|substringBeforeLast|substringAfterLast|log|logD|logE|logW|logI|debug|warn|info|trace)""" +
                    """\s*\(\s*(?:[^()"]*,\s*)?$""",
                """\b(?:require|check|requireNotNull|checkNotNull)\s*\(.*\)\s*\{\s*$""",
                """@[A-Za-z.]+\(\s*(?:[a-z]+\s*=\s*)?$""",
            ).joinToString("|"),
        )

        /** What comes right after a literal that is compared or used as a key. */
        val QUIET_AFTER = Regex("""^\s*(?:==|!=|->|to\b|\.toRegex|\.equals|in\s)""")

        /** An English sentence written beside its catalog text, for logs and tests. */
        val BESIDE_CATALOG = Regex("""\btext\s*=.*\bUiText\.|\bfailureOf\(""")

        /** The catalog text right after the English, as the next argument: `Refused("...", UiText.Res(...))`. */
        val CATALOG_NEXT = Regex("""^[^"]*,\s*UiText\.""")

        /** A marker on the line above that covers this one (not the end of a block). */
        val IGNORE_ABOVE = Regex("""i18n-ignore(?!-end)""")

        class Literal(val start: Int, val end: Int, val line: Int, val text: String)

        /**
         * The string literals of Kotlin [code], comments left out; a template's `${'$'}name` or
         * `${'$'}{...}` reads `{}`, an escape a space or its character.
         */
        fun literals(code: String): List<Literal> {
            val out = mutableListOf<Literal>()
            var i = 0
            var line = 0
            val n = code.length

            fun readString(raw: Boolean): String {
                val text = StringBuilder()
                while (i < n) {
                    val c = code[i]
                    if (c == '\n') line++
                    if (raw) {
                        if (code.startsWith("\"\"\"", i)) {
                            i += 3
                            while (i < n && code[i] == '"') {
                                text.append('"')
                                i++
                            }
                            return text.toString()
                        }
                    } else {
                        if (c == '"') {
                            i++
                            return text.toString()
                        }
                        if (c == '\\' && i + 1 < n) {
                            val e = code[i + 1]
                            text.append(if (e == 'n' || e == 't') ' ' else if (e == 'u') '?' else e)
                            i += if (e == 'u') 6 else 2
                            continue
                        }
                    }
                    if (c == '$' && i + 1 < n && code[i + 1] == '{') {
                        i += 2
                        var depth = 1
                        while (i < n && depth > 0) {
                            val d = code[i]
                            if (d == '\n') line++
                            when (d) {
                                '{' -> depth++
                                '}' -> depth--
                                '"' -> {
                                    val inner = code.startsWith("\"\"\"", i)
                                    i += if (inner) 3 else 1
                                    readString(inner)
                                    continue
                                }
                            }
                            i++
                        }
                        text.append("{}")
                        continue
                    }
                    if (c == '$' && i + 1 < n && (code[i + 1].isLetter() || code[i + 1] == '_')) {
                        i++
                        while (i < n && (code[i].isLetterOrDigit() || code[i] == '_')) i++
                        text.append("{}")
                        continue
                    }
                    text.append(c)
                    i++
                }
                return text.toString()
            }

            while (i < n) {
                val c = code[i]
                when {
                    c == '\n' -> {
                        line++
                        i++
                    }
                    c == '/' && i + 1 < n && code[i + 1] == '/' -> while (i < n && code[i] != '\n') i++
                    c == '/' && i + 1 < n && code[i + 1] == '*' -> {
                        i += 2
                        while (i < n && !code.startsWith("*/", i)) {
                            if (code[i] == '\n') line++
                            i++
                        }
                        i += 2
                    }
                    c == '\'' -> {
                        i++
                        if (i < n && code[i] == '\\') i += 2 else i++
                        if (i < n && code[i] == '\'') i++
                    }
                    c == '"' -> {
                        val raw = code.startsWith("\"\"\"", i)
                        val start = i
                        val startLine = line
                        i += if (raw) 3 else 1
                        val text = readString(raw)
                        out += Literal(start, i, startLine, text)
                    }
                    else -> i++
                }
            }
            return out
        }

        fun looksLikeProse(text: String): Boolean =
            (PROSE_CAPITAL.containsMatchIn(text) || PROSE_AFTER_VALUE.containsMatchIn(text)) &&
                !NOT_PROSE.containsMatchIn(text.replace("{}", ""))

        /** The lines of [lines] between `i18n-ignore-start` and `i18n-ignore-end`, the markers included. */
        fun ignoredBlocks(lines: List<String>): Set<Int> {
            val quiet = HashSet<Int>()
            var inside = false
            lines.forEachIndexed { index, text ->
                if ("i18n-ignore-start" in text) inside = true
                if (inside) quiet += index
                if ("i18n-ignore-end" in text) inside = false
            }
            return quiet
        }

        /** The hardcoded texts of one file's code, in order. */
        fun hardcodedIn(code: String): List<String> {
            val lines = code.split('\n')
            val blocks = ignoredBlocks(lines)
            val found = mutableListOf<String>()
            for (literal in literals(code)) {
                val text = literal.text.replace(Regex("""\s+"""), " ").trim()
                if (!HAS_WORD.containsMatchIn(text)) continue
                val line = lines.getOrElse(literal.line) { "" }
                if (literal.line in blocks || "i18n-ignore" in line || IGNORE_ABOVE.containsMatchIn(lines.getOrElse(literal.line - 1) { "" })) continue
                val lineStart = code.lastIndexOf('\n', literal.start - 1) + 1
                val onLine = code.substring(lineStart, literal.start)
                if (PLACES.any { it.containsMatchIn(onLine) }) {
                    found += text
                    continue
                }
                if (!looksLikeProse(text)) continue
                // A literal that starts its line: its call may have opened up to three lines above.
                val before = if (onLine.isBlank() && lineStart > 0) {
                    var from = lineStart
                    repeat(3) { if (from > 0) from = code.lastIndexOf('\n', from - 2) + 1 }
                    code.substring(from, literal.start).replace(Regex("""\s+"""), " ")
                } else {
                    onLine
                }
                val lineEnd = code.indexOf('\n', literal.end).let { if (it < 0) code.length else it }
                val after = code.substring(literal.end, lineEnd)
                if (QUIET_BEFORE.containsMatchIn(before) || QUIET_AFTER.containsMatchIn(after)) continue
                val near = (literal.line..literal.line + 2).joinToString("\n") { lines.getOrElse(it) { "" } }
                if (BESIDE_CATALOG.containsMatchIn(near) || CATALOG_NEXT.containsMatchIn(after)) continue
                found += text
            }
            return found
        }
    }
}
