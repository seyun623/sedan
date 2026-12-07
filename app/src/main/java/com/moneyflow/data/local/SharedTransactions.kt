package com.moneyflow.data.local

import com.moneyflow.data.model.TransactionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn
import java.util.WeakHashMap

/**
 * One live "all records" query per database, shared by every repository that needs the whole list
 * (ledger, cards, titles…). Without this each collector re-read every row on every change — with
 * tens of thousands of records the home screen alone triggered three full reads per new record.
 *
 * For screens that keep listening only. While anyone listens, the cached list can be one change
 * behind a record saved a moment ago (Room re-runs the query after the write, asynchronously), so a
 * one-shot `first()` here could miss it. One-shot reads use [now] / `LedgerRepository.allTransactionsNow()`,
 * which read the database directly. `SharedReadsGuardTest` keeps app code from calling `first()` on it.
 */
object SharedTransactions {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val flows = WeakHashMap<AppDatabase, Flow<List<TransactionEntity>>>()

  /** Every live record read now from the database: always includes a record saved a moment ago. */
  suspend fun now(db: AppDatabase): List<TransactionEntity> = db.transactionDao().getAllLive()

  @Synchronized
  fun of(db: AppDatabase): Flow<List<TransactionEntity>> = flows.getOrPut(db) {
    db.transactionDao().observeAll()
      .shareIn(scope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0), replay = 1)
  }
}
