package com.moneyflow

import com.moneyflow.ui.settings.CheckResult
import com.moneyflow.ui.settings.FeatureChecks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V214FeatureCheckTest {
  private fun key(id: String) = FeatureChecks.all.first { it.id == id }.key

  @Test fun reportAndStorage() {
    val results = mapOf(key("benefit_search") to CheckResult(true), key("bc_members") to CheckResult(false, "여전히\t가려짐\n"))
    val back = FeatureChecks.decode(FeatureChecks.encode(results))
    assertEquals(true, back[key("benefit_search")]?.ok)
    assertEquals("여전히 가려짐 ", back[key("bc_members")]?.note)
    val report = FeatureChecks.report(FeatureChecks.visible(true), back, "3.2.3")
    assertTrue(report.startsWith("머니플로우 3.2.3 확인 결과"))
    assertTrue(report.contains("✅ 카드 혜택 자동 찾기"))
    assertTrue(report.contains("⚠ 우리·농협·IBK → BC카드로 가져오기 — 여전히 가려짐"))
    assertTrue(report.lines().size == FeatureChecks.visible(true).size + 1)
  }

  /** 3.2.1: an answer belongs to the item's version; an updated item starts unanswered. */
  @Test fun oldAnswersDontCarryOver() {
    val old = mapOf("bc_members@3.0.1" to CheckResult(false, "안 올라와요"), "bc_members" to CheckResult(false, "옛날"))
    assertTrue(FeatureChecks.report(FeatureChecks.visible(true), old, "3.2.3").contains("⬜ 우리·농협·IBK → BC카드로 가져오기"))
  }

  /** Only checks still waiting for a test are listed (finished ones were removed). */
  @Test fun onlyPendingChecksAreListed() {
    val ids = FeatureChecks.all.map { it.id }
    listOf("bill", "swipe_delete", "capture", "capture_no_account", "weekly_report", "shop_orders", "security_pin", "kb_login", "backup_ai").forEach { assertTrue(it, it !in ids) }
    assertTrue("bc_members" in ids && "benefit_search" in ids)
  }

  @Test fun basicEditionHidesAutoCaptureOnlyChecks() {
    assertEquals(FeatureChecks.all.filter { !it.fullOnly }, FeatureChecks.visible(false))
    assertEquals(FeatureChecks.all.size, FeatureChecks.visible(true).size)
  }
}
