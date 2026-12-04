package com.moneyflow.perf

import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.FinanceCategories
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.model.spending
import com.moneyflow.domain.HouseholdScore
import com.moneyflow.domain.ScorePart
import com.moneyflow.domain.TitleDef
import com.moneyflow.domain.TitleInput
import com.moneyflow.domain.TitleStatus
import com.moneyflow.domain.Titles
import com.moneyflow.data.repository.HouseholdMode
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

/** The 3.5 implementations before the perf pass (copied verbatim), to prove the faster ones give the same results. */
internal object LegacyScore {
  fun parts(
    today: LocalDate,
    month: YearMonth,
    transactions: List<TransactionEntity>,
    accounts: List<AccountEntity>,
    budgetTotal: Long,
    emergencyAccountIds: Set<Long>,
    zone: ZoneId
  ): List<ScorePart> {
    val monthEnd = month.atEndOfMonth()
    // For a past month the whole month counts as elapsed.
    val asOf = if (today.isAfter(monthEnd)) monthEnd else today
    fun dateOf(t: TransactionEntity) = Instant.ofEpochMilli(t.timestamp).atZone(zone).toLocalDate()
    val upToNow = transactions.filter { !dateOf(it).isAfter(asOf) }
    val inMonth = upToNow.filter { YearMonth.from(dateOf(it)) == month }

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
    val incomeByMonth = lastMonths.map { m -> upToNow.filter { it.type == TransactionType.INCOME && YearMonth.from(dateOf(it)) == m }.sumOf { it.amount } }
    val incomeMonths = incomeByMonth.filter { it > 0 }
    val avgIncome = if (incomeMonths.isEmpty()) 0.0 else incomeMonths.average()
    val spendByMonth = lastMonths.map { m -> upToNow.filter { YearMonth.from(dateOf(it)) == m }.sumOf { it.spending }.coerceAtLeast(0) }.filter { it > 0 }
    val avgSpend = if (spendByMonth.isEmpty()) 0.0 else spendByMonth.average()

    val parts = listOf(
      HouseholdScore.budgetPace(asOf, month, spent, fixed, budgetTotal),
      HouseholdScore.savingRate(saved, avgIncome),
      HouseholdScore.fixedRatio(fixed, avgIncome),
      HouseholdScore.recordHabit(asOf, upToNow.map(::dateOf)),
      HouseholdScore.emergency(accounts, emergencyAccountIds, avgSpend)
    )
    return parts
  }
}

