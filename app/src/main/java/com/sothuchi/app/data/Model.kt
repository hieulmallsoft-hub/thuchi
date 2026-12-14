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
)

/** A monthly spending limit for one expense category. */
@Entity(tableName = "budgets")
data class Budget(
    @PrimaryKey val categoryId: Long,
    val monthlyLimit: Long,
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
)
