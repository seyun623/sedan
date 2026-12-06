package com.moneyflow.qa

import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.domain.alerts.BillReminders
import com.moneyflow.domain.card.CardBill
import com.moneyflow.data.model.TransactionType
import com.moneyflow.domain.cardimport.TableFileReader
import com.moneyflow.domain.cardimport.TableStatementReader
import com.moneyflow.widget.WidgetContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** QA 8회차: 알림·위젯·가져오기. */
class Qa8RegressionTest {
  private val zone = ZoneId.of("Asia/Seoul")
  private val today = LocalDate.of(2026, 12, 6)

  private fun tx(id: Long, type: TransactionType, amount: Long, category: String) = TransactionEntity(
    id = id, type = type, amount = amount, category = category, accountId = 1, accountName = "카드",
    timestamp = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), memo = "m$id"
  )

  /** A refund lowers its category on the large widget instead of adding to it. */
  @Test fun widgetTopCategoriesSubtractRefunds() {
    val txs = listOf(
      tx(1, TransactionType.EXPENSE, 50_000, "쇼핑"),
      tx(2, TransactionType.REFUND, 40_000, "쇼핑"),
      tx(3, TransactionType.EXPENSE, 20_000, "식비")
    )
    val c = WidgetContent.of(txs, today, zone, budgetTotal = 0, hidden = false)
    assertEquals(listOf("식비" to 20_000L, "쇼핑" to 10_000L), c.topCategories)
  }

  /** A category fully refunded is not listed. */
  @Test fun widgetTopCategoriesSkipFullyRefunded() {
    val txs = listOf(tx(1, TransactionType.EXPENSE, 30_000, "쇼핑"), tx(2, TransactionType.REFUND, 30_000, "쇼핑"))
    assertTrue(WidgetContent.of(txs, today, zone, 0, false).topCategories.isEmpty())
  }

  /** "2026/12/01" and "26/12/02" (Excel's usual date look) were dropped from file imports. */
  @Test fun slashFullDatesAreRead() {
    val csv = """
      이용일,가맹점명,이용금액
      2026/12/01,스타벅스,"5,600"
      26/12/02,GS25,"3,500"
      2026/12/03 14:05,이마트,"12,000"
    """.trimIndent()
    val items = TableStatementReader(today).read(TableFileReader.read(csv.toByteArray(), "a.csv"), "파일").items
    assertEquals(listOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 3)), items.map { it.date })
    assertEquals(listOf(5_600L, 3_500L, 12_000L), items.map { it.amount })
    assertEquals(14, items[2].time?.hour)
  }

  /** A tab-separated bank file with "1,234,567" amounts was split at the commas. */
  @Test fun tabFileWithThousandsCommas() {
    // Three columns per line, but two big amounts (four commas) on every record line.
    val tsv = listOf(
      "거래일자\t적요\t출금액\t잔액",
      "2026.12.01\t관리비\t1,234,567\t12,345,678",
      "2026.12.02\t보험료\t3,500,000\t15,845,678",
      "2026.12.03\t카드대금\t2,100,000\t13,745,678",
      "2026.12.04\t통신비\t1,065,000\t13,680,678"
    ).joinToString("\n")
    val rows = TableFileReader.read(tsv.toByteArray(), "bank.xls")
    assertEquals(4, rows[1].size)
    val items = TableStatementReader(today).read(rows, "파일").items
    assertEquals(listOf(1_234_567L, 3_500_000L, 2_100_000L, 1_065_000L), items.map { it.amount })
  }

  /** "△3,500" (Korean minus sign in many statements) is a cancellation, not a dropped row. */
  @Test fun triangleMinusIsCancel() {
    val csv = """
      이용일,가맹점명,이용금액
      2026.12.01,스타벅스,"△5,600"
    """.trimIndent()
    val items = TableStatementReader(today).read(TableFileReader.read(csv.toByteArray(), "a.csv"), "파일").items
    assertEquals(1, items.size)
    assertEquals(5_600L, items[0].amount)
    assertTrue(items[0].isCancel)
  }

  /**
   * The card company moved this month's due date earlier (12/12 instead of the usual 14th) and it
   * has passed: no "결제일이 다가와요" for the 14th, but next month's 14th still reminds.
   */
  @Test fun noSecondReminderAfterEarlierBillDate() {
    val card = AccountEntity(id = 7, name = "현대카드", bankName = "현대카드", accountType = AccountType.CREDIT_CARD, balance = 0, isDebt = true, paymentDay = 14)
    val bill = CardBill(amount = 300_000, dueEpochDay = LocalDate.of(2026, 12, 12).toEpochDay(), source = "명세서", fetchedAt = 0)
    assertTrue(BillReminders.due(LocalDate.of(2026, 12, 13), listOf(card), emptyList(), emptySet(), mapOf(7L to bill)).isEmpty())
    val next = BillReminders.due(LocalDate.of(2027, 1, 12), listOf(card), emptyList(), emptySet(), mapOf(7L to bill))
    assertEquals(1, next.size)
    assertTrue(next[0].key.endsWith("2027-01-14"))
    // A due date moved into the next month (1/2) doesn't hide that month's own 31st.
    val endCard = card.copy(paymentDay = 31)
    val moved = CardBill(amount = 1, dueEpochDay = LocalDate.of(2027, 1, 2).toEpochDay(), source = "명세서", fetchedAt = 0)
    assertEquals(1, BillReminders.due(LocalDate.of(2027, 1, 29), listOf(endCard), emptyList(), emptySet(), mapOf(7L to moved)).size)
  }
}
