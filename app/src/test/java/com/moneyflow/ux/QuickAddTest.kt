package com.moneyflow.ux

import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.moneyflow.MainActivity
import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.domain.capture.FormPrefill
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.card
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.ui.common.QuickAddStore
import com.moneyflow.ui.common.UserMessage
import com.moneyflow.ui.common.UserMessageBus
import com.moneyflow.ui.theme.MoneyFlowTheme
import com.moneyflow.ui.transaction.QuickAddEvent
import com.moneyflow.ui.transaction.QuickAddHost
import com.moneyflow.ui.transaction.QuickAddSheet
import com.moneyflow.ui.transaction.QuickAddShortcuts
import com.moneyflow.ui.transaction.QuickAddViewModel
import com.moneyflow.ui.transaction.categoriesByUse
import com.moneyflow.ui.transaction.lastUsedByType
import kotlinx.coroutines.CoroutineStart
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.LooperMode
import java.time.LocalDateTime

/** 빠른 추가 (B1), 마지막 카테고리 기억 (B2), 앱 아이콘 바로가기 (B3). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.PAUSED)
class QuickAddTest {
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

  private fun tx(
    category: String, account: Long = cardId, type: TransactionType = TransactionType.EXPENSE,
    source: TransactionSource = TransactionSource.MANUAL, method: String = "신용카드", id: Long = 0
  ) = TransactionEntity(
    id = id, type = type, amount = 5_000, category = category, accountId = account,
    timestamp = System.currentTimeMillis(), memo = "m", paymentMethod = method, source = source
  )

  // ---- B2: remembered category ----

  @Test fun lastHandPickedCategoryPerType() {
    val m = lastUsedByType(
      listOf(
        tx("식비", id = 1),
        tx("카페/간식", id = 2),
        tx("쇼핑", id = 3, source = TransactionSource.NOTIFICATION), // auto-captured: ignored
        tx("교통", id = 4).copy(deletedAt = 1L),                        // in the trash: ignored
        tx("급여", id = 5, type = TransactionType.INCOME, account = bankId)
      ),
      setOf(bankId, cardId)
    )
    assertEquals("카페/간식", m[TransactionType.EXPENSE]!!.category)
    assertEquals("급여", m[TransactionType.INCOME]!!.category)
  }

  @Test fun categoryNoLongerOfferedIsNotRemembered() {
    val m = lastUsedByType(listOf(tx("옛날 카테고리", id = 1)), setOf(cardId))
    assertEquals(cardId, m[TransactionType.EXPENSE]!!.accountId)
    assertNull(m[TransactionType.EXPENSE]!!.category)
  }

  @Test fun chipsPutMostUsedFirst() {
    val now = System.currentTimeMillis()
    val list = listOf(tx("교통"), tx("교통"), tx("카페/간식"), tx("교통").copy(timestamp = now - 200L * 86_400_000L))
    val order = categoriesByUse(list, TransactionType.EXPENSE, now)
    assertEquals(listOf("교통", "카페/간식", "식비"), order.take(3))
    assertEquals(com.moneyflow.data.model.FinanceCategories.categoriesFor(TransactionType.EXPENSE).toSet(), order.toSet())
  }

  // ---- B1: quick add ----

  @Test fun saveUsesDefaultsAndUndoMovesItToTrash() = runBlocking {
    val vm = QuickAddViewModel(ledger, bus)
    val msg = async(start = CoroutineStart.UNDISPATCHED) { withTimeout(5_000) { bus.messages.first() } }
    val saved = async(start = CoroutineStart.UNDISPATCHED) { withTimeout(5_000) { vm.events.first() } }
    vm.save(TransactionType.EXPENSE, 12_000, "식비", "", cardId, "신용카드")
    assertEquals(QuickAddEvent.Saved, saved.await())
    val m: UserMessage = msg.await()
    assertEquals("지출 12,000원을 저장했어요.", m.text)
    assertEquals("실행 취소", m.actionLabel)
    val row = ledger.allTransactionsNow().single()
    assertEquals(12_000L, row.amount)
    assertEquals("식비", row.memo) // blank memo → category, like the full form
    assertEquals(TransactionSource.MANUAL, row.source)
    m.onAction!!.invoke()
    assertTrue(ledger.getTransaction(row.id)!!.isDeleted)
  }

  @Test fun zeroAmountIsRefused() = runBlocking {
    val vm = QuickAddViewModel(ledger, bus)
    val ev = async(start = CoroutineStart.UNDISPATCHED) { withTimeout(5_000) { vm.events.first() } }
    vm.save(TransactionType.EXPENSE, 0, "식비", "", cardId, "신용카드")
    assertEquals(QuickAddEvent.Error("금액을 입력해 주세요."), ev.await())
    assertTrue(ledger.allTransactionsNow().isEmpty())
  }

  @Test fun sheetStartsWithLastCategoryFocusesAmountAndSaves() {
    runBlocking { ledger.addTransaction(tx("카페/간식", account = cardId, method = "체크카드")) }
    val vm = QuickAddViewModel(ledger, bus)
    runBlocking { withTimeout(5_000) { vm.data.filterNotNull().first { it.lastUsed.isNotEmpty() } } }
    var dismissed = false
    compose.setContent {
      MoneyFlowTheme { QuickAddSheet(TransactionType.EXPENSE, onDismiss = { dismissed = true }, onOpenFullForm = {}, viewModel = vm) }
    }
    compose.waitUntil(5_000) { runCatching { compose.onNodeWithTag("form_amount_input").assertIsFocused(); true }.getOrDefault(false) }
    compose.onNodeWithTag("form_category_카페/간식").assertIsSelected()
    compose.onNodeWithTag("form_amount_input").performTextInput("4500")
    compose.onNodeWithTag("quick_add_save").performScrollTo().performClick()
    compose.waitUntil(5_000) { dismissed }
    // The shared list can lag a moment behind the write; wait for the saved row instead of reading once.
    val added = runBlocking { withTimeout(5_000) { ledger.transactions.first { r -> r.any { it.amount == 4_500L } } } }
      .first { it.amount == 4_500L }
    assertEquals("카페/간식", added.category)
    assertEquals(cardId, added.accountId)
    assertEquals("체크카드", added.paymentMethod)
  }

  @Test fun detailButtonCarriesWhatWasTyped() {
    val vm = QuickAddViewModel(ledger, bus)
    runBlocking { withTimeout(5_000) { vm.data.filterNotNull().first() } }
    var opened: FormPrefill? = null
    compose.setContent {
      MoneyFlowTheme { QuickAddSheet(TransactionType.INCOME, onDismiss = {}, onOpenFullForm = { opened = it }, viewModel = vm) }
    }
    compose.onNodeWithTag("form_amount_input").performTextInput("300000")
    compose.onNodeWithTag("form_category_상여금").performScrollTo().performClick()
    compose.onNodeWithTag("quick_add_full_form").performScrollTo().performClick()
    compose.waitUntil(5_000) { opened != null }
    val p = opened!!
    assertEquals(TransactionType.INCOME, p.type)
    assertEquals(300_000L, p.amount)
    assertEquals("상여금", p.category)
    assertNotNull(p.accountId)
    assertNotNull(p.paymentMethod)
    assertTrue(runBlocking { ledger.allTransactionsNow() }.isEmpty()) // nothing saved yet
  }

  // ---- B3: app-icon shortcuts ----

  @Test fun shortcutIntentTargetsMainActivityAndIsHandledOnce() {
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    val shortcuts = QuickAddShortcuts.shortcuts(ctx)
    assertEquals(listOf(QuickAddShortcuts.ID_EXPENSE, QuickAddShortcuts.ID_INCOME), shortcuts.map { it.id })
    assertEquals(listOf("지출 추가", "수입 추가"), shortcuts.map { it.shortLabel.toString() })
    val intent = shortcuts[1].intent
    assertEquals(MainActivity::class.java.name, intent.component!!.className)
    assertEquals(ctx.packageName, intent.component!!.packageName)
    assertEquals(TransactionType.INCOME, QuickAddShortcuts.take(intent))
    assertNull(QuickAddShortcuts.take(intent)) // handled once
  }

  @Test fun shortcutIntentOnlyEverAsksForExpenseOrIncome() {
    assertNull(QuickAddShortcuts.take(Intent(Intent.ACTION_MAIN)))
    assertNull(QuickAddShortcuts.take(null))
    val odd = Intent(QuickAddShortcuts.ACTION).putExtra("com.moneyflow.extra.QUICK_TYPE", "TRANSFER")
    assertEquals(TransactionType.EXPENSE, QuickAddShortcuts.take(odd))
    val store = QuickAddStore()
    store.request(TransactionType.TRANSFER)
    assertEquals(TransactionType.EXPENSE, store.take())
    assertNull(store.take())
  }

  @Test fun shortcutWaitsForUnlockThenOpensTheSheet() {
    val store = QuickAddStore()
    val vm = QuickAddViewModel(ledger, bus)
    var unlock: () -> Unit = {}
    compose.setContent {
      MoneyFlowTheme {
        // Same shape as MainActivity: the lock screen replaces the app content while locked.
        var locked by remember { mutableStateOf(true) }
        unlock = { locked = false }
        if (locked) Text("잠금 화면") else QuickAddHost(store, onOpenFullForm = {}, viewModel = { vm })
      }
    }
    store.request(TransactionType.INCOME) // shortcut tapped while the app is locked
    compose.waitForIdle()
    compose.onNodeWithTag("quick_add_sheet").assertDoesNotExist()
    compose.onNodeWithText("잠금 화면").assertExists()
    compose.runOnIdle { unlock() }
    compose.waitUntil(5_000) { runCatching { compose.onNodeWithTag("quick_add_sheet").assertExists(); true }.getOrDefault(false) }
    compose.onNodeWithText("얼마를 받았나요?").assertExists()
    assertNull(store.take()) // consumed
  }
}
