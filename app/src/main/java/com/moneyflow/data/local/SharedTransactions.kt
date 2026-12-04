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
 * The cache is dropped as soon as nobody listens, so a later one-shot `first()` reads fresh rows.
 */
object SharedTransactions {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val flows = WeakHashMap<AppDatabase, Flow<List<TransactionEntity>>>()

  @Synchronized
  fun of(db: AppDatabase): Flow<List<TransactionEntity>> = flows.getOrPut(db) {
    db.transactionDao().observeAll()
      .shareIn(scope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0), replay = 1)
  }
}
