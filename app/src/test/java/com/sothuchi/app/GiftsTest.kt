package com.sothuchi.app

import com.sothuchi.app.data.Gift
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.domain.Backup
import com.sothuchi.app.data.GiftEvent
import com.sothuchi.app.domain.giftHint
import com.sothuchi.app.domain.giftPeople
import java.time.LocalDate
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull

class GiftsTest {
    private fun gift(person: String, given: Boolean, amount: Long, day: Int) =
        Gift(person = person, given = given, amount = amount, currency = "VND", event = GiftEvent.WEDDING, date = LocalDate.of(2025, 1, day))

    @Test fun `hint finds the latest gift each way, ignoring case and spaces`() {
        val gifts = listOf(
            gift("Anh A", true, 300_000, 1),
            gift(" anh a ", true, 500_000, 5),
            gift("Anh A", false, 200_000, 3),
        )
        val h = giftHint("ANH A", gifts)
        assertEquals(500_000L, h.lastGiven?.amount)
        assertEquals(200_000L, h.lastReceived?.amount)
    }

    @Test fun `no hint for a new or blank name`() {
        val gifts = listOf(gift("Chị B", true, 100_000, 1))
        assertNull(giftHint("Anh C", gifts).lastGiven)
        assertNull(giftHint("   ", gifts).lastGiven)
    }

    @Test fun `people are listed most recent first, once each`() {
        val gifts = listOf(gift("Chị B", true, 1, 1), gift("Anh A", true, 1, 4), gift("chị b", false, 1, 6))
        assertEquals(listOf("chị b", "Anh A"), giftPeople(gifts))
    }

    @Test fun `gifts survive a backup round trip`() {
        val g = Gift(id = 7, person = "Chị B", given = false, amount = 1_000_000, currency = "VND", event = GiftEvent.BABY,
            date = LocalDate.of(2025, 2, 3), note = "con trai", createdAt = 123L)
        val back = Backup.fromJson(Backup.toJson(Snapshot(gifts = listOf(g))))
        assertEquals(listOf(g), back.gifts)
    }

    @Test fun `an old backup without gifts still reads`() {
        val old = Backup.toJson(Snapshot())
        assertEquals(emptyList<Gift>(), Backup.fromJson(old).gifts)
    }
}
