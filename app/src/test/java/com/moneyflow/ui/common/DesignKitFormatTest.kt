package com.moneyflow.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class DesignKitFormatTest {
  @Test fun amountNumber() {
    assertEquals("1,284,300", formatAmountNumber(1_284_300))
    assertEquals("+3,450,000", formatAmountNumber(3_450_000, signed = true))
    assertEquals("−9,460", formatAmountNumber(-9_460, signed = true))
    assertEquals("0", formatAmountNumber(0, signed = true))
  }

  @Test fun manWon() {
    assertEquals("9,800원", formatManWon(9_800))
    assertEquals("128.4만원", formatManWon(1_284_300))
    assertEquals("345만원", formatManWon(3_450_000))
    assertEquals("1,986만원", formatManWon(19_860_000))
    assertEquals("−71.5만원", formatManWon(-715_700))
    assertEquals("10만원", formatManWon(100_350))
  }

  @Test fun keepWordsJoinsLettersButNotSpaces() {
    val out = keepWords("늘려도 점수")
    assertEquals("늘\u2060려\u2060도 점\u2060수", out)
    assertEquals("늘려도 점수", out.replace("\u2060", ""))
  }
}
