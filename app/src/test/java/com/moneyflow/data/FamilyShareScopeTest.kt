package com.moneyflow.data

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.DealKind
import com.moneyflow.data.model.MoneyOwner
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.BackupRepository
import com.moneyflow.data.repository.FamilyShareScope
import com.moneyflow.data.repository.FamilySyncRepository
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.SettingsRepository
import com.moneyflow.data.repository.familyShareTransactions
import com.moneyflow.domain.backup.WrongPasswordException
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 3.5 가족 공유: 올리는 쪽에서 범위 거르기, 가족 비밀번호 바꾸기. */
@RunWith(RobolectricTestRunner::class)
class FamilyShareScopeTest {
  private val clock = FakeClock()
  private lateinit var source: AppDatabase
  private lateinit var target: AppDatabase
  private lateinit var settings: SettingsRepository

  @Before fun setUp() { source = inMemoryDb(); target = inMemoryDb(); settings = testSettingsRepository() }
  @After fun tearDown() { source.close(); target.close() }

  private fun tx(id: Long, owner: MoneyOwner = MoneyOwner.SHARED, deal: DealKind = DealKind.NORMAL, people: String? = null, deleted: Long? = null) =
    TransactionEntity(
      id = id, type = TransactionType.EXPENSE, amount = 10_000, category = "식비", accountId = 1, accountName = "통장",
      memo = "", timestamp = 1_000L * id, owner = owner, dealKind = deal, splitPeople = people, deletedAt = deleted
    )

  @Test fun sharedOnlyDropsPersonalTrashAndNames() {
    val all = listOf(
      tx(1),
      tx(2, owner = MoneyOwner.PERSONAL),
      tx(3, deal = DealKind.DUTCH, people = "지수,민준"),
      tx(4, deleted = 5L)
    )
    val shared = familyShareTransactions(all, FamilyShareScope.SHARED_ONLY)
    assertEquals(listOf(1L, 3L), shared.map { it.id })
    assertNull(shared.first { it.id == 3L }.splitPeople)
    assertEquals(DealKind.DUTCH, shared.first { it.id == 3L }.dealKind)

    val everything = familyShareTransactions(all, FamilyShareScope.ALL)
    assertEquals(listOf(1L, 2L, 3L), everything.map { it.id })
    assertEquals("지수,민준", everything.first { it.id == 3L }.splitPeople)
  }

  @Test fun familyFileCarriesOnlyTheChosenScope() = runBlocking {
    val ledger = LedgerRepository(source, clock)
    val acc = ledger.addAccount(bank("통장", 1_000_000))
    source.transactionDao().insert(tx(10).copy(accountId = acc))
    source.transactionDao().insert(tx(11, owner = MoneyOwner.PERSONAL).copy(accountId = acc))
    val pw = "가족비밀1234".toCharArray()
    val repo = BackupRepository(source, settings, clock)

    val sharedFile = repo.createBackup(pw, "3.5.0", recordAsBackup = false, familyScope = FamilyShareScope.SHARED_ONLY)
    val shared = BackupRepository(target, settings, clock).readBackup(sharedFile, pw)
    assertEquals(FamilyShareScope.SHARED_ONLY, shared.familyScope)
    assertEquals(1, shared.summary.transactionCount)

    val allFile = repo.createBackup(pw, "3.5.0", recordAsBackup = false, familyScope = FamilyShareScope.ALL)
    assertEquals(2, BackupRepository(target, settings, clock).readBackup(allFile, pw).summary.transactionCount)

    // An ordinary backup is still complete and not marked as a family copy.
    val full = BackupRepository(target, settings, clock).readBackup(repo.createBackup(pw, "3.5.0"), pw)
    assertNull(full.familyScope)
    assertEquals(2, full.summary.transactionCount)
  }

  @Test fun rotatedPasswordOpensNewFileAndOldPasswordCannot() = runBlocking {
    LedgerRepository(source, clock).addAccount(bank("통장", 1))
    val old = "옛가족비밀번호12".toCharArray()
    val fresh = FamilySyncRepository.generatePassword()
    assertTrue(fresh.length >= FamilySyncRepository.MIN_PASSWORD)
    assertTrue(fresh.none { it in "0O1lI" })
    val repo = BackupRepository(source, settings, clock)
    val file = repo.createBackup(fresh.toCharArray(), "3.5.0", recordAsBackup = false, familyScope = FamilyShareScope.SHARED_ONLY)
    // Round trip with the new password works …
    assertEquals(1, BackupRepository(target, settings, clock).readBackup(file, fresh.toCharArray()).summary.accountCount)
    // … and a removed member who only knows the old password can't open it.
    assertTrue(runCatching { BackupRepository(target, settings, clock).readBackup(file, old) }.exceptionOrNull() is WrongPasswordException)
  }

  @Test fun scopeSettingDefaultsToSharedOnlyAndMarksDataChanged() = runBlocking {
    assertEquals(FamilyShareScope.SHARED_ONLY, settings.current().familyShareScope)
    val before = settings.familySyncGenerations().first
    settings.setFamilyShareScope(FamilyShareScope.ALL)
    assertEquals(FamilyShareScope.ALL, settings.current().familyShareScope)
    assertTrue(settings.familySyncGenerations().first > before)
    settings.excludeFamilyFile("moneyflow-family-민준.mfbackup")
    assertTrue("moneyflow-family-민준.mfbackup" in settings.current().familySyncExcluded)
  }
}
