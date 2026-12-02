package com.moneyflow.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class AnalysisPaceTest {
  private val nov = YearMonth.of(2026, 11)
  private val today = LocalDate.of(2026, 11, 20)

  @Test fun currentMonthUnderBudget() {
    val p = AnalysisPace.compute(nov, today, 2_000_000, 1_284_300)!!
    assertEquals(1_926_450, p.projected)
    assertFalse(p.overBudget)
    assertEquals("이대로면 월말 약 192.6만원, 예산 안이에요", p.conclusion)
    assertEquals("날짜는 67% 지났고 예산은 64% 썼어요", p.detail)
  }

  @Test fun currentMonthOverBudget() {
    val p = AnalysisPace.compute(nov, today, 1_500_000, 1_284_300)!!
    assertTrue(p.overBudget)
    assertEquals("이대로면 월말 약 192.6만원, 예산을 42.6만원 넘어요", p.conclusion)
  }

  @Test fun noBudgetAndPastAndFuture() {
    assertEquals("이대로면 월말 약 192.6만원 써요", AnalysisPace.compute(nov, today, 0, 1_284_300)!!.conclusion)
    assertNull(AnalysisPace.compute(nov, today, 0, 0)!!.detail)
    val oct = AnalysisPace.compute(YearMonth.of(2026, 10), today, 2_000_000, 1_870_000)!!
    assertEquals(1_870_000, oct.projected)
    assertEquals(1f, oct.dateRatio)
    assertEquals("10월에 187만원 썼어요, 예산 안이었어요", oct.conclusion)
    assertNull(AnalysisPace.compute(YearMonth.of(2026, 12), today, 0, 0))
  }
}
