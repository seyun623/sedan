package com.moneyflow.domain

import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.BudgetEntity
import com.moneyflow.data.model.FinanceCategories
import com.moneyflow.data.model.RecurringTransactionEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.HouseholdMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class TitlesTest {
  private val zone = ZoneId.of("Asia/Seoul")
  private val today = LocalDate.of(2026, 11, 20)
  private val nov = YearMonth.of(2026, 11)
  private var nextId = 1L

  private fun at(d: LocalDate) = d.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
  private fun tx(
    d: LocalDate, amount: Long = 10_000, type: TransactionType = TransactionType.EXPENSE, category: String = "식비",
    source: TransactionSource = TransactionSource.MANUAL, to: Long? = null
  ) = TransactionEntity(id = nextId++, type = type, amount = amount, category = category, accountId = 1, timestamp = at(d), memo = "가게", source = source, toAccountId = to)

  private fun rec(id: Long, active: Boolean = true) = RecurringTransactionEntity(
    id = id, title = "구독$id", type = TransactionType.EXPENSE, amount = 10_000, category = "구독", dayOfMonth = 5, accountId = 1, accountName = "통장", isActive = active
  )

  private val accounts = listOf(
    AccountEntity(id = 1, name = "통장", bankName = "", accountType = AccountType.BANK, balance = 3_000_000),
    AccountEntity(id = 2, name = "적금", bankName = "", accountType = AccountType.SAVINGS, balance = 0)
  )

  private fun eval(
    txs: List<TransactionEntity> = emptyList(),
    budgets: List<BudgetEntity> = emptyList(),
    recurring: List<RecurringTransactionEntity> = emptyList(),
    emergency: Set<Long> = emptySet(),
    mode: HouseholdMode = HouseholdMode.SOLO,
    members: Int = 0,
    familyMonths: Map<Long, Set<YearMonth>> = emptyMap(),
    saved: Map<Int, LocalDate> = emptyMap()
  ) = Titles.evaluate(TitleInput(today, zone, txs, accounts, budgets, recurring, emergency, mode, members, familyMonths), saved)
    .associateBy { it.def.id }

  private fun budget(month: YearMonth, total: Long) = BudgetEntity(id = nextId++, monthKey = month.toString(), totalBudget = total)

  @Test fun eighteenTitlesWithFamilyOnlyFlags() {
    assertEquals(18, Titles.all.size)
    assertEquals(setOf(6, 18), Titles.all.filter { it.familyOnly }.map { it.id }.toSet())
    assertEquals(18, Titles.all.map { it.id }.toSet().size)
  }

  @Test fun firstPage() {
    assertFalse(eval()[1]!!.met)
    assertTrue(eval(txs = listOf(tx(today)))[1]!!.met)
  }

  @Test fun firstBudget() {
    assertFalse(eval()[2]!!.met)
    assertTrue(eval(budgets = listOf(budget(nov, 2_000_000)))[2]!!.met)
  }

  @Test fun threeRecurringItems() {
    assertFalse(eval(recurring = listOf(rec(1), rec(2)))[3]!!.met)
    assertTrue(eval(recurring = listOf(rec(1), rec(2), rec(3)))[3]!!.met)
  }

  @Test fun restDayCountsAnyDayWithoutSpending() {
    // Spending every day from the 18th to today: no rest day yet.
    val busy = (18..20).map { tx(nov.atDay(it)) }
    assertFalse(eval(txs = busy)[4]!!.met)
    // A gap on the 19th is a rest day (not a streak).
    assertTrue(eval(txs = listOf(tx(nov.atDay(18)), tx(nov.atDay(20))))[4]!!.met)
  }

  @Test fun cleanLedgerNeedsFiveAndNoOthers() {
    val five = (1..5).map { tx(nov.atDay(it)) }
    assertTrue(eval(txs = five)[5]!!.met)
    assertFalse(eval(txs = five + tx(nov.atDay(6), category = FinanceCategories.OTHER_EXPENSE))[5]!!.met)
    assertFalse(eval(txs = five.take(4))[5]!!.met)
  }

  @Test fun familyHomeNeedsModeAndMember() {
    assertFalse(eval(mode = HouseholdMode.SOLO, members = 1)[6]!!.met)
    assertFalse(eval(mode = HouseholdMode.FAMILY, members = 0)[6]!!.met)
    assertTrue(eval(mode = HouseholdMode.COUPLE, members = 1)[6]!!.met)
  }

  @Test fun fifteenRecordDaysInOneMonth() {
    assertFalse(eval(txs = (1..14).map { tx(nov.atDay(it)) })[7]!!.met)
    assertTrue(eval(txs = (1..15).map { tx(nov.atDay(it)) })[7]!!.met)
  }

  @Test fun budgetKeeperCountsFinishedMonthsOnly() {
    val oct = nov.minusMonths(1)
    val b = listOf(budget(oct, 100_000))
    assertTrue(eval(txs = listOf(tx(oct.atDay(3), 90_000)), budgets = b)[8]!!.met)
    assertFalse(eval(txs = listOf(tx(oct.atDay(3), 120_000)), budgets = b)[8]!!.met)
    // The running month does not count yet.
    assertFalse(eval(txs = listOf(tx(nov.atDay(3), 10_000)), budgets = listOf(budget(nov, 100_000)))[8]!!.met)
  }

  @Test fun savingSproutCountsMonthsNotStreak() {
    fun save(m: YearMonth) = tx(m.atDay(10), 100_000, TransactionType.TRANSFER, FinanceCategories.SAVING_TRANSFER, to = 2)
    val two = listOf(save(nov), save(nov.minusMonths(3)))
    assertFalse(eval(txs = two)[9]!!.met)
    assertTrue(eval(txs = two + save(nov.minusMonths(5)))[9]!!.met)
  }

  @Test fun pausedSubscription() {
    assertFalse(eval(recurring = listOf(rec(1)))[10]!!.met)
    assertTrue(eval(recurring = listOf(rec(1), rec(2, active = false)))[10]!!.met)
  }

  @Test fun emergencyTitlesNeedPickedAccounts() {
    val spend = listOf(tx(nov.atDay(5), 1_000_000))
    // Not picked: neither title, and the progress text asks to pick.
    assertFalse(eval(txs = spend)[11]!!.met)
    assertEquals("비상금 통장을 고르면 계산해요", eval(txs = spend)[11]!!.progressText)
    // 3,000,000 / 1,000,000 = 3 months.
    assertTrue(eval(txs = spend, emergency = setOf(1))[11]!!.met)
    assertTrue(eval(txs = spend, emergency = setOf(1))[16]!!.met)
    val more = listOf(tx(nov.atDay(5), 2_000_000))
    assertTrue(eval(txs = more, emergency = setOf(1))[11]!!.met)
    assertFalse(eval(txs = more, emergency = setOf(1))[16]!!.met)
  }

  @Test fun comebackAfterOverBudgetMonth() {
    val sep = nov.minusMonths(2); val oct = nov.minusMonths(1)
    val b = listOf(budget(sep, 100_000))
    val over = tx(sep.atDay(5), 150_000)
    assertTrue(eval(txs = listOf(over, tx(oct.atDay(5), 50_000)), budgets = b)[12]!!.met)
    assertFalse(eval(txs = listOf(over, tx(oct.atDay(5), 150_000)), budgets = b)[12]!!.met)
    // Under then under: no comeback.
    assertFalse(eval(txs = listOf(tx(sep.atDay(5), 50_000), tx(oct.atDay(5), 50_000)), budgets = b)[12]!!.met)
  }

  @Test fun memoTitleCountsManualRecords() {
    val auto = (1..30).map { tx(nov.atDay(1 + it % 19), source = TransactionSource.NOTIFICATION) }
    assertFalse(eval(txs = auto)[13]!!.met)
    assertTrue(eval(txs = (1..30).map { tx(nov.atDay(1 + it % 19)) })[13]!!.met)
  }

  @Test fun steadyKeeperNeedsThreeUnderBudgetMonthsNotInARow() {
    val months = listOf(nov.minusMonths(1), nov.minusMonths(3), nov.minusMonths(5))
    val b = listOf(budget(nov.minusMonths(6), 100_000))
    val under = months.map { tx(it.atDay(5), 50_000) }
    assertTrue(eval(txs = under + tx(nov.minusMonths(2).atDay(5), 200_000), budgets = b)[14]!!.met)
    assertFalse(eval(txs = under.take(2), budgets = b)[14]!!.met)
  }

  @Test fun twentyPercentClub() {
    val oct = nov.minusMonths(1)
    fun month(saved: Long) = listOf(
      tx(oct.atDay(1), 3_000_000, TransactionType.INCOME, "급여"),
      tx(oct.atDay(5), saved, TransactionType.TRANSFER, FinanceCategories.SAVING_TRANSFER, to = 2)
    )
    assertTrue(eval(txs = month(600_000))[15]!!.met)
    assertFalse(eval(txs = month(300_000))[15]!!.met)
  }

  @Test fun yearOfRecordsCountsMonthsWithGaps() {
    val eleven = (0L..20L step 2).map { tx(nov.minusMonths(it).atDay(3)) }
    assertEquals(11, eleven.size)
    assertFalse(eval(txs = eleven)[17]!!.met)
    assertTrue(eval(txs = eleven + tx(nov.minusMonths(1).atDay(3)))[17]!!.met)
  }

  @Test fun everyonesLedgerNeedsThreeMembersInOneMonth() {
    val mine = listOf(tx(nov.atDay(3)))
    val two = mapOf(1L to setOf(nov), 2L to setOf(nov.minusMonths(1)))
    assertFalse(eval(txs = mine, mode = HouseholdMode.FAMILY, members = 2, familyMonths = two)[18]!!.met)
    val three = mapOf(1L to setOf(nov), 2L to setOf(nov))
    assertTrue(eval(txs = mine, mode = HouseholdMode.FAMILY, members = 2, familyMonths = three)[18]!!.met)
    assertFalse(eval(txs = mine, mode = HouseholdMode.SOLO, members = 2, familyMonths = three)[18]!!.met)
  }

  @Test fun savedTitlesAreNeverRevoked() {
    val saved = mapOf(8 to LocalDate.of(2026, 10, 1), 1 to LocalDate.of(2026, 9, 1))
    val st = eval(saved = saved)
    assertFalse(st[8]!!.met)
    assertTrue(st[8]!!.unlocked)
    assertEquals(LocalDate.of(2026, 10, 1), st[8]!!.unlockedOn)
    assertTrue(st[1]!!.unlocked)
    // Already saved ones are not "new".
    val again = Titles.evaluate(TitleInput(today, zone, listOf(tx(today)), accounts, emptyList(), emptyList(), emptySet(), HouseholdMode.SOLO, 0, emptyMap()), saved)
    assertTrue(Titles.newlyMet(again, saved).isEmpty())
    assertEquals(listOf(1), Titles.newlyMet(again, emptyMap()))
  }

  @Test fun encodeDecodeRoundTrip() {
    val m = mapOf(3 to LocalDate.of(2026, 11, 2), 17 to LocalDate.of(2026, 12, 1))
    assertEquals(m, Titles.decode(Titles.encode(m)))
    assertTrue(Titles.decode(setOf("x@y", "4@not-a-date")).isEmpty())
  }

  @Test fun collectionExcludesFamilyOnlyAndRewardsFollowUnlocks() {
    val st = Titles.evaluate(
      TitleInput(today, zone, listOf(tx(today)), accounts, listOf(budget(nov, 1_000_000)), emptyList(), emptySet(), HouseholdMode.SOLO, 0, emptyMap()),
      mapOf(6 to today) // family-only title saved earlier
    )
    // 1 and 2 are met; family-only 6 is unlocked but not counted: 2 of 16 = 13%.
    assertEquals(13, Titles.collectionPercent(st))
    assertEquals(listOf(GaugeStyle.HALF, GaugeStyle.RING), Titles.availableGauges(st))
    assertEquals(listOf(ScoreAccent.BLUE, ScoreAccent.MINT), Titles.availableAccents(st))
    assertEquals(listOf(CardFrame.NONE), Titles.availableFrames(st))
  }
}
