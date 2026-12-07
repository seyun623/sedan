package com.moneyflow.domain

import com.moneyflow.data.model.RecurringTransactionEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** "넷플릭스 · 매달 17일쯤 · 17,000원 · 4개월" — a payment typed in every month that could be a 고정 거래. */
data class RecurringSuggestion(
  val key: String,
  val title: String,
  val type: TransactionType,
  val amount: Long,
  val dayOfMonth: Int,
  val category: String,
  val accountId: Long,
  val paymentMethod: String,
  val months: Int,
  /** This month's payment is already recorded (registering should start next month). */
  val paidThisMonth: Boolean
)

/**
 * Finds payments the user records by hand about once a month with a similar amount on a similar
 * day (pure). Auto-recorded payments (SMS, notifications, card import) are left out: they are
 * already recorded every month, and a 고정 거래 would record them twice.
 */
class RecurringDetector(private val zone: ZoneId) {

  fun detect(
    txs: List<TransactionEntity>,
    existing: List<RecurringTransactionEntity>,
    dismissed: Set<String>,
    today: LocalDate
  ): List<RecurringSuggestion> {
    val current = YearMonth.from(today)
    val from = MonthKeys.startMillis(current.minusMonths(LOOKBACK_MONTHS), zone)
    return txs.asSequence()
      .filter { it.timestamp >= from && it.source == TransactionSource.MANUAL && it.type != TransactionType.TRANSFER }
      .filter { tx -> name(tx).let { it.length >= 2 && it != norm(tx.category) } }
      .groupBy { it.type to name(it) }
      .mapNotNull { (key, list) -> suggestion(key.first, key.second, list, existing, today, current) }
      .filter { it.key !in dismissed }
      .sortedByDescending { it.months }
      .toList()
  }

  private fun suggestion(
    type: TransactionType,
    name: String,
    list: List<TransactionEntity>,
    existing: List<RecurringTransactionEntity>,
    today: LocalDate,
    current: YearMonth
  ): RecurringSuggestion? {
    val sorted = list.sortedBy { it.timestamp }
    val dates = sorted.map { MonthKeys.toLocalDate(it.timestamp, zone) }
    if (sorted.size < MIN_MONTHS) return null
    // About once a month, judged by the gaps between payments rather than the day of the month,
    // so a payment that drifts across month-end (31일 → 1일 → 30일) still counts, while one seen
    // in scattered months (1·3·6월) or every week does not. One skipped month is allowed.
    val gaps = dates.zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b) }
    val regular = gaps.count { it in REGULAR_GAP }
    val skipped = gaps.count { it in SKIPPED_GAP }
    if (regular + skipped != gaps.size || skipped > 1 || regular < MIN_MONTHS - 1) return null
    // Still going: seen within the last ~40 days.
    if (ChronoUnit.DAYS.between(dates.last(), today) > 40) return null
    // Similar amount, or one price change (구독료 인상) after which it stays the same.
    if (!similarAmounts(sorted.map { it.amount })) return null
    val day = typicalDay(dates.map { it.dayOfMonth })
    val latest = sorted.last()
    val covered = existing.any { r ->
      r.type == type && (norm(r.title) == name || norm(r.memo) == name ||
        (r.category == latest.category && kotlin.math.abs(r.amount - latest.amount) <= latest.amount / 10 &&
          kotlin.math.abs(r.dayOfMonth - day) <= 3))
    }
    if (covered) return null
    return RecurringSuggestion(
      key = "${type.name}|$name",
      title = latest.memo.substringBefore(" (").trim().take(30),
      type = type,
      amount = latest.amount,
      dayOfMonth = day,
      category = latest.category,
      accountId = latest.accountId,
      paymentMethod = latest.paymentMethod,
      months = sorted.size,
      paidThisMonth = YearMonth.from(dates.last()) == current
    )
  }

  private fun close(a: List<Long>): Boolean {
    if (a.isEmpty()) return true
    val sortedA = a.sorted()
    return sortedA.last() - sortedA.first() <= maxOf(1_000L, sortedA[sortedA.size / 2] / 10)
  }

  /** All close, or close before and after a single change of at most 35%. */
  private fun similarAmounts(chrono: List<Long>): Boolean {
    if (close(chrono)) return true
    for (k in 1 until chrono.size) {
      val before = chrono.subList(0, k); val after = chrono.subList(k, chrono.size)
      if (close(before) && close(after)) {
        val b = before.last().toDouble(); val c = after.first().toDouble()
        if (kotlin.math.abs(c - b) <= maxOf(b, c) * 0.35) return true
      }
    }
    return false
  }

  /** Median day, treating early days as after month-end when payments sit around the turn of the month. */
  private fun typicalDay(days: List<Int>): Int {
    val wraps = days.any { it >= 25 } && days.any { it <= 5 }
    val shifted = days.map { if (wraps && it <= 5) it + 31 else it }.sorted()
    val m = shifted[shifted.size / 2]
    return if (m > 31) m - 31 else m
  }

  private val TAG = Regex("#\\S+")
  private fun name(tx: TransactionEntity) = norm(tx.memo.substringBefore(" (").replace(TAG, ""))
  private fun norm(s: String) = s.replace(" ", "").lowercase()

  companion object {
    const val LOOKBACK_MONTHS = 6L
    const val MIN_MONTHS = 3
    val REGULAR_GAP = 24L..38L
    val SKIPPED_GAP = 52L..68L
  }
}
