package com.moneyflow.qa

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.SettingsRepository
import com.moneyflow.domain.InstallmentSplitter
import com.moneyflow.domain.capture.AutoCaptureProcessor
import com.moneyflow.domain.capture.CaptureChannel
import com.moneyflow.domain.capture.CaptureOutcome
import com.moneyflow.domain.capture.ParseResult
import com.moneyflow.domain.capture.PaymentMessageParser
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.card
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.random.Random

/** QA 6회차: money correctness of auto-capture and installment math. */
@RunWith(RobolectricTestRunner::class)
class Qa6RegressionTest {
  private lateinit var db: AppDatabase
  private lateinit var ledger: LedgerRepository
  private lateinit var settings: SettingsRepository
  private lateinit var processor: AutoCaptureProcessor
  private val clock = FakeClock(LocalDateTime.of(2026, 11, 21, 14, 32, 30))
  private val notifier = object : com.moneyflow.domain.capture.CaptureNotifier {
    override fun foreignPayment(prompt: com.moneyflow.domain.capture.ForeignPaymentPrompt) {}
  }
  private val zone = ZoneId.of("Asia/Seoul")
  private val parser = PaymentMessageParser(zone)

  @Before fun setUp() = runBlocking {
    db = inMemoryDb()
    ledger = LedgerRepository(db, clock)
    settings = testSettingsRepository()
    settings.setNotificationCapture(true)
    settings.setSmsCapture(true)
    processor = AutoCaptureProcessor(db, ledger, settings, clock, notifier)
    ledger.addAccount(bank(balance = 1_000_000))
    ledger.addAccount(card(name = "신한카드 Deep", number = "1234-56**-****-1234"))
    Unit
  }

  @After fun tearDown() = db.close()

  private suspend fun txs() = db.transactionDao().observeAll().first()

  /** Bug 1: the SMS says "3개월" and is split; the app push of the same purchase has no months. */
  @Test fun splitInstallmentIsNotRecordedAgainByAPushWithoutMonths() = runBlocking {
    settings.setSplitInstallments(true)
    val sms = "[Web발신] 신한카드(1234)승인 홍*동 300,001원(03개월)11/21 14:32 하이마트 누적1,234,560원"
    val push = "신한카드(1234) 승인 300,001원 하이마트"
    processor.process(CaptureChannel.SMS, "15447200", null, "", sms, clock.nowMillis())
    val out = processor.process(CaptureChannel.NOTIFICATION, "com.shcard.smartpay", "신한 SOL페이", "신한카드", push, clock.nowMillis() + 70_000)
    assertTrue("push must be a duplicate: $out", out is CaptureOutcome.Skipped)
    assertEquals(300_001L, txs().sumOf { it.amount })
  }

  /** A different shop with the same total is still a separate purchase. */
  @Test fun samePriceAtAnotherShopIsStillRecordedAfterASplitPurchase() = runBlocking {
    settings.setSplitInstallments(true)
    val sms = "[Web발신] 신한카드(1234)승인 홍*동 300,001원(03개월)11/21 14:32 하이마트 누적1,234,560원"
    processor.process(CaptureChannel.SMS, "15447200", null, "", sms, clock.nowMillis())
    val other = processor.process(CaptureChannel.NOTIFICATION, "com.shcard.smartpay", "신한 SOL페이", "신한카드", "신한카드(1234) 승인 300,001원 롯데마트", clock.nowMillis() + 20_000)
    assertTrue("$other", other is CaptureOutcome.Recorded)
  }

  /** Bug 2: reward / discount figures written without brackets end up in the shop name. */
  @Test fun discountAndPointNotesStayOutOfTheShopName() {
    val at = LocalDateTime.of(2026, 11, 21, 14, 35).atZone(zone).toInstant().toEpochMilli()
    fun merchant(body: String) = (parser.parse("", body, at) as ParseResult.Success).payment
    merchant("[Web발신] 삼성카드 승인 홍*동 5,000원 일시불 11/21 14:30 CU 포인트 1,000원 사용").let {
      assertEquals(5_000L, it.amount); assertEquals("CU", it.merchant)
    }
    merchant("[Web발신] 하나카드(1234) 승인 50,000원 일시불 11/21 14:30 롯데호텔 할인 5,000원").let {
      assertEquals(50_000L, it.amount); assertEquals("롯데호텔", it.merchant)
    }
    merchant("[Web발신] BC카드 승인 홍*동 1,000원 일시불 11/21 14:30 0원할인 GS25").let {
      assertEquals(1_000L, it.amount); assertEquals("GS25", it.merchant)
    }
  }

  /** Realistic variants: the approval amount is never the cumulative / balance / limit figure. */
  @Test fun approvalAmountIsNeverTheRunningTotal() {
    val rnd = Random(7)
    val at = LocalDateTime.of(2026, 11, 21, 14, 35).atZone(zone).toInstant().toEpochMilli()
    val tails = listOf("누적", "누적 ", "잔액 ", "잔여한도 ", "사용가능 ")
    repeat(300) {
      val amount = rnd.nextLong(100, 5_000_000)
      val other = rnd.nextLong(5_000_001, 90_000_000)
      val head = listOf("신한카드(1234)승인 홍*동", "삼성1337승인", "KB국민카드1*2*승인 홍*동", "우리(9*0*)승인").random(rnd)
      val body = "[Web발신] $head ${"%,d".format(amount)}원 일시불 11/21 14:30 스타벅스 ${tails.random(rnd)}${"%,d".format(other)}원"
      val r = parser.parse("", body, at)
      assertTrue(body, r is ParseResult.Success)
      assertEquals(body, amount, (r as ParseResult.Success).payment.amount)
    }
  }

  /** Year rollover: a 12/31 message read just after midnight on 1/1 stays in the old year. */
  @Test fun newYearMessageKeepsItsYear() {
    val jan1 = LocalDateTime.of(2027, 1, 1, 0, 3).atZone(zone).toInstant().toEpochMilli()
    val p = (parser.parse("", "[Web발신] 롯데카드 승인 홍*동 9,900원 일시불 12/31 23:58 넷플릭스", jan1) as ParseResult.Success).payment
    assertEquals(LocalDateTime.of(2026, 12, 31, 23, 58), java.time.Instant.ofEpochMilli(p.paidAt!!).atZone(zone).toLocalDateTime())
  }

  /** Installment parts always add up to the purchase, and land on clamped month ends. */
  @Test fun installmentPartsAddUpAndClampToMonthEnd() {
    val rnd = Random(11)
    val start = LocalDateTime.of(2026, 1, 31, 12, 0).atZone(zone)
    repeat(200) {
      val months = rnd.nextInt(2, 37)
      val amount = rnd.nextLong(months.toLong(), 50_000_000)
      val tx = TransactionEntity(type = TransactionType.EXPENSE, amount = amount, category = "쇼핑", accountId = 1, timestamp = start.toInstant().toEpochMilli(), memo = "가전 (할부 ${months}개월)")
      val parts = InstallmentSplitter.split(tx, months, zone)
      assertEquals(months, parts.size)
      assertEquals(amount, parts.sumOf { it.amount })
      assertTrue(parts.all { it.amount > 0 })
      val feb = java.time.Instant.ofEpochMilli(parts[1].timestamp).atZone(zone).toLocalDate()
      assertEquals(java.time.LocalDate.of(2026, 2, 28), feb)
      if (months < 3) return@repeat
      val mar = java.time.Instant.ofEpochMilli(parts[2].timestamp).atZone(zone).toLocalDate()
      assertEquals(java.time.LocalDate.of(2026, 3, 31), mar)
    }
  }
}
