package com.moneyflow

import com.moneyflow.ui.settings.CheckResult
import com.moneyflow.ui.settings.FeatureChecks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V214FeatureCheckTest {
  private fun key(id: String) = FeatureChecks.all.first { it.id == id }.key

  @Test fun reportAndStorage() {
    val results = mapOf(key("receipt") to CheckResult(true), key("kb_login") to CheckResult(false, "여전히\t가려짐\n"))
    val back = FeatureChecks.decode(FeatureChecks.encode(results))
    assertEquals(true, back[key("receipt")]?.ok)
    assertEquals("여전히 가려짐 ", back[key("kb_login")]?.note)
    val report = FeatureChecks.report(FeatureChecks.visible(true), back, "3.2.1")
    assertTrue(report.startsWith("머니플로우 3.2.1 확인 결과"))
    assertTrue(report.contains("✅ 영수증 사진으로 입력"))
    assertTrue(report.contains("⚠ KB국민카드 로그인 — 여전히 가려짐"))
    assertTrue(report.contains("⬜ 포인트 모아보기"))
  }

  /** 3.2.1: an answer belongs to the item's version; an updated item starts unanswered. */
  @Test fun oldAnswersDontCarryOver() {
    val old = mapOf("kb_login@3.0.1" to CheckResult(false, "안 올라와요"), "kb_login" to CheckResult(false, "옛날"))
    assertTrue(FeatureChecks.report(FeatureChecks.visible(true), old, "3.2.1").contains("⬜ KB국민카드 로그인"))
  }

  /** Only checks still waiting for a test are listed (finished ones were removed). */
  @Test fun onlyPendingChecksAreListed() {
    val ids = FeatureChecks.all.map { it.id }
    listOf("bill", "swipe_delete", "capture", "capture_no_account", "weekly_report", "shop_orders", "security_pin").forEach { assertTrue(it, it !in ids) }
    assertTrue("receipt" in ids && "benefit_search" in ids)
  }

  @Test fun basicEditionHidesAutoCaptureOnlyChecks() {
    assertEquals(FeatureChecks.all.filter { !it.fullOnly }, FeatureChecks.visible(false))
    assertEquals(FeatureChecks.all.size, FeatureChecks.visible(true).size)
  }
}
