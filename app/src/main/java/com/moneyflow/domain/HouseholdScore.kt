package com.moneyflow.domain

import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.FinanceCategories
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.model.spending
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.ceil
import kotlin.math.roundToInt

/** One part of the 살림 점수. [score] is null when the part has no data and is left out. */
data class ScorePart(
  val id: String,
  val title: String,
  val max: Int,
  val score: Int?,
  /** Plain-language basis, e.g. "적금 50만원 = 평균 소득의 14.5% · 목표 20%". */
  val detail: String
) {
  val included: Boolean get() = score != null
}

data class HouseholdScoreResult(
  /** 0..100, rescaled over the included parts. */
  val total: Int,
  val parts: List<ScorePart>,
  /** Days 1–7: shown as a preview (few records yet, fixed costs just went out). */
  val preview: Boolean,
  /** Short phrase shown with the number (never a grade). */
  val phrase: String,
  /** One easy next step. */
  val nextStep: String
) {
  val includedCount: Int get() = parts.count { it.included }
  /** "4개 항목 기준" when some part is left out. */
  val basisLabel: String? get() = if (includedCount < parts.size) "${includedCount}개 항목 기준" else null
}

/**
 * 살림 점수 (3.4, docs/score-and-titles-review-2026-12.md A안).
 *
 * 예산 페이스 35 · 저축률 25 · 고정비 비율 15 · 기록 습관 15 · 비상금 10. No app-usage points.
 * A part without data is left out and the rest is rescaled to 100.
 *
 * Decisions where the doc is open:
 * - 고정비 = this month's spending recorded from 고정 거래 (recurringId != null).
 * - 저축 = this month's transfers in category 저축/투자이체 or into a 예적금/투자 account.
 * - 평균 소득 = average over the months with income among the last 3 months (this month included);
 *   with no income at all, 저축률 and 고정비 비율 are left out (the goal-based fallback is not used).
 * - 기록한 날 = days with any record; a household member's records count the same.
 * - 비상금 = balance of the accounts the user picked ÷ average monthly spending of the last 3 months.
 */
object HouseholdScore {
  const val SAVING_TARGET = 0.20
  const val EMERGENCY_TARGET_MONTHS = 3.0
  const val RECORD_TARGET_DAYS = 16
  const val RECORD_WINDOW_DAYS = 28

