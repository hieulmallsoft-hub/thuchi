package com.sothuchi.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class LangPref(val code: String?) { SYSTEM(null), VI("vi"), EN("en"), ES("es"), FR("fr"), ZH("zh"), JA("ja"), KO("ko"), TH("th") }
enum class ThemePref { SYSTEM, LIGHT, DARK }

data class Settings(
    val language: LangPref = LangPref.SYSTEM,
    val theme: ThemePref = ThemePref.SYSTEM,
    val reminderOn: Boolean = false,
    val reminderHour: Int = 21,
    val reminderMinute: Int = 0,
    val lockOn: Boolean = false,
    /** Salted hash of the app PIN, see [Pin]. Empty for locks set up before the app had its own PIN. */
    val pinHash: String = "",
    /** Hide amounts on the overview (for using the app in public). */
    val hideAmounts: Boolean = false,
    val seeded: Boolean = false,
    /** ISO 4217 code the person picked, or null while they have not: then the currency follows the language. */
    val currencyPref: String? = null,
) {
    /** The one currency every amount is in: the pick, else đồng for Vietnamese and the phone's region's money otherwise. */
    val currency: String get() = currencyPref ?: when (lang) {
        "vi" -> "VND"; "ja" -> "JPY"; "zh" -> "CNY"; "ko" -> "KRW"; "th" -> "THB"; "es", "fr" -> "EUR"
        else -> localCurrency()
    }

    /** The language code the app speaks: the pick, or the phone's language when the app has it, else English. */
    val lang: String get() = language.code ?: com.sothuchi.app.l10n.L10n.forPhone()

    val vi: Boolean get() = lang == "vi"
}

/** Small app settings in SharedPreferences, exposed as a StateFlow. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private fun read() = Settings(
        language = runCatching { LangPref.valueOf(sp.getString("language", null)!!) }.getOrDefault(LangPref.SYSTEM),
        theme = runCatching { ThemePref.valueOf(sp.getString("theme", null)!!) }.getOrDefault(ThemePref.SYSTEM),
        reminderOn = sp.getBoolean("reminderOn", false),
        reminderHour = sp.getInt("reminderHour", 21),
        reminderMinute = sp.getInt("reminderMinute", 0),
        lockOn = sp.getBoolean("lockOn", false),
        pinHash = sp.getString("pinHash", "").orEmpty(),
        hideAmounts = sp.getBoolean("hideAmounts", false),
        seeded = sp.getBoolean("seeded", false),
        // Before this setting existed everything was in đồng, so an existing install keeps it; a new one follows the language.
        currencyPref = sp.getString("currency", null) ?: if (!sp.contains("currencyKnown") && sp.getBoolean("seeded", false)) "VND" else null,
    )

    fun update(block: (Settings) -> Settings) {
        val s = block(_settings.value)
        sp.edit()
            .putString("language", s.language.name).putString("theme", s.theme.name)
            .putBoolean("reminderOn", s.reminderOn).putInt("reminderHour", s.reminderHour).putInt("reminderMinute", s.reminderMinute)
            .putBoolean("lockOn", s.lockOn).putString("pinHash", s.pinHash).putBoolean("hideAmounts", s.hideAmounts).putBoolean("seeded", s.seeded).putString("currency", s.currencyPref).putBoolean("currencyKnown", true)
            .apply()
        _settings.value = s
    }
}

/** The money of the phone's region, or đồng when that cannot be told. */
fun localCurrency(): String =
    runCatching { java.util.Currency.getInstance(Locale.getDefault()).currencyCode }.getOrNull()?.takeIf { it != "XXX" } ?: "VND"
