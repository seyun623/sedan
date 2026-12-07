package com.moneyflow.ux

import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType
import com.moneyflow.ui.transaction.LastUsed
import com.moneyflow.ui.transaction.lastUsedByType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormDefaultsTest {
  private fun tx(id: Long, type: TransactionType, account: Long, method: String, source: TransactionSource = TransactionSource.MANUAL, deleted: Long? = null, ts: Long = 0) =
    TransactionEntity(id = id, type = type, amount = 1_000, category = "식비", accountId = account, timestamp = ts, memo = "m", paymentMethod = method, source = source, deletedAt = deleted)

  @Test fun newestManualPerTypeWins() {
    val m = lastUsedByType(
      listOf(
        tx(1, TransactionType.EXPENSE, 10, "체크카드"),
        tx(3, TransactionType.EXPENSE, 11, "신용카드"),
        tx(2, TransactionType.INCOME, 12, "계좌이체")
      ),
      setOf(10, 11, 12)
    )
    assertEquals(LastUsed(11, "신용카드", "식비"), m[TransactionType.EXPENSE])
    assertEquals(LastUsed(12, "계좌이체", null), m[TransactionType.INCOME]) // "식비" is not an income category
    assertNull(m[TransactionType.TRANSFER])
  }

  @Test fun addOrderNotPaymentDate() {
    // A back-dated entry added last is still the last choice.
    val m = lastUsedByType(
      listOf(tx(5, TransactionType.EXPENSE, 11, "현금", ts = 0), tx(4, TransactionType.EXPENSE, 10, "체크카드", ts = 9_999_999)),
      setOf(10, 11)
    )
    assertEquals(11L, m[TransactionType.EXPENSE]!!.accountId)
  }

  @Test fun skipsAutoCapturedDeletedAndMissingAccounts() {
    val m = lastUsedByType(
      listOf(
        tx(1, TransactionType.EXPENSE, 10, "체크카드"),
        tx(2, TransactionType.EXPENSE, 11, "신용카드", source = TransactionSource.NOTIFICATION),
        tx(3, TransactionType.EXPENSE, 12, "현금", deleted = 1L),
        tx(4, TransactionType.EXPENSE, 99, "현금")
      ),
      setOf(10, 11, 12)
    )
    assertEquals(LastUsed(10, "체크카드", "식비"), m[TransactionType.EXPENSE])
  }
}
