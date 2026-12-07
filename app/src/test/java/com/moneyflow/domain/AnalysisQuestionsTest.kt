package com.moneyflow.domain

import com.moneyflow.ai.AnalysisWriter
import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.CardProfileEntity
import com.moneyflow.data.model.RecurringTransactionEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.domain.card.CardPerformanceCalculator
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** org.json needs the Android runtime: run on Robolectric. */
@RunWith(RobolectricTestRunner::class)
class AnalysisQuestionsTest {
  private val zone = ZoneId.of("Asia/Seoul")
  private val month = YearMonth.of(2026, 11)
  private val today = LocalDate.of(2026, 11, 20)
  private var nextId = 1L

  private fun at(day: Int, m: YearMonth = month) = m.atDay(day).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
  private fun tx(type: TransactionType, amount: Long, day: Int, m: YearMonth = month, category: String = "식비", memo: String = "", account: Long = 1) =
    TransactionEntity(id = nextId++, type = type, amount = amount, category = category, accountId = account, timestamp = at(day, m), memo = memo)

  private val accounts = listOf(
    AccountEntity(id = 1, name = "생활비 통장", bankName = "", accountType = AccountType.BANK, balance = 3_580_000),
    AccountEntity(id = 3, name = "신한카드", bankName = "", accountType = AccountType.CREDIT_CARD, balance = 0)
  )

  private fun input(
    txs: List<TransactionEntity>,
    budget: Long = 2_000_000,
    recurring: List<RecurringTransactionEntity> = emptyList(),
    emergency: Set<Long> = emptySet(),
    day: LocalDate = today,
    cards: List<com.moneyflow.domain.card.CardStatus> = emptyList()
  ) = AnalysisQuestions.Input(day, month, txs, accounts, recurring, cards, budget, emergency, zone)

  // ---- ranking ----
  private fun signals(pace: Double? = 0.9, day: Int = 15, card: Boolean = false, emergency: Double? = 2.0, current: Boolean = true) =
    AnalysisSignals(pace, day, 30, current, card, emergency)

  @Test fun rankHighPacePicksWhy() {
    val r = AnalysisQuestions.rank(signals(pace = 1.3))
    assertEquals(listOf(AnalysisQuestion.WHY_SPENT), r.highlighted)
    assertEquals(3, r.others.size)
  }

  @Test fun rankMonthEndPicksNextMonthAndAtMostTwo() {
    val r = AnalysisQuestions.rank(signals(pace = 1.2, day = 27, card = true, emergency = 0.5))
    assertEquals(listOf(AnalysisQuestion.WHY_SPENT, AnalysisQuestion.NEXT_MONTH), r.highlighted)
    assertEquals(2, r.others.size)
    assertTrue(AnalysisQuestions.rank(signals(day = 2)).highlighted.contains(AnalysisQuestion.NEXT_MONTH))
  }

  @Test fun rankCardAndEmergency() {
    assertEquals(listOf(AnalysisQuestion.CARDS, AnalysisQuestion.HOUSEHOLD), AnalysisQuestions.rank(signals(card = true, emergency = 0.4)).highlighted)
  }

  @Test fun rankDefaultsWhenNothingStandsOut() {
    assertEquals(listOf(AnalysisQuestion.WHY_SPENT), AnalysisQuestions.rank(signals()).highlighted)
    assertEquals(listOf(AnalysisQuestion.HOUSEHOLD), AnalysisQuestions.rank(signals(pace = null, current = false)).highlighted)
  }

  // ---- answers ----
  @Test fun whySpentFindsIncreasesAndBigExpense() {
    val txs = listOf(
      tx(TransactionType.EXPENSE, 100_000, 5, month.minusMonths(1), "식비"),
      tx(TransactionType.EXPENSE, 50_000, 6, month.minusMonths(1), "카페/간식"),
      tx(TransactionType.EXPENSE, 180_000, 5, category = "식비"),
      tx(TransactionType.EXPENSE, 30_000, 6, category = "카페/간식"),
      tx(TransactionType.EXPENSE, 20_000, 7, category = "교통"),
      tx(TransactionType.EXPENSE, 900_000, 8, category = "쇼핑", memo = "냉장고")
    )
    val a = AnalysisQuestions.answer(AnalysisQuestion.WHY_SPENT, input(txs))
    assertTrue(a.lines[0], a.lines[0].contains("더 썼어요"))
    assertTrue(a.lines.any { it.contains("쇼핑") })
    assertTrue(a.lines.any { it.contains("냉장고") })
    assertTrue(a.lines.size in 2..4)
    assertTrue(a.action is AnalysisAction.Budget)
  }

  @Test fun nextMonthSubtractsRecurringAndInstallments() {
    val rec = RecurringTransactionEntity(id = 1, title = "관리비", type = TransactionType.EXPENSE, amount = 300_000, category = "주거/통신", dayOfMonth = 25, accountId = 1, accountName = "생활비 통장")
    val salary = rec.copy(id = 2, type = TransactionType.INCOME, amount = 3_000_000)
    val txs = listOf(tx(TransactionType.EXPENSE, 100_000, 3, month.plusMonths(1), "쇼핑", memo = "냉장고 (할부 2/3)"))
    val a = AnalysisQuestions.answer(AnalysisQuestion.NEXT_MONTH, input(txs, recurring = listOf(rec, salary)))
    assertEquals(400_000L, a.facts.getLong("fixedCosts") + a.facts.getLong("installments"))
    assertEquals(1_600_000L, a.facts.getLong("free"))
    assertTrue(a.lines[0].contains("12월"))
  }

