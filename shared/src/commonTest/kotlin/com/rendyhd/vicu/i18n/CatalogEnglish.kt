package com.rendyhd.vicu.i18n

import com.rendyhd.vicu.util.readRepoFile

/**
 * The English catalog (`composeResources/values/strings.xml`) read from the repository, and a
 * [UiText] written with it the way Compose resources write it: positional `%1$s` / `%1$d`, an
 * argument that is a [UiText] written first, and the English plural forms (`one` for 1, else
 * `other`). No resource can be read in a unit test, so this stands in for `load()` there.
 */
internal object CatalogEnglish {
    private val text: String = readRepoFile("shared/src/commonMain/composeResources/values/strings.xml")
        .replace(Regex("""<!--[\s\S]*?-->"""), "")

    private fun unescape(value: String): String = value
        .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
        .replace("\\n", "\n").replace("\\t", "\t").replace("\\\\", "\\")

    val strings: Map<String, String> = Regex("""<string name="([^"]+)"[^>]*>([\s\S]*?)</string>""").findAll(text)
        .associate { it.groupValues[1] to unescape(it.groupValues[2]) }

    val plurals: Map<String, Map<String, String>> = Regex("""<plurals name="([^"]+)"[^>]*>([\s\S]*?)</plurals>""").findAll(text)
        .associate { plural ->
            plural.groupValues[1] to Regex("""<item quantity="(\w+)">([\s\S]*?)</item>""").findAll(plural.groupValues[2])
                .associate { it.groupValues[1] to unescape(it.groupValues[2]) }
        }

    private val placeholder = Regex("""%(\d+)\$([sd])""")

    private fun fill(template: String, args: List<Any>): String = placeholder.replace(template) { match ->
        val arg = args[match.groupValues[1].toInt() - 1]
        if (arg is UiText) render(arg) else arg.toString()
    }

    /** [value] written in English from the catalog; fails when a string is missing. */
    fun render(value: UiText): String = when (value) {
        is UiText.Raw -> value.value
        is UiText.Res -> fill(strings[value.id.key] ?: error("no string ${value.id.key} in values/strings.xml"), value.args)
        is UiText.Plural -> {
            val items = plurals[value.id.key] ?: error("no plurals ${value.id.key} in values/strings.xml")
            fill(items.getValue(if (value.quantity == 1) "one" else "other"), value.args)
        }
    }
}
