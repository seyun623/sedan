package com.moneyflow.domain.alerts

import com.moneyflow.data.repository.MonthBudget
import com.moneyflow.util.Formatters
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class ReminderChannel(val id: String, val label: String) {
  BUDGET("budget_alerts", "예산 알림"),
  BACKUP("backup_alerts", "백업 알림"),
  CARD("card_alerts", "카드 실적·혜택 알림"),
  CAPTURE("capture_alerts", "결제 확인 알림"),
  BILL("bill_alerts", "결제일 미리 알림"),
  RECEIPT("receipt_alerts", "영수증 자동 인식")
}

/** A notification to show. [key] makes sure each one is sent once. */
data class Reminder(val key: String, val channel: ReminderChannel, val title: String, val text: String)

/** Budget 80% / 100% alerts and the monthly summary (pure, testable). */
object BudgetReminders {
  private val LEVELS = listOf(100, 80)

  /**
   * @param spent budget expense of [month] so far (excluded-from-budget items not counted)
   * @param categorySpent the same by category
   */
  fun due(month: YearMonth, budget: MonthBudget, spent: Long, categorySpent: Map<String, Long>, sent: Set<String>): List<Reminder> {
    val out = mutableListOf<Reminder>()
    val label = "${month.monthValue}월"
    if (budget.total > 0) {
      // Only the highest level reached; lower levels are marked as sent with it.
      LEVELS.firstOrNull { spent * 100 >= budget.total * it }?.let { level ->
        val key = "budget|$month|$level"
        if (key !in sent) {
          out += Reminder(
            key, ReminderChannel.BUDGET,
            if (level >= 100) "$label 예산을 넘었어요" else "$label 예산의 ${level}%를 썼어요",
            if (level >= 100) "예산 ${Formatters.formatCurrency(budget.total)}보다 ${Formatters.formatCurrency(spent - budget.total)} 더 썼어요."
            else "${Formatters.formatCurrency(spent)} / ${Formatters.formatCurrency(budget.total)} · ${Formatters.formatCurrency(budget.total - spent)} 남았어요."
          )
        }
      }
    }
    budget.categoryLimits.forEach { (category, limit) ->
      val used = categorySpent[category] ?: 0L
      val key = "budget|$month|cat|$category"
      if (limit > 0 && used > limit && key !in sent) {
        out += Reminder(key, ReminderChannel.BUDGET, "$label $category 예산을 넘었어요",
          "${Formatters.formatCurrency(used)} / ${Formatters.formatCurrency(limit)}")
      }
    }
    return out
  }

  /** Keys to mark as sent together with [r] (a 100% alert also covers 80%). */
  /** 가족 공동 예산 (2.21): everyone's spending against the family budget, 80% and 100%. */
  fun family(month: YearMonth, familyBudget: Long, spent: Long, sent: Set<String>): Reminder? {
    if (familyBudget <= 0) return null
    val level = LEVELS.firstOrNull { spent * 100 >= familyBudget * it } ?: return null
    val key = "family|$month|$level"
    if (key in sent) return null
    val label = "${month.monthValue}월"
    return Reminder(
      key, ReminderChannel.BUDGET,
      if (level >= 100) "$label 가족 예산을 넘었어요" else "$label 가족 예산의 ${level}%를 썼어요",
      if (level >= 100) "가족 예산 ${Formatters.formatCurrency(familyBudget)}보다 ${Formatters.formatCurrency(spent - familyBudget)} 더 썼어요."
      else "가족 합계 ${Formatters.formatCurrency(spent)} / ${Formatters.formatCurrency(familyBudget)} · ${Formatters.formatCurrency(familyBudget - spent)} 남았어요."
    )
  }

  fun alsoCovers(r: Reminder): List<String> =
    if (r.key.endsWith("|100") && r.key.count { it == '|' } == 2) listOf(r.key.removeSuffix("|100") + "|80") else emptyList()

  /** Summary of last month, sent once during the first 3 days of a month. */
  fun monthlySummary(
    today: LocalDate,
    income: Long,
    expense: Long,
    budgetTotal: Long,
    topCategory: Pair<String, Long>?,
    previousExpense: Long?,
    sent: Set<String>,
    /** Spending that counts toward the budget (items marked "예산 제외" left out). */
    budgetExpense: Long = expense
  ): Reminder? {
    if (today.dayOfMonth > 3) return null
    val last = YearMonth.from(today).minusMonths(1)
    val key = "summary|$last"
    if (key in sent || (income == 0L && expense == 0L)) return null
    val text = buildList {
      add("지출 ${Formatters.formatCurrency(expense)} · 수입 ${Formatters.formatCurrency(income)}")
      if (budgetTotal > 0) add("예산 대비 ${budgetExpense * 100 / budgetTotal}%")
      previousExpense?.takeIf { it > 0 }?.let { prev ->
        val diff = expense - prev
        add(if (diff >= 0) "전달보다 ${Formatters.formatCurrency(diff)} 더 씀" else "전달보다 ${Formatters.formatCurrency(-diff)} 덜 씀")
      }
      topCategory?.let { add("가장 많이 쓴 곳: ${it.first} ${Formatters.formatCurrency(it.second)}") }
    }.joinToString("\n")
    return Reminder(key, ReminderChannel.BUDGET, "${last.monthValue}월 가계부 요약", text)
  }
}

