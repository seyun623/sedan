package com.moneyflow.domain

import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.FinanceCategories
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.RecurringTransactionEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.model.spending
import com.moneyflow.domain.card.CardStatus
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 분석 탭 "질문 4개" (3.5 B8, 방안 B+C).
 *
 * Each question gets a short rule-based answer from the app's own data. The answer's [AnalysisAnswer.facts]
 * hold only aggregated numbers and category names — never merchant names or memos — so they can be sent to
 * the AI to reword the sentences when the user turned that on (AI 설정 → 분석 문장을 AI로 다듬기).
 */
enum class AnalysisQuestion(val id: String, val title: String) {
  WHY_SPENT("why", "왜 많이 썼지?"),
  NEXT_MONTH("next", "다음 달 얼마 쓸 수 있지?"),
  CARDS("cards", "카드 잘 쓰고 있나?"),
  HOUSEHOLD("household", "우리 집 괜찮나?")
}

/** Where the answer's one suggested step goes. */
sealed class AnalysisAction(val label: String) {
  class Budget(label: String) : AnalysisAction(label)
  class Card(label: String, val accountId: Long) : AnalysisAction(label)
  class Home(label: String) : AnalysisAction(label)
  class Yearly(label: String) : AnalysisAction(label)
}

data class AnalysisAnswer(
  val question: AnalysisQuestion,
  /** 2–4 short sentences, the conclusion first. */
  val lines: List<String>,
  /** 근거 보기: label → value. */
  val evidence: List<Pair<String, String>>,
  val action: AnalysisAction?,
  /** Aggregated numbers / category names only (sent to the AI when polishing). */
  val facts: JSONObject
) {
  /** Changes when the numbers behind the answer change. */
  val factsKey: String get() = facts.toString().hashCode().toString()
}

/** Signals that decide which questions are highlighted. */
data class AnalysisSignals(
  /** Budget used ÷ month elapsed; null without a budget or for a past month. */
  val spendingPace: Double?,
  val dayOfMonth: Int,
  val monthLength: Int,
  val isCurrentMonth: Boolean,
  /** A card is short of its 실적 with ≤ 10 days left in its period. */
  val cardShortSoon: Boolean,
  /** Months the emergency accounts would last; null when none are picked. */
  val emergencyMonths: Double?
)

data class AnalysisRanking(val highlighted: List<AnalysisQuestion>, val others: List<AnalysisQuestion>)

object AnalysisQuestions {
  const val PACE_HIGH = 1.1
  const val CARD_DAYS = 10
  const val BIG_EXPENSE_MIN = 100_000L

  /** 1–2 questions that fit right now, the rest under "다른 질문 보기". */
  fun rank(s: AnalysisSignals): AnalysisRanking {
    val picks = mutableListOf<AnalysisQuestion>()
    if (s.spendingPace != null && s.spendingPace > PACE_HIGH) picks += AnalysisQuestion.WHY_SPENT
    if (s.isCurrentMonth && (s.dayOfMonth > s.monthLength - 7 || s.dayOfMonth <= 3)) picks += AnalysisQuestion.NEXT_MONTH
    if (s.isCurrentMonth && s.cardShortSoon) picks += AnalysisQuestion.CARDS
    if (s.emergencyMonths != null && s.emergencyMonths < 1.0) picks += AnalysisQuestion.HOUSEHOLD
    val highlighted = picks.take(2).ifEmpty { listOf(if (s.isCurrentMonth) AnalysisQuestion.WHY_SPENT else AnalysisQuestion.HOUSEHOLD) }
    return AnalysisRanking(highlighted, AnalysisQuestion.entries.filter { it !in highlighted })
  }

  data class Input(
    val today: LocalDate,
    val month: YearMonth,
    /** All (non-trashed) transactions. */
    val transactions: List<TransactionEntity>,
    val accounts: List<AccountEntity>,
    val recurring: List<RecurringTransactionEntity>,
    val cards: List<CardStatus>,
    val budgetTotal: Long,
    val emergencyAccountIds: Set<Long>,
    val zone: ZoneId
  ) {
    val isCurrentMonth: Boolean get() = YearMonth.from(today) == month
    /** For a past month the whole month counts. */
    val asOf: LocalDate get() = if (today.isAfter(month.atEndOfMonth())) month.atEndOfMonth() else today
  }

