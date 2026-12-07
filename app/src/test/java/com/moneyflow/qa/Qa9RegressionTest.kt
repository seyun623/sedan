package com.moneyflow.qa

import com.moneyflow.data.model.RecurringTransactionEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType
import com.moneyflow.domain.RecurringDetector
import com.moneyflow.domain.alerts.BillReminders
import com.moneyflow.domain.alerts.SentAlertKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** QA 9회차: 정기결제 찾기 정확도, 알림 키 보관, 하루 건너뛴 고정 거래 알림. */
class Qa9RegressionTest {
  private val zone = ZoneId.of("Asia/Seoul")
  private val detector = RecurringDetector(zone)
  private var id = 0L

  private fun tx(date: LocalDate, memo: String, amount: Long, category: String = "문화/여가") = TransactionEntity(
    id = ++id, type = TransactionType.EXPENSE, amount = amount, category = category, accountId = 1,
    timestamp = date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli(), memo = memo, source = TransactionSource.MANUAL
  )

  private fun detect(txs: List<TransactionEntity>, today: LocalDate) = detector.detect(txs, emptyList(), emptySet(), today)

  @Test fun scatteredMonthsAreNotMonthly() {
    // 1·3·6월에만 있던 결제: 매달 결제가 아님.
    val txs = listOf(1, 3, 6).map { tx(LocalDate.of(2026, it, 10), "필라테스", 80_000) }
    assertTrue(detect(txs, LocalDate.of(2026, 6, 20)).isEmpty())
    // 격월(1·3·5월)도 아님.
    val bimonthly = listOf(1, 3, 5).map { tx(LocalDate.of(2026, it, 10), "정수기", 30_000) }
    assertTrue(detect(bimonthly, LocalDate.of(2026, 5, 20)).isEmpty())
  }

  @Test fun monthEndDriftIsMonthly() {
    // 31일 → 1일 → 30일: 날짜 숫자는 크게 다르지만 간격은 한 달.
    val txs = listOf(LocalDate.of(2026, 8, 31), LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 30), LocalDate.of(2026, 11, 30))
      .map { tx(it, "관리비", 150_000, "주거/통신") }
    val s = detect(txs, LocalDate.of(2026, 12, 5)).single()
    assertEquals(4, s.months)
    assertTrue("day ${s.dayOfMonth}", s.dayOfMonth >= 28 || s.dayOfMonth <= 2)
  }

  @Test fun oneSkippedMonthAndOnePriceChangeAreAllowed() {
    // 9월을 빼먹고(7·8·10·11월) 값이 9,900 → 13,900으로 한 번 오른 구독료.
    val txs = listOf(
      tx(LocalDate.of(2026, 7, 5), "음악 구독", 9_900), tx(LocalDate.of(2026, 8, 5), "음악 구독", 9_900),
      tx(LocalDate.of(2026, 10, 5), "음악 구독", 12_900), tx(LocalDate.of(2026, 11, 5), "음악 구독", 12_900)
    )
    val s = detect(txs, LocalDate.of(2026, 11, 20)).single()
    assertEquals(12_900, s.amount)
    // Amounts that keep jumping around are still not a 고정 거래.
    val bouncing = listOf(30_000L, 52_000, 31_000, 50_000).mapIndexed { i, a -> tx(LocalDate.of(2026, 8 + i, 20), "가스요금", a) }
    assertTrue(detect(bouncing, LocalDate.of(2026, 11, 25)).isEmpty())
  }

  @Test fun frequentSameShopIsNotMonthly() {
    val txs = (0 until 16).map { tx(LocalDate.of(2026, 8, 3).plusDays(it * 7L), "편의점", 4_500, "식비") }
    assertTrue(detect(txs, LocalDate.of(2026, 11, 25)).isEmpty())
  }

  @Test fun sentAlertKeysAreKeptByAgeNotCount() {
    val today = LocalDate.of(2026, 12, 6)
    // 300 keys from this month would have pushed earlier ones out under the old 200 cap.
    val thisMonth = (1..300).map { "budget|2026-12|cat|분류$it" }
    val old = "bill|card|1|2026-06-14"
    val recent = "bill|card|1|2026-11-14"
    val noDate = "short|1|p"
    val kept = SentAlertKeys.prune(listOf(old, recent, noDate) + thisMonth, today)
    assertTrue(recent in kept && noDate in kept && thisMonth.all { it in kept })
    assertTrue(old !in kept)
    assertEquals(LocalDate.of(2026, 12, 31), SentAlertKeys.dateOf("summary|2026-12"))
  }

  @Test fun recurringAlertCatchesUpOnTheDayWhenTheDayBeforeWasSkipped() {
    val rent = RecurringTransactionEntity(id = 3, title = "월세", type = TransactionType.EXPENSE, amount = 700_000, category = "주거/통신",
      dayOfMonth = 25, accountId = 1, accountName = "생활비 통장", lastExecutedMonth = "2026-10")
    val onTheDay = BillReminders.due(LocalDate.of(2026, 11, 25), emptyList(), listOf(rent), emptySet()).single()
    assertTrue(onTheDay.title.startsWith("오늘"))
    // Already reminded the day before: same key, nothing more on the day.
    val dayBefore = BillReminders.due(LocalDate.of(2026, 11, 24), emptyList(), listOf(rent), emptySet()).single()
    assertEquals(dayBefore.key, onTheDay.key)
    assertTrue(BillReminders.due(LocalDate.of(2026, 11, 25), emptyList(), listOf(rent), setOf(dayBefore.key)).isEmpty())
  }
}