  fun compute(
    today: LocalDate,
    month: YearMonth,
    transactions: List<TransactionEntity>,
    accounts: List<AccountEntity>,
    budgetTotal: Long,
    emergencyAccountIds: Set<Long>,
    zone: ZoneId
  ): HouseholdScoreResult {
    val monthEnd = month.atEndOfMonth()
    // For a past month the whole month counts as elapsed.
    val asOf = if (today.isAfter(monthEnd)) monthEnd else today
    // Day/month boundaries as epoch millis: comparing timestamps is much cheaper than turning every
    // record into a LocalDate (this runs over all records, twice per home refresh).
    val asOfEnd = MonthKeys.dayEndMillis(asOf, zone)
    val upToNow = transactions.filter { it.timestamp <= asOfEnd }
    fun inMonthOf(m: YearMonth): (TransactionEntity) -> Boolean {
      val start = MonthKeys.startMillis(m, zone); val end = MonthKeys.endMillis(m, zone)
      return { it.timestamp in start..end }
    }
    val inMonth = upToNow.filter(inMonthOf(month))

    val spent = inMonth.filter { !it.isExcludedFromBudget }.sumOf { it.spending }.coerceAtLeast(0)
    val fixed = inMonth.filter { it.recurringId != null && !it.isExcludedFromBudget }.sumOf { it.spending }.coerceAtLeast(0)
    val accountTypes = accounts.associate { it.id to it.accountType }
    val saved = inMonth.filter {
      it.type == TransactionType.TRANSFER && (
        it.category == FinanceCategories.SAVING_TRANSFER ||
          accountTypes[it.toAccountId] == AccountType.SAVINGS ||
          accountTypes[it.toAccountId] == AccountType.INVESTMENT
        )
    }.sumOf { it.amount }

    val lastMonths = (0L..2L).map { month.minusMonths(it) }
    val byLastMonth = lastMonths.map { m -> upToNow.filter(inMonthOf(m)) }
    val incomeByMonth = byLastMonth.map { l -> l.filter { it.type == TransactionType.INCOME }.sumOf { it.amount } }
    val incomeMonths = incomeByMonth.filter { it > 0 }
    val avgIncome = if (incomeMonths.isEmpty()) 0.0 else incomeMonths.average()
    val spendByMonth = byLastMonth.map { l -> l.sumOf { it.spending }.coerceAtLeast(0) }.filter { it > 0 }
    val avgSpend = if (spendByMonth.isEmpty()) 0.0 else spendByMonth.average()

    // recordHabit needs the first record date and the dates inside its (≤ 28 day) window only.
    val windowStart = MonthKeys.dayStartMillis(asOf.minusDays(RECORD_WINDOW_DAYS - 1L), zone)
    val firstDate = upToNow.minOfOrNull { it.timestamp }?.let { MonthKeys.toLocalDate(it, zone) }
    val recordDates = listOfNotNull(firstDate) + upToNow.filter { it.timestamp >= windowStart }.map { MonthKeys.toLocalDate(it.timestamp, zone) }

    val parts = listOf(
      budgetPace(asOf, month, spent, fixed, budgetTotal),
      savingRate(saved, avgIncome),
      fixedRatio(fixed, avgIncome),
      recordHabit(asOf, recordDates),
      emergency(accounts, emergencyAccountIds, avgSpend)
    )
    val included = parts.filter { it.included }
    val total = if (included.isEmpty()) 0 else (included.sumOf { it.score!! } * 100.0 / included.sumOf { it.max }).roundToInt()
    val remaining = budgetTotal - spent
    val daysLeft = monthEnd.dayOfMonth - asOf.dayOfMonth + 1
    return HouseholdScoreResult(
      total = total,
      parts = parts,
      preview = asOf.dayOfMonth <= 7 && !today.isAfter(monthEnd),
      phrase = phrase(total),
      nextStep = nextStep(parts, remaining, daysLeft)
    )
  }

  internal fun budgetPace(asOf: LocalDate, month: YearMonth, spent: Long, fixed: Long, budget: Long): ScorePart {
    val title = "예산 페이스"
    val variableBudget = budget - fixed
    if (budget <= 0 || variableBudget <= 0) return ScorePart("budget", title, 35, null, "예산을 정하면 점수가 더 정확해져요")
    val elapsed = asOf.dayOfMonth.toDouble() / month.lengthOfMonth()
    val used = (spent - fixed).coerceAtLeast(0).toDouble() / variableBudget
    val pace = used / elapsed
    val score = when {
      pace <= 1.0 -> 35
      pace >= 1.3 -> 0
      else -> (35 * (1.3 - pace) / 0.3).roundToInt()
    }
    return ScorePart("budget", title, 35, score, "고정비를 뺀 생활비 ${pct(used)} 썼고, 날짜는 ${pct(elapsed)} 지났어요")
  }

  internal fun savingRate(saved: Long, avgIncome: Double): ScorePart {
    val title = "저축률"
    if (avgIncome <= 0) return ScorePart("saving", title, 25, null, "수입을 기록하면 계산해요")
    val rate = saved / avgIncome
    val score = (25 * (rate / SAVING_TARGET).coerceIn(0.0, 1.0)).roundToInt()
    return ScorePart("saving", title, 25, score, "저축 ${manWon(saved)} = 평균 소득의 ${pct1(rate)} · 목표 20%")
  }

