package com.rendyhd.vicu.util

/**
 * Release notes as Settings, About shows them: read from the Markdown of `docs/releases/vX.Y.Z.md`
 * (the installed version's file, carried by the app through [ReleaseNotesSource]) or from a GitHub
 * release's text, which is made from the same file. The desktop app reads its notes with the same
 * rules (`src/shared/release-notes.ts`).
 *
 * What is kept: the opening paragraph, every `##` or `###` section with its bullets, and plain
 * paragraphs inside a section. A bullet that starts with bold text ("**Saved filters.** Vikunja's
 * ...") has that text as its [Item.title]; the highlights list those titles. Left out: the parts
 * written for the release page rather than the app ([isLeftOut]: the issues closed, "Get it",
 * "Support Vicu", the changelog), the "**Full changelog:**" line and the references to issues and
 * pull requests after an item ("([#122](...))"). Links keep their text; other Markdown is removed.
 */
data class ReleaseNotes(
    /** The version the notes are for ("3.0.2"), from the title line; empty when there is none. */
    val version: String,
    val intro: String,
    val sections: List<Section>,
) {
    data class Section(val heading: String, val text: String, val items: List<Item>)

    /** One bullet. [title] is its bold opening without the final full stop, or empty. */
    data class Item(val title: String, val body: String) {
        /** What a short list shows: the title, or the whole bullet when it has none. */
        val headline: String get() = title.ifEmpty { body }
    }

    val items: List<Item> get() = sections.flatMap { it.items }

    /** The headline of every item, in order. */
    val highlights: List<String> get() = items.map { it.headline }

    val isEmpty: Boolean get() = intro.isEmpty() && sections.all { it.text.isEmpty() && it.items.isEmpty() }

    companion object {
        val EMPTY = ReleaseNotes("", "", emptyList())

        private val TITLE_VERSION = Regex("""\b[vV]?(\d+\.\d+(?:\.\d+)?(?:-[0-9A-Za-z.-]+)?)\b""")
        private val BULLET = Regex("""^(\s*)[-*+]\s+(.*)$""")
        private val HEADING = Regex("""^(#{1,6})\s+(.*?)\s*#*\s*$""")
        private val BOLD_LEAD = Regex("""^\*\*([^\n]+?)\*\*\s*([\s\S]*)$""")

        /** "([#122](https://...))" or "([#120](...), [#113](...))" after an item, with the space before it. */
        private val REFERENCES = Regex("""\s*\((?:\s*\[[^\]]*]\([^)]*\)\s*,?)+\s*\)""")
        private val LINK = Regex("""\[([^\]]*)]\([^)]*\)""")
        private val CODE = Regex("""`([^`]*)`""")
        private val EMPHASIS = Regex("""(\*\*|__)(.+?)\1""")
        private val ITALIC = Regex("""(?<![\w*])[*_]([^*_\s][^*_]*?)[*_](?![\w*])""")

        private val LEFT_OUT = listOf("issues and pull requests", "get it", "support vicu", "changelog", "full changelog")

        /** Whether a section of the release page stays out of the app. */
        fun isLeftOut(heading: String): Boolean {
            val h = inline(heading).lowercase().trim()
            return LEFT_OUT.any { h.startsWith(it) }
        }

        fun parse(markdown: String): ReleaseNotes {
            var version = ""
            val intro = StringBuilder()
            val sections = mutableListOf<Section>()

            var heading: String? = null
            var skipping = false
            var sectionText = StringBuilder()
            var items = mutableListOf<Item>()
            var bullet: StringBuilder? = null
            var paragraph = StringBuilder()

            fun flushBullet() {
                val raw = bullet?.toString()?.trim() ?: return
                bullet = null
                if (raw.isEmpty()) return
                val lead = BOLD_LEAD.find(raw)
                items += if (lead != null) {
                    Item(
                        title = inline(lead.groupValues[1]).trimEnd('.', ':', ' '),
                        body = inline(lead.groupValues[2]),
                    )
                } else {
                    Item(title = "", body = inline(raw))
                }
            }

            fun flushParagraph() {
                val raw = paragraph.toString().trim()
                paragraph = StringBuilder()
                if (raw.isEmpty() || raw.startsWith("**Full changelog", ignoreCase = true)) return
                val text = inline(raw)
                if (text.isEmpty()) return
                val target = if (heading == null) intro else sectionText
                if (target.isNotEmpty()) target.append("\n\n")
                target.append(text)
            }

            fun flushSection() {
                flushBullet()
                flushParagraph()
                val h = heading
                if (h != null && !skipping) {
                    val text = sectionText.toString()
                    if (text.isNotEmpty() || items.isNotEmpty()) sections += Section(h, text, items)
                }
                sectionText = StringBuilder()
                items = mutableListOf()
            }

            for (rawLine in markdown.replace("\r\n", "\n").split('\n')) {
                val line = rawLine.trimEnd()
                val head = HEADING.find(line)
                if (head != null) {
                    val level = head.groupValues[1].length
                    val text = head.groupValues[2]
                    if (level == 1) {
                        flushSection()
                        if (version.isEmpty()) version = TITLE_VERSION.find(text)?.groupValues?.get(1).orEmpty()
                        continue
                    }
                    flushSection()
                    heading = inline(text)
                    skipping = isLeftOut(text)
                    continue
                }
                if (skipping) continue
                if (line.isBlank()) {
                    flushBullet()
                    flushParagraph()
                    continue
                }
                val item = BULLET.find(line)
                if (item != null && item.groupValues[1].length < 2) {
                    flushBullet()
                    flushParagraph()
                    bullet = StringBuilder(item.groupValues[2])
                    continue
                }
                val open = bullet
                if (open != null) {
                    // A nested bullet or a wrapped line belongs to the item above it.
                    val nested = item?.groupValues?.get(2)
                    if (nested != null) open.append('\n').append(nested) else open.append(' ').append(line.trim())
                    continue
                }
                if (paragraph.isNotEmpty()) paragraph.append(' ')
                paragraph.append(line.trim())
            }
            flushSection()
            return ReleaseNotes(version = version, intro = intro.toString(), sections = sections)
        }

        /** Inline Markdown to plain text: references dropped, links to their text, emphasis and code marks removed. */
        fun inline(text: String): String {
            var s = REFERENCES.replace(text, "")
            s = LINK.replace(s) { it.groupValues[1] }
            s = CODE.replace(s) { it.groupValues[1] }
            s = EMPHASIS.replace(s) { it.groupValues[2] }
            s = ITALIC.replace(s) { it.groupValues[1] }
            return s.replace(Regex("""[ \t]+"""), " ").replace(" \n", "\n").trim()
        }
    }
}

