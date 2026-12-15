package com.sothuchi.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sothuchi.app.cloud.Cloud
import com.sothuchi.app.cloud.SyncEngine
import com.sothuchi.app.data.AppDatabase
import com.sothuchi.app.data.Budget
import com.sothuchi.app.data.Category
import com.sothuchi.app.data.Prefs
import com.sothuchi.app.data.Seed
import com.sothuchi.app.data.Settings
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.Wallet
import com.sothuchi.app.domain.Backup
import com.sothuchi.app.notify.Reminder
import com.sothuchi.app.ui.mascot.CatMood
import com.sothuchi.app.ui.mascot.MascotDirector
import com.sothuchi.app.ui.mascot.reactionToBudget
import com.sothuchi.app.ui.mascot.reactionToSave
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = AppDatabase.get(app).dao()
    private val prefs = Prefs(app)
    val settings: StateFlow<Settings> = prefs.settings

    /** Everything in the database, kept current by Room. Null until the first read finishes. */
    val data: StateFlow<Snapshot?> = combine(dao.wallets(), dao.categories(), dao.txns(), dao.budgets()) { w, c, t, b ->
        Snapshot(w, c, t, b)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val cloud = Cloud(app)
    val sync = SyncEngine(app, cloud, dao, data, viewModelScope)

    /** What the cat on the overview reacts to. */
    val mascot = MascotDirector()

    init {
        mascot.post(CatMood.HELLO)
        sync.start()
        viewModelScope.launch {
            if (!settings.value.seeded) {
                if (dao.walletCount() == 0) seed()
                prefs.update { it.copy(seeded = true) }
            }
        }
        Reminder.sync(app, settings.value, timeChanged = false)
    }

    private suspend fun seed() {
        val vi = settings.value.vi
        dao.insertWallets(Seed.wallets(vi))
        dao.insertCategories(Seed.categories(vi))
    }

    // ---- Transactions
    fun saveTxn(t: Txn) = viewModelScope.launch {
        val before = data.value
        dao.upsertTxn(t)
        // Only after the entry is safely stored does the cat hear about it.
        before?.let { reactionToSave(it, t, YearMonth.now()) }?.let { (mood, gentle) -> mascot.post(mood, gentle) }
    }
    fun deleteTxn(t: Txn) = viewModelScope.launch { dao.deleteTxn(t) }

    // ---- Wallets and categories. One that has history is archived instead, so past months still add up.
    fun saveWallet(w: Wallet) = viewModelScope.launch { dao.upsertWallet(w) }

    /** Returns true if deleted, false if it had transactions and was archived. */
    suspend fun removeWallet(w: Wallet): Boolean =
        if (dao.txnCountForWallet(w.id) == 0) { dao.deleteWallet(w.id); true }
        else { dao.upsertWallet(w.copy(archived = true)); false }

    fun saveCategory(c: Category) = viewModelScope.launch { dao.upsertCategory(c) }

    suspend fun removeCategory(c: Category): Boolean {
        dao.deleteBudget(c.id)
        return if (dao.txnCountForCategory(c.id) == 0) { dao.deleteCategory(c.id); true }
        else { dao.upsertCategory(c.copy(archived = true)); false }
    }

    /** A limit of 0 removes the budget. */
    fun setBudget(categoryId: Long, limit: Long) = viewModelScope.launch {
        val before = data.value
        if (limit <= 0) dao.deleteBudget(categoryId) else dao.upsertBudget(Budget(categoryId, limit))
        before?.let { reactionToBudget(it, categoryId, limit, YearMonth.now()) }?.let { mascot.post(it) }
    }

    // ---- Settings
    fun updateSettings(block: (Settings) -> Settings) {
        val old = settings.value
        prefs.update(block)
        val new = settings.value
        // Only the reminder's own settings touch its schedule, not e.g. hiding the amounts.
        if (old.reminderOn != new.reminderOn || old.reminderHour != new.reminderHour || old.reminderMinute != new.reminderMinute) {
            Reminder.sync(getApplication(), new, timeChanged = true)
        }
    }

    // ---- Backup
    fun backupJson(): String = Backup.toJson(data.value ?: Snapshot())
    fun csv(): String = Backup.toCsv(data.value ?: Snapshot(), settings.value.vi)

    /** Replaces all data with the backup. Returns the number of transactions restored, or an error. */
    suspend fun restore(text: String): Result<Int> = runCatching {
        val s = Backup.fromJson(text)
        dao.replaceAll(s)
        s.txns.size
    }

    /** Wipes everything and starts again with the starter wallets and categories. */
    suspend fun deleteAll() {
        dao.replaceAll(Snapshot())
        seed()
    }
}
