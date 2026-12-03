package com.moneyflow.family

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.DealKind
import com.moneyflow.data.model.FamilyMemberEntity
import com.moneyflow.data.model.FamilyTransactionEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.BackupRepository
import com.moneyflow.data.repository.FamilyRepository
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.familyReceivedDebts
import com.moneyflow.domain.DealLedgers
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime
import java.time.ZoneId

/** 3.5 B6: 가족 기록의 무슨 거래·나눈 사람·'받았어요'가 불러오기와 장부에 들어간다. */
@RunWith(RobolectricTestRunner::class)
class FamilyDealLedgersTest {
  private val clock = FakeClock(LocalDateTime.of(2026, 11, 24, 12, 0))
  private lateinit var mine: AppDatabase
  private lateinit var spouse: AppDatabase
  private val mySettings = testSettingsRepository()
  private val spouseSettings = testSettingsRepository()
  private lateinit var family: FamilyRepository
  private val pw = "family1".toCharArray()
  private val zone = ZoneId.of("Asia/Seoul")

  @Before fun setUp() {
    mine = inMemoryDb(); spouse = inMemoryDb()
    family = FamilyRepository(mine, BackupRepository(mine, mySettings, clock), mySettings, clock)
  }

  @After fun tearDown() { mine.close(); spouse.close() }

  @Test fun importKeepsDealFieldsAndReceivedMarks() = runBlocking {
    val sp = LedgerRepository(spouse, clock)
    val a = sp.addAccount(bank("배우자 통장"))
    val dutch = TransactionEntity(type = TransactionType.EXPENSE, amount = 30_000, category = "식비", accountId = a, timestamp = clock.nowMillis(), memo = "한우마을", dealKind = DealKind.DUTCH, splitPeople = "민준, 서연")
    sp.addTransaction(dutch)
    sp.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = 100_000, category = "경조사", accountId = a, timestamp = clock.nowMillis(), memo = "결혼식", dealKind = DealKind.EVENT))
    spouseSettings.setDebtReceived(DealLedgers.key(dutch, "민준"), true)

    family.import(BackupRepository(spouse, spouseSettings, clock).createBackup(pw, "3.5.0"), pw, "지수")

    val members = family.members.first()
    val txs = family.allTransactions.first()
    assertEquals(setOf(DealKind.DUTCH, DealKind.EVENT), txs.map { it.dealKind }.toSet())
    assertEquals("민준, 서연", txs.first { it.dealKind == DealKind.DUTCH }.splitPeople)
    assertEquals(setOf(DealLedgers.key(dutch, "민준")), members.single().receivedDebtSet)

    val books = DealLedgers.familyDebtBooks(members, txs)
    val jisu = books.single()
    assertEquals("지수", jisu.member)
    assertTrue(jisu.marksKnown)
    assertEquals(10_000L, jisu.book.outstanding) // 서연 몫만 남음
    assertEquals(10_000L, jisu.book.receivedTotal) // 민준 몫은 지수가 받았다고 표시

    // 경조사: 나만 보면 비고, 가족 합계에서는 지수 이름으로 보인다.
    val year = 2026
    assertTrue(DealLedgers.eventBook(emptyList(), year, zone, members, txs, withFamily = false).isEmpty)
    val all = DealLedgers.eventBook(emptyList(), year, zone, members, txs, withFamily = true)
    assertEquals(100_000L, all.sentTotal)
    assertEquals("지수", all.items.single().who)
  }

  @Test fun oldFilesHaveNoMarksAndNormalDeals() {
    // 예전 파일: userPrefs 없음 → null로 저장되어 "상대 휴대폰에서 표시"로 보인다.
    assertNull(familyReceivedDebts(null))
    assertEquals("", familyReceivedDebts(emptySet()))
    assertEquals("a\nb", familyReceivedDebts(setOf("b", "a")))
    val old = FamilyMemberEntity(id = 1, name = "지수", deviceId = "d", backupCreatedAt = 0, importedAt = 0)
    assertNull(old.receivedDebtSet)
    val lent = FamilyTransactionEntity(id = 1, memberId = 1, type = TransactionType.EXPENSE, amount = 20_000, category = "식비", timestamp = 0, memo = "택시", dealKind = DealKind.RECEIVABLE, splitPeople = "민준")
    val plain = FamilyTransactionEntity(id = 2, memberId = 1, type = TransactionType.EXPENSE, amount = 9_000, category = "식비", timestamp = 0, memo = "점심")
    assertEquals(DealKind.NORMAL, plain.dealKind)
    val book = DealLedgers.familyDebtBooks(listOf(old), listOf(lent, plain)).single()
    assertFalse(book.marksKnown)
    assertEquals(20_000L, book.book.outstanding)
  }

  @Test fun myBookAndFamilyBooksStaySeparate() {
    val me = TransactionEntity(id = 5, type = TransactionType.EXPENSE, amount = 40_000, category = "식비", accountId = 1, timestamp = 0, memo = "저녁", dealKind = DealKind.DUTCH, splitPeople = "민준")
    val m = FamilyMemberEntity(id = 1, name = "지수", deviceId = "d", backupCreatedAt = 0, importedAt = 0, receivedDebts = "")
    val f = FamilyTransactionEntity(id = 1, memberId = 1, type = TransactionType.EXPENSE, amount = 30_000, category = "식비", timestamp = 0, memo = "점심", dealKind = DealKind.DUTCH, splitPeople = "민준, 서연")
    assertEquals(20_000L, DealLedgers.debtBook(listOf(me), emptySet()).outstanding)
    val fam = DealLedgers.familyDebtBooks(listOf(m), listOf(f)).single()
    assertEquals(20_000L, fam.book.outstanding)
    assertTrue(fam.marksKnown)
    // 다른 가족의 기록은 그 가족 장부에만.
    assertTrue(DealLedgers.familyDebtBooks(listOf(m.copy(id = 2)), listOf(f)).isEmpty())
  }
}