/**
 * 주간 소비 리포트 (2.19): on Monday (or by Wednesday if the phone was off), last week's spending
 * (Mon–Sun) against the average of the 4 weeks before, the top category and the biggest payment.
 */
object WeeklyReport {
  /** Monday of the week before [today]'s week. */
  fun lastWeekStart(today: LocalDate): LocalDate =
    today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)).minusWeeks(1)

  /**
   * @param weekExpense last week's spending
   * @param earlierWeeks spending of each of the 4 weeks before (only weeks the ledger already covered)
   */
  fun due(
    today: LocalDate,
    weekExpense: Long,
    earlierWeeks: List<Long>,
    topCategory: Pair<String, Long>?,
    biggest: Pair<String, Long>?,
    sent: Set<String>,
    /** Everyone's spending last week, when family records are combined (2.21). */
    familyWeek: Long? = null
  ): Reminder? {
    if (today.dayOfWeek.value > 3) return null
    val start = lastWeekStart(today)
    val key = "weekly|$start"
    if (key in sent) return null
    if (weekExpense <= 0 && earlierWeeks.all { it <= 0 }) return null
    val end = start.plusDays(6)
    val average = earlierWeeks.filter { it > 0 }.takeIf { it.isNotEmpty() }?.average()?.toLong()
    val compare = average?.let { avg ->
      val pct = Math.round((weekExpense - avg) * 100.0 / avg)
      when {
        pct >= 5 -> ", 평소보다 ${pct}% 많아요"
        pct <= -5 -> ", 평소보다 ${-pct}% 적어요"
        else -> ", 평소와 비슷해요"
      }
    }.orEmpty()
    val text = buildList {
      add("지난주 ${Formatters.formatCurrency(weekExpense)} 썼어요$compare")
      if (average != null) add("최근 4주 평균 ${Formatters.formatCurrency(average)}")
      topCategory?.takeIf { it.second > 0 }?.let { add("가장 많이 쓴 곳: ${it.first} ${Formatters.formatCurrency(it.second)}") }
      biggest?.takeIf { it.second > 0 }?.let { add("가장 큰 지출: ${it.first} ${Formatters.formatCurrency(it.second)}") }
      familyWeek?.takeIf { it > 0 }?.let { add("가족 전체 ${Formatters.formatCurrency(it)}") }
    }.joinToString("\n")
    return Reminder(key, ReminderChannel.BUDGET, "주간 소비 리포트 (${start.monthValue}.${start.dayOfMonth}~${end.monthValue}.${end.dayOfMonth})", text)
  }
}

/** Card payment day (3 days before) and recurring payments (the day before), pure and testable. */
object BillReminders {
  const val CARD_DAYS_BEFORE = 3L
  const val RECURRING_DAYS_BEFORE = 1L
  /** A typed-in payment day this close after the card company's past due date is that same bill. */
  const val SAME_BILL_DAYS = 10L

  /** The next date with day [day] (clamped to the month's length) on or after [from]. */
  fun nextDate(from: LocalDate, day: Int): LocalDate {
    fun inMonth(m: YearMonth) = m.atDay(day.coerceIn(1, m.lengthOfMonth()))
    val thisMonth = inMonth(YearMonth.from(from))
    return if (!thisMonth.isBefore(from)) thisMonth else inMonth(YearMonth.from(from).plusMonths(1))
  }