/**
 * Version numbers the way the update check compares them (semantic versioning): the numbers
 * first, so 3.10.0 is after 3.9.0; a version with a suffix ("3.1.0-beta.1", "3.0.0-pro.12") comes
 * before the same numbers without one; build metadata ("+...") is ignored. The desktop's
 * `src/main/update-version.ts` has the same rules.
 */
object AppVersion {
    private val DIGITS = Regex("""^\d+$""")

    private class Parsed(val core: List<String>, val prerelease: List<String>)

    private fun parse(raw: String): Parsed {
        var text = raw.trim().removePrefix("v").removePrefix("V")
        text = text.substringBefore('+')
        val core = text.substringBefore('-')
        val pre = if ('-' in text) text.substringAfter('-') else ""
        return Parsed(
            core = core.split('.').map { if (DIGITS.matches(it)) it else "0" },
            prerelease = if (pre.isEmpty()) emptyList() else pre.split('.'),
        )
    }

    private fun compareDigits(a: String, b: String): Int {
        val left = a.trimStart('0').ifEmpty { "0" }
        val right = b.trimStart('0').ifEmpty { "0" }
        if (left.length != right.length) return left.length.compareTo(right.length)
        return left.compareTo(right).coerceIn(-1, 1)
    }

    private fun compareIdentifier(a: String, b: String): Int {
        val aNumeric = DIGITS.matches(a)
        val bNumeric = DIGITS.matches(b)
        return when {
            aNumeric && bNumeric -> compareDigits(a, b)
            aNumeric -> -1
            bNumeric -> 1
            else -> a.compareTo(b).coerceIn(-1, 1)
        }
    }

    /** Negative when [a] is before [b], zero when they are the same version, positive when after. */
    fun compare(a: String, b: String): Int {
        val left = parse(a)
        val right = parse(b)
        for (i in 0 until maxOf(left.core.size, right.core.size)) {
            val diff = compareDigits(left.core.getOrElse(i) { "0" }, right.core.getOrElse(i) { "0" })
            if (diff != 0) return diff
        }
        if (left.prerelease.isEmpty() || right.prerelease.isEmpty()) {
            return when {
                left.prerelease.isEmpty() && right.prerelease.isEmpty() -> 0
                left.prerelease.isEmpty() -> 1
                else -> -1
            }
        }
        for (i in 0 until maxOf(left.prerelease.size, right.prerelease.size)) {
            val l = left.prerelease.getOrNull(i) ?: return -1
            val r = right.prerelease.getOrNull(i) ?: return 1
            val diff = compareIdentifier(l, r)
            if (diff != 0) return diff
        }
        return 0
    }

    fun isNewer(current: String, candidate: String): Boolean = compare(candidate, current) > 0

    /** A build with a suffix ("3.0.0-pro.12", the debug build's "3.0.2-debug") is a test build. */
    fun isTestBuild(version: String): Boolean = '-' in version.substringBefore('+')
}
