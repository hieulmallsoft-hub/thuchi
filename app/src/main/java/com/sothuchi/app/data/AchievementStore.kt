package com.sothuchi.app.data

import android.content.Context
import com.sothuchi.app.domain.Achievement

/**
 * Which achievements were already unlocked, kept in SharedPreferences (not in the database, so entries and
 * backups are untouched). The first time the app looks, whatever the entries already reach is recorded quietly:
 * only goals reached after that are celebrated.
 */
class AchievementStore(context: Context) {
    private val sp = context.getSharedPreferences("achievements", Context.MODE_PRIVATE)

    val started: Boolean get() = sp.getBoolean("started", false)

    fun unlocked(): Set<String> = sp.getStringSet("unlocked", emptySet()).orEmpty().toSet()

    /** Remembers [list] as unlocked. */
    fun record(list: Collection<Achievement>, markStarted: Boolean = true) {
        sp.edit().putStringSet("unlocked", unlocked() + list.map { it.id }).apply { if (markStarted) putBoolean("started", true) }.apply()
    }
}
