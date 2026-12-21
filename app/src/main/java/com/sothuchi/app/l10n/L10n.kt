package com.sothuchi.app.l10n

import android.content.Context
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * The app's languages. Text is written in English and Vietnamese right where it is used (see tr in I18n.kt); every
 * other language is a dictionary keyed by the English text, in assets/i18n/<code>.json. A text with no entry
 * shows in English, so a missing translation never breaks a screen.
 */
object L10n {
    /** Codes the app can show, besides English and Vietnamese which live in the code. */
    val supported = listOf("vi", "en", "es", "fr", "zh", "ja", "ko", "th")

    private var appContext: Context? = null
    private val tables = ConcurrentHashMap<String, Table>()

    /** The language the screens are in now, and the locale that decides dates, separators and symbols. */
    @Volatile var code: String = "en"
        private set
    @Volatile var locale: Locale = Locale.ENGLISH
        private set

    fun init(context: Context) { if (appContext == null) appContext = context.applicationContext }

    /** Makes [lang] the current language (set before anything is drawn, and again when the setting changes). */
    fun use(lang: String) {
        code = lang
        val device = Locale.getDefault()
        locale = when {
            lang == "vi" -> Locale.forLanguageTag("vi-VN")
            // English in a Vietnamese phone has no region to follow: use US conventions.
            lang == "en" -> if (device.language == "vi") Locale.US else device
            // Keep the phone's region when it speaks the same language (Spanish in Mexico, French in Canada).
            device.language == lang -> device
            else -> Locale.forLanguageTag(lang)
        }
    }

    /** The language code for a phone: its own language if the app has it, else English. */
    fun forPhone(): String = Locale.getDefault().language.takeIf { it in supported } ?: "en"

    /** The [en] text in [lang], or null when that language has no entry for it. */
    fun lookup(lang: String, en: String): String? {
        if (lang == "en" || lang == "vi") return null
        return table(lang)?.find(en)
    }

    /** English or Vietnamese as written, else the dictionary, else English. For text outside the screens (notifications, files). */
    fun pick(lang: String, en: String, vi: String): String = when (lang) {
        "vi" -> vi
        "en" -> en
        else -> lookup(lang, en) ?: en
    }

    /** The same for the current language. */
    fun pick(en: String, vi: String): String = pick(code, en, vi)

    private fun table(lang: String): Table? = tables[lang] ?: load(lang)?.also { tables[lang] = it }

    private fun load(lang: String): Table? {
        val context = appContext ?: return null
        return runCatching {
            val text = context.assets.open("i18n/$lang.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            Table.of(JSONObject(text))
        }.getOrNull()
    }

    /** Exact matches, plus texts with `$name` blanks (a count, a time) that are matched by shape. */
    class Table(private val exact: Map<String, String>, private val shaped: List<Shaped>) {
        class Shaped(val regex: Regex, val names: List<String>, val value: String)

        fun find(en: String): String? {
            exact[en]?.let { return it }
            for (s in shaped) {
                val m = s.regex.matchEntire(en) ?: continue
                var out = s.value
                s.names.forEachIndexed { i, n -> out = out.replace(n, m.groupValues[i + 1]) }
                return out
            }
            return null
        }

        companion object {
            private val blank = Regex("\\$[A-Za-z]+")

            fun of(json: JSONObject): Table {
                val exact = HashMap<String, String>()
                val shaped = ArrayList<Shaped>()
                for (key in json.keys()) {
                    val value = json.getString(key)
                    val names = blank.findAll(key).map { it.value }.toList()
                    if (names.isEmpty()) { exact[key] = value; continue }
                    val pattern = StringBuilder()
                    var last = 0
                    for (m in blank.findAll(key)) {
                        pattern.append(Regex.escape(key.substring(last, m.range.first))).append("(.+?)")
                        last = m.range.last + 1
                    }
                    pattern.append(Regex.escape(key.substring(last)))
                    shaped += Shaped(Regex(pattern.toString(), RegexOption.DOT_MATCHES_ALL), names, value)
                }
                return Table(exact, shaped)
            }
        }
    }
}
