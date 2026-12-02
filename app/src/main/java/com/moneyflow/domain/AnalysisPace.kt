package com.moneyflow.domain

import java.time.LocalDate
import java.time.YearMonth

/**
 * 분석 첫 카드: "이대로면 월말 약 X원" 결론과 날짜 진행률 · 예산 진행률.
 * [spent] is budget spending (예산에서 제외한 내역은 빼고).
 */
data class AnalysisPace(
  val month: YearMonth,
  val isCurrentMonth: Boolean,
  val budget: Long,
  val spent: Long,
  /** 0..1 share of the month that has passed (1 for past months). */
  val dateRatio: Float,
  /** spent ÷ budget (can exceed 1), 0 without a budget. */
  val budgetRatio: Float,
  /** Month-end spending if the current pace continues; the actual total for past months. */
  val projected: Long
) {
  val hasBudget: Boolean get() = budget > 0
  val overBudget: Boolean get() = hasBudget && projected > budget

  /** One-line conclusion. */
  val conclusion: String
    get() {
      val p = com.moneyflow.ui.common.formatManWon(projected)
      return if (isCurrentMonth) {
        when {
          !hasBudget -> "이대로면 월말 약 ${p} 써요"
          overBudget -> "이대로면 월말 약 ${p}, 예산을 ${com.moneyflow.ui.common.formatManWon(projected - budget)} 넘어요"
          else -> "이대로면 월말 약 ${p}, 예산 안이에요"
        }
      } else {
        when {
          !hasBudget -> "${month.monthValue}월에 ${p} 썼어요"
          overBudget -> "${month.monthValue}월에 ${p} 썼어요, 예산보다 ${com.moneyflow.ui.common.formatManWon(projected - budget)} 더 썼어요"
          else -> "${month.monthValue}월에 ${p} 썼어요, 예산 안이었어요"
        }
      }
    }

  /** "날짜는 67% 지났고 예산은 64% 썼어요". */
  val detail: String?
    get() = if (!hasBudget) null
    else if (isCurrentMonth) "날짜는 ${pct(dateRatio)}% 지났고 예산은 ${pct(budgetRatio)}% 썼어요"
    else "예산의 ${pct(budgetRatio)}%를 썼어요"

  companion object {
    private fun pct(r: Float) = Math.round(r * 100)

    /** Null for a future month. */
    fun compute(month: YearMonth, today: LocalDate, budget: Long, spent: Long): AnalysisPace? {
      val current = YearMonth.from(today)
      if (month.isAfter(current)) return null
      val days = month.lengthOfMonth()
      val isCurrent = month == current
      val elapsed = if (isCurrent) today.dayOfMonth else days
      val projected = if (isCurrent) Math.round(spent.toDouble() * days / elapsed) else spent
      return AnalysisPace(
        month = month,
        isCurrentMonth = isCurrent,
        budget = budget.coerceAtLeast(0),
        spent = spent,
        dateRatio = elapsed.toFloat() / days,
        budgetRatio = if (budget > 0) spent.toFloat() / budget else 0f,
        projected = projected
      )
    }
  }
}
