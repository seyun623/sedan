package com.moneyflow.qa

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.CardImportRepository
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.domain.cardimport.StatementItem
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.card
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** QA legacy (3.5): 오래된 핵심 기능 회귀 테스트. */
@RunWith(RobolectricTestRunner::class)
class LegacyQaTest {
  private lateinit var db: AppDatabase
  private lateinit var ledger: LedgerRepository
  private lateinit var repo: CardImportRepository
  private val clock = FakeClock(LocalDateTime.of(2026, 11, 23, 12, 0))
  private var cardId = 0L

  @Before fun setUp() = runBlocking {
    db = inMemoryDb()
    ledger = LedgerRepository(db, clock)
    repo = CardImportRepository(db, ledger, testSettingsRepository(), clock)
    ledger.addAccount(bank())
    cardId = ledger.addAccount(card(name = "현대카드 M"))
  }

  @After fun tearDown() = db.close()

  private suspend fun live() = db.transactionDao().observeAll().first()

  /** 같은 명세서(취소 행 포함)를 두 번 가져와도 취소가 두 번 반영되면 안 된다. */
  @Test fun reimportingACancellationDoesNotRefundTwice() = runBlocking {
    ledger.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = 30_000, category = "쇼핑", accountId = cardId,
      timestamp = clock.millis(LocalDateTime.of(2026, 11, 20, 10, 0)), memo = "무신사", source = TransactionSource.SMS))
    val balanceBefore = db.accountDao().getById(cardId)!!.balance
    val cancel = StatementItem(LocalDate.of(2026, 11, 21), LocalTime.of(11, 0), "무신사", 30_000, isCancel = true)
    val card = db.accountDao().getById(cardId)!!
    repo.import(repo.review(listOf(cancel), cardId).map { it.copy() }, card)
    assertEquals(0, live().size)
    val afterFirst = db.accountDao().getById(cardId)!!.balance
    // Second import of the same file.
    val r = repo.import(repo.review(listOf(cancel), cardId), db.accountDao().getById(cardId)!!)
    assertEquals(0, r.cancelled)
    assertEquals("no refund row may be added", 0, live().size)
    assertEquals(afterFirst, db.accountDao().getById(cardId)!!.balance)
    assertEquals("the purchase is undone once", balanceBefore - 30_000, afterFirst)
  }

  /** 결제 알림으로 이미 취소된(휴지통) 결제의 취소 행을 카드사 명세서에서 가져와도 환불이 또 생기면 안 된다. */
  @Test fun cancellationAlreadyAppliedByCaptureIsNotRefundedAgain() = runBlocking {
    val id = ledger.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = 12_000, category = "식비", accountId = cardId,
      timestamp = clock.millis(LocalDateTime.of(2026, 11, 20, 12, 0)), memo = "김밥천국", source = TransactionSource.SMS))
    ledger.deleteWithEffects(db.transactionDao().getById(id)!!) // capture cancellation → trash
    val balance = db.accountDao().getById(cardId)!!.balance
    val cancel = StatementItem(LocalDate.of(2026, 11, 20), LocalTime.of(12, 5), "김밥천국", 12_000, isCancel = true)
    repo.import(repo.review(listOf(cancel), cardId), db.accountDao().getById(cardId)!!)
    assertEquals(0, live().size)
    assertEquals(balance, db.accountDao().getById(cardId)!!.balance)
  }

  /** 할부로 나눠 기록한 카드사 결제의 취소: 나눠진 회차를 모두 지우고 환불은 따로 만들지 않는다. */
  @Test fun cancellingASplitInstallmentRemovesAllParts() = runBlocking {
    val card = db.accountDao().getById(cardId)!!
    val buy = StatementItem(LocalDate.of(2026, 11, 10), LocalTime.of(15, 0), "하이마트", 120_000, installmentMonths = 3)
    repo.import(repo.review(listOf(buy), cardId), card, splitInstallments = true)
    assertEquals(3, live().size)
    val balance = db.accountDao().getById(cardId)!!.balance
    val cancel = StatementItem(LocalDate.of(2026, 11, 12), LocalTime.of(9, 0), "하이마트", 120_000, isCancel = true)
    val r = repo.import(repo.review(listOf(cancel), cardId), db.accountDao().getById(cardId)!!)
    assertEquals(1, r.cancelled)
    assertEquals("all installment parts removed, no refund row", 0, live().size)
    assertEquals(balance - 120_000, db.accountDao().getById(cardId)!!.balance)
  }
}
