package com.moneyflow.data

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.DealKind
import com.moneyflow.data.model.MoneyOwner
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.BackupRepository
import com.moneyflow.data.repository.FamilyRepository
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.LedgerResult
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import com.moneyflow.ui.transaction.dutchError
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime

/** 3.4.0: 휴지통 (soft delete) and 누구 돈 / 무슨 거래 / 더치페이 사람. */
@RunWith(RobolectricTestRunner::class)
class TrashAndDealKindTest {
  private val clock = FakeClock(LocalDateTime.of(2026, 11, 20, 12, 0))
  private lateinit var db: AppDatabase
  private lateinit var ledger: LedgerRepository
  private val day = 24L * 3_600_000L

  @Before fun setUp() { db = inMemoryDb(); ledger = LedgerRepository(db, clock) }
  @After fun tearDown() = db.close()

  private fun tx(amount: Long, account: Long, memo: String = "", dedup: String? = null) =
    TransactionEntity(type = TransactionType.EXPENSE, amount = amount, category = "식비", accountId = account, timestamp = clock.nowMillis(), memo = memo, dedupKey = dedup)

  private suspend fun balance(id: Long) = db.accountDao().getById(id)!!.balance

  @Test fun deleteMovesToTrashAndEveryReadIgnoresIt() = runBlocking {
    val a = ledger.addAccount(bank(balance = 100_000))
    val keep = ledger.addTransaction(tx(10_000, a, "점심"))
    val gone = ledger.addTransaction(tx(30_000, a, "장보기", dedup = "n|1"))
    ledger.deleteTransaction(ledger.getTransaction(gone)!!)
    assertEquals(90_000, balance(a))

    val dao = db.transactionDao()
    val start = clock.nowMillis() - day; val end = clock.nowMillis() + day
    assertEquals(listOf(keep), ledger.allTransactionsNow().map { it.id })
    assertEquals(listOf(keep), dao.observeBetween(start, end).first().map { it.id })
    assertEquals(listOf(keep), dao.getBetween(start, end).map { it.id })
    assertEquals(listOf(keep), dao.observeRecent(10).first().map { it.id })
    assertEquals(listOf(keep), dao.observeByAccount(a).first().map { it.id })
    assertEquals(listOf(keep), dao.getForAccountBetween(a, start, end).map { it.id })
    assertTrue(dao.findExpensesForCancel(30_000, start, end).isEmpty())
    assertEquals(1, dao.count())
    // Kept for dedup: the same notification is not recorded again while it is in the trash.
    assertEquals(1, dao.countByDedupKey("n|1"))
    assertEquals(listOf(gone), ledger.trash.first().map { it.id })
    assertNotNull(ledger.getTransaction(gone)!!.deletedAt)
  }

  @Test fun undoAndRestoreBringTheSameRecordBack() = runBlocking {
    val a = ledger.addAccount(bank(balance = 100_000))
    val id = ledger.addTransaction(tx(30_000, a, dedup = "k"))
    val removed = ledger.deleteTransaction(ledger.getTransaction(id)!!)!!
    assertEquals(100_000, balance(a))
    assertEquals(id, ledger.restoreTransaction(removed)) // snackbar undo, no unique-key clash
    assertEquals(70_000, balance(a))
    assertNull(ledger.getTransaction(id)!!.deletedAt)

    ledger.deleteTransaction(ledger.getTransaction(id)!!)
    assertEquals(LedgerResult.Ok, ledger.restoreFromTrash(id))
    assertEquals(70_000, balance(a))
    assertTrue(ledger.trash.first().isEmpty())
    // deleting twice does not revert the balance twice
    ledger.deleteTransaction(ledger.getTransaction(id)!!)
    ledger.deleteTransaction(ledger.getTransaction(id)!!)
    assertEquals(100_000, balance(a))
  }

  @Test fun permanentDeleteAndPurgeKeepBalances() = runBlocking {
    val a = ledger.addAccount(bank(balance = 100_000))
    val old = ledger.addTransaction(tx(10_000, a))
    val recent = ledger.addTransaction(tx(20_000, a))
    ledger.deleteTransaction(ledger.getTransaction(old)!!)
    clock.advanceMillis(31 * day)
    ledger.deleteTransaction(ledger.getTransaction(recent)!!)
    assertEquals(1, ledger.purgeExpiredTrash())
    assertNull(ledger.getTransaction(old))
    ledger.deletePermanently(recent)
    assertNull(ledger.getTransaction(recent))
    assertEquals(100_000, balance(a))
    // deletePermanently never removes a live record
    val live = ledger.addTransaction(tx(5_000, a))
    ledger.deletePermanently(live)
    assertNotNull(ledger.getTransaction(live))
  }

