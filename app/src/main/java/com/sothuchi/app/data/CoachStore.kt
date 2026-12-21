package com.sothuchi.app.data

import android.content.Context
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Remembers which remarks the cat has made, so it does not repeat them: at most one a day,
 * and the same kind of remark only once a week. Hiding a remark also ends it for the day.
 */
class CoachStore(context: Context) {
    private val prefs = context.getSharedPreferences("coach", Context.MODE_PRIVATE)

    fun canOffer(key: String, today: LocalDate): Boolean {
        if (prefs.getString("lastDay", null) == today.toString()) return prefs.getString("lastKey", null) == key
        val shown = prefs.getString("shown:$key", null)?.let(LocalDate::parse) ?: return true
        return ChronoUnit.DAYS.between(shown, today) >= 7
    }

    /** The remark was shown: it counts for today and starts its week. */
    fun record(today: LocalDate, key: String) {
        prefs.edit().putString("lastDay", today.toString()).putString("lastKey", key).putString("shown:$key", today.toString()).apply()
    }

    /** The person hid the remark: nothing else is shown today, and the same remark waits a week. */
    fun dismiss(today: LocalDate, key: String) {
        prefs.edit().putString("lastDay", today.toString()).putString("lastKey", "").putString("shown:$key", today.toString()).apply()
    }
}
