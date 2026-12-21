package com.sothuchi.app.domain

import com.sothuchi.app.data.Category
import com.sothuchi.app.data.TxnType
import java.text.Normalizer

/** What was understood from a spoken entry. [amount] is 0 when no sum was heard; [categoryId] is null when nothing matched. */
data class VoiceEntry(val type: TxnType, val amount: Long, val categoryId: Long?, val note: String)

private val marks = Regex("\\p{Mn}+")

/** Lower case with the accents removed, so "Nghìn", "nghin" and "NGHÌN" are the same word. */
internal fun plain(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(marks, "").replace('đ', 'd')

private val digitWords = mapOf(
    "khong" to 0.0, "mot" to 1.0, "hai" to 2.0, "ba" to 3.0, "bon" to 4.0, "tu" to 4.0,
    "nam" to 5.0, "lam" to 5.0, "sau" to 6.0, "bay" to 7.0, "tam" to 8.0, "chin" to 9.0,
)
private val scaleWords = mapOf("thousand" to 1e3, "million" to 1e6, "billion" to 1e9, "nghin" to 1e3, "ngan" to 1e3, "k" to 1e3, "trieu" to 1e6, "tr" to 1e6, "ty" to 1e9, "ti" to 1e9)
private val currencyWords = setOf(
    "d", "dong", "vnd", "dollar", "dollars", "usd", "euro", "euros", "eur", "pound", "pounds", "gbp", "yen", "jpy", "baht", "thb", "won", "krw",
    "rupee", "rupees", "inr", "yuan", "rmb", "cny",
)
private val strongWords = scaleWords.keys + setOf("tram", "muoi", "ruoi")
private val literal = Regex("\\d+([.,]\\d+)*")
private val groups = Regex("\\d{1,3}([.,]\\d{3})+")

private class Tok(val text: String, val norm: String)

/** "50k" becomes "50", "k"; "2tr5" becomes "2", "tr", "5". */
private fun tokens(said: String): List<Tok> =
    said.replace(Regex("[\\p{Sc}]"), " ").replace(Regex("(?<=\\d)(?=\\p{L})|(?<=\\p{L})(?=\\d)"), " ").trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .map { Tok(it, plain(it).trim('.', ',', '!', '?')) }

private fun isNumber(t: Tok) = literal.matches(t.norm) || t.norm in digitWords || t.norm in scaleWords || t.norm in currencyWords ||
    t.norm in setOf("muoi", "tram", "linh", "le", "ruoi")

private fun literalValue(s: String): Double =
    if (groups.matches(s)) s.replace(".", "").replace(",", "").toDouble() else s.replace(',', '.').toDouble()

/** The sum a run of number words and digits adds up to, in đồng. Handles "hai mươi lăm nghìn", "1,5 triệu", "2tr5", "một triệu hai". */
private fun evaluate(run: List<Tok>): Double {
    var total = 0.0
    var cur = 0.0
    var pending: Double? = null
    var lastScale = 0.0
    var lastWasHundred = false
    for ((i, t) in run.withIndex()) {
        val w = t.norm
        var hundred = false
        when {
            literal.matches(w) -> pending = literalValue(w)
            w in scaleWords -> {
                val s = scaleWords.getValue(w)
                var group = cur + (pending ?: 0.0)
                if (group == 0.0) group = 1.0
                total += group * s
                cur = 0.0; pending = null; lastScale = s
            }
            w == "muoi" -> { cur += (pending ?: 1.0) * 10; pending = null }
            w == "tram" -> { cur += (pending ?: 1.0) * 100; pending = null; hundred = true }
            w == "ruoi" -> if (lastWasHundred) cur += 50 else if (lastScale > 0) total += lastScale / 2
            w in digitWords -> pending = digitWords.getValue(w)
            // "linh", "le" (the zero in "một nghìn lẻ năm"), and currency words add nothing.
        }
        lastWasHundred = hundred
    }
    val rest = cur + (pending ?: 0.0)
    // Whatever follows the last unit is the next unit down: "một triệu hai trăm" is 1,200,000, "2tr5" is 2,500,000.
    total += if (rest > 0 && lastScale > 0) (if (rest < 10) rest * lastScale / 10 else rest * lastScale / 1000) else rest
    return total
}

private val incomeWords = setOf("thu", "luong", "nhan", "thuong", "bonus", "lai", "income", "salary", "received", "earned", "sold")
private val transferWords = setOf("chuyen", "rut", "transfer", "withdraw", "move")
private val filler = setOf("het", "mat", "ton", "voi", "la", "gia", "cost", "costs", "for", "spent", "paid", "pay") + currencyWords

/** Words that point at a category, by the category's name (in either language, accents removed). */
private val hints: Map<String, List<String>> = mapOf(
    "an uong" to listOf("an", "uong", "pho", "com", "bun", "banh", "mi", "lau", "nhau", "bia", "tra sua", "bua", "sang", "trua", "toi", "nuoc ngot", "food", "lunch", "dinner", "breakfast", "meal"),
    "food & drinks" to listOf("an", "uong", "pho", "com", "bun", "banh", "lau", "bia", "food", "lunch", "dinner", "breakfast", "meal", "drink"),
    "ca phe" to listOf("ca phe", "cafe", "cf", "coffee"),
    "coffee" to listOf("ca phe", "cafe", "coffee", "latte"),
    "di cho" to listOf("cho", "rau", "thit", "trung", "hai san", "sieu thi", "tap hoa"),
    "groceries" to listOf("cho", "rau", "thit", "trung", "supermarket", "grocery", "groceries"),
    "di lai" to listOf("xang", "grab", "taxi", "xe", "be", "gui xe", "ve xe", "tau", "may bay", "xe bus", "gojek"),
    "transport" to listOf("xang", "grab", "taxi", "bus", "train", "flight", "fuel", "parking", "uber"),
    "nha o" to listOf("thue nha", "tien nha", "phong", "chung cu", "rent", "housing"),
    "housing" to listOf("thue nha", "rent", "mortgage"),
    "dien nuoc" to listOf("dien", "tien nuoc", "gas", "rac", "hoa don"),
    "bills" to listOf("dien", "tien nuoc", "gas", "electricity", "water bill", "bill"),
    "dien thoai, mang" to listOf("dien thoai", "mang", "wifi", "4g", "nap tien", "nap the", "internet"),
    "phone & internet" to listOf("dien thoai", "wifi", "internet", "phone", "data"),
    "mua sam" to listOf("mua", "quan", "ao", "giay", "my pham", "tui", "shopping", "buy", "bought"),
    "shopping" to listOf("mua", "quan", "ao", "giay", "shopping", "buy", "bought", "clothes", "shoes"),
    "giai tri" to listOf("phim", "game", "karaoke", "du lich", "xem", "choi", "movie", "cinema", "concert"),
    "entertainment" to listOf("phim", "game", "karaoke", "movie", "cinema", "concert", "netflix"),
    "suc khoe" to listOf("thuoc", "kham", "benh", "vien", "gym", "nha khoa", "doctor", "medicine", "hospital"),
    "health" to listOf("thuoc", "kham", "benh", "gym", "doctor", "medicine", "hospital", "dentist"),
    "hoc tap" to listOf("hoc", "sach", "khoa hoc", "hoc phi", "book", "course", "tuition", "school"),
    "education" to listOf("hoc", "sach", "book", "course", "tuition", "school"),
    "con cai" to listOf("con", "sua", "ta", "bim", "do choi", "bau", "kid", "kids", "baby", "toy", "diaper"),
    "kids" to listOf("con", "sua", "bim", "do choi", "kid", "baby", "toy", "diaper"),
    "hieu hi" to listOf("cuoi", "tang", "dam", "mung", "qua", "phong bi", "dam cuoi", "dam ma", "gift", "wedding"),
    "gifts & events" to listOf("cuoi", "tang", "dam", "mung", "qua", "gift", "wedding", "funeral", "present"),
    "luong" to listOf("luong", "salary", "payroll"),
    "salary" to listOf("luong", "salary", "payroll"),
    "thuong" to listOf("thuong", "bonus"),
    "bonus" to listOf("thuong", "bonus"),
    "kinh doanh" to listOf("ban", "doanh thu", "khach", "business", "sold", "sale", "customer"),
    "business" to listOf("ban", "doanh thu", "khach", "business", "sold", "sale"),
    "duoc cho" to listOf("cho", "tang", "li xi", "mung tuoi", "gift", "given"),
    "gifts" to listOf("li xi", "gift", "given", "tang"),
    "tien lai" to listOf("lai", "lai suat", "interest"),
    "interest" to listOf("lai", "lai suat", "interest"),
)

private fun mentions(sentence: String, phrase: String) = " $sentence ".contains(" $phrase ")

/**
 * Turns what was said ("ăn phở 50 nghìn", "lương 15 triệu", "coffee 45k") into a draft entry.
 * The sum is the biggest run of numbers, in the currency's smallest unit ([decimals] places: 2 turns 12.50 into 1250).
 * With [thousandsShorthand] (đồng), a sum under 1,000 is taken as thousands, the way people say it ("ăn trưa 50" is 50,000). Anything not understood is left empty for the person to fill in.
 */
fun parseVoice(said: String, categories: List<Category>, decimals: Int = 0, thousandsShorthand: Boolean = true): VoiceEntry {
    val all = tokens(said)
    // The runs of consecutive number tokens; only one that has a digit or a unit word counts as a sum.
    data class Run(val from: Int, val to: Int, val value: Double, val currency: Boolean)
    val runs = mutableListOf<Run>()
    var i = 0
    while (i < all.size) {
        if (!isNumber(all[i])) { i++; continue }
        var j = i
        while (j < all.size && isNumber(all[j])) j++
        val run = all.subList(i, j)
        if (run.any { literal.matches(it.norm) || it.norm in strongWords }) {
            runs += Run(i, j, evaluate(run), run.any { it.norm in currencyWords })
        }
        i = j
    }
    val best = runs.maxByOrNull { it.value }
    var amount = best?.value ?: 0.0
    if (thousandsShorthand && best != null && amount in 1.0..999.0 && !best.currency) amount *= 1000
    val rest = all.filterIndexed { k, t -> (best == null || k !in best.from until best.to) && t.norm !in filler }
    val norm = rest.joinToString(" ") { it.norm }
    val words = norm.split(" ").toSet()

    val type = when {
        words.any { it in transferWords } -> TxnType.TRANSFER
        words.any { it in incomeWords } || mentions(norm, "ban duoc") -> TxnType.INCOME
        else -> TxnType.EXPENSE
    }

    val spoken = " " + all.joinToString(" ") { it.norm } + " "
    var pick: Category? = null
    var top = 0
    if (type != TxnType.TRANSFER) for (c in categories) {
        if (c.type != type || c.archived) continue
        val name = plain(c.name)
        var score = 0
        if (mentions(spoken.trim(), name)) score += 4
        for (h in hints[name].orEmpty()) if (mentions(spoken.trim(), h)) score += 1
        if (score > top) { top = score; pick = c }
    }

    val note = rest.joinToString(" ") { it.text }.trim().replaceFirstChar { it.uppercase() }
    return VoiceEntry(type, Math.round(amount * pow10(decimals)), pick?.id, note)
}
