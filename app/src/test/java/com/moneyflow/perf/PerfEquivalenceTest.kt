package com.moneyflow.perf

import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.BudgetEntity
import com.moneyflow.data.model.FinanceCategories
import com.moneyflow.data.model.RecurringTransactionEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.HouseholdMode
import com.moneyflow.domain.HouseholdScore
import com.moneyflow.domain.TitleInput
import com.moneyflow.domain.Titles
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import kotlin.random.Random

/** Perf rewrites (millis boundaries, dates worked out once) must give exactly the old results. */
class PerfEquivalenceTest {
  private val zone = ZoneId.of("Asia/Seoul")
  private val accounts = listOf(
    AccountEntity(id = 1, name = "통장", bankName = "", accountType = AccountType.BANK, balance = 3_000_000),
    AccountEntity(id = 2, name = "적금", bankName = "", accountType = AccountType.SAVINGS, balance = 1_000_000),
    AccountEntity(id = 3, name = "카드", bankName = "", accountType = AccountType.CREDIT_CARD, balance = 0, isDebt = true)
  )

  /** Random records over ~2 years, many right on day/month edges (00:00:00.000 and 23:59:59.999). */
  private fun records(seed: Int, n: Int): List<TransactionEntity> {
    val r = Random(seed)
    val first = LocalDateTime.of(2024, 12, 1, 0, 0)
    return (1..n).map { i ->
      val day = first.plusDays(r.nextLong(0, 740))
      val at = when (r.nextInt(4)) {
        0 -> day.toLocalDate().atStartOfDay()
        1 -> day.toLocalDate().atTime(23, 59, 59, 999_000_000)
        else -> day.plusMinutes(r.nextLong(0, 1440))
      }
      val type = when (r.nextInt(10)) { 0 -> TransactionType.INCOME; 1 -> TransactionType.TRANSFER; 2 -> TransactionType.REFUND; else -> TransactionType.EXPENSE }
      TransactionEntity(
        id = i.toLong(), type = type, amount = 1_000L + r.nextLong(0, 900_000),
        category = when { type == TransactionType.TRANSFER && r.nextBoolean() -> FinanceCategories.SAVING_TRANSFER; r.nextInt(8) == 0 -> FinanceCategories.OTHER_EXPENSE; else -> "식비" },
        accountId = 1, toAccountId = if (type == TransactionType.TRANSFER) listOf(2L, 3L)[r.nextInt(2)] else null,
        timestamp = at.atZone(zone).toInstant().toEpochMilli(), memo = "",
        isExcludedFromBudget = r.nextInt(12) == 0, recurringId = if (r.nextInt(7) == 0) 1L else null,
        source = if (r.nextBoolean()) TransactionSource.MANUAL else TransactionSource.NOTIFICATION,
        deletedAt = if (r.nextInt(30) == 0) 1L else null
      )
    }
  }

  @Test fun householdScoreMatchesOld() {
    val todays = listOf(LocalDate.of(2026, 11, 21), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 3, 31), LocalDate.of(2025, 1, 1), LocalDate.of(2024, 12, 15))
    repeat(12) { seed ->
      val txs = records(seed, if (seed == 0) 0 else 300 + seed * 40)
      for (today in todays) for (back in 0L..2L) {
        val month = YearMonth.from(today).minusMonths(back)
        for (budget in listOf(0L, 2_000_000L)) for (ids in listOf(emptySet(), setOf(1L, 2L))) {
          val old = LegacyScore.parts(today, month, txs, accounts, budget, ids, zone)
          val new = HouseholdScore.compute(today, month, txs, accounts, budget, ids, zone).parts
          assertEquals("seed=$seed today=$today month=$month budget=$budget ids=$ids", old, new)
        }
      }
    }
  }

  @Test fun titlesMatchOld() {
    val budgets = listOf(BudgetEntity(id = 1, monthKey = "2025-01", totalBudget = 1_500_000), BudgetEntity(id = 2, monthKey = "2026-03", totalBudget = 2_500_000))
    val recurring = listOf(
      RecurringTransactionEntity(id = 1, title = "월세", type = TransactionType.EXPENSE, amount = 500_000, category = "주거", accountId = 1, accountName = "통장", dayOfMonth = 1, isActive = true),
      RecurringTransactionEntity(id = 2, title = "구독", type = TransactionType.EXPENSE, amount = 10_000, category = "구독", accountId = 1, accountName = "통장", dayOfMonth = 15, isActive = false)
    )
    repeat(10) { seed ->
      val txs = records(100 + seed, if (seed == 0) 0 else 200 + seed * 60)
      for (today in listOf(LocalDate.of(2026, 11, 21), LocalDate.of(2026, 1, 1), LocalDate.of(2025, 6, 30))) {
        for (mode in HouseholdMode.entries) {
          val input = TitleInput(
            today, zone, txs, accounts, budgets, recurring, if (seed % 2 == 0) setOf(1L) else emptySet(), mode,
            familyMemberCount = seed % 3, familyRecordMonths = mapOf(9L to setOf(YearMonth.of(2025, 5), YearMonth.from(today)))
          )
          val unlocked = mapOf(1 to LocalDate.of(2025, 1, 2))
          assertEquals("seed=$seed today=$today mode=$mode", LegacyTitles.evaluate(input, unlocked), Titles.evaluate(input, unlocked))
        }
      }
    }
  }
}
