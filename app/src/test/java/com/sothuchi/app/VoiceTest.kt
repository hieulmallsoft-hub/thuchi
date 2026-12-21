package com.sothuchi.app

import com.sothuchi.app.data.Category
import com.sothuchi.app.data.Seed
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.domain.parseVoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceTest {
    private val cats: List<Category> = Seed.categories(vi = true).mapIndexed { i, c -> c.copy(id = i + 1L) }
    private fun id(name: String, type: TxnType) = cats.first { it.name == name && it.type == type }.id
    private fun say(s: String) = parseVoice(s, cats)

    @Test fun thousandsInWordsAndDigits() {
        assertEquals(50_000L, say("ăn phở 50 nghìn").amount)
        assertEquals(50_000L, say("ăn phở 50k").amount)
        assertEquals(50_000L, say("ăn phở năm mươi nghìn").amount)
        assertEquals(50_000L, say("ăn phở 50.000").amount)
        assertEquals(25_000L, say("hai mươi lăm nghìn tiền xăng").amount)
        assertEquals(15_000L, say("mười lăm ngàn").amount)
        assertEquals(150_000L, say("một trăm năm mươi nghìn").amount)
    }

    @Test fun millions() {
        assertEquals(15_000_000L, say("lương 15 triệu").amount)
        assertEquals(1_500_000L, say("1,5 triệu").amount)
        assertEquals(2_500_000L, say("hai triệu rưỡi").amount)
        assertEquals(2_500_000L, say("2tr5").amount)
        assertEquals(1_200_000L, say("một triệu hai trăm").amount)
        assertEquals(1_200_000L, say("1 triệu 200").amount)
        assertEquals(2_300_000L, say("2 triệu 300 nghìn").amount)
        assertEquals(1_000_000_000L, say("một tỷ").amount)
    }

    @Test fun smallNumbersAreThousands() {
        assertEquals(50_000L, say("ăn trưa 50").amount)
        assertEquals(30_000L, say("cà phê ba mươi").amount)
        assertEquals(500L, say("500 đồng").amount)
    }

    @Test fun noSumHeard() {
        assertEquals(0L, say("gửi ba").amount)
        assertEquals(0L, say("ăn phở").amount)
    }

    @Test fun typeAndCategory() {
        val food = say("ăn phở 50 nghìn")
        assertEquals(TxnType.EXPENSE, food.type)
        assertEquals(id("Ăn uống", TxnType.EXPENSE), food.categoryId)
        assertEquals("Ăn phở", food.note)

        assertEquals(id("Cà phê", TxnType.EXPENSE), say("cà phê 45k").categoryId)
        assertEquals(id("Đi lại", TxnType.EXPENSE), say("đổ xăng 80 nghìn").categoryId)

        val pay = say("lương 15 triệu")
        assertEquals(TxnType.INCOME, pay.type)
        assertEquals(id("Lương", TxnType.INCOME), pay.categoryId)
        assertEquals(id("Thưởng", TxnType.INCOME), say("nhận thưởng 2 triệu").categoryId)
        assertEquals(TxnType.INCOME, say("bán được 500k").type)

        assertEquals(TxnType.TRANSFER, say("chuyển 1 triệu sang ngân hàng").type)
        assertNull(say("chuyển 1 triệu").categoryId)
    }

    @Test fun unknownThingHasNoCategory() {
        assertNull(say("xyz 10 nghìn").categoryId)
    }
}
