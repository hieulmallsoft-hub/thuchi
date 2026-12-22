package com.sothuchi.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sothuchi.app.cloud.Cloud
import com.sothuchi.app.cloud.SyncEngine
import com.sothuchi.app.data.AppDatabase
import com.sothuchi.app.data.Budget
import com.sothuchi.app.data.Category
import com.sothuchi.app.data.Gift
import com.sothuchi.app.data.Prefs
import com.sothuchi.app.data.Seed
import com.sothuchi.app.data.LangPref
import com.sothuchi.app.data.Settings
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.data.Txn
import com.sothuchi.app.data.Wallet
import com.sothuchi.app.domain.Backup
import com.sothuchi.app.domain.convertBase
import com.sothuchi.app.notify.Reminder
import com.sothuchi.app.ui.mascot.CatMood
import com.sothuchi.app.ui.mascot.MascotDirector
import com.sothuchi.app.ui.mascot.reactionToBudget
import com.sothuchi.app.ui.mascot.reactionToSave
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = AppDatabase.get(app).dao()
    private val prefs = Prefs(app).also { com.sothuchi.app.l10n.L10n.init(app); com.sothuchi.app.l10n.L10n.use(it.settings.value.lang) }
    val settings: StateFlow<Settings> = prefs.settings

    private val rateStore = com.sothuchi.app.data.RateStore(app)
    /** Exchange rates last read (null until the first read works). */
    val rates: StateFlow<com.sothuchi.app.domain.RateTable?> = rateStore.table

    /** Everything in the database, kept current by Room. Null until the first read finishes. */
    val data: StateFlow<Snapshot?> = combine(dao.wallets(), dao.categories(), dao.txns(), dao.budgets(), dao.gifts()) { w, c, t, b, g ->
        Snapshot(w, c, t, b, gifts = g)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val cloud = Cloud(app)

    /** Voice entries left per account (a few free, then one per rewarded ad). */
    val voiceQuota = com.sothuchi.app.data.VoiceQuota(app)
    /** Whose voice entries count now: the signed-in account, or the shared local key. */
    val voiceAccount: StateFlow<String> = cloud.account()
        .map { it?.uid ?: com.sothuchi.app.data.VoiceQuota.LOCAL }
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.sothuchi.app.data.VoiceQuota.LOCAL)
    val sync = SyncEngine(app, cloud, dao, data, viewModelScope)

    /** What the cat on the overview reacts to. */
    val mascot = MascotDirector()

    init {
        mascot.post(CatMood.HELLO)
        sync.start()
        viewModelScope.launch { rateStore.refresh() }
        // Starter names made in another language (say Spanish "Efectivo") follow the app's language when it opens.
        viewModelScope.launch {
            data.first { it != null }
            relabelDefaults(settings.value.lang)
        }
        viewModelScope.launch {
            if (!settings.value.seeded) {
                if (dao.walletCount() == 0) seed()
                prefs.update { it.copy(seeded = true) }
            }
        }
        Reminder.sync(app, settings.value, timeChanged = false)
    }

    private suspend fun seed() {
        val lang = settings.value.lang
        dao.insertWallets(Seed.wallets(lang))
        dao.insertCategories(Seed.categories(lang))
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

    fun saveGift(g: Gift) = viewModelScope.launch { dao.upsertGift(g) }
    fun removeGift(g: Gift) = viewModelScope.launch { dao.deleteGift(g.id) }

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

    /** Starter wallets and categories still under their default name follow the new language. Names the person typed stay. */
    fun relabelDefaults(lang: String) = viewModelScope.launch {
        val s = data.value ?: return@launch
        s.wallets.forEach { w -> Seed.walletName(w.name, lang)?.let { dao.upsertWallet(w.copy(name = it)) } }
        s.categories.forEach { c -> Seed.categoryName(c.name, c.type, lang)?.let { dao.upsertCategory(c.copy(name = it)) } }
    }

    /** Makes sure there are rates to convert with, reading them now if needed. */
    suspend fun ensureRates(): Boolean = rateStore.refresh()

    /**
     * Changes the main currency to [pick] (null = follow the language). With [convert] every amount kept in the old one is
     * rewritten at today's rate, so 500.000 ₫ becomes about 19 US$ and not 500.000 US$. Returns false, changing
     * nothing, when conversion was asked for and the rates are not available.
     */
    private var beforeConversion: Pair<Snapshot, Pair<String?, LangPref>>? = null

    /** Puts the data and the currency back as they were before the last conversion. */
    suspend fun undoConversion() {
        val (snap, before) = beforeConversion ?: return
        beforeConversion = null
        dao.replaceAll(snap)
        prefs.update { it.copy(currencyPref = before.first, language = before.second) }
    }

    /** Changes the money to [pick] (null: follow the language). [language] is applied with it, when the language changes too. */
    suspend fun switchCurrency(pick: String?, convert: Boolean, language: LangPref? = null): Boolean {
        val from = settings.value.currency
        val to = settings.value.copy(language = language ?: settings.value.language, currencyPref = pick).currency
        if (convert && from != to) {
            if (!rateStore.refresh()) return false
            val table = rateStore.table.value ?: return false
            val now = data.value ?: return false
            val next = now.convertBase(from, to, table) ?: return false
            beforeConversion = now to (settings.value.currencyPref to settings.value.language)
            dao.replaceAll(next)
        } else beforeConversion = null
        prefs.update { it.copy(currencyPref = pick, language = language ?: it.language) }
        return true
    }

    // ---- Backup
    fun backupJson(): String = Backup.toJson(data.value ?: Snapshot())
    fun csv(): String = Backup.toCsv(data.value ?: Snapshot(), settings.value.vi, settings.value.currency, settings.value.lang)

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
