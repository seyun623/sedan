package com.moneyflow.domain

import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.FinanceCategories
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class HouseholdScoreTest {
  private val zone = ZoneId.of("Asia/Seoul")
  private val month = YearMonth.of(2026, 11)
  private var nextId = 1L

  private fun at(day: Int, m: YearMonth = month) = m.atDay(day).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
  private fun tx(type: TransactionType, amount: Long, day: Int, m: YearMonth = month, category: String = "식비", recurring: Boolean = false, to: Long? = null) =
    TransactionEntity(id = nextId++, type = type, amount = amount, category = category, accountId = 1, timestamp = at(day, m), memo = "", recurringId = if (recurring) 7L else null, toAccountId = to)

  private val accounts = listOf(
    AccountEntity(id = 1, name = "생활비 통장", bankName = "", accountType = AccountType.BANK, balance = 3_580_000),
    AccountEntity(id = 2, name = "적금", bankName = "", accountType = AccountType.SAVINGS, balance = 0)
  )

  /** The doc's example month (30-day month, day 20 of 30 — November has 30 days). */
  private fun exampleTxs(): List<TransactionEntity> {
    val list = mutableListOf<TransactionEntity>()
    list += tx(TransactionType.INCOME, 3_450_000, 10, category = "급여")
    list += tx(TransactionType.EXPENSE, 513_000, 1, recurring = true, category = "주거/통신")
    // 16 recorded days in the last 28 (Oct 24 .. Nov 20), spending adds up to 1,284,300 with the fixed costs.
    val days = listOf(2, 3, 5, 6, 7, 8, 9, 12, 13, 14, 16, 17, 18, 19, 20)
    val each = (1_284_300L - 513_000L) / days.size
    days.forEachIndexed { i, d -> list += tx(TransactionType.EXPENSE, if (i == 0) 1_284_300L - 513_000L - each * (days.size - 1) else each, d) }
    list += tx(TransactionType.TRANSFER, 500_000, 10, category = FinanceCategories.SAVING_TRANSFER, to = 2)
    // Spending months for the 비상금 average: make the average 1,884,000 (3,580,000 / 1.9).
    list += tx(TransactionType.EXPENSE, 2_483_700, 15, m = month.minusMonths(1))
    return list
  }

  @Test fun exampleMonthIs89() {
    val r = HouseholdScore.compute(LocalDate.of(2026, 11, 20), month, exampleTxs(), accounts, 2_000_000, setOf(1L), zone)
    val byId = r.parts.associateBy { it.id }
    assertEquals(35, byId["budget"]!!.score)
    assertEquals(18, byId["saving"]!!.score)
    assertEquals(15, byId["fixed"]!!.score)
    assertEquals(15, byId["record"]!!.score)
    assertEquals(6, byId["emergency"]!!.score)
    assertEquals(89, r.total)
    assertNull(r.basisLabel)
    assertFalse(r.preview)
    assertEquals("안정적이에요", r.phrase)
  }

  @Test fun withoutEmergencyTheRestIsRescaled() {
    val r = HouseholdScore.compute(LocalDate.of(2026, 11, 20), month, exampleTxs(), accounts, 2_000_000, emptySet(), zone)
    assertNull(r.parts.first { it.id == "emergency" }.score)
    assertEquals(92, r.total) // 83 / 90 * 100
    assertEquals("4개 항목 기준", r.basisLabel)
  }

  @Test fun noAppUsagePart() {
    val r = HouseholdScore.compute(LocalDate.of(2026, 11, 20), month, exampleTxs(), accounts, 2_000_000, setOf(1L), zone)
    assertEquals(listOf(35, 25, 15, 15, 10), r.parts.map { it.max })
    assertEquals(100, r.parts.sumOf { it.max })
  }

  @Test fun budgetPaceIsLinearBetween1And13() {
    val m = YearMonth.of(2026, 11)
    val day15 = LocalDate.of(2026, 11, 15) // elapsed 50%
    assertEquals(35, HouseholdScore.budgetPace(day15, m, 500_000, 0, 1_000_000).score) // pace 1.0
    assertEquals(0, HouseholdScore.budgetPace(day15, m, 650_000, 0, 1_000_000).score) // pace 1.3
    assertEquals(18, HouseholdScore.budgetPace(day15, m, 575_000, 0, 1_000_000).score) // pace 1.15
    assertNull(HouseholdScore.budgetPace(day15, m, 1, 0, 0).score)
  }

  @Test fun firstWeekIsPreview() {
    val r = HouseholdScore.compute(LocalDate.of(2026, 11, 3), month, exampleTxs(), accounts, 2_000_000, emptySet(), zone)
    assertTrue(r.preview)
  }

  @Test fun recordHabitNeedsNoStreakAndScalesForNewUsers() {
    val asOf = LocalDate.of(2026, 11, 20)
    val scattered = (0 until 16).map { asOf.minusDays(it * 1L + (it / 4) * 1L) }
    assertEquals(15, HouseholdScore.recordHabit(asOf, scattered).score)
    // Started 7 days ago with 4 recorded days: target is ceil(16 * 7 / 28) = 4 → full.
    val newUser = listOf(asOf.minusDays(6), asOf.minusDays(4), asOf.minusDays(2), asOf)
    assertEquals(15, HouseholdScore.recordHabit(asOf, newUser).score)
  }

  @Test fun noIncomeLeavesSavingAndFixedOut() {
    val r = HouseholdScore.compute(LocalDate.of(2026, 11, 20), month, listOf(tx(TransactionType.EXPENSE, 10_000, 20)), accounts, 0, emptySet(), zone)
    assertEquals(listOf("record"), r.parts.filter { it.included }.map { it.id })
    assertEquals(100, r.total)
  }
}