  fun signals(input: Input): AnalysisSignals {
    val spent = monthSpend(input, input.month, input.asOf.dayOfMonth)
    val elapsed = input.asOf.dayOfMonth.toDouble() / input.month.lengthOfMonth()
    val pace = if (input.budgetTotal > 0 && input.isCurrentMonth) (spent.toDouble() / input.budgetTotal) / elapsed else null
    return AnalysisSignals(
      spendingPace = pace,
      dayOfMonth = input.asOf.dayOfMonth,
      monthLength = input.month.lengthOfMonth(),
      isCurrentMonth = input.isCurrentMonth,
      cardShortSoon = input.cards.any { it.target > 0 && !it.achieved && it.daysLeft <= CARD_DAYS },
      emergencyMonths = emergencyMonths(input)
    )
  }

  fun answer(q: AnalysisQuestion, input: Input): AnalysisAnswer = when (q) {
    AnalysisQuestion.WHY_SPENT -> whySpent(input)
    AnalysisQuestion.NEXT_MONTH -> nextMonth(input)
    AnalysisQuestion.CARDS -> cards(input)
    AnalysisQuestion.HOUSEHOLD -> household(input)
  }

  // ---- 왜 많이 썼지? ----------------------------------------------------------------------------
  private fun whySpent(input: Input): AnalysisAnswer {
    val day = input.asOf.dayOfMonth
    val prev = input.month.minusMonths(1)
    val prevDay = day.coerceAtMost(prev.lengthOfMonth())
    val now = categorySpend(input, input.month, day)
    val before = categorySpend(input, prev, prevDay)
    val total = now.values.sum()
    val totalBefore = before.values.sum()
    val diff = total - totalBefore
    val changes = (now.keys + before.keys).associateWith { (now[it] ?: 0) - (before[it] ?: 0) }
    val ups = changes.filter { it.value > 0 }.entries.sortedByDescending { it.value }.take(2)
    val big = bigExpenses(input, input.month, day)
    val period = if (input.isCurrentMonth) "지난달 같은 기간(1~${prevDay}일)" else "${prev.monthValue}월"

    val lines = mutableListOf<String>()
    lines += when {
      total == 0L -> "아직 이번 달 지출 기록이 없어요."
      totalBefore == 0L -> "${period}에는 기록이 없어서, 이번 달 ${won(total)}을 기준으로 볼게요."
      diff > 0 -> "${period}보다 ${won(diff)} 더 썼어요."
      diff < 0 -> "${period}보다 ${won(-diff)} 덜 썼어요. 잘하고 있어요."
      else -> "${period}와 거의 같게 썼어요."
    }
    if (ups.isNotEmpty() && total > 0) lines += "가장 많이 늘어난 곳은 " + ups.joinToString(", ") { "${it.key}(▲${won(it.value)})" } + "이에요."
    big.firstOrNull()?.let { lines += "평소보다 큰 지출이 있었어요: ${it.memo.ifBlank { it.category }} ${won(it.amount)}." }
    if (ups.isEmpty() && big.isEmpty() && total > 0 && diff <= 0) lines += "특별히 늘어난 카테고리는 없어요."

    val evidence = buildList {
      add("이번 달 (1~${day}일)" to won(total))
      add("$period" to won(totalBefore))
      ups.forEach { add("${it.key} 늘어난 금액" to "▲${won(it.value)}") }
      big.take(2).forEach { add("큰 지출 · ${it.category}" to won(it.amount)) }
    }
    val facts = JSONObject()
      .put("question", AnalysisQuestion.WHY_SPENT.title)
      .put("thisMonthSoFar", total).put("samePeriodLastMonth", totalBefore).put("difference", diff)
      .put("topIncreases", JSONArray(ups.map { JSONObject().put("category", it.key).put("increase", it.value) }))
      .put("bigExpenses", JSONArray(big.take(2).map { JSONObject().put("category", it.category).put("amount", it.amount) }))
    val action = ups.firstOrNull()?.let { AnalysisAction.Budget("${it.key} 예산 정하기") } ?: AnalysisAction.Budget("예산 살펴보기")
    return AnalysisAnswer(AnalysisQuestion.WHY_SPENT, lines.take(4), evidence, action, facts)
  }