  @Test fun cardsWithoutTargetsSuggestsSettingOne() {
    val a = AnalysisQuestions.answer(AnalysisQuestion.CARDS, input(emptyList()))
    assertTrue(a.lines[0].contains("실적 목표"))
    assertEquals(3L, (a.action as AnalysisAction.Card).accountId)
  }

  @Test fun cardsReportsShortageAndDaysLeft() {
    val calc = CardPerformanceCalculator(zone)
    val txs = listOf(tx(TransactionType.EXPENSE, 270_000, 5, account = 3))
    val status = calc.status(CardProfileEntity(3, 300_000), emptyList(), txs, today)
    val a = AnalysisQuestions.answer(AnalysisQuestion.CARDS, input(txs, cards = listOf(status)))
    assertTrue(a.lines[0].contains("1장 중 0장"))
    assertTrue(a.lines[1], a.lines[1].contains("신한카드") && a.lines[1].contains("3만원"))
    // 11 days left on the 20th: not yet "soon"; on the 22nd (9 days left) it is.
    assertFalse(AnalysisQuestions.signals(input(txs, cards = listOf(status))).cardShortSoon)
    val later = LocalDate.of(2026, 11, 22)
    val laterStatus = calc.status(CardProfileEntity(3, 300_000), emptyList(), txs, later)
    assertTrue(AnalysisQuestions.signals(input(txs, cards = listOf(laterStatus), day = later)).cardShortSoon)
  }

  @Test fun householdEmergencyMonths() {
    val txs = listOf(
      tx(TransactionType.INCOME, 3_000_000, 10, category = "급여"),
      tx(TransactionType.EXPENSE, 1_790_000, 12)
    )
    val a = AnalysisQuestions.answer(AnalysisQuestion.HOUSEHOLD, input(txs, emergency = setOf(1)))
    assertTrue(a.lines[0], a.lines[0].contains("2.0개월"))
    val none = AnalysisQuestions.answer(AnalysisQuestion.HOUSEHOLD, input(txs))
    assertTrue(none.lines[0].contains("비상금 통장을 고르면"))
    assertNull(AnalysisQuestions.emergencyMonths(input(txs)))
  }

  @Test fun factsNeverCarryMerchantsOrMemos() {
    val txs = listOf(
      tx(TransactionType.EXPENSE, 100_000, 5, month.minusMonths(1), "식비", memo = "비밀식당"),
      tx(TransactionType.EXPENSE, 20_000, 5, memo = "스타벅스 강남"),
      tx(TransactionType.EXPENSE, 25_000, 6, memo = "이마트 성수"),
      tx(TransactionType.EXPENSE, 900_000, 8, category = "쇼핑", memo = "하이마트 냉장고"),
      tx(TransactionType.EXPENSE, 90_000, 3, month.plusMonths(1), "쇼핑", memo = "쿠팡 (할부 2/3)")
    )
    AnalysisQuestion.entries.forEach { q ->
      val facts = AnalysisQuestions.answer(q, input(txs, emergency = setOf(1))).facts.toString()
      listOf("비밀식당", "스타벅스", "이마트", "하이마트", "냉장고", "쿠팡", "생활비 통장", "신한카드").forEach { word ->
        assertFalse("$q facts leak '$word': $facts", facts.contains(word))
      }
    }
  }

  // ---- AI rewording ----
  private val sample get() = AnalysisQuestions.answer(AnalysisQuestion.HOUSEHOLD, input(emptyList()))

  @Test fun writerOffKeepsRuleTextLabelledAuto() = runBlocking {
    var calls = 0
    val w = AnalysisWriter({ null }, { calls++; """{"lines":["x"]}""" })
    val p = w.polish(sample, "d")
    assertFalse(p.byAi)
    assertEquals("자동 분석", p.label)
    assertEquals(sample.lines, p.lines)
    assertEquals(0, calls)
  }

  @Test fun writerUsesAiAndCaches() = runBlocking {
    var calls = 0
    val w = AnalysisWriter({ "Google Gemini" }, { calls++; """{"lines":["비상금은 아직 정하지 않았어요.","통장을 고르면 알려 드릴게요."]}""" })
    val p = w.polish(sample, "d")
    assertTrue(p.byAi)
    assertEquals("AI 분석 · Google Gemini", p.label)
    assertEquals(2, p.lines.size)
    w.polish(sample, "d")
    assertEquals(1, calls)
  }

  @Test fun writerFallsBackOnErrorTimeoutAndBadJson() = runBlocking {
    val failing = AnalysisWriter({ "Groq" }, { throw RuntimeException("boom") })
    assertFalse(failing.polish(sample, "d").byAi)
    val slow = AnalysisWriter({ "Groq" }, { delay(5_000); """{"lines":["a"]}""" }, timeoutMs = 50)
    assertFalse(slow.polish(sample, "d").byAi)
    val odd = AnalysisWriter({ "Groq" }, { """{"lines":[]}""" })
    assertFalse(odd.polish(sample, "d").byAi)
    assertEquals(sample.lines, odd.polish(sample, "d").lines)
  }

  @Test fun writerCallsAtMostThreeTimesPerDay() = runBlocking {
    var calls = 0
    val w = AnalysisWriter({ "Groq" }, { calls++; throw RuntimeException("x") })
    repeat(5) { w.polish(sample, "day1") }
    assertEquals(AnalysisWriter.MAX_CALLS_PER_DAY, calls)
  }

  @Test fun promptCarriesOnlyFacts() {
    val txs = listOf(tx(TransactionType.EXPENSE, 900_000, 8, category = "쇼핑", memo = "하이마트 냉장고"))
    val a = AnalysisQuestions.answer(AnalysisQuestion.WHY_SPENT, input(txs))
    assertFalse(AnalysisWriter.prompt(a).contains("하이마트"))
  }
}
