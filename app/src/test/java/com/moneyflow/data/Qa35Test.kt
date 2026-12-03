package com.moneyflow.data

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.DealKind
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.BackupRepository
import com.moneyflow.data.repository.FamilyShareScope
import com.moneyflow.data.repository.FamilySyncRepository
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.LedgerResult
import com.moneyflow.data.repository.SettingsRepository
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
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

/** QA 3.5: regressions for bugs found in the 3.4–3.5 review. */
@RunWith(RobolectricTestRunner::class)
class Qa35Test {
  private val clock = FakeClock()
  private lateinit var source: AppDatabase
  private lateinit var target: AppDatabase
  private lateinit var settings: SettingsRepository

  @Before fun setUp() { source = inMemoryDb(); target = inMemoryDb(); settings = testSettingsRepository() }
  @After fun tearDown() { source.close(); target.close() }

  /** '생활비만' 가족 파일은 받았어요 표시를 담지 않는다 → 가족 화면은 "모름"(null)이지 "아무것도 안 받음"이 아니다. */
  @Test fun sharedOnlyFamilyFileLeavesReceivedMarksUnknown() = runBlocking {
    val acc = LedgerRepository(source, clock).addAccount(bank("통장", 1_000_000))
    source.transactionDao().insert(
      TransactionEntity(type = TransactionType.EXPENSE, amount = 30_000, category = "식비", accountId = acc, accountName = "통장",
        memo = "", timestamp = 1_000L, dealKind = DealKind.RECEIVABLE, splitPeople = "지수")
    )
    settings.setDebtReceived("1000:30000:지수", true)
    val pw = "가족비밀1234".toCharArray()
    val repo = BackupRepository(source, settings, clock)

    val shared = BackupRepository(target, settings, clock)
      .readBackup(repo.createBackup(pw, "3.5.0", recordAsBackup = false, familyScope = FamilyShareScope.SHARED_ONLY), pw)
    assertNull(shared.receivedDebtsInFile)

    val all = BackupRepository(target, settings, clock)
      .readBackup(repo.createBackup(pw, "3.5.0", recordAsBackup = false, familyScope = FamilyShareScope.ALL), pw)
    assertEquals(setOf("1000:30000:지수"), all.receivedDebtsInFile)
  }

  /** 내보낸 가족의 파일은 드라이브가 붙인 " (1)" 꼬리가 있어도 다시 불러오지 않는다. */
  @Test fun excludedFamilyFileMatchesDriveDuplicateNames() {
    val excluded = setOf(FamilySyncRepository.fileNameFor("민준"))
    assertTrue(FamilySyncRepository.isExcluded("moneyflow-family-민준.mfbackup", excluded))
    assertTrue(FamilySyncRepository.isExcluded("moneyflow-family-민준 (1).mfbackup", excluded))
    assertFalse(FamilySyncRepository.isExcluded("moneyflow-family-지수.mfbackup", excluded))
  }

  /** 휴지통에만 기록이 남은 계좌는 "거래 0건"이라며 막히지 않고 지워진다. */
  @Test fun accountWithOnlyTrashedRecordsCanBeDeleted() = runBlocking {
    val ledger = LedgerRepository(source, clock)
    val a = ledger.addAccount(bank(balance = 100_000))
    val id = ledger.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = 10_000, category = "식비", accountId = a, timestamp = clock.nowMillis(), memo = ""))
    ledger.deleteTransaction(ledger.getTransaction(id)!!)
    assertEquals(0, ledger.accountUsage(a).transactionCount)
    assertEquals(LedgerResult.Ok, ledger.deleteAccount(a, deleteRelated = false))
    assertNull(source.accountDao().getById(a))
    assertNull(ledger.getTransaction(id))
  }
}
