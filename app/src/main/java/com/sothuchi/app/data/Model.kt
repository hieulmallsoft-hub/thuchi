package com.sothuchi.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import java.time.LocalDate

/** Amounts are whole Vietnamese đồng, stored as Long (no fractions, no floating-point rounding). */
enum class TxnType { EXPENSE, INCOME, TRANSFER }

@Entity(tableName = "wallets")
data class Wallet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String,
    val color: Long,
    /** Money already in the wallet when it was added to the app. */
    val initialBalance: Long = 0,
    /** Hidden from pickers, but its history and balance stay. */
    val archived: Boolean = false,
    val sort: Int = 0,
    /** ISO 4217 code of the money in this wallet; blank = the app's main currency (and it follows it if that changes). */
    val currency: String = "",
)

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String,
    val color: Long,
    /** EXPENSE or INCOME. */
    val type: TxnType,
    val archived: Boolean = false,
    val sort: Int = 0,
)

@Entity(
    tableName = "txns",
    indices = [Index("date"), Index("walletId"), Index("toWalletId"), Index("categoryId")],
)
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TxnType,
    /** Always positive; [type] says which way the money moved. */
    val amount: Long,
    val walletId: Long,
    /** Only for TRANSFER: the wallet that receives the money. */
    val toWalletId: Long? = null,
    /** Null for TRANSFER. */
    val categoryId: Long? = null,
    val note: String = "",
    val date: LocalDate,
    val createdAt: Long = System.currentTimeMillis(),
    /** Only for a TRANSFER between wallets of different currencies: what arrives, in the receiving wallet's currency. */
    val toAmount: Long? = null,
)

/** A monthly spending limit for one expense category. */
@Entity(tableName = "budgets")
data class Budget(
    @PrimaryKey val categoryId: Long,
    val monthlyLimit: Long,
)

/** The occasion a gift was for. */
enum class GiftEvent { WEDDING, FUNERAL, BABY, HOUSE, BIRTHDAY, OTHER }

/**
 * A cash gift (mừng cưới, đám hiếu, ...): given to someone, or received from them. It is a record for the gift book,
 * not money in a wallet, so it does not change any balance. [currency] is the money it was given in.
 */
@Entity(tableName = "gifts", indices = [Index("person")])
data class Gift(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val person: String,
    /** True: I gave it. False: I received it. */
    val given: Boolean,
    val amount: Long,
    val currency: String,
    val event: GiftEvent,
    val date: LocalDate,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

class Converters {
    @TypeConverter fun dateToDay(d: LocalDate?): Long? = d?.toEpochDay()
    @TypeConverter fun dayToDate(v: Long?): LocalDate? = v?.let(LocalDate::ofEpochDay)
}

/** Everything the app holds, as one value: what the screens read and what a backup contains. */
data class Snapshot(
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val txns: List<Txn> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val gifts: List<Gift> = emptyList(),
    /** Set on the view the screens read (everything in the main currency): the data as stored, in each wallet's own money. */
    val raw: Snapshot? = null,
)
