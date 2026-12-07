package com.moneyflow.domain

import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.ui.analytics.headline
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthlyRecapTest {
  private val zone = ZoneId.of("Asia/Seoul")
  private fun tx(date: String, amount: Long, cat: String, type: TransactionType = TransactionType.EXPENSE, memo: String = "") = TransactionEntity(
    type = type, amount = amount, category = cat, accountId = 1,
    timestamp = LocalDate.parse(date).atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), memo = memo
  )

  @Test fun homeCardOnlyOnDays1To3AndUntilClosed() {
    assertEquals(YearMonth.of(2026, 11), MonthlyRecap.homeCardMonth(LocalDate.of(2026, 12, 1), true, null))
    assertEquals(YearMonth.of(2026, 11), MonthlyRecap.homeCardMonth(LocalDate.of(2026, 12, 3), true, "2026-10"))
    assertNull(MonthlyRecap.homeCardMonth(LocalDate.of(2026, 12, 4), true, null))
    assertNull(MonthlyRecap.homeCardMonth(LocalDate.of(2026, 12, 2), false, null))
    assertNull(MonthlyRecap.homeCardMonth(LocalDate.of(2026, 12, 2), true, "2026-11"))
  }

  @Test fun recapTotalsCategoriesAndChanges() {
    val all = listOf(
      tx("2026-10-05", 100_000, "식비"),
      tx("2026-11-03", 150_000, "식비", memo = "장보기"),
      tx("2026-11-10", 50_000, "교통"),
      tx("2026-11-25", 3_000_000, "급여", TransactionType.INCOME)
    )
    val r = MonthlyRecap.compute(YearMonth.of(2026, 11), LocalDate.of(2026, 12, 2), all, emptyList(), 300_000, emptySet(), zone)
    assertEquals(200_000, r.spent)
    assertEquals(100_000, r.leftover)
    assertTrue(r.underBudget)
    assertEquals(100_000L, r.spentChangeVsPrev)
    assertEquals("식비", r.categories.first().category)
    assertEquals(50_000L, r.categories.first().changeVsPrev)
    assertEquals(50_000L, r.categories[1].changeVsPrev) // 교통: none in October
    assertEquals(150_000L, r.biggestExpense?.amount)
    assertEquals(28, r.noSpendDays)
    assertEquals(3_000_000, r.income)
    assertEquals("11월 예산을 지켰어요. 10만원 남았어요", headline(r, "11월"))
  }

  @Test fun overBudgetAndNoBudgetHeadlines() {
    val all = listOf(tx("2026-11-03", 250_000, "식비"))
    val over = MonthlyRecap.compute(YearMonth.of(2026, 11), LocalDate.of(2026, 12, 2), all, emptyList(), 200_000, emptySet(), zone)
    assertEquals("11월 예산을 5만원 넘었어요", headline(over, "11월"))
    val none = MonthlyRecap.compute(YearMonth.of(2026, 11), LocalDate.of(2026, 12, 2), all, emptyList(), 0, emptySet(), zone)
    assertEquals("11월에 25만원 썼어요", headline(none, "11월"))
    assertNull(none.spentChangeVsPrev)
  }
}
