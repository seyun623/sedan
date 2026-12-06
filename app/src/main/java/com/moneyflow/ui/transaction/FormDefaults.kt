package com.moneyflow.ui.transaction

import com.moneyflow.data.model.FinanceCategories
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType

/**
 * Account, payment method and category the user last chose when adding a transaction of one type by hand.
 * [category] is null when that category is no longer offered for the type.
 */
data class LastUsed(val accountId: Long, val paymentMethod: String, val category: String? = null)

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
  return best.mapValues { (type, tx) ->
    LastUsed(tx.accountId, tx.paymentMethod, tx.category.takeIf { it in FinanceCategories.categoriesFor(type) })
  }
}

/**
 * Categories for [type] with the ones used most in the last [recentDays] first (hand-entered or captured,
 * trash excluded), then the rest in their usual order. Used for the quick-add chips.
 */
fun categoriesByUse(
  transactions: List<TransactionEntity>,
  type: TransactionType,
  now: Long,
  recentDays: Int = 90
): List<String> {
  val all = FinanceCategories.categoriesFor(type)
  val since = now - recentDays * 86_400_000L
  val counts = HashMap<String, Int>()
  for (tx in transactions) {
    if (tx.isDeleted || tx.type != type || tx.timestamp < since) continue
    counts[tx.category] = (counts[tx.category] ?: 0) + 1
  }
  val order = all.withIndex().associate { it.value to it.index }
  return all.sortedWith(compareByDescending<String> { counts[it] ?: 0 }.thenBy { order[it] ?: 0 })
}
