package com.moneyflow.domain

import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** One category line of the 월간 결산: amount and change vs the month before (null when that month had none). */
data class RecapCategory(val category: String, val amount: Long, val share: Float, val changeVsPrev: Long?)

/** 3.5 월간 결산 for one finished (or running) month. */
data class MonthlyRecapData(
  val month: YearMonth,
  val spent: Long,
  val income: Long,
  /** Budget used for the month (carry-over included), 0 when not set. */
  val budget: Long,
  /** budget − spent; positive = 남은 돈, negative = 넘은 돈. 0 without a budget. */
  val leftover: Long,
  val spentChangeVsPrev: Long?,
  val categories: List<RecapCategory>,
  val noSpendDays: Int,
  val biggestExpense: TransactionEntity?,
  val recordCount: Int,
  val score: HouseholdScoreResult?
) {
  val hasBudget: Boolean get() = budget > 0
  val underBudget: Boolean get() = hasBudget && leftover > 0
  val hasRecords: Boolean get() = recordCount > 0
}

object MonthlyRecap {
  /** Home shows the 결산 card on days 1–3 for the month just finished. */
  const val HOME_CARD_DAYS = 3

  fun homeCardMonth(today: LocalDate, hasPrevRecords: Boolean, dismissed: String?): YearMonth? {
    if (today.dayOfMonth > HOME_CARD_DAYS || !hasPrevRecords) return null
    val prev = YearMonth.from(today).minusMonths(1)
    return prev.takeIf { it.toString() != dismissed }
  }

  fun compute(
    month: YearMonth,
    today: LocalDate,
    all: List<TransactionEntity>,
    accounts: List<AccountEntity>,
    budget: Long,
    emergencyAccountIds: Set<Long>,
    zone: ZoneId,
    top: Int = 5
  ): MonthlyRecapData {
    val stats = MonthlyStatsCalculator(zone)
    val txs = stats.inMonth(all, month)
    val prevTxs = stats.inMonth(all, month.minusMonths(1))
    val spent = stats.budgetExpense(txs)
    val prevSpent = if (prevTxs.isEmpty()) null else stats.budgetExpense(prevTxs)
    val prevByCat = stats.categoryBreakdown(prevTxs).associate { it.category to it.amount }
    val categories = stats.categoryBreakdown(txs).take(top).map {
      RecapCategory(it.category, it.amount, it.percentage, if (prevTxs.isEmpty()) null else it.amount - (prevByCat[it.category] ?: 0L))
    }
    return MonthlyRecapData(
      month = month,
      spent = spent,
      income = stats.totalIncome(txs),
      budget = budget,
      leftover = if (budget > 0) budget - spent else 0L,
      spentChangeVsPrev = prevSpent?.let { spent - it },
      categories = categories,
      noSpendDays = stats.noSpendDays(txs, month, today),
      biggestExpense = txs.filter { it.type == TransactionType.EXPENSE }.maxByOrNull { it.amount },
      recordCount = txs.size,
      score = if (txs.isEmpty()) null else HouseholdScore.compute(today, month, all, accounts, budget, emergencyAccountIds, zone)
    )
  }
}