  @Test fun trashedRecordOfDeletedAccountCannotComeBackAndAccountDeleteSkipsItsEffect() = runBlocking {
    val a = ledger.addAccount(bank(balance = 100_000))
    val b = ledger.addAccount(bank("다른 통장", 50_000))
    val t = ledger.addTransaction(TransactionEntity(type = TransactionType.TRANSFER, amount = 10_000, category = "계좌이체", accountId = a, toAccountId = b, timestamp = clock.nowMillis(), memo = ""))
    ledger.deleteTransaction(ledger.getTransaction(t)!!)
    assertEquals(50_000, balance(b))
    assertEquals(LedgerResult.Ok, ledger.deleteAccount(a, deleteRelated = true))
    assertEquals(50_000, balance(b)) // the trashed transfer was already undone
    assertNull(ledger.getTransaction(t))
  }

  @Test fun updateOfTrashedRecordIsRejected() = runBlocking {
    val a = ledger.addAccount(bank(balance = 100_000))
    val id = ledger.addTransaction(tx(10_000, a))
    ledger.deleteTransaction(ledger.getTransaction(id)!!)
    assertTrue(ledger.updateTransaction(ledger.getTransaction(id)!!.copy(amount = 1)) is LedgerResult.Rejected)
  }

  @Test fun dealFieldsRoundTripThroughBackupAndOldFilesGetDefaults() = runBlocking {
    val settings = testSettingsRepository()
    val a = ledger.addAccount(bank(balance = 100_000))
    ledger.addTransaction(tx(40_000, a, "회식").copy(dealKind = DealKind.DUTCH, splitPeople = "지수, 민준", owner = MoneyOwner.PERSONAL))
    val trashed = ledger.addTransaction(tx(1_000, a, "커피"))
    ledger.deleteTransaction(ledger.getTransaction(trashed)!!)
    val repo = BackupRepository(db, settings, clock)
    val pw = "pw".toCharArray()
    val content = repo.readBackup(repo.createBackup(pw, "3.4.0"), pw)
    assertEquals(1, content.summary.transactionCount)
    val dutch = content.transactions.first { it.memo == "회식" }
    assertEquals(DealKind.DUTCH, dutch.dealKind)
    assertEquals(MoneyOwner.PERSONAL, dutch.owner)
    assertEquals(listOf("지수", "민준"), dutch.splitPeopleList)
    assertNotNull(content.transactions.first { it.memo == "커피" }.deletedAt)

    val target = inMemoryDb()
    try {
      BackupRepository(target, settings, clock).restore(content)
      assertEquals(1, target.transactionDao().observeDeleted().first().size)
      assertEquals(60_000, target.accountDao().getById(a)!!.balance)
    } finally { target.close() }
  }

  @Test fun familyCopyLeavesOutPersonalAndTrashedRecords() = runBlocking {
    val other = inMemoryDb()
    val mine = inMemoryDb()
    try {
      val theirSettings = testSettingsRepository()
      val mySettings = testSettingsRepository()
      val sp = LedgerRepository(other, clock)
      val b = sp.addAccount(bank("배우자 통장"))
      sp.addTransaction(tx(70_000, b, "장보기"))
      sp.addTransaction(tx(20_000, b, "내 옷").copy(owner = MoneyOwner.PERSONAL))
      val del = sp.addTransaction(tx(5_000, b, "지운 것"))
      sp.deleteTransaction(sp.getTransaction(del)!!)
      val pw = "family1".toCharArray()
      val file = BackupRepository(other, theirSettings, clock).createBackup(pw, "3.4.0")
      val family = FamilyRepository(mine, BackupRepository(mine, mySettings, clock), mySettings, clock)
      val r = family.import(file, pw, "배우자")
      assertEquals(1, r.transactionCount)
    } finally { other.close(); mine.close() }
  }

  @Test fun dutchNeedsEveryPerson() {
    assertNotNull(dutchError(DealKind.DUTCH, 3, listOf("지수")))
    assertNull(dutchError(DealKind.DUTCH, 2, listOf("지수", "민준")))
    assertNull(dutchError(DealKind.EVENT, 3, emptyList()))
  }

  @Test fun recentSplitPeopleAreDistinctNewestFirst() = runBlocking {
    val a = ledger.addAccount(bank(balance = 100_000))
    ledger.addTransaction(tx(10_000, a).copy(dealKind = DealKind.DUTCH, splitPeople = "지수, 민준"))
    clock.advanceMillis(1_000)
    ledger.addTransaction(tx(10_000, a).copy(dealKind = DealKind.DUTCH, splitPeople = "서연, 지수"))
    assertEquals(listOf("서연", "지수", "민준"), ledger.recentSplitPeople())
  }
}
