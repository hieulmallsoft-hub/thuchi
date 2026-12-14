package com.sothuchi.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class LangPref { SYSTEM, VI, EN }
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
) {
    val vi: Boolean
        get() = when (language) {
            LangPref.VI -> true
            LangPref.EN -> false
            LangPref.SYSTEM -> Locale.getDefault().language == "vi"
        }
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
    )

    fun update(block: (Settings) -> Settings) {
        val s = block(_settings.value)
        sp.edit()
            .putString("language", s.language.name).putString("theme", s.theme.name)
            .putBoolean("reminderOn", s.reminderOn).putInt("reminderHour", s.reminderHour).putInt("reminderMinute", s.reminderMinute)
            .putBoolean("lockOn", s.lockOn).putString("pinHash", s.pinHash).putBoolean("hideAmounts", s.hideAmounts).putBoolean("seeded", s.seeded)
            .apply()
        _settings.value = s
    }
}
