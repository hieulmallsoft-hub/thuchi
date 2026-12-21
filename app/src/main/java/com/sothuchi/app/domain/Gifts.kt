package com.sothuchi.app.domain

import com.sothuchi.app.data.Gift

/** Names in the gift book, the most recent first, for suggestions. Each name once. */
fun giftPeople(gifts: List<Gift>): List<String> =
    gifts.sortedWith(compareByDescending<Gift> { it.date }.thenByDescending { it.createdAt })
        .map { it.person.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

/** What was last given to a person and last received from them: the amounts to match when giving back. */
data class GiftHint(val lastGiven: Gift?, val lastReceived: Gift?)

fun giftHint(person: String, gifts: List<Gift>): GiftHint {
    val name = person.trim()
    val mine = gifts.filter { it.person.trim().equals(name, ignoreCase = true) && name.isNotEmpty() }
        .sortedWith(compareByDescending<Gift> { it.date }.thenByDescending { it.createdAt })
    return GiftHint(mine.firstOrNull { it.given }, mine.firstOrNull { !it.given })
}
