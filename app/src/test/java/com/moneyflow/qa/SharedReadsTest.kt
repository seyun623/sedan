package com.moneyflow.qa

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.CardProfileEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.CardRepository
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.RecurringRepository
import com.moneyflow.data.repository.TitlesRepository
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.card
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.LooperMode
import java.io.File
import java.time.LocalDateTime

/**
 * The shared "all records" list (SharedTransactions) is for screens that keep listening. While anyone
 * listens its cached list can be one change behind a write that just finished, because Room re-runs
 * the query only after it notices the change. One-shot reads must not use it.
 *
 * To make that race deterministic, the tests write a row with plain SQL: Room's triggers record the
 * change but nothing tells the shared query to re-run, so the cached list stays behind on purpose.
 */
@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.PAUSED)
class SharedReadsTest {
  private lateinit var db: AppDatabase
  private lateinit var ledger: LedgerRepository
  private val clock = FakeClock(LocalDateTime.of(2026, 11, 28, 12, 0))
  private var bankId = 0L
  private var cardId = 0L

  @Before fun setUp() = runBlocking {
    db = inMemoryDb()
    ledger = LedgerRepository(db, clock)
    bankId = ledger.addAccount(bank())
    cardId = ledger.addAccount(card())
    Unit
  }

  @After fun tearDown() = db.close()

  private fun expense(amount: Long, account: Long, memo: String) =
    TransactionEntity(type = TransactionType.EXPENSE, amount = amount, category = "식비", accountId = account, timestamp = clock.millis(LocalDateTime.of(2026, 11, 28, 11, 0)), memo = memo, paymentMethod = "신용카드")

  /** Copies record [id] with plain SQL under a new amount and memo: a write the shared list has not seen yet. */
  private fun writeBehindRoomsBack(id: Long, amount: Long, memo: String) {
    val sql = db.openHelper.writableDatabase
    val cols = sql.query("PRAGMA table_info(transactions)").use { c ->
      buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
    }.filter { it != "id" }
    val select = cols.joinToString { c -> when (c) { "amount" -> "$amount"; "memo" -> "'$memo'"; else -> c } }
    sql.execSQL("INSERT INTO transactions (${cols.joinToString()}) SELECT $select FROM transactions WHERE id = $id")
  }

  @Test fun sharedListReallyLagsAfterTheWriteUsedInTheseTests() = runBlocking {
    val id = ledger.addTransaction(expense(10_000, bankId, "점심"))
    val listener = launch(Dispatchers.Default) { ledger.transactions.collect { } }
    withTimeout(5_000) { ledger.transactions.first { l -> l.any { it.id == id } } }
    writeBehindRoomsBack(id, 7_000, "저녁")
    // Without this lag the other tests would prove nothing.
    assertTrue(ledger.transactions.first().none { it.memo == "저녁" })
    assertTrue(ledger.allTransactionsNow().any { it.memo == "저녁" })
    listener.cancel()
  }

  /** Card-alert worker: a card payment saved a moment ago counts toward 실적 even while a screen listens. */
  @Test fun currentCardStatusesIncludeARecordTheSharedListHasNotSeen() = runBlocking {
    val cards = CardRepository(db, clock)
    cards.saveProfile(CardProfileEntity(cardId, 300_000))
    val id = ledger.addTransaction(expense(10_000, cardId, "점심"))
    val listener = launch(Dispatchers.Default) { cards.statuses.collect { } }
    withTimeout(5_000) { cards.statuses.first { it.singleOrNull()?.performance == 10_000L } }
    writeBehindRoomsBack(id, 25_000, "저녁")
    assertEquals(35_000L, cards.currentStatuses().single().performance)
    listener.cancel()
  }

  /** Titles "now": the first record saved a moment ago already meets 첫 장. */
  @Test fun currentTitlesIncludeARecordTheSharedListHasNotSeen() = runBlocking {
    val settings = testSettingsRepository()
    val titles = TitlesRepository(db, ledger, settings, RecurringRepository(db, ledger, clock), clock)
    val id = ledger.addTransaction(expense(10_000, bankId, "점심"))
    ledger.deleteTransaction(ledger.getTransaction(id)!!) // trashed: the live list is empty, 첫 장 not met
    val listener = launch(Dispatchers.Default) { titles.state.collect { } }
    withTimeout(5_000) { titles.state.first { s -> s.statuses.first { it.def.id == 1 }.met.not() } }
    db.openHelper.writableDatabase.execSQL("UPDATE transactions SET deletedAt = NULL WHERE id = $id")
    assertTrue(titles.current().statuses.first { it.def.id == 1 }.met)
    listener.cancel()
  }

  /**
   * Guard: app code never takes a one-shot `first()` of the shared lists (they can lag a write that just
   * finished). One-shot reads go through LedgerRepository.allTransactionsNow() / the DAOs instead.
   */
  @Test fun appCodeNeverTakesOneShotReadsOfTheSharedLists() {
    val root = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
    val oneShot = """\s*\.\s*(first|firstOrNull|single|take\(1\))\s*[({]"""
    val shared = Regex("""(\.transactions|SharedTransactions\.of\([^)]*\)|cards\.statuses|\bstatuses|computedStatuses|titles\.state)$oneShot""")
    // Inside repositories, flows built on the shared list (e.g. TitlesRepository.state) count too.
    val repoShared = Regex("""\b(state|transactions)$oneShot""")
    val offenders = root.walkTopDown().filter { it.extension == "kt" }.flatMap { f ->
      f.readLines().mapIndexedNotNull { i, line ->
        // `state.transactions.first { … }` on a UI state list (a plain List) is fine; only flows matter.
        val hit = shared.containsMatchIn(line) || (f.path.contains("data/repository") && repoShared.containsMatchIn(line))
        if (hit && !line.contains("state.transactions") && !line.contains("content.transactions") && !line.contains("input.transactions"))
          "${f.path}:${i + 1}: ${line.trim()}" else null
      }
    }.toList()
    if (offenders.isNotEmpty()) fail("One-shot read of a shared list (use allTransactionsNow / DAO):\n" + offenders.joinToString("\n"))
  }
}
