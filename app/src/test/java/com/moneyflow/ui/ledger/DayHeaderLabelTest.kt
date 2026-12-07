package com.moneyflow.ui.ledger

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DayHeaderLabelTest {
  private val today = LocalDate.of(2026, 11, 20) // 금요일

  @Test fun todayYesterdayAndOther() {
    assertEquals("20일 오늘 · 금요일", dayHeaderLabel(today, today))
    assertEquals("19일 어제 · 목요일", dayHeaderLabel(today.minusDays(1), today))
    assertEquals("17일 화요일", dayHeaderLabel(today.minusDays(3), today))
  }

  @Test fun otherMonthShowsMonth() {
    assertEquals("10월 31일 토요일", dayHeaderLabel(LocalDate.of(2026, 10, 31), today))
  }
}
