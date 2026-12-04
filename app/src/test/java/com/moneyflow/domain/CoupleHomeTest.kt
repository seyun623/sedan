package com.moneyflow.domain

import com.moneyflow.data.model.FamilyMemberEntity
import com.moneyflow.data.model.FamilyTransactionEntity
import com.moneyflow.data.model.MoneyOwner
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CoupleHomeTest {
  private val zone = ZoneId.of("Asia/Seoul")
  private fun mine(amount: Long, owner: MoneyOwner = MoneyOwner.SHARED, excluded: Boolean = false, type: TransactionType = TransactionType.EXPENSE) =
    TransactionEntity(accountId = 1, type = type, amount = amount, category = "식비", timestamp = 0L, memo = "", owner = owner, isExcludedFromBudget = excluded)
  private fun theirs(amount: Long, memberId: Long = 7, excluded: Boolean = false, type: TransactionType = TransactionType.EXPENSE) =
    FamilyTransactionEntity(memberId = memberId, type = type, amount = amount, category = "식비", timestamp = 0L, memo = "", isExcludedFromBudget = excluded)
  private val wife = FamilyMemberEntity(id = 7, name = "지수", deviceId = "d", backupCreatedAt = 1_000L, importedAt = 2_000L)

  @Test fun noPartnerMeansNull() {
    assertNull(CoupleHome.summarize(listOf(mine(10_000)), emptyList(), emptyList(), 2_000_000, 0))
  }

  @Test fun sumsBothAndSkipsMyPersonalMoney() {
    val s = CoupleHome.summarize(
      listOf(mine(100_000), mine(50_000, owner = MoneyOwner.PERSONAL), mine(30_000, excluded = true)),
      listOf(theirs(70_000), theirs(20_000, excluded = true), theirs(5_000, type = TransactionType.REFUND), theirs(99_000, memberId = 99)),
      listOf(wife), 2_000_000, 0
    )!!
    // 100,000 + 30,000 (excluded still spent) + 70,000 + 20,000 − 5,000; member 99 ignored; 내 돈 skipped.
    assertEquals(215_000L, s.expense)
    assertEquals(165_000L, s.budgetExpense)
    assertEquals(2_000_000L, s.budget)
    assertEquals(false, s.usesFamilyBudget)
    assertEquals(listOf("지수"), s.partnerNames)
  }

  @Test fun familyBudgetWins() {
    val s = CoupleHome.summarize(listOf(mine(10_000)), listOf(theirs(10_000)), listOf(wife), 2_000_000, 3_000_000)!!
    assertTrue(s.usesFamilyBudget)
    assertEquals(3_000_000L, s.budget)
    assertEquals(2_980_000L, s.remaining)
  }

  @Test fun freshnessLabel() {
    val today = LocalDate.of(2026, 12, 3)
    val yesterday3pm = today.minusDays(1).atTime(15, 0).atZone(zone).toInstant().toEpochMilli()
    assertEquals("지수 기록 · 어제 오후 3시 기준", CoupleHome.freshness(listOf("지수"), yesterday3pm, today, zone))
    val todayMorning = today.atTime(0, 30).atZone(zone).toInstant().toEpochMilli()
    assertEquals("지수 기록 · 오늘 오전 12시 기준", CoupleHome.freshness(listOf("지수"), todayMorning, today, zone))
    assertNull(CoupleHome.freshness(emptyList(), yesterday3pm, today, zone))
  }
}
