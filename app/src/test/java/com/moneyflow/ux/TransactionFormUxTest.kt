package com.moneyflow.ux

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.SavedStateHandle
import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.card
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import com.moneyflow.ui.common.UserMessage
import com.moneyflow.ui.common.UserMessageBus
import com.moneyflow.ui.transaction.ARG_TRANSACTION_ID
import com.moneyflow.ui.transaction.FormEvent
import com.moneyflow.ui.transaction.TransactionFormViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.LooperMode
import java.time.LocalDateTime

/** Usability round 1: fewer taps when adding / deleting a transaction. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.PAUSED)
class TransactionFormUxTest {
  @get:Rule val compose = createComposeRule()

  private lateinit var db: AppDatabase
  private lateinit var ledger: LedgerRepository
  private val bus = UserMessageBus()
  private val clock = FakeClock(LocalDateTime.of(2026, 12, 6, 12, 0))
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

  private fun vm(editId: Long = 0L): TransactionFormViewModel {
    val settings = testSettingsRepository()
    val ai = com.moneyflow.ai.AiService(settings, com.moneyflow.testing.PlainSecretStore, com.moneyflow.ai.GeminiClient(), com.moneyflow.ai.OpenAiCompatClient())
    return TransactionFormViewModel(
      SavedStateHandle(if (editId > 0) mapOf(ARG_TRANSACTION_ID to editId) else emptyMap()),
      ledger, com.moneyflow.ai.CategorySuggester(ai, db, clock), settings, com.moneyflow.data.repository.CardRepository(db, clock), bus,
      com.moneyflow.domain.receipt.ReceiptReading(
        androidx.test.core.app.ApplicationProvider.getApplicationContext(), settings, com.moneyflow.testing.PlainSecretStore,
        com.moneyflow.ai.GoogleVisionClient(), com.moneyflow.domain.receipt.AiReceiptReader(ai)
      ),
      com.moneyflow.ui.common.PrefillStore()
    )
  }

  private fun expense(amount: Long, account: Long, method: String = "신용카드") =
    TransactionEntity(type = TransactionType.EXPENSE, amount = amount, category = "식비", accountId = account, timestamp = clock.millis(LocalDateTime.of(2026, 12, 6, 12, 0)), memo = "점심", paymentMethod = method)

  @Test fun lastUsedAccountAndMethodAreOffered() = runBlocking {
    ledger.addTransaction(expense(9_000, cardId, "신용카드"))
    val vm = vm()
    val last = withTimeout(5_000) { vm.lastUsed.filterNotNull().first { it.isNotEmpty() } }
    assertEquals(cardId, last[TransactionType.EXPENSE]!!.accountId)
    assertEquals("신용카드", last[TransactionType.EXPENSE]!!.paymentMethod)
    assertNull(last[TransactionType.INCOME])
  }

  @Test fun singleDeleteSkipsQuestionAndOffersUndo() = runBlocking {
    val id = ledger.addTransaction(expense(9_000, bankId))
    val vm = vm(id)
    withTimeout(5_000) { vm.editing.filterNotNull().first() }
    val msg = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { withTimeout(5_000) { bus.messages.first() } }
    val closed = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { withTimeout(5_000) { vm.events.first() } }
    vm.requestDelete()
    assertEquals(FormEvent.Closed, closed.await())
    val m: UserMessage = msg.await()
    assertEquals("실행 취소", m.actionLabel)
    assertNull(ledger.getTransaction(id)?.takeIf { !it.isDeleted })
    assertEquals(0, vm.installmentParts.value)
  }

  @Test fun installmentDeleteStillAsks() = runBlocking {
    ledger.addInstallments(expense(30_000, cardId), 3)
    val first = withTimeout(5_000) { ledger.transactions.first { it.size == 3 } }.first()
    val vm = vm(first.id)
    withTimeout(5_000) { vm.editing.filterNotNull().first() }
    vm.requestDelete()
    withTimeout(5_000) { vm.installmentParts.first { it == 3 } }
    assertEquals(3, ledger.allTransactionsNow().count { !it.isDeleted })
    vm.cancelDelete()
    assertEquals(0, vm.installmentParts.value)
  }

  @Test fun newFormFocusesAmount() {
    val vm = vm()
    compose.setContent { com.moneyflow.ui.transaction.TransactionFormScreen({}, viewModel = vm) }
    compose.waitUntil(5_000) {
      runCatching { compose.onNodeWithTag("form_amount_input").assertIsFocused(); true }.getOrDefault(false)
    }
  }
}
