package com.moneyflow.ui.home

import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.RecurringTransactionEntity
import com.moneyflow.data.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class UpcomingTest {
  private val today = LocalDate.of(2026, 11, 20)

  @Test fun onlyWithinSevenDays() {
    val accounts = listOf(
      AccountEntity(id = 1, name = "신한카드", bankName = "", accountType = AccountType.CREDIT_CARD, balance = 354_000, isDebt = true, paymentDay = 25),
      AccountEntity(id = 2, name = "우리카드", bankName = "", accountType = AccountType.CREDIT_CARD, balance = 353_000, isDebt = true, paymentDay = 14)
    )
    val recurring = listOf(
      RecurringTransactionEntity(id = 1, title = "넷플릭스", type = TransactionType.EXPENSE, amount = 13_500, category = "구독", dayOfMonth = 27, accountId = 1, accountName = ""),
      RecurringTransactionEntity(id = 2, title = "월급", type = TransactionType.INCOME, amount = 3_450_000, category = "급여", dayOfMonth = 22, accountId = 1, accountName = ""),
      RecurringTransactionEntity(id = 3, title = "관리비", type = TransactionType.EXPENSE, amount = 200_000, category = "주거", dayOfMonth = 5, accountId = 1, accountName = "")
    )
    val items = upcomingWithin7Days(today, accounts, recurring)
    assertEquals(listOf("신한카드 결제", "넷플릭스"), items.map { it.title })
    assertEquals(listOf(5, 7), items.map { it.daysLeft })
  }

  @Test fun alreadyRecordedThisMonthMovesToNextMonth() {
    val r = RecurringTransactionEntity(id = 1, title = "보험", type = TransactionType.EXPENSE, amount = 50_000, category = "보험", dayOfMonth = 20, accountId = 1, accountName = "", lastExecutedMonth = "2026-11")
    assertEquals(emptyList<UpcomingItem>(), upcomingWithin7Days(today, emptyList(), listOf(r)))
  }
}
