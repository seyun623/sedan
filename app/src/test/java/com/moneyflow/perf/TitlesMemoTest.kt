package com.moneyflow.perf

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.RecurringRepository
import com.moneyflow.data.repository.ThemeMode
import com.moneyflow.data.repository.TitlesRepository
import com.moneyflow.data.repository.TitlesState
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.bank
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime

/**
 * Titles are re-scored only when something they depend on changes. A settings write that titles do not
 * read (theme, sync times, widget…) reuses the last statuses; results always match a fresh evaluation.
 */
@RunWith(RobolectricTestRunner::class)
class TitlesMemoTest {
  private val clock = FakeClock(LocalDateTime.of(2026, 11, 28, 12, 0))
  private lateinit var db: AppDatabase

  @After fun tearDown() { if (::db.isInitialized) db.close() }

  @Test fun unrelatedSettingReusesStatusesAndDataChangeRescores() = runBlocking {
    db = inMemoryDb()
    val ledger = LedgerRepository(db, clock)
    val settings = testSettingsRepository()
    val titles = TitlesRepository(db, ledger, settings, RecurringRepository(db, ledger, clock), clock)
    val bankId = ledger.addAccount(bank())

    val latest = MutableStateFlow<TitlesState?>(null)
    val job = launch(Dispatchers.Default) { titles.state.collect { latest.value = it } }
    val first = withTimeout(10_000) { latest.filterNotNull().first() }

    // Theme is not a titles input: a new state comes out (settings changed) but the statuses are reused.
    settings.setThemeMode(ThemeMode.DARK)
    val afterTheme = withTimeout(10_000) { latest.filterNotNull().first { it.settings.themeMode == ThemeMode.DARK } }
    assertSame(first.statuses, afterTheme.statuses)

    // A new record is an input: statuses are scored again and match a fresh evaluation.
    ledger.addTransaction(
      TransactionEntity(type = TransactionType.EXPENSE, amount = 5_000, category = "식비", accountId = bankId,
        timestamp = clock.millis(LocalDateTime.of(2026, 11, 28, 11, 0)), memo = "점심", paymentMethod = "현금")
    )
    val afterRecord = withTimeout(10_000) { latest.filterNotNull().first { it.statuses !== first.statuses } }
    assertNotSame(first.statuses, afterRecord.statuses)
    assertEquals(titles.current().statuses, afterRecord.statuses)
    job.cancel()
  }
}
