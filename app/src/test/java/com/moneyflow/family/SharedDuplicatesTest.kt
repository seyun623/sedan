package com.moneyflow.family

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.FamilyMemberEntity
import com.moneyflow.data.model.FamilyTransactionEntity
import com.moneyflow.data.model.MoneyOwner
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.BackupRepository
import com.moneyflow.data.repository.FamilyRepository
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.domain.CoupleHome
import com.moneyflow.domain.family.SharedDuplicates
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

/** A2: the same shared expense recorded by both partners is counted once in the combined view. */
@RunWith(RobolectricTestRunner::class)
class SharedDuplicatesTest {
  private val zone = ZoneId.of("Asia/Seoul")
  private val clock = FakeClock(LocalDateTime.of(2026, 11, 24, 12, 0))
  private val month = YearMonth.of(2026, 11)
  private lateinit var mine: AppDatabase
  private lateinit var spouse: AppDatabase
  private val mySettings = testSettingsRepository()
  private val spouseSettings = testSettingsRepository()
  private lateinit var family: FamilyRepository
  private lateinit var myLedger: LedgerRepository
  private lateinit var spLedger: LedgerRepository
  private val pw = "family1".toCharArray()
  private var myAcc = 0L
  private var spAcc = 0L
  private val hour = 3_600_000L

  @Before fun setUp() = runBlocking {
    mine = inMemoryDb()
    spouse = inMemoryDb()
    family = FamilyRepository(mine, BackupRepository(mine, mySettings, clock), mySettings, clock)
    myLedger = LedgerRepository(mine, clock)
    spLedger = LedgerRepository(spouse, clock)
    myAcc = myLedger.addAccount(bank())
    spAcc = spLedger.addAccount(bank("배우자 통장"))
  }

  @After fun tearDown() { mine.close(); spouse.close() }

  private suspend fun my(amount: Long, memo: String, at: Long = clock.nowMillis()) =
    myLedger.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = amount, category = "식비", accountId = myAcc, timestamp = at, memo = memo))
  private suspend fun theirs(amount: Long, memo: String, at: Long = clock.nowMillis()) =
    spLedger.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = amount, category = "식비", accountId = spAcc, timestamp = at, memo = memo))
  private suspend fun sync() = family.import(BackupRepository(spouse, spouseSettings, clock).createBackup(pw, "t"), pw, "지수")
  private suspend fun combined() = family.month(month).first()

  @Test fun sameExpenseByBoth_countedOnce_ownLedgersKeepIt() = runBlocking {
    my(54_000, "이마트 성수점")
    theirs(54_000, "이마트성수점 #장보기", clock.nowMillis() + 2 * hour)
    my(10_000, "점심")
    sync()
    val m = combined()
    assertEquals(64_000, m.totalExpense)
    assertEquals(1, m.merged.size)
    assertEquals("나", m.merged.single().kept.person)
    assertEquals("지수", m.merged.single().dropped.person)
    // Nobody's own ledger loses a record.
    assertEquals(2, mine.transactionDao().observeAll().first().size)
    assertEquals(1, mine.familyDao().observeAll().first().size)
  }

  @Test fun unmerge_persistsAcrossResync() = runBlocking {
    my(54_000, "이마트")
    theirs(54_000, "이마트")
    sync()
    val pair = combined().merged.single().pairKey
    mySettings.setFamilyPairUnmerged(pair, true)
    assertEquals(108_000, combined().totalExpense)
    // The next sync clears and reloads the family copy: the key (their record's id) stays the same.
    sync()
    assertEquals(108_000, combined().totalExpense)
    assertTrue(combined().merged.isEmpty())
  }

  @Test fun noFalseMerge() = runBlocking {
    my(54_000, "이마트")
    theirs(54_000, "이마트24") // different shop
    my(30_000, "스타벅스")
    theirs(31_000, "스타벅스") // different amount
    my(20_000, "다이소", clock.nowMillis() - 2 * 24 * hour)
    theirs(20_000, "다이소") // two days apart
    my(7_000, "")
    theirs(7_000, "") // no shop name: never merged
    sync()
    val m = combined()
    assertTrue(m.merged.toString(), m.merged.isEmpty())
    assertEquals(54_000 * 2 + 30_000 + 31_000 + 20_000 * 2 + 7_000 * 2L, m.totalExpense)
  }

  @Test fun samePersonTwice_isNotMerged() {
    val recs = SharedDuplicates.mine(listOf(tx(1, 5_000, "김밥천국"), tx(2, 5_000, "김밥천국")))
    assertTrue(SharedDuplicates.find(recs, emptySet(), zone).isEmpty())
  }

  @Test fun oneToOne_twoOfMineAgainstOneOfTheirs() {
    val member = FamilyMemberEntity(id = 3, name = "지수", deviceId = "dev", backupCreatedAt = 1, importedAt = 1)
    val recs = SharedDuplicates.mine(listOf(tx(1, 5_000, "김밥천국", 0), tx(2, 5_000, "김밥천국", 5 * hour))) +
      SharedDuplicates.family(listOf(ftx(9, 5_000, "김밥천국", 4 * hour)), listOf(member))
    val found = SharedDuplicates.find(recs, emptySet(), zone).single()
    assertEquals("me:2", found.kept.key) // the closest in time
    assertEquals("dev:9", found.dropped.key)
  }

  @Test fun importSetsSourceId_oldCopiesFallBackToContent() = runBlocking {
    val theirId = theirs(9_000, "빵집")
    sync()
    val member = mine.familyDao().observeMembers().first().single()
    val copy = mine.familyDao().observeAll().first().single { it.memberId == member.id }
    assertEquals(theirId, copy.sourceId)
    assertEquals("${member.deviceId}:$theirId", SharedDuplicates.familyKey(member.deviceId, copy))
    // A copy loaded by an older version (no sourceId) still matches, by its content.
    val old = copy.copy(sourceId = null)
    val recs = SharedDuplicates.mine(listOf(tx(1, 9_000, "빵집", clock.nowMillis()))) + SharedDuplicates.family(listOf(old), listOf(member))
    assertEquals(1, SharedDuplicates.find(recs, emptySet(), zone).size)
  }

  @Test fun coupleHomeCard_countsOnceUntilUnmerged() {
    val wife = FamilyMemberEntity(id = 7, name = "지수", deviceId = "d", backupCreatedAt = 1, importedAt = 2)
    val mineList = listOf(tx(1, 40_000, "코스트코", 0))
    val theirList = listOf(ftx(5, 40_000, "코스트코", hour, memberId = 7))
    val s = CoupleHome.summarize(mineList, theirList, listOf(wife), 1_000_000, 0, zone = zone)!!
    assertEquals(40_000L, s.expense)
    val key = SharedDuplicates.pairKey("me:1", "d:5")
    val u = CoupleHome.summarize(mineList, theirList, listOf(wife), 1_000_000, 0, unmerged = setOf(key), zone = zone)!!
    assertEquals(80_000L, u.expense)
  }

  private fun tx(id: Long, amount: Long, memo: String, at: Long = 0) =
    TransactionEntity(id = id, type = TransactionType.EXPENSE, amount = amount, category = "식비", accountId = 1, timestamp = at, memo = memo, owner = MoneyOwner.SHARED)
  private fun ftx(sourceId: Long, amount: Long, memo: String, at: Long = 0, memberId: Long = 3) =
    FamilyTransactionEntity(memberId = memberId, type = TransactionType.EXPENSE, amount = amount, category = "식비", timestamp = at, memo = memo, sourceId = sourceId)
}
