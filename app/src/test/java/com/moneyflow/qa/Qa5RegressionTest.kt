package com.moneyflow.qa

import androidx.lifecycle.SavedStateHandle
import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.CardProfileEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.BackupRepository
import com.moneyflow.data.repository.CardRepository
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.card
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import com.moneyflow.ui.common.UserMessage
import com.moneyflow.ui.common.UserMessageBus
import com.moneyflow.ui.transaction.ARG_TRANSACTION_ID
import com.moneyflow.ui.transaction.TransactionFormViewModel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.LooperMode
import java.time.LocalDateTime

/** QA round 5: regressions in the perf / backup / a11y / usability / error-text changes. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.PAUSED)
class Qa5RegressionTest {
  private lateinit var db: AppDatabase
  private lateinit var ledger: LedgerRepository
  private val clock = FakeClock(LocalDateTime.of(2026, 11, 28, 12, 0))
  private var bankId = 0L
  private var cardId = 0L

  @Before fun setUp() = runBlocking {
    Dispatchers.setMain(Dispatchers.Unconfined)
    db = inMemoryDb()
    ledger = LedgerRepository(db, clock)
    bankId = ledger.addAccount(bank())
    cardId = ledger.addAccount(card())
    Unit
  }

  @After fun tearDown() { db.close(); Dispatchers.resetMain() }

  private fun expense(amount: Long, account: Long, memo: String = "점심", at: LocalDateTime = LocalDateTime.of(2026, 11, 28, 12, 0)) =
    TransactionEntity(type = TransactionType.EXPENSE, amount = amount, category = "식비", accountId = account, timestamp = clock.millis(at), memo = memo, paymentMethod = "신용카드")

  /**
   * The card-alert worker asks for "current" statuses. Since statuses became a shared flow, a screen
   * that kept listening across a period change handed the worker the old period (old 'today').
   */
  @Test fun currentCardStatusesUseTodayEvenWhileAScreenListens() = runBlocking {
    val cards = CardRepository(db, clock)
    cards.saveProfile(CardProfileEntity(cardId, 300_000))
    ledger.addTransaction(expense(10_000, cardId))
    val listener = launch(Dispatchers.Default) { cards.statuses.collect { } }
    withTimeout(5_000) { cards.statuses.first { it.isNotEmpty() && it[0].period.key == "2026-11-01" } }
    clock.set(LocalDateTime.of(2026, 12, 2, 9, 0)) // new 실적 period, no data change
    val now = cards.currentStatuses()
    listener.cancel()
    assertEquals("2026-12-01", now.single().period.key)
  }

  /** Deleting from the form skips the question now, so its snackbar is what people see: no "''" for a blank memo. */
  @Test fun formDeleteSnackbarNamesBlankMemoByCategory() = runBlocking {
    val id = ledger.addTransaction(expense(9_000, bankId, memo = ""))
    val bus = UserMessageBus()
    val vm = formVm(id, bus)
    withTimeout(5_000) { vm.editing.filterNotNull().first() }
    val msg = async(start = CoroutineStart.UNDISPATCHED) { withTimeout(5_000) { bus.messages.first() } }
    vm.requestDelete()
    val m: UserMessage = msg.await()
    assertFalse(m.text, m.text.contains("''"))
    assertTrue(m.text, m.text.contains("식비"))
  }

  /** Restore replaces every record: a screen listening to the shared list sees the restored data. */
  @Test fun restoreIsSeenByListeningScreens() = runBlocking {
    val settings = testSettingsRepository()
    val backups = BackupRepository(db, settings, clock)
    ledger.addTransaction(expense(1_000, bankId, memo = "백업 전"))
    val file = backups.createBackup("pw".toCharArray(), "test")
    ledger.addTransaction(expense(2_000, bankId, memo = "백업 후"))
    val seen = mutableListOf<List<String>>()
    val listener = launch(Dispatchers.Default) { ledger.transactions.collect { l -> synchronized(seen) { seen += l.filter { !it.isDeleted }.map { it.memo } } } }
    withTimeout(5_000) { while (synchronized(seen) { seen.none { it.size == 2 } }) kotlinx.coroutines.delay(10) }
    backups.restore(backups.readBackup(file, "pw".toCharArray()))
    withTimeout(5_000) { while (synchronized(seen) { seen.last() != listOf("백업 전") }) kotlinx.coroutines.delay(10) }
    listener.cancel()
  }

  private fun formVm(editId: Long, bus: UserMessageBus): TransactionFormViewModel {
    val settings = testSettingsRepository()
    val ai = com.moneyflow.ai.AiService(settings, com.moneyflow.testing.PlainSecretStore, com.moneyflow.ai.GeminiClient(), com.moneyflow.ai.OpenAiCompatClient())
    return TransactionFormViewModel(
      SavedStateHandle(mapOf(ARG_TRANSACTION_ID to editId)),
      ledger, com.moneyflow.ai.CategorySuggester(ai, db, clock), settings, CardRepository(db, clock), bus,
      com.moneyflow.domain.receipt.ReceiptReading(
        androidx.test.core.app.ApplicationProvider.getApplicationContext(), settings, com.moneyflow.testing.PlainSecretStore,
        com.moneyflow.ai.GoogleVisionClient(), com.moneyflow.domain.receipt.AiReceiptReader(ai)
      ),
      com.moneyflow.ui.common.PrefillStore()
    )
  }
}
