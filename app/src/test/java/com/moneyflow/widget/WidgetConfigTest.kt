package com.moneyflow.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetConfigTest {
  private val content = WidgetContent(
    hidden = false, today = 15_060, month = 1_284_300, monthLabel = "11월",
    remainingBudget = 715_700, budgetTotal = 2_000_000
  )

  @Test fun defaultIsRemainingTodayAndButton() {
    val c = WidgetConfig.decode(null)
    assertEquals(listOf(WidgetItem.REMAINING, WidgetItem.TODAY), c.items)
    assertTrue(c.showAddButton)
    assertFalse(c.maskAmounts)
    // Existing widgets (no config) look like 3.4: headline 남은 예산, one row 오늘 지출, button.
    val d = WidgetDisplay.build(c, content)
    assertEquals("남은 예산", d.headlineLabel)
    assertEquals(listOf("오늘 지출" to "15,060원"), d.rows)
    assertEquals(64, d.barPercent)
    assertTrue(d.showAddButton)
  }

  @Test fun encodeDecodeRoundTripAndBrokenText() {
    val c = WidgetConfig(listOf(WidgetItem.SCORE, WidgetItem.UPCOMING, WidgetItem.MONTH), showAddButton = false, maskAmounts = true)
    assertEquals(c, WidgetConfig.decode(c.encode()))
    assertEquals(WidgetConfig.DEFAULT, WidgetConfig.decode("garbage"))
    // Unknown names are dropped, duplicates removed, never more than 3.
    assertEquals(
      listOf(WidgetItem.TODAY, WidgetItem.MONTH, WidgetItem.SCORE),
      WidgetConfig.decode("items=TODAY,FOO,TODAY,MONTH,SCORE,UPCOMING;add=1;mask=0").items
    )
  }

  @Test fun toggleKeepsOrderAndMaxThree() {
    var c = WidgetConfig(items = emptyList())
    c = c.toggle(WidgetItem.MONTH).toggle(WidgetItem.TODAY).toggle(WidgetItem.SCORE)
    assertEquals(listOf(WidgetItem.MONTH, WidgetItem.TODAY, WidgetItem.SCORE), c.items)
    assertEquals(c, c.toggle(WidgetItem.UPCOMING))
    assertEquals(listOf(WidgetItem.MONTH, WidgetItem.SCORE), c.toggle(WidgetItem.TODAY).items)
  }

  @Test fun maskHidesEveryAmount() {
    val d = WidgetDisplay.build(
      WidgetConfig(listOf(WidgetItem.REMAINING, WidgetItem.MONTH, WidgetItem.UPCOMING), maskAmounts = true),
      content, upcoming = WidgetUpcoming("신한카드 결제", 354_000, 3)
    )
    assertEquals(WidgetDisplay.MASK, d.headlineText)
    assertEquals("예산의 64% 사용", d.headlineSub)
    assertEquals("이번 달 지출" to WidgetDisplay.MASK, d.rows[0])
    assertEquals("다가오는 결제" to "신한카드 결제 · 3일 뒤 · ${WidgetDisplay.MASK}", d.rows[1])
  }

  @Test fun otherHeadlinesAndStates() {
    val score = WidgetDisplay.build(WidgetConfig(listOf(WidgetItem.SCORE, WidgetItem.TODAY)), content, score = 89)
    assertEquals("89점", score.headlineText)
    assertNull(score.barPercent)
    assertEquals("숨김", WidgetDisplay.build(WidgetConfig(listOf(WidgetItem.SCORE)), content, score = 89, scoreHidden = true).headlineText)

    val none = WidgetDisplay.build(WidgetConfig(listOf(WidgetItem.UPCOMING)), content)
    assertEquals("7일 안에 나갈 결제가 없어요", none.headlineSub)
    val today = WidgetDisplay.build(WidgetConfig(listOf(WidgetItem.UPCOMING)), content, upcoming = WidgetUpcoming("통신요금", 55_000, 0))
    assertEquals("통신요금 · 오늘", today.headlineSub)

    // 예산 넘음 / 예산 없음 keep the 3.4 wording and red headline.
    val over = WidgetDisplay.build(WidgetConfig.DEFAULT, content.copy(remainingBudget = -82_000))
    assertEquals("예산 넘음", over.headlineLabel)
    assertTrue(over.headlineIsWarning)
    val noBudget = WidgetDisplay.build(WidgetConfig(listOf(WidgetItem.TODAY, WidgetItem.REMAINING)), content.copy(remainingBudget = null, budgetTotal = 0))
    assertEquals("남은 예산" to "예산 없음", noBudget.rows[0])

    // App lock hides everything whatever was chosen.
    val locked = WidgetDisplay.build(WidgetConfig(listOf(WidgetItem.SCORE, WidgetItem.MONTH)), WidgetContent(hidden = true), score = 89)
    assertEquals("앱 잠금 중", locked.headlineText)
    assertTrue(locked.rows.isEmpty())
  }
}
