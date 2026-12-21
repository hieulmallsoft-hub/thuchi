package com.sothuchi.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface MoneyDao {
    @Query("SELECT * FROM wallets ORDER BY sort, id") fun wallets(): Flow<List<Wallet>>
    @Query("SELECT * FROM categories ORDER BY type, sort, id") fun categories(): Flow<List<Category>>
    @Query("SELECT * FROM txns ORDER BY date DESC, createdAt DESC") fun txns(): Flow<List<Txn>>
    @Query("SELECT * FROM budgets") fun budgets(): Flow<List<Budget>>
    @Query("SELECT * FROM gifts ORDER BY date DESC, createdAt DESC") fun gifts(): Flow<List<Gift>>

    @Upsert suspend fun upsertWallet(w: Wallet): Long
    @Upsert suspend fun upsertCategory(c: Category): Long
    @Upsert suspend fun upsertTxn(t: Txn): Long
    @Upsert suspend fun upsertBudget(b: Budget)
    @Upsert suspend fun upsertGift(g: Gift): Long
    @Query("DELETE FROM gifts WHERE id = :id") suspend fun deleteGift(id: Long)

    @Delete suspend fun deleteTxn(t: Txn)
    @Query("DELETE FROM budgets WHERE categoryId = :categoryId") suspend fun deleteBudget(categoryId: Long)
    @Query("DELETE FROM wallets WHERE id = :id") suspend fun deleteWallet(id: Long)
    @Query("DELETE FROM categories WHERE id = :id") suspend fun deleteCategory(id: Long)

    @Query("SELECT COUNT(*) FROM txns WHERE walletId = :id OR toWalletId = :id") suspend fun txnCountForWallet(id: Long): Int
    @Query("SELECT COUNT(*) FROM txns WHERE categoryId = :id") suspend fun txnCountForCategory(id: Long): Int
    @Query("SELECT COUNT(*) FROM wallets") suspend fun walletCount(): Int
    @Query("SELECT COUNT(*) FROM txns WHERE createdAt >= :since") suspend fun txnsCreatedSince(since: Long): Int

    @Insert suspend fun insertWallets(w: List<Wallet>)
    @Insert suspend fun insertCategories(c: List<Category>)
    @Insert suspend fun insertTxns(t: List<Txn>)
    @Insert suspend fun insertBudgets(b: List<Budget>)
    @Insert suspend fun insertGifts(g: List<Gift>)

    @Query("DELETE FROM wallets") suspend fun clearWallets()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("DELETE FROM txns") suspend fun clearTxns()
    @Query("DELETE FROM budgets") suspend fun clearBudgets()
    @Query("DELETE FROM gifts") suspend fun clearGifts()

    /** Replaces everything in one transaction: a restore either fully happens or not at all. */
    @Transaction
    suspend fun replaceAll(s: Snapshot) {
        clearTxns(); clearBudgets(); clearGifts(); clearCategories(); clearWallets()
        insertWallets(s.wallets); insertCategories(s.categories); insertTxns(s.txns); insertBudgets(s.budgets); insertGifts(s.gifts)
    }
}