  // ---- 다음 달 얼마 쓸 수 있지? ------------------------------------------------------------------
  private fun nextMonth(input: Input): AnalysisAnswer {
    val next = input.month.plusMonths(1)
    val nextKey = MonthKeys.of(next)
    val fixedItems = input.recurring.filter {
      it.isActive && it.type == TransactionType.EXPENSE && (it.startMonth.isBlank() || it.startMonth <= nextKey)
    }
    val fixed = fixedItems.sumOf { it.amount }
    val installments = input.transactions.filter {
      it.type.isSpending && InstallmentSplitter.partOf(it.memo) != null && YearMonth.from(dateOf(it, input.zone)) == next
    }
    val installmentTotal = installments.sumOf { it.amount }
    val committed = fixed + installmentTotal
    val reference = if (input.budgetTotal > 0) input.budgetTotal else averageMonthlySpend(input)
    val free = (reference - committed).coerceAtLeast(0)
    val perDay = if (free > 0) free / next.lengthOfMonth() else 0

    val lines = mutableListOf<String>()
    lines += if (committed > 0) "${next.monthValue}월에 이미 정해진 돈은 약 ${won(committed)}이에요." else "${next.monthValue}월에 미리 정해진 지출은 아직 없어요."
    if (reference > 0) {
      val base = if (input.budgetTotal > 0) "예산 ${won(input.budgetTotal)}" else "평소 한 달 지출 ${won(reference)}"
      lines += "${base}에서 빼면 자유롭게 쓸 수 있는 돈은 약 ${won(free)}, 하루 ${won(perDay)}꼴이에요."
    } else {
      lines += "예산을 정하면 쓸 수 있는 돈을 계산해 드릴게요."
    }
    if (committed > 0 && reference > 0 && committed * 2 > reference) lines += "정해진 돈이 절반을 넘어요. 고정 지출을 한번 살펴보면 좋아요."

    val evidence = buildList {
      add("고정 지출 ${fixedItems.size}건" to won(fixed))
      add("할부 ${installments.size}건" to won(installmentTotal))
      add((if (input.budgetTotal > 0) "예산" else "평소 한 달 지출 (최근 3달)") to won(reference))
      add("자유롭게 쓸 수 있는 돈" to won(free))
    }
    val facts = JSONObject()
      .put("question", AnalysisQuestion.NEXT_MONTH.title).put("nextMonth", next.monthValue)
      .put("fixedCostsCount", fixedItems.size).put("fixedCosts", fixed)
      .put("installmentsCount", installments.size).put("installments", installmentTotal)
      .put("budgetOrUsual", reference).put("budgetIsSet", input.budgetTotal > 0)
      .put("free", free).put("perDay", perDay)
    val action = if (input.budgetTotal > 0) AnalysisAction.Budget("고정 지출 살펴보기") else AnalysisAction.Budget("예산 정하기")
    return AnalysisAnswer(AnalysisQuestion.NEXT_MONTH, lines.take(4), evidence, action, facts)
  }

  // ---- 카드 잘 쓰고 있나? -----------------------------------------------------------------------
  private fun cards(input: Input): AnalysisAnswer {
    val withTarget = input.cards.filter { it.target > 0 }
    val creditCard = input.accounts.firstOrNull { it.accountType == AccountType.CREDIT_CARD }
    if (withTarget.isEmpty()) {
      val lines = listOf(
        "실적 목표를 정한 카드가 아직 없어요.",
        "카드 상세에서 실적 목표와 혜택을 넣으면, 얼마 남았는지와 받은 혜택을 알려 드려요."
      )
      val facts = JSONObject().put("question", AnalysisQuestion.CARDS.title).put("cardsWithTarget", 0)
      return AnalysisAnswer(AnalysisQuestion.CARDS, lines, emptyList(), creditCard?.let { AnalysisAction.Card("카드 실적 목표 정하기", it.id) }, facts)
    }
    val achieved = withTarget.filter { it.achieved }
    val short = withTarget.filter { !it.achieved }.sortedBy { it.daysLeft }
    val benefit = input.cards.sumOf { it.totalBenefit }
    val lines = mutableListOf<String>()
    lines += "카드 ${withTarget.size}장 중 ${achieved.size}장이 이번 실적을 채웠어요."
    short.firstOrNull()?.let { c ->
      val onTrack = projected(c) >= c.target
      lines += "${cardName(input, c)}는 ${won(c.shortage)} 남았고 ${c.daysLeft}일 남았어요. " +
        if (onTrack) "평소대로면 채울 수 있어요." else "평소대로면 조금 빠듯해요."
    }
    if (benefit > 0) lines += "이번 기간에 받은 혜택은 약 ${won(benefit)}이에요."
    val evidence = withTarget.map { c ->
      (cardName(input, c)) to "${won(c.performance)} / ${won(c.target)}" + if (c.achieved) " ✓" else " · ${c.daysLeft}일 남음"
    } + listOfNotNull(if (benefit > 0) "받은 혜택 합계" to won(benefit) else null)
    val facts = JSONObject()
      .put("question", AnalysisQuestion.CARDS.title)
      .put("cardsWithTarget", withTarget.size).put("cardsAchieved", achieved.size).put("benefitTotal", benefit)
      .put("shortCards", JSONArray(short.map { c ->
        JSONObject().put("shortage", c.shortage).put("daysLeft", c.daysLeft).put("onTrack", projected(c) >= c.target)
      }))
    val focus = short.firstOrNull() ?: withTarget.first()
    return AnalysisAnswer(AnalysisQuestion.CARDS, lines.take(4), evidence, AnalysisAction.Card("카드 실적 자세히 보기", focus.accountId), facts)
  }