internal object LegacyTitles {
  fun evaluate(input: TitleInput, unlockedOn: Map<Int, LocalDate>): List<TitleStatus> {
    val zone = input.zone
    val today = input.today
    val current = YearMonth.from(today)
    fun dateOf(t: TransactionEntity) = Instant.ofEpochMilli(t.timestamp).atZone(zone).toLocalDate()
    val txs = input.transactions.filter { !it.isDeleted && !dateOf(it).isAfter(today) }
    val byMonth = txs.groupBy { YearMonth.from(dateOf(it)) }
    val recordMonths = byMonth.keys
    val finished = recordMonths.filter { it.isBefore(current) }.sorted()

    fun budgetFor(m: YearMonth): Long {
      val key = m.toString()
      return input.budgets.filter { it.monthKey <= key }.maxByOrNull { it.monthKey }?.totalBudget ?: 0L
    }
    fun spentIn(m: YearMonth): Long =
      byMonth[m].orEmpty().filter { !it.isExcludedFromBudget }.sumOf { it.spending }.coerceAtLeast(0)
    val under = finished.filter { budgetFor(it) > 0 && spentIn(it) <= budgetFor(it) }
    val over = finished.filter { budgetFor(it) > 0 && spentIn(it) > budgetFor(it) }.toSet()

    // 비상금: 고른 통장 잔액 ÷ 최근 3개월 평균 지출.
    val emergencyMonths: Double? = run {
      val picked = input.accounts.filter { it.id in input.emergencyAccountIds && !it.isDebt }
      val spends = (0L..2L).map { current.minusMonths(it) }.map { m -> byMonth[m].orEmpty().sumOf { it.spending }.coerceAtLeast(0) }.filter { it > 0 }
      if (picked.isEmpty() || spends.isEmpty()) null else picked.sumOf { it.balance }.coerceAtLeast(0) / spends.average()
    }

    val accountTypes = input.accounts.associate { it.id to it.accountType }
    fun isSaving(t: TransactionEntity) = t.type == TransactionType.TRANSFER && (
      t.category == FinanceCategories.SAVING_TRANSFER ||
        accountTypes[t.toAccountId] == AccountType.SAVINGS || accountTypes[t.toAccountId] == AccountType.INVESTMENT
      )

    fun s(def: TitleDef, have: Int, need: Int, unit: String): TitleStatus {
      val met = have >= need
      return TitleStatus(def, (have.toFloat() / need).coerceIn(0f, 1f), "${have.coerceAtMost(need)}/$need$unit", met, unlockedOn[def.id])
    }
    fun months(def: TitleDef, value: Double?, need: Double): TitleStatus {
      val v = value ?: 0.0
      val met = value != null && v >= need
      val text = if (value == null) "비상금 통장을 고르면 계산해요" else "${"%.1f".format(minOf(v, need))}/${"%.0f".format(need)}개월"
      return TitleStatus(def, (v / need).toFloat().coerceIn(0f, 1f), text, met, unlockedOn[def.id])
    }

    return Titles.all.map { def ->
      when (def.id) {
        1 -> s(def, if (txs.isNotEmpty()) 1 else 0, 1, "건")
        2 -> s(def, if (input.budgets.any { it.totalBudget > 0 }) 1 else 0, 1, "")
        3 -> s(def, input.recurring.size, 3, "개")
        4 -> {
          val first = txs.minOfOrNull { dateOf(it) }
          val spendDays = txs.filter { it.type.isSpending }.map { dateOf(it) }.toSet()
          val restDays = if (first == null) 0 else
            generateSequence(first) { it.plusDays(1) }.takeWhile { it.isBefore(today) }.count { it !in spendDays }
          s(def, restDays.coerceAtMost(1), 1, "일")
        }
        5 -> {
          val month = byMonth[current].orEmpty()
          val others = month.count { it.category == FinanceCategories.OTHER_EXPENSE || it.category == FinanceCategories.OTHER_INCOME }
          val met = month.size >= 5 && others == 0
          TitleStatus(
            def, if (met) 1f else (month.size.coerceAtMost(5) / 10f + if (others == 0) 0.5f else 0f).coerceAtMost(0.9f),
            if (month.size < 5) "이번 달 ${month.size}/5건" else "'기타' ${others}건 남음", met, unlockedOn[def.id]
          )
        }
        6 -> s(def, if (input.mode != HouseholdMode.SOLO && input.familyMemberCount > 0) 1 else 0, 1, "명")
        7 -> s(def, byMonth.values.maxOfOrNull { l -> l.map { dateOf(it) }.toSet().size } ?: 0, 15, "일")
        8 -> s(def, under.size.coerceAtMost(1), 1, "달")
        9 -> s(def, byMonth.count { (_, l) -> l.any(::isSaving) }, 3, "달")
        10 -> s(def, input.recurring.count { !it.isActive }.coerceAtMost(1), 1, "개")
        11 -> months(def, emergencyMonths, 1.0)
        12 -> s(def, if (under.any { it.minusMonths(1) in over }) 1 else 0, 1, "번")
        13 -> s(def, txs.count { it.source == TransactionSource.MANUAL }, 30, "건")
        14 -> s(def, under.size, 3, "달")
        15 -> {
          val hit = finished.takeLast(12).any { m ->
            val score = HouseholdScore.compute(today, m, txs, input.accounts, budgetFor(m), emptySet(), zone)
            score.parts.firstOrNull { it.id == "saving" }?.score == 25
          }
          s(def, if (hit) 1 else 0, 1, "번")
        }
        16 -> months(def, emergencyMonths, 3.0)
        17 -> s(def, recordMonths.size, 12, "달")
        18 -> {
          val best = recordMonths.union(input.familyRecordMonths.values.flatten().toSet()).maxOfOrNull { m ->
            (if (m in recordMonths) 1 else 0) + input.familyRecordMonths.count { (_, ms) -> m in ms }
          } ?: 0
          s(def, if (input.mode == HouseholdMode.SOLO) 0 else best, 3, "명")
        }
        else -> TitleStatus(def, 0f, "", false, unlockedOn[def.id])
      }
    }
  }

}
