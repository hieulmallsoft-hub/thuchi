package com.sothuchi.app.data

import android.content.Context

/**
 * How many voice entries each account may start: [FREE] for nothing, then one more for each rewarded ad watched.
 * Counted per account (the signed-in uid, or a shared "local" key when nobody is signed in), and kept on the phone.
 */
class VoiceQuota(context: Context) {
    private val prefs = context.getSharedPreferences("voice_quota", Context.MODE_PRIVATE)

    fun remaining(account: String): Int = (FREE + bonus(account) - used(account)).coerceAtLeast(0)

    /** Uses one of the account's entries. False, changing nothing, when none is left. */
    fun spend(account: String): Boolean {
        if (remaining(account) <= 0) return false
        prefs.edit().putInt("used:$account", used(account) + 1).apply()
        return true
    }

    /** Adds one entry for a rewarded ad that was watched through. */
    fun addBonus(account: String) {
        prefs.edit().putInt("bonus:$account", bonus(account) + 1).apply()
    }

    private fun used(account: String) = prefs.getInt("used:$account", 0)
    private fun bonus(account: String) = prefs.getInt("bonus:$account", 0)

    companion object {
        const val FREE = 2
        const val LOCAL = "local"
    }
}
