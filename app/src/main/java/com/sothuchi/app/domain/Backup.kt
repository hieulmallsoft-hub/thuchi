package com.sothuchi.app.domain

import com.sothuchi.app.data.Budget
import com.sothuchi.app.data.Category
import com.sothuchi.app.data.Gift
import com.sothuchi.app.data.GiftEvent
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.TxnType
import com.sothuchi.app.data.Wallet
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Backup file: plain JSON the user keeps wherever they like (Drive, Zalo, email...). */
object Backup {
    private const val APP = "sothuchi"
    const val VERSION = 1

    fun toJson(s: Snapshot, exportedAt: Long = System.currentTimeMillis()): String = JSONObject().apply {
        put("app", APP); put("version", VERSION); put("exportedAt", exportedAt)
        put("wallets", JSONArray(s.wallets.map {
            JSONObject().put("id", it.id).put("name", it.name).put("icon", it.icon).put("color", it.color)
                .put("initialBalance", it.initialBalance).put("archived", it.archived).put("sort", it.sort).also { o -> if (it.currency.isNotBlank()) o.put("currency", it.currency) }
        }))
        put("categories", JSONArray(s.categories.map {
            JSONObject().put("id", it.id).put("name", it.name).put("icon", it.icon).put("color", it.color)
                .put("type", it.type.name).put("archived", it.archived).put("sort", it.sort)
        }))
        put("txns", JSONArray(s.txns.map {
            JSONObject().put("id", it.id).put("type", it.type.name).put("amount", it.amount).put("walletId", it.walletId)
                .put("toWalletId", it.toWalletId ?: JSONObject.NULL).put("categoryId", it.categoryId ?: JSONObject.NULL)
                .put("note", it.note).put("date", it.date.toString()).put("createdAt", it.createdAt).also { o -> it.toAmount?.let { v -> o.put("toAmount", v) } }
        }))
        put("budgets", JSONArray(s.budgets.map { JSONObject().put("categoryId", it.categoryId).put("monthlyLimit", it.monthlyLimit) }))
        // Optional key: backups made before the gift book have none.
        if (s.gifts.isNotEmpty()) put("gifts", JSONArray(s.gifts.map {
            JSONObject().put("id", it.id).put("person", it.person).put("given", it.given).put("amount", it.amount)
                .put("currency", it.currency).put("event", it.event.name).put("date", it.date.toString())
                .put("note", it.note).put("createdAt", it.createdAt)
        }))
    }.toString()

    /** Reads a backup. Throws [IllegalArgumentException] if it isn't one of ours or is damaged. */
    fun fromJson(text: String): Snapshot {
        val o = runCatching { JSONObject(text) }.getOrElse { throw IllegalArgumentException("not json") }
        require(o.optString("app") == APP) { "not a backup of this app" }
        require(o.optInt("version", 0) in 1..VERSION) { "made by a newer version of the app" }
        val s = try {
            Snapshot(
                wallets = o.getJSONArray("wallets").objects().map {
                    Wallet(it.getLong("id"), it.getString("name"), it.getString("icon"), it.getLong("color"),
                        it.optLong("initialBalance"), it.optBoolean("archived"), it.optInt("sort"), it.optString("currency"))
                },
                categories = o.getJSONArray("categories").objects().map {
                    Category(it.getLong("id"), it.getString("name"), it.getString("icon"), it.getLong("color"),
                        TxnType.valueOf(it.getString("type")), it.optBoolean("archived"), it.optInt("sort"))
                },
                txns = o.getJSONArray("txns").objects().map {
                    Txn(it.getLong("id"), TxnType.valueOf(it.getString("type")), it.getLong("amount"), it.getLong("walletId"),
                        it.optLongOrNull("toWalletId"), it.optLongOrNull("categoryId"), it.optString("note"),
                        LocalDate.parse(it.getString("date")), it.optLong("createdAt"), it.optLongOrNull("toAmount"))
                },
                budgets = o.optJSONArray("budgets")?.objects()?.map { Budget(it.getLong("categoryId"), it.getLong("monthlyLimit")) }.orEmpty(),
                gifts = o.optJSONArray("gifts")?.objects()?.map {
                    Gift(it.getLong("id"), it.getString("person"), it.getBoolean("given"), it.getLong("amount"), it.getString("currency"),
                        GiftEvent.valueOf(it.getString("event")), LocalDate.parse(it.getString("date")), it.optString("note"), it.optLong("createdAt"))
                }.orEmpty(),
            )
        } catch (e: Exception) {
            throw IllegalArgumentException("damaged backup", e)
        }
        val walletIds = s.wallets.map { it.id }.toSet()
        require(s.txns.all { it.walletId in walletIds && (it.toWalletId == null || it.toWalletId in walletIds) && it.amount > 0 }) {
            "damaged backup"
        }
        return s
    }

    /** CSV for Excel / Google Sheets: UTF-8 with BOM so Vietnamese shows correctly; expenses negative. */
    fun toCsv(s: Snapshot, vi: Boolean, currency: String = "VND", lang: String = if (vi) "vi" else "en"): String {
        val wallets = s.wallets.associateBy { it.id }
        val cats = s.categories.associateBy { it.id }
        fun w(en: String, vi: String) = com.sothuchi.app.l10n.L10n.pick(lang, en, vi)
        val head = listOf(w("Date", "Ngày"), w("Type", "Loại"), w("Amount", "Số tiền"), w("Wallet", "Ví"), w("To wallet", "Đến ví"), w("Category", "Danh mục"), w("Note", "Ghi chú"))
        val type = { t: TxnType ->
            when (t) {
                TxnType.EXPENSE -> w("Expense", "Chi")
                TxnType.INCOME -> w("Income", "Thu")
                TxnType.TRANSFER -> w("Transfer", "Chuyển")
            }
        }
        val rows = s.txns.sortedWith(compareBy({ it.date }, { it.createdAt })).map { t ->
            listOf(
                t.date.toString(), type(t.type),
                plainAmount(if (t.type == TxnType.EXPENSE) -t.amount else t.amount, currency),
                wallets[t.walletId]?.name.orEmpty(), t.toWalletId?.let { wallets[it]?.name }.orEmpty(),
                t.categoryId?.let { cats[it]?.name }.orEmpty(), t.note,
            )
        }
        return "\uFEFF" + (listOf(head) + rows).joinToString("\r\n") { r -> r.joinToString(",") { csvCell(it) } } + "\r\n"
    }

    /** Quotes when needed, and defuses text that a spreadsheet would run as a formula. */
    fun csvCell(v: String): String {
        val safe = if (v.isNotEmpty() && v[0] in "=+-@\t\r" && v.toLongOrNull() == null) "'$v" else v
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
    private fun JSONObject.optLongOrNull(k: String): Long? = if (isNull(k) || !has(k)) null else getLong(k)
}
