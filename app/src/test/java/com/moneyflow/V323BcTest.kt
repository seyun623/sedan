package com.moneyflow

import com.moneyflow.domain.cardimport.StatementTextParser
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** 3.2.3: BC카드 이용대금명세서 — a date heading over several payments, each with its card name. */
class V323BcTest {
  private val text = """
    우리카드(4)
    11월 이용대금명세서
    632,990 원
    결제일 2026.11.26
    요약내역
    상세내역
    10.13(화)
    빽다방 화양사거리점 4,700 원
    카드의 정석 POINT 주거래 | 일시
    이마트24본점 2,250 원
    카드의 정석 POINT 주거래 | 일시 4 P
    10.15(목)
    바나프레소건대점 8,700 원
    카드의 정석 POINT 주거래 | 일시
    쿠팡 32,000 원
    카드의정석 NEW우리V | 할부 3개월
  """.trimIndent()

  @Test fun everyRowUnderADateIsAPayment() {
    val items = StatementTextParser(LocalDate.of(2026, 11, 30)).parse(text).items.sortedBy { it.amount }
    assertEquals(listOf(2_250L, 4_700L, 8_700L, 32_000L), items.map { it.amount })
    assertEquals("빽다방 화양사거리점", items.first { it.amount == 4_700L }.merchant)
    assertEquals(LocalDate.of(2026, 10, 13), items.first { it.amount == 2_250L }.date)
    assertEquals("카드의 정석 POINT 주거래", items.first { it.amount == 8_700L }.cardName)
    assertEquals("카드의정석 NEW우리V", items.first { it.amount == 32_000L }.cardName)
    assertEquals(3, items.first { it.amount == 32_000L }.installmentMonths)
  }

  @Test fun eachCardCompanyHasItsOwnBill() {
    val text = "카드결제금액\n총 결제금액\n634,890 원\n우리카드(4)\n632,990 원\n결제일 2026.11.26\nNH농협카드(1)\n1,900 원\n결제일 2026.11.23"
    val bills = com.moneyflow.domain.card.BillText.perCompany(text, LocalDate.of(2026, 11, 30))
    assertEquals(632_990L, bills["우리"]!!.amount)
    assertEquals(LocalDate.of(2026, 11, 26), bills["우리"]!!.dueDate)
    assertEquals(1_900L, bills["NH농협"]!!.amount)
  }

  @Test fun benefitsAreCheckedAgainstTheSource() {
    fun b(kind: com.moneyflow.data.model.BenefitKind, v: Long, shops: String = "") =
      com.moneyflow.data.model.CardBenefitEntity(accountId = 0, title = "x", category = null, merchantKeywords = shops, kind = kind, value = v)
    val page = com.moneyflow.domain.card.BenefitVerifier.htmlToText("<div>스타벅스 <b>20%</b> 환급할인</div><p>이동통신요금 2,500원 할인</p><script>var x='CGV 35%'</script>")
    val v = com.moneyflow.domain.card.BenefitVerifier
    assertEquals(true, v.isVerified(b(com.moneyflow.data.model.BenefitKind.PERCENT, 2_000, "스타벅스"), page))
    assertEquals(true, v.isVerified(b(com.moneyflow.data.model.BenefitKind.FIXED, 2_500), page))
    // Text only in a script, a wrong rate, or a shop that isn't there: not confirmed.
    assertEquals(false, v.isVerified(b(com.moneyflow.data.model.BenefitKind.PERCENT, 3_500, "CGV"), page))
    assertEquals(false, v.isVerified(b(com.moneyflow.data.model.BenefitKind.PERCENT, 500, "스타벅스"), page))
    assertEquals(false, v.isVerified(b(com.moneyflow.data.model.BenefitKind.PERCENT, 2_000, "투썸"), page))
  }
}