  private fun cardName(input: Input, c: CardStatus) = input.accounts.firstOrNull { it.id == c.accountId }?.name?.ifBlank { null } ?: "카드"

  /** 실적 at the end of the period if spending goes on at the same daily rate. */
  private fun projected(c: CardStatus): Long {
    val length = java.time.temporal.ChronoUnit.DAYS.between(c.period.start, c.period.end).toInt() + 1
    val passed = (length - c.daysLeft + 1).coerceAtLeast(1)
    return c.performance * length / passed
  }

  // ---- 우리 집 괜찮나? --------------------------------------------------------------------------
  private fun household(input: Input): AnalysisAnswer {
    val avgIncome = averageMonthlyIncome(input)
    val months = emergencyMonths(input)
    val fixed = input.transactions.filter {
      it.recurringId != null && !it.isExcludedFromBudget && YearMonth.from(dateOf(it, input.zone)) == input.month
    }.sumOf { it.spending }.coerceAtLeast(0)
    val accountTypes = input.accounts.associate { it.id to it.accountType }
    val saved = input.transactions.filter {
      it.type == TransactionType.TRANSFER && YearMonth.from(dateOf(it, input.zone)) == input.month && (
        it.category == FinanceCategories.SAVING_TRANSFER ||
          accountTypes[it.toAccountId] == AccountType.SAVINGS || accountTypes[it.toAccountId] == AccountType.INVESTMENT
        )
    }.sumOf { it.amount }
    val fixedRatio = if (avgIncome > 0 && fixed > 0) fixed.toDouble() / avgIncome else null
    val saveRate = if (avgIncome > 0) saved.toDouble() / avgIncome else null

    val lines = mutableListOf<String>()
    lines += when {
      months == null -> "비상금 통장을 고르면 수입이 끊겨도 몇 달 버틸 수 있는지 알려 드려요."
      months >= HouseholdScore.EMERGENCY_TARGET_MONTHS -> "비상금으로 ${one(months)}개월 버틸 수 있어요. 든든해요."
      months >= 1.0 -> "비상금으로 ${one(months)}개월 버틸 수 있어요. 3개월이 되면 든든해요."
      else -> "비상금이 한 달 생활비에 못 미쳐요 (${one(months)}개월). 조금씩 모아 두면 좋아요."
    }
    fixedRatio?.let { lines += "고정비는 소득의 ${pct(it)}예요. " + if (it <= 0.30) "적당한 편이에요." else "30%가 넘으면 빠듯해질 수 있어요." }
    saveRate?.let { lines += "이번 달 저축은 소득의 ${pct(it)}예요" + if (it >= HouseholdScore.SAVING_TARGET) ", 목표(20%)를 넘었어요." else ", 목표는 20%예요." }
    if (lines.size == 1 && avgIncome <= 0) lines += "수입을 기록하면 저축률과 고정비 비율도 함께 봐 드려요."

    val evidence = buildList {
      add("비상금" to (months?.let { "${one(it)}개월 · 목표 3개월" } ?: "통장을 고르지 않았어요"))
      add("평균 소득 (최근 3달)" to if (avgIncome > 0) won(avgIncome.toLong()) else "기록 없음")
      add("이번 달 고정비" to won(fixed))
      add("이번 달 저축" to won(saved))
    }
    val facts = JSONObject()
      .put("question", AnalysisQuestion.HOUSEHOLD.title)
      .put("emergencyMonths", months ?: JSONObject.NULL).put("averageIncome", avgIncome.toLong())
      .put("fixedCosts", fixed).put("fixedRatioPercent", fixedRatio?.let { (it * 100).roundToInt() } ?: JSONObject.NULL)
      .put("saved", saved).put("savingRatePercent", saveRate?.let { (it * 100).roundToInt() } ?: JSONObject.NULL)
    val action = if (months == null) AnalysisAction.Home("살림 점수에서 비상금 통장 고르기") else AnalysisAction.Home("살림 점수 자세히 보기")
    return AnalysisAnswer(AnalysisQuestion.HOUSEHOLD, lines.take(4), evidence, action, facts)
  }

