package com.sothuchi.app.cloud

import android.content.Context
import com.sothuchi.app.data.MoneyDao
import com.sothuchi.app.data.Snapshot
import com.sothuchi.app.domain.Backup
import com.sothuchi.app.domain.SyncStep
import com.sothuchi.app.domain.fingerprint
import com.sothuchi.app.domain.isUntouched
import com.sothuchi.app.domain.syncStep
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

/** Both sides changed; how many entries each has, to help choose. */
data class Conflict(val phoneEntries: Int, val accountEntries: Int)

enum class SyncProblem { OFFLINE, TOO_BIG, BAD_DATA }

data class SyncState(
    val account: Account? = null,
    val syncing: Boolean = false,
    /** When the phone and the account last matched, or 0. */
    val syncedAt: Long = 0,
    val problem: SyncProblem? = null,
    val conflict: Conflict? = null,
)

/** Keeps the phone's database and the signed-in account the same, while the app is running. */
class SyncEngine(
    context: Context,
    private val cloud: Cloud,
    private val dao: MoneyDao,
    private val data: Flow<Snapshot?>,
    private val scope: CoroutineScope,
) {
    private val sp = context.getSharedPreferences("sync", Context.MODE_PRIVATE)
    private val mutex = Mutex()
    private val _state = MutableStateFlow(SyncState())
    val state: StateFlow<SyncState> = _state.asStateFlow()

    /** True while nothing may be moved: a conflict was put off, or the account is being deleted. */
    private var paused = false

    @OptIn(FlowPreview::class)
    fun start() {
        scope.launch {
            var watching: Job? = null
            cloud.account().collect { account ->
                // A new name or a confirmed email is the same person: keep syncing, just show the change.
                if (account?.uid == _state.value.account?.uid) {
                    _state.update { it.copy(account = account) }
                    return@collect
                }
                watching?.cancel()
                paused = false
                val known = account != null && sp.getString(UID, null) == account.uid
                _state.value = SyncState(account, syncedAt = if (known) sp.getLong(AT, 0) else 0)
                if (account != null) watching = launch {
                    // Local edits (after a short pause, so a burst is one upload) and changes in the account.
                    merge(data.filterNotNull().debounce(1500).map { }, cloud.changes(account.uid)).collect { run() }
                }
            }
        }
    }

    /** "Sync now", also used to come back to a postponed conflict. */
    fun syncNow() {
        paused = false
        scope.launch { run() }
    }

    fun later() {
        paused = true
        _state.update { it.copy(conflict = null) }
    }

    fun keepPhone() = resolve(SyncStep.UPLOAD)

    fun keepAccount() = resolve(SyncStep.DOWNLOAD)

    private fun resolve(choice: SyncStep) {
        paused = false
        _state.update { it.copy(conflict = null) }
        scope.launch { run(choice) }
    }

    /** Deletes the account. No sync may run alongside, or it would write the data back right after its removal. */
    suspend fun deleteAccount() = mutex.withLock {
        paused = true
        try {
            cloud.deleteAccount()
        } catch (e: Exception) {
            paused = false
            throw e
        }
    }

    /** One round: read both sides, decide, move the data. [choice] is the person's answer to a conflict. */
    private suspend fun run(choice: SyncStep? = null) = mutex.withLock {
        val account = _state.value.account
        if (account == null || paused) return@withLock
        _state.update { it.copy(syncing = true, problem = null) }
        try {
            // A second try when the account was written to in between.
            for (attempt in 1..2) {
                try {
                    withTimeout(30_000) { once(account.uid, choice) }
                    break
                } catch (e: RemoteChanged) {
                    if (attempt == 2) throw e
                }
            }
        } catch (e: TooBig) {
            _state.update { it.copy(problem = SyncProblem.TOO_BIG) }
        } catch (e: IllegalArgumentException) {
            _state.update { it.copy(problem = SyncProblem.BAD_DATA) }
        } catch (e: TimeoutCancellationException) {
            _state.update { it.copy(problem = SyncProblem.OFFLINE) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.w("Sync", "sync failed", e)
            _state.update { it.copy(problem = SyncProblem.OFFLINE) }
        } finally {
            _state.update { it.copy(syncing = false) }
        }
    }

    private suspend fun once(uid: String, choice: SyncStep?) {
        val phone = read()
        // Before the starter data is in, there is nothing meaningful to compare.
        if (phone.wallets.isEmpty()) return
        val remote = cloud.fetch(uid)
        val account = remote?.let { Backup.fromJson(it.json) }
        val local = fingerprint(phone)
        val theirs = account?.let(::fingerprint)
        val last = if (sp.getString(UID, null) == uid) sp.getString(HASH, null) else null
        var step = syncStep(local, last, theirs, isUntouched(phone))
        if (step == SyncStep.ASK && choice != null) step = choice
        when (step) {
            SyncStep.NOTHING -> matched(uid, local)
            SyncStep.UPLOAD -> {
                cloud.upload(uid, Backup.toJson(phone), remote?.revision ?: 0)
                matched(uid, local)
            }
            SyncStep.DOWNLOAD -> {
                // An entry saved while the account was being read must not be overwritten: look again next round.
                if (fingerprint(read()) != local) return
                dao.replaceAll(account!!)
                matched(uid, theirs!!)
            }
            SyncStep.ASK -> _state.update { it.copy(conflict = Conflict(phone.txns.size, account!!.txns.size)) }
        }
    }

    private suspend fun read() = Snapshot(dao.wallets().first(), dao.categories().first(), dao.txns().first(), dao.budgets().first())

    private fun matched(uid: String, hash: String) {
        val now = System.currentTimeMillis()
        sp.edit().putString(UID, uid).putString(HASH, hash).putLong(AT, now).apply()
        _state.update { it.copy(syncedAt = now, conflict = null) }
    }

    private companion object {
        const val UID = "uid"
        const val HASH = "hash"
        const val AT = "at"
    }
}
