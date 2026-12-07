package com.moneyflow.qa

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.util.AtomicFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.LocalDateTime

/** Follow-ups to QA round 5: safe file replacement, fresh CSV export, undo onto a deleted account. */
@RunWith(RobolectricTestRunner::class)
class Qa5FollowUpTest {
  @get:Rule val tmp = TemporaryFolder()
  private lateinit var db: AppDatabase
  private lateinit var ledger: LedgerRepository
  private val clock = FakeClock(LocalDateTime.of(2026, 12, 6, 12, 0))

  @Before fun setUp() { db = inMemoryDb(); ledger = LedgerRepository(db, clock) }
  @After fun tearDown() { db.close() }

  private fun expense(account: Long, memo: String) =
    TransactionEntity(type = TransactionType.EXPENSE, amount = 7_000, category = "식비", accountId = account, timestamp = clock.nowMillis(), memo = memo, paymentMethod = "체크카드")

  /** A write that fails half-way (e.g. phone storage full) leaves the previous copy as it was. */
  @Test fun failedWriteKeepsPreviousFile() {
    val f = tmp.newFile("before-restore.mfbak")
    AtomicFiles.writeText(f, "이전 기록")
    try {
      AtomicFiles.write(f) { out ->
        out.write("새 기록의 앞부분".toByteArray())
        throw IOException("No space left on device")
      }
      fail("should have thrown")
    } catch (e: IOException) { /* expected */ }
    assertEquals("이전 기록", f.readText())
    assertEquals(listOf("before-restore.mfbak"), tmp.root.list()!!.toList())
  }

  @Test fun successfulWriteReplacesFile() {
    val f = tmp.newFile("capture-log.json")
    AtomicFiles.writeText(f, "a")
    AtomicFiles.writeText(f, "b")
    assertEquals("b", f.readText())
    assertEquals(1, tmp.root.list()!!.size)
  }

  /** The full CSV export reads the database itself, so a record saved a moment ago is in it even while screens listen. */
  @Test fun exportReadIncludesJustSavedRecord() = runBlocking {
    val acc = ledger.addAccount(bank())
    ledger.addTransaction(expense(acc, "먼저"))
    val listener = launch(Dispatchers.Default) { ledger.transactions.collect { } }
    withTimeout(5_000) { ledger.transactions.first { it.size == 1 } }
    ledger.addTransaction(expense(acc, "방금"))
    val all = ledger.allTransactionsNow()
    listener.cancel()
    assertTrue(all.map { it.memo }.toString(), all.any { it.memo == "방금" })
    assertEquals(2, all.size)
  }

  /** Undo must not bring a trashed record back onto an account that no longer exists. */
  @Test fun undoOntoMissingAccountIsRefusedAndKeepsRecordInTrash() = runBlocking {
    val acc = ledger.addAccount(bank())
    val id = ledger.addTransaction(expense(acc, "점심"))
    val removed = ledger.deleteTransaction(db.transactionDao().getById(id)!!)!!
    db.accountDao().delete(db.accountDao().getById(acc)!!) // account gone, trashed record still there
    try {
      ledger.restoreTransaction(removed)
      fail("should have refused")
    } catch (e: IllegalArgumentException) {
      assertTrue(e.message, e.message!!.contains("계좌"))
    }
    assertTrue(db.transactionDao().getById(id)!!.isDeleted)
    assertFalse(ledger.allTransactionsNow().any { it.id == id })
  }

  /** Normal case: the account was deleted with its records, so undo inserts nothing. */
  @Test fun undoAfterAccountDeletedWithRecordsInsertsNothing() = runBlocking {
    val acc = ledger.addAccount(bank())
    val keep = ledger.addAccount(bank(name = "다른 통장"))
    val id = ledger.addTransaction(expense(acc, "점심"))
    val removed = ledger.deleteTransaction(db.transactionDao().getById(id)!!)!!
    ledger.deleteAccount(acc, deleteRelated = true)
    try {
      ledger.restoreTransaction(removed)
      fail("should have refused")
    } catch (e: IllegalArgumentException) { /* the snackbar handler shows "되돌리지 못했어요…" */ }
    assertTrue(ledger.allTransactionsNow().isEmpty())
    assertNotNull(db.accountDao().getById(keep))
  }
}