  // ---- helpers ---------------------------------------------------------------------------------
  private fun dateOf(t: TransactionEntity, zone: ZoneId): LocalDate = Instant.ofEpochMilli(t.timestamp).atZone(zone).toLocalDate()

  private fun inPeriod(input: Input, month: YearMonth, lastDay: Int) = input.transactions.filter {
    val d = dateOf(it, input.zone)
    YearMonth.from(d) == month && d.dayOfMonth <= lastDay && !it.isExcludedFromBudget
  }

  private fun monthSpend(input: Input, month: YearMonth, lastDay: Int): Long =
    inPeriod(input, month, lastDay).sumOf { it.spending }.coerceAtLeast(0)

  private fun categorySpend(input: Input, month: YearMonth, lastDay: Int): Map<String, Long> =
    inPeriod(input, month, lastDay).filter { it.type.isSpending }.groupBy { it.category }
      .mapValues { (_, v) -> v.sumOf { it.spending } }.filter { it.value > 0 }

  /** Expenses at least 3× the month's median and ≥ 10만원, largest first. */
  private fun bigExpenses(input: Input, month: YearMonth, lastDay: Int): List<TransactionEntity> {
    val ex = inPeriod(input, month, lastDay).filter { it.type == TransactionType.EXPENSE }
    if (ex.size < 3) return emptyList()
    val sorted = ex.map { it.amount }.sorted()
    val median = sorted[sorted.size / 2]
    return ex.filter { it.amount >= BIG_EXPENSE_MIN && it.amount >= median * 3 }.sortedByDescending { it.amount }
  }

  private fun lastThree(input: Input) = (1L..3L).map { input.month.minusMonths(it) }

  private fun averageMonthlySpend(input: Input): Long {
    val values = lastThree(input).map { monthSpend(input, it, 31) }.filter { it > 0 }
    return if (values.isEmpty()) 0 else values.average().toLong()
  }

  private fun averageMonthlyIncome(input: Input): Double {
    val months = (0L..2L).map { input.month.minusMonths(it) }
    val values = months.map { m ->
      input.transactions.filter { it.type == TransactionType.INCOME && YearMonth.from(dateOf(it, input.zone)) == m && !dateOf(it, input.zone).isAfter(input.asOf) }
        .sumOf { it.amount }
    }.filter { it > 0 }
    return if (values.isEmpty()) 0.0 else values.average()
  }

  /** Emergency-account balance ÷ average monthly spending of the last 3 months (same as the 살림 점수). */
  fun emergencyMonths(input: Input): Double? {
    val picked = input.accounts.filter { it.id in input.emergencyAccountIds && !it.isDebt }
    if (picked.isEmpty()) return null
    val months = (0L..2L).map { input.month.minusMonths(it) }
    val spend = months.map { m ->
      input.transactions.filter { YearMonth.from(dateOf(it, input.zone)) == m && !dateOf(it, input.zone).isAfter(input.asOf) }.sumOf { it.spending }.coerceAtLeast(0)
    }.filter { it > 0 }
    if (spend.isEmpty()) return null
    return picked.sumOf { it.balance }.coerceAtLeast(0) / spend.average()
  }

  private fun won(v: Long) = com.moneyflow.ui.common.formatManWon(v)
  private fun pct(x: Double) = "${(x * 100).roundToInt()}%"
  private fun one(x: Double) = "%.1f".format(abs(x))
}
