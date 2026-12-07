package com.moneyflow.ui.a6

import com.moneyflow.data.repository.HouseholdMode
import com.moneyflow.domain.capture.CaptureLogEntry
import com.moneyflow.ui.home.onboardingNextStep
import com.moneyflow.ui.settings.CaptureSourceState
import com.moneyflow.ui.settings.captureSourceState
import com.moneyflow.ui.settings.lastRecorded
import com.moneyflow.widget.WidgetContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiA6Test {
  @Test fun onboardingSkipsInviteForSolo() {
    assertEquals(1, onboardingNextStep(0, HouseholdMode.SOLO))
    assertEquals(3, onboardingNextStep(1, HouseholdMode.SOLO))
    assertEquals(2, onboardingNextStep(1, HouseholdMode.FAMILY))
    assertEquals(2, onboardingNextStep(1, HouseholdMode.COUPLE))
  }

  private fun entry(channel: String, recorded: Boolean, time: Long) =
    CaptureLogEntry(time = time, channel = channel, source = "x", sender = "x", recorded = recorded, result = "기록됨 · $time", preview = "")

  @Test fun captureStatusComesFromRealState() {
    assertEquals(CaptureSourceState.OFF, captureSourceState(on = false, granted = true, lastRecorded = null))
    // A permission tap alone is not "recorded".
    assertEquals(CaptureSourceState.NEED_PERMISSION, captureSourceState(on = true, granted = false, lastRecorded = null))
    assertEquals(CaptureSourceState.WAITING, captureSourceState(on = true, granted = true, lastRecorded = null))
    val log = listOf(entry("알림", true, 1), entry("알림", true, 5), entry("알림", false, 9), entry("시험", true, 10))
    assertEquals(5L, lastRecorded(log, "알림")?.time)
    assertEquals(null, lastRecorded(log, "문자"))
    assertEquals(CaptureSourceState.RECORDED, captureSourceState(true, true, lastRecorded(log, "알림")))
  }

  @Test fun widgetHeadlineStates() {
    val noBudget = WidgetContent(hidden = false, today = 15_060, month = 1_284_300, monthLabel = "11월", remainingBudget = null, budgetTotal = 0)
    assertEquals("11월에 쓴 돈", noBudget.headlineLabel)
    assertEquals("예산을 정하면 남은 돈이 보여요", noBudget.headlineSub)
    assertFalse(noBudget.isOverBudget)
    val normal = noBudget.copy(remainingBudget = 715_700, budgetTotal = 2_000_000)
    assertEquals("남은 예산", normal.headlineLabel)
    assertTrue(normal.headlineText.startsWith("715,700"))
    val over = noBudget.copy(remainingBudget = -82_000, budgetTotal = 2_000_000)
    assertEquals("예산 넘음", over.headlineLabel)
    assertTrue(over.isOverBudget)
    assertTrue(over.headlineText.startsWith("82,000"))
    assertEquals("앱 잠금 중", WidgetContent(hidden = true).headlineText)
  }
}