  internal fun fixedRatio(fixed: Long, avgIncome: Double): ScorePart {
    val title = "고정비 비율"
    if (fixed <= 0 || avgIncome <= 0) return ScorePart("fixed", title, 15, null, "고정 거래를 등록하면 계산해요")
    val ratio = fixed / avgIncome
    val score = when {
      ratio <= 0.30 -> 15
      ratio >= 0.50 -> 0
      else -> (15 * (0.50 - ratio) / 0.20).roundToInt()
    }
    return ScorePart("fixed", title, 15, score, "고정비 ${manWon(fixed)} = 평균 소득의 ${pct1(ratio)}")
  }

  internal fun recordHabit(asOf: LocalDate, recordDates: List<LocalDate>): ScorePart {
    val title = "기록 습관"
    val first = recordDates.minOrNull()
    val window = if (first == null) RECORD_WINDOW_DAYS else
      (java.time.temporal.ChronoUnit.DAYS.between(first, asOf) + 1).toInt().coerceIn(1, RECORD_WINDOW_DAYS)
    val from = asOf.minusDays(window - 1L)
    val days = recordDates.filter { !it.isBefore(from) && !it.isAfter(asOf) }.toSet().size
    val target = ceil(RECORD_TARGET_DAYS * window / RECORD_WINDOW_DAYS.toDouble()).toInt().coerceAtLeast(1)
    val score = (15 * (days.toDouble() / target).coerceIn(0.0, 1.0)).roundToInt()
    return ScorePart("record", title, 15, score, "최근 ${window}일 중 ${days}일 기록했어요")
  }

  internal fun emergency(accounts: List<AccountEntity>, ids: Set<Long>, avgSpend: Double): ScorePart {
    val title = "비상금"
    val picked = accounts.filter { it.id in ids && !it.isDebt }
    if (picked.isEmpty() || avgSpend <= 0) return ScorePart("emergency", title, 10, null, "비상금 통장을 고르면 계산해요")
    val months = picked.sumOf { it.balance }.coerceAtLeast(0) / avgSpend
    val score = (10 * (months / EMERGENCY_TARGET_MONTHS).coerceIn(0.0, 1.0)).roundToInt()
    return ScorePart("emergency", title, 10, score, "통장 ${manWon(picked.sumOf { it.balance })} = ${"%.1f".format(months)}개월 생활비 · 목표 3개월")
  }

  fun phrase(total: Int): String = when {
    total >= 80 -> "안정적이에요"
    total >= 60 -> "괜찮아요"
    else -> "조금 빠듯해요"
  }

  /** The single easiest step: the part that lost the most points. */
  internal fun nextStep(parts: List<ScorePart>, remaining: Long, daysLeft: Int): String {
    val weakest = parts.filter { it.included }.maxByOrNull { it.max - it.score!! }
    val budget = parts.first { it.id == "budget" }
    if (weakest == null || weakest.max == weakest.score) {
      return if (budget.included && remaining > 0 && daysLeft > 0) "하루 ${manWon(remaining / daysLeft)} 이하로 쓰면 지금 점수가 유지돼요"
      else "지금처럼 기록하면 돼요"
    }
    return when (weakest.id) {
      "budget" -> if (remaining > 0 && daysLeft > 0) "남은 ${daysLeft}일, 하루 ${manWon(remaining / daysLeft)} 이하로 쓰면 점수가 올라가요" else "다음 달 예산을 조금 넉넉하게 잡아 보세요"
      "saving" -> "이번 달 저축을 조금만 늘려도 점수가 올라가요"
      "fixed" -> "안 쓰는 구독이 있는지 정기 결제를 살펴보세요"
      "record" -> "오늘 쓴 돈을 하나 적어 보세요"
      else -> "비상금을 조금씩 모아 보세요"
    }
  }

  private fun pct(x: Double) = "${(x * 100).roundToInt()}%"
  private fun pct1(x: Double) = "${"%.1f".format(x * 100)}%"
  private fun manWon(v: Long) = com.moneyflow.ui.common.formatManWon(v)
}