  fun due(
    today: LocalDate,
    accounts: List<com.moneyflow.data.model.AccountEntity>,
    recurring: List<com.moneyflow.data.model.RecurringTransactionEntity>,
    sent: Set<String>,
    /** Bills read from the card company (amount and date to pay). */
    bills: Map<Long, com.moneyflow.domain.card.CardBill> = emptyMap()
  ): List<Reminder> {
    val out = mutableListOf<Reminder>()
    accounts.forEach { a ->
      val bill = bills[a.id]?.takeIf { b -> b.dueDate?.let { !it.isBefore(today) } == true }
      // The card company's own date wins over the day typed in (it moves on weekends and holidays).
      val date = bill?.dueDate ?: a.paymentDay.takeIf { it in 1..31 }?.let { nextDate(today, it) } ?: return@forEach
      // This month's bill was already due on the card company's (earlier) date: the typed-in day a
      // few days later is the same bill, not a new one.
      val paid = bills[a.id]?.dueDate?.takeIf { bill == null && it.isBefore(today) }
      if (paid != null && ChronoUnit.DAYS.between(paid, date) <= SAME_BILL_DAYS) return@forEach
      val days = ChronoUnit.DAYS.between(today, date)
      val key = "bill|card|${a.id}|$date"
      if (days in 0..CARD_DAYS_BEFORE && key !in sent) {
        val label = if (a.accountType == com.moneyflow.data.model.AccountType.LOAN) "상환일" else "결제일"
        val whenText = if (days == 0L) "오늘" else "${days}일 뒤(${date.monthValue}/${date.dayOfMonth})"
        out += Reminder(key, ReminderChannel.BILL, "${a.name} $label${if (days == 0L) "이에요" else "이 다가와요"}",
          "$whenText ${label}이에요." + when {
            bill != null -> " 결제하실 금액 ${Formatters.formatCurrency(bill.amount)} (${bill.source} 기준). 통장 잔액을 확인해 주세요."
            a.isDebt && a.balance > 0 -> " 지금까지 ${if (label == "상환일") "남은 금액" else "카드 사용 잔액(할부 포함)"} ${Formatters.formatCurrency(a.balance)}"
            else -> ""
          })
      }
    }
    recurring.filter { it.isActive && it.type != com.moneyflow.data.model.TransactionType.INCOME }.forEach { r ->
      val date = nextDate(today, r.dayOfMonth)
      val dateMonth = YearMonth.from(date).toString()
      if (r.lastExecutedMonth != null && r.lastExecutedMonth >= dateMonth) return@forEach
      if (r.startMonth.isNotEmpty() && r.startMonth > dateMonth) return@forEach
      val days = ChronoUnit.DAYS.between(today, date)
      val key = "bill|rec|${r.id}|$dateMonth"
      // Day 0 is a catch-up for a phone that skipped the day before (battery saver kept the
      // background check from running): the same key, so it is never sent twice.
      if (days in 0..RECURRING_DAYS_BEFORE && key !in sent) {
        val whenText = if (days == 0L) "오늘" else "내일"
        out += Reminder(key, ReminderChannel.BILL, "$whenText '${r.title}' ${Formatters.formatCurrency(r.amount)}이 나가요",
          "${r.accountName}에서 ${date.monthValue}/${date.dayOfMonth}에 빠져나가요. 잔액을 확인해 주세요.")
      }
    }
    return out
  }
}

/** "백업한 지 오래됐어요" (pure, testable). */
object BackupReminders {
  const val STALE_DAYS = 14L

  /**
   * @param lastBackupAt last backup (manual or automatic), 0 = never
   * @param firstUseAt earliest record in the app (no reminder before using it for a while)
   * @param autoBackupError the last automatic backup failed with this message
   */
  fun due(today: LocalDate, lastBackup: LocalDate?, firstUse: LocalDate?, autoBackupError: String?, sent: Set<String>): Reminder? {
    val weekKey = today.toEpochDay() / 7
    if (autoBackupError != null) {
      val key = "backup|error|$weekKey"
      return if (key in sent) null else Reminder(key, ReminderChannel.BACKUP, "자동 백업을 하지 못했어요",
        "$autoBackupError\n설정 → 백업 및 복원에서 확인해 주세요.")
    }
    val since = lastBackup ?: firstUse ?: return null
    val days = ChronoUnit.DAYS.between(since, today)
    if (days < STALE_DAYS) return null
    val key = "backup|stale|$weekKey"
    if (key in sent) return null
    return Reminder(
      key, ReminderChannel.BACKUP,
      if (lastBackup == null) "아직 백업한 적이 없어요" else "백업한 지 ${days}일 지났어요",
      "백업해 두면 휴대폰을 바꾸거나 잃어버려도 기록을 그대로 옮길 수 있어요. 설정 → 백업 및 복원에서 자동 백업을 켜 두면 편해요."
    )
  }
}

/** Keeps the store of sent-alert keys bounded by age instead of a plain count (pure, testable). */
object SentAlertKeys {
  const val KEEP_DAYS = 120L
  const val MAX_KEYS = 2000
  private val DATE = Regex("""\b(\d{4})-(\d{2})(?:-(\d{2}))?\b""")

  /** The latest day a key is about: its date, or the last day of its month; null if it has none. */
  fun dateOf(key: String): LocalDate? = DATE.find(key)?.let { m ->
    val ym = runCatching { YearMonth.of(m.groupValues[1].toInt(), m.groupValues[2].toInt()) }.getOrNull() ?: return null
    val d = m.groupValues[3].toIntOrNull()
    if (d != null) runCatching { ym.atDay(d) }.getOrNull() else ym.atEndOfMonth()
  }

  /** Drops keys about days more than [KEEP_DAYS] ago; keys without a date are kept (newest last). */
  fun prune(keys: Collection<String>, today: LocalDate): Set<String> {
    val cutoff = today.minusDays(KEEP_DAYS)
    val kept = keys.filter { k -> dateOf(k)?.let { !it.isBefore(cutoff) } ?: true }
    return kept.takeLast(MAX_KEYS).toCollection(LinkedHashSet())
  }
}
