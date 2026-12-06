package com.moneyflow.domain

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.repository.BackupRepository
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.SettingsRepository
import com.moneyflow.domain.capture.AutoCaptureProcessor
import com.moneyflow.domain.capture.CaptureChannel
import com.moneyflow.domain.capture.CaptureOutcome
import com.moneyflow.domain.backup.BackupCrypto
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.card
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A1 ② '중복 같아요': a copy of an auto-captured payment arriving 3–30 minutes later is recorded but
 * marked; the 3-minute skip is unchanged; '둘 다 맞아요' clears the mark for good.
 */
@RunWith(RobolectricTestRunner::class)
class DuplicateMarkTest {
  private lateinit var db: AppDatabase
  private lateinit var ledger: LedgerRepository
  private lateinit var settings: SettingsRepository
  private lateinit var processor: AutoCaptureProcessor
  private val clock = FakeClock()
  private val notifier = object : com.moneyflow.domain.capture.CaptureNotifier {
    override fun foreignPayment(prompt: com.moneyflow.domain.capture.ForeignPaymentPrompt) {}
  }
  private var cardId = 0L
  private var bankId = 0L

  private fun approval(time: String, shop: String = "스타벅스", amount: String = "12,500") =
    "[Web발신] 신한카드(1234)승인 홍*동 ${amount}원(일시불)11/21 $time $shop 누적1,234,560원"

  @Before fun setUp() = runBlocking {
    db = inMemoryDb()
    ledger = LedgerRepository(db, clock)
    settings = testSettingsRepository()
    settings.setNotificationCapture(true)
    settings.setSmsCapture(true)
    processor = AutoCaptureProcessor(db, ledger, settings, clock, notifier)
    bankId = ledger.addAccount(bank(balance = 1_000_000))
    cardId = ledger.addAccount(card(name = "신한카드 Deep", number = "1234-56**-****-1234"))
  }

  @After fun tearDown() = db.close()

  private suspend fun sms(text: String) = processor.process(CaptureChannel.SMS, "15447200", null, "", text, clock.nowMillis())
  private suspend fun alive() = db.transactionDao().observeAll().first().filter { !it.isDeleted }.sortedBy { it.timestamp }

  @Test fun withinThreeMinutes_stillSkipped() = runBlocking {
    sms(approval("14:32"))
    assertTrue(sms(approval("14:35")) is CaptureOutcome.Skipped)
    assertEquals(1, alive().size)
  }

  @Test fun fourMinutesLater_recordedButMarked() = runBlocking {
    sms(approval("14:32"))
    val out = sms(approval("14:36"))
    assertTrue(out is CaptureOutcome.Recorded)
    assertTrue((out as CaptureOutcome.Recorded).suspectDuplicate)
    val (first, second) = alive()
    assertNull(first.dupOfId)
    assertEquals(first.id, second.dupOfId)
    // Recorded, not deleted: both count, the balance holds both.
    assertEquals(25_000, db.accountDao().getById(cardId)!!.balance)
    assertEquals(1, ledger.suspectedDuplicates.first().size)
  }

  @Test fun windowEdges_thirtyMinutesMarked_thirtyOneNot() = runBlocking {
    sms(approval("14:00"))
    assertTrue((sms(approval("14:30")) as CaptureOutcome.Recorded).suspectDuplicate)
    sms(approval("09:00", shop = "올리브영", amount = "8,000"))
    val late = sms(approval("09:31", shop = "올리브영", amount = "8,000")) as CaptureOutcome.Recorded
    assertFalse(late.suspectDuplicate)
    assertNull(alive().last { it.memo.contains("올리브영") }.dupOfId)
  }

  @Test fun differentShopOrAccount_notMarked() = runBlocking {
    sms(approval("14:00"))
    assertFalse((sms(approval("14:10", shop = "이디야커피")) as CaptureOutcome.Recorded).suspectDuplicate)
    // Same shop and amount, but the earlier one is on another account.
    val earlier = alive().first { it.memo.contains("스타벅스") }
    ledger.updateTransaction(earlier.copy(accountId = bankId, accountName = "생활비 통장"))
    assertFalse((sms(approval("14:20")) as CaptureOutcome.Recorded).suspectDuplicate)
  }

  @Test fun keepBoth_persistsAndIsNotAskedAgain() = runBlocking {
    sms(approval("14:32"))
    sms(approval("14:40"))
    val later = alive().last()
    ledger.markNotDuplicate(later.id)
    assertNull(ledger.getTransaction(later.id)!!.dupOfId)
    assertTrue(ledger.suspectedDuplicates.first().isEmpty())
    assertEquals(2, alive().size)
  }

  @Test fun deleteLater_withUndo_bringsThePairBack() = runBlocking {
    sms(approval("14:32"))
    sms(approval("14:40"))
    val later = alive().last()
    val removed = ledger.deleteTransaction(later)!!
    assertTrue(ledger.suspectedDuplicates.first().isEmpty())
    assertEquals(12_500, db.accountDao().getById(cardId)!!.balance)
    ledger.restoreTransaction(removed)
    assertEquals(1, ledger.suspectedDuplicates.first().size)
  }

  @Test fun deletingTheEarlier_clearsTheMark() = runBlocking {
    sms(approval("14:32"))
    sms(approval("14:40"))
    val (first, second) = alive()
    ledger.deleteTransaction(first)
    assertNull(ledger.getTransaction(second.id)!!.dupOfId)
  }

  @Test fun backupRoundTrip_keepsTheMark_unmarkedRecordsUnchanged() = runBlocking {
    sms(approval("14:32"))
    sms(approval("14:40"))
    val pw = "가족비밀1234".toCharArray()
    val repo = BackupRepository(db, settings, clock)
    val file = repo.createBackup(pw, "t")
    val arr = JSONObject(String(BackupCrypto.decrypt(file, pw), Charsets.UTF_8)).getJSONArray("transactions")
    val objs = (0 until arr.length()).map { arr.getJSONObject(it) }
    assertEquals(1, objs.count { it.has("dupOfId") })
    val back = repo.readBackup(file, pw).transactions.sortedBy { it.timestamp }
    assertEquals(alive().map(TransactionEntity::dupOfId), back.map { it.dupOfId })
    // A file from before the mark existed (no "dupOfId" key) reads with no marks.
    val old = JSONObject(String(BackupCrypto.decrypt(file, pw), Charsets.UTF_8))
    (0 until old.getJSONArray("transactions").length()).forEach { old.getJSONArray("transactions").getJSONObject(it).remove("dupOfId") }
    val oldBack = repo.readBackup(BackupCrypto.encrypt(old.toString().toByteArray(Charsets.UTF_8), pw), pw)
    assertTrue(oldBack.transactions.all { it.dupOfId == null })
  }
}
