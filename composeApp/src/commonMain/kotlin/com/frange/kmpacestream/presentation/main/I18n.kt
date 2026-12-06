package com.frange.kmpacestream.presentation.main

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Minimal translation layer. Spanish is the default and the fallback: a key missing from a language
 * is shown in Spanish. Reading [lang] inside a composable makes it recompose when the language changes.
 */
object I18n {
    const val DEFAULT = "es"

    val languages = listOf(
        "es" to "Español",
        "en" to "English",
        "fr" to "Français",
        "de" to "Deutsch",
        "it" to "Italiano",
        "pt" to "Português"
    )

    var lang by mutableStateOf(DEFAULT)

    private val tables: Map<String, Map<String, String>> by lazy {
        mapOf("es" to stringsEs, "en" to stringsEn, "fr" to stringsFr, "de" to stringsDe, "it" to stringsIt, "pt" to stringsPt)
    }

    fun t(key: String, vararg args: Any): String {
        val raw = tables[lang]?.get(key) ?: tables[DEFAULT]?.get(key) ?: key
        return args.foldIndexed(raw) { i, acc, a -> acc.replace("{$i}", a.toString()) }
    }
}

/** Shorthand: `t("key")` or `t("key", arg0, arg1)` with `{0}`, `{1}` placeholders. */
fun t(key: String, vararg args: Any): String = I18n.t(key, *args)
