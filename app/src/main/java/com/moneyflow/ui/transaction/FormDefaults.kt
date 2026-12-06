package com.moneyflow.ui.transaction

import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType

/** Account and payment method the user last chose when adding a transaction of one type by hand. */
data class LastUsed(val accountId: Long, val paymentMethod: String)

/**
 * The newest hand-entered (MANUAL) live transaction of each type decides the defaults for the next new one,
 * so someone who always pays with the same card doesn't have to pick it every time.
 * "Newest" = highest id (the order rows were added), not the payment date: back-dated entries still count.
 * Accounts that no longer exist are skipped.
 */
fun lastUsedByType(transactions: List<TransactionEntity>, accountIds: Set<Long>): Map<TransactionType, LastUsed> {
  val best = HashMap<TransactionType, TransactionEntity>()
  for (tx in transactions) {
    if (tx.source != TransactionSource.MANUAL || tx.isDeleted || tx.accountId !in accountIds) continue
    val cur = best[tx.type]
    if (cur == null || tx.id > cur.id) best[tx.type] = tx
  }
  return best.mapValues { (_, tx) -> LastUsed(tx.accountId, tx.paymentMethod) }
}
