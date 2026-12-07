package com.moneyflow.domain

import com.moneyflow.data.model.DealKind
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DealLedgersTest {
  private val zone = ZoneId.of("Asia/Seoul")
  private fun at(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atStartOfDay(zone).toInstant().toEpochMilli()
  private var nextId = 1L
  private fun tx(
    amount: Long, kind: DealKind, people: String? = null, type: TransactionType = TransactionType.EXPENSE,
    time: Long = at(2026, 11, 18), memo: String = "한우마을", deleted: Long? = null
  ) = TransactionEntity(
    id = nextId++, type = type, amount = amount, category = "식비", accountId = 1, timestamp = time,
    memo = memo, dealKind = kind, splitPeople = people, deletedAt = deleted
  )

  @Test fun dutchSharesSplitEquallyAndIRoundDown() {
    assertEquals(listOf("지수" to 13_000L, "민준" to 13_000L, "서연" to 13_000L), DealLedgers.dutchShares(52_000, listOf("지수", "민준", "서연")))
    // 10,000 ÷ 3 = 3,333 each; the leftover 1원 is mine.
    assertEquals(listOf("a" to 3_333L, "b" to 3_333L), DealLedgers.dutchShares(10_000, listOf("a", "b")))
    assertTrue(DealLedgers.dutchShares(10_000, emptyList()).isEmpty())
  }

  @Test fun debtBookGroupsByPersonAndTracksReceived() {
    val dutch = tx(52_000, DealKind.DUTCH, "지수, 민준, 서연")
    val lent = tx(30_000, DealKind.RECEIVABLE, "지수", memo = "빌려준 돈")
    val noName = tx(5_000, DealKind.RECEIVABLE, null, memo = "택시비")
    val normal = tx(9_000, DealKind.NORMAL)
    val trashed = tx(40_000, DealKind.DUTCH, "민준", deleted = 1L)
    val received = setOf(DealLedgers.key(dutch, "민준"))
    val book = DealLedgers.debtBook(listOf(dutch, lent, noName, normal, trashed), received)

    val jisu = book.people.first { it.person == "지수" }
    assertEquals(43_000L, jisu.outstanding)
    assertEquals(2, jisu.openCount)
    val minjun = book.people.first { it.person == "민준" }
    assertEquals(0L, minjun.outstanding)
    assertEquals(13_000L, minjun.receivedTotal)
    assertEquals(5_000L, book.people.first { it.person == DealLedgers.UNKNOWN_PERSON }.outstanding)
    assertEquals(43_000L + 13_000L + 5_000L, book.outstanding)
    assertEquals(4, book.openCount)
    // Most owed first.
    assertEquals("지수", book.people.first().person)
  }

  @Test fun receivedKeyIsStableAcrossIds() {
    val a = tx(52_000, DealKind.DUTCH, "지수")
    val restored = a.copy(id = 999)
    assertEquals(DealLedgers.key(a, "지수"), DealLedgers.key(restored, "지수"))
  }

  @Test fun eventBookSplitsSentAndReceivedByYear() {
    val sent = tx(100_000, DealKind.EVENT, memo = "민준 결혼식", time = at(2026, 12, 5))
    val got = tx(50_000, DealKind.EVENT, type = TransactionType.INCOME, memo = "돌잔치 축하금", time = at(2026, 3, 1))
    val lastYear = tx(70_000, DealKind.EVENT, memo = "장례식", time = at(2025, 6, 1))
    val other = tx(9_000, DealKind.NORMAL)
    val book = DealLedgers.eventBook(listOf(sent, got, lastYear, other), 2026, zone)
    assertEquals(100_000L, book.sentTotal)
    assertEquals(50_000L, book.receivedTotal)
    assertEquals(listOf(2026, 2025), book.years)
    assertEquals("민준 결혼식", book.items.first().title)
    assertEquals(70_000L, DealLedgers.eventBook(listOf(sent, lastYear), 2025, zone).sentTotal)
  }
}

class DealLedgersDuplicateNameTest {
  @org.junit.Test fun duplicateNamesGetSeparateReceivedMarks() {
    val tx = com.moneyflow.data.model.TransactionEntity(
      id = 1, type = com.moneyflow.data.model.TransactionType.EXPENSE, amount = 30_000, category = "식비", accountId = 1,
      timestamp = 5L, memo = "", dealKind = com.moneyflow.data.model.DealKind.DUTCH, splitPeople = "지수,지수"
    )
    val first = DealLedgers.key(tx, "지수")
    val book = DealLedgers.debtBook(listOf(tx), setOf(first))
    val items = book.people.single().items
    org.junit.Assert.assertEquals(2, items.size)
    org.junit.Assert.assertEquals(2, items.map { it.key }.toSet().size)
    org.junit.Assert.assertEquals(1, items.count { it.received })
  }
}
