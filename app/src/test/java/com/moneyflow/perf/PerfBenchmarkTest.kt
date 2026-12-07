package com.moneyflow.perf

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.moneyflow.data.local.AppDatabase
import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.DealKind
import com.moneyflow.data.model.FamilyMemberEntity
import com.moneyflow.data.model.FamilyTransactionEntity
import com.moneyflow.data.model.MoneyOwner
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.BackupRepository
import com.moneyflow.data.repository.BudgetRepository
import com.moneyflow.data.repository.CardRepository
import com.moneyflow.data.repository.FamilyRepository
import com.moneyflow.data.repository.FamilyShareScope
import com.moneyflow.data.repository.HouseholdMode
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.RecurringRepository
import com.moneyflow.data.repository.SampleDataSeeder
import com.moneyflow.data.repository.SettingsRepository
import com.moneyflow.data.repository.TitlesRepository
import com.moneyflow.domain.MonthKeys
import com.moneyflow.domain.MonthlyStatsCalculator
import com.moneyflow.testing.FakeClock
import com.moneyflow.testing.inMemoryDb
import com.moneyflow.testing.testSettingsRepository
import com.moneyflow.ui.analytics.AnalyticsViewModel
import com.moneyflow.ui.analytics.RecapViewModel
import com.moneyflow.ui.analytics.YearlyReportViewModel
import com.moneyflow.ui.common.SelectedMonthStore
import com.moneyflow.ui.common.UserMessageBus
import com.moneyflow.ui.family.DealLedgerViewModel
import com.moneyflow.ui.home.HomeViewModel
import com.moneyflow.ui.ledger.LedgerViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDateTime
import java.time.YearMonth
import kotlin.random.Random

/**
 * 많은 데이터(5년치 2만·5만 건 + 가족 3명 × 1만 건)에서 주요 화면이 처음 준비될 때까지 걸리는 시간.
 *
 * 무거워서 평소에는 건너뛴다. 재려면: `MF_PERF=1 ./gradlew :app:testFullDebugUnitTest --tests '*PerfBenchmarkTest*'`
 * 결과는 표준 출력과 app/build/perf/perf-<건수>.txt 에 남는다. JVM(Robolectric)의 SQLite라 실제 휴대폰보다
 * 절대값은 다르지만, 같은 기계에서 고치기 전·후를 비교하는 데 쓴다.
 */
@RunWith(RobolectricTestRunner::class)
class PerfBenchmarkTest {
  private val clock = FakeClock(LocalDateTime.of(2026, 11, 21, 12, 0))
  private val stats = MonthlyStatsCalculator(clock.zone)
  private val bus = UserMessageBus()
  private lateinit var db: AppDatabase
  private lateinit var ledger: LedgerRepository
  private lateinit var budgets: BudgetRepository
  private lateinit var recurring: RecurringRepository
  private lateinit var settings: SettingsRepository
  private val results = linkedMapOf<String, Long>()

  @After fun tearDown() { if (::db.isInitialized) db.close() }

  @Test fun perf20k() = run(20_000)
  @Test fun perf50k() = run(50_000)

  private fun run(count: Int) {
    Assume.assumeTrue("MF_PERF=1 일 때만 잰다", System.getenv("MF_PERF") != null)
    db = inMemoryDb()
    ledger = LedgerRepository(db, clock)
    budgets = BudgetRepository(db)
    recurring = RecurringRepository(db, ledger, clock)
    settings = testSettingsRepository()
    seed(count)

    // Warm-up: class loading, JIT and SQLite statement caches would otherwise land on the first flow measured.
    runBlocking { db.transactionDao().observeAll().first() }

    time("목록 전체 읽기 (observeAll 1회)") { runBlocking { db.transactionDao().observeAll().first() } }

    val titles = TitlesRepository(db, ledger, settings, recurring, clock)
    val home = HomeViewModel(ledger, budgets, settings, CardRepository(db, clock), SampleDataSeeder(ledger, budgets, recurring, clock), stats, bus, clock, recurring, titles, db)
    time("홈 첫 화면 (요약·점수)") { await(home.uiState) { !it.isLoading && it.score != null } }
    time("홈 칭호 계산") { await(home.titleState) { it != null } }
    time("설정 1건 변경 → 칭호 갱신 (대기 300ms 포함)") {
      runBlocking { settings.setThemeMode(com.moneyflow.data.repository.ThemeMode.DARK) }
      await(home.titleState) { it?.settings?.themeMode == com.moneyflow.data.repository.ThemeMode.DARK }
    }
    runBlocking { settings.setThemeMode(com.moneyflow.data.repository.ThemeMode.SYSTEM) }
    close(home)

    runBlocking { settings.setHouseholdMode(HouseholdMode.COUPLE); settings.setCoupleHomeCombined(true) }
    val couple = HomeViewModel(ledger, budgets, settings, CardRepository(db, clock), SampleDataSeeder(ledger, budgets, recurring, clock), stats, bus, clock, recurring, TitlesRepository(db, ledger, settings, recurring, clock), db)
    time("홈 첫 화면 (부부 합산)") { await(couple.uiState) { !it.isLoading && it.coupleLabel != null } }
    close(couple)
    runBlocking { settings.setHouseholdMode(HouseholdMode.SOLO); settings.setCoupleHomeCombined(false) }

    val ledgerVm = LedgerViewModel(ledger, SelectedMonthStore(clock), stats, bus, clock, settings)
    time("가계부 이번 달 목록·달력") { await(ledgerVm.uiState) { !it.isLoading && it.dailyExpense.isNotEmpty() } }
    val before = ledgerVm.uiState.value.transactions.size
    time("가계부 검색 (입력 → 결과, 대기 250ms 포함)") {
      ledgerVm.setQuery("스타벅스")
      await(ledgerVm.uiState) { it.filters.query == "스타벅스" }
    }
    check(ledgerVm.uiState.value.transactions.size <= before)
    close(ledgerVm)

    val analytics = AnalyticsViewModel(ledger, SelectedMonthStore(clock), stats, clock, budgets, settings, recurring, CardRepository(db, clock), com.moneyflow.ai.AnalysisWriter({ null }, { "" }))
    time("분석 (AI 분석 질문 4개·속도 포함)") { await(analytics.uiState) { !it.isLoading && it.insights != null } }
    close(analytics)

    val yearly = YearlyReportViewModel(ApplicationProvider.getApplicationContext(), ledger, stats, clock)
    time("연간 결산") { await(yearly.report) { it != null } }
    close(yearly)

    val dec2 = FakeClock(LocalDateTime.of(2026, 12, 2, 9, 0))
    val recap = RecapViewModel(SavedStateHandle(), ledger, budgets, settings, dec2, bus)
    time("월간 결산") { await(recap.uiState) { it.data != null } }
    close(recap)

    val family = FamilyRepository(db, BackupRepository(db, settings, clock), settings, clock)
    val deals = DealLedgerViewModel(ledger, settings, clock, family)
    time("받을 돈 장부") { await(deals.debts) { it != null } }
    time("경조사 장부 (가족 포함)") { await(deals.events) { it != null } }
    close(deals)

    time("위젯 갱신 계산 (이번 달 + 살림 점수)") {
      runBlocking {
        val month = YearMonth.from(clock.today())
        val txs = db.transactionDao().getBetween(MonthKeys.startMillis(month, clock.zone), MonthKeys.endMillis(month, clock.zone))
        com.moneyflow.widget.WidgetContent.of(txs, clock.today(), clock.zone, 2_000_000, hidden = false)
        val all = db.transactionDao().observeAll().first()
        com.moneyflow.domain.HouseholdScore.compute(clock.today(), month, all, db.accountDao().getAll(), 2_000_000, emptySet(), clock.zone)
      }
    }

    val backup = BackupRepository(db, settings, clock)
    var file = ByteArray(0)
    time("백업 만들기 (전체)") { file = runBlocking { backup.createBackup("pw-1234".toCharArray(), "perf") } }
    time("가족 파일 만들기 (생활비만)") { runBlocking { backup.createBackup("pw-1234".toCharArray(), "perf", recordAsBackup = false, familyScope = FamilyShareScope.SHARED_ONLY) } }
    time("백업 복원 (읽기 + 바꿔 넣기)") { runBlocking { backup.restore(backup.readBackup(file, "pw-1234".toCharArray())) } }

    // One new record while the home screen is open: how long until the home reflects it.
    val live = HomeViewModel(ledger, budgets, settings, CardRepository(db, clock), SampleDataSeeder(ledger, budgets, recurring, clock), stats, bus, clock, recurring, TitlesRepository(db, ledger, settings, recurring, clock), db)
    await(live.uiState) { !it.isLoading && it.score != null }
    val expenseBefore = live.uiState.value.monthlyExpense
    time("내역 1건 추가 → 홈 갱신") {
      runBlocking {
        ledger.addTransaction(TransactionEntity(type = TransactionType.EXPENSE, amount = 12_345, category = "식비", accountId = 1, timestamp = clock.nowMillis(), memo = "측정"))
      }
      await(live.uiState) { it.monthlyExpense == expenseBefore + 12_345 }
    }
    close(live)

    val plans = listOf(
      "SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY timestamp DESC, id DESC",
      "SELECT * FROM transactions WHERE deletedAt IS NULL AND timestamp BETWEEN 1 AND 2 ORDER BY timestamp DESC, id DESC",
      "SELECT * FROM transactions WHERE deletedAt IS NULL AND accountId = 1 AND timestamp BETWEEN 1 AND 2",
      "SELECT * FROM transactions WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id DESC",
      "SELECT dedupKey FROM transactions WHERE deletedAt IS NOT NULL AND deletedAt < 5 AND dedupKey IS NOT NULL",
      "SELECT COUNT(*) FROM transactions WHERE dedupKey = 'k'",
      "SELECT * FROM family_transactions WHERE timestamp BETWEEN 1 AND 2"
    ).associateWith { q ->
      db.openHelper.readableDatabase.query("EXPLAIN QUERY PLAN $q").use { c -> buildList { while (c.moveToNext()) add(c.getString(3)) }.joinToString(" / ") }
    }
    val report = buildString {
      appendLine("MoneyFlow perf — 내 내역 $count 건 + 가족 3명 × 10,000 건")
      results.forEach { (k, v) -> appendLine("%-40s %6d ms".format(k, v)) }
      appendLine("-- query plans")
      plans.forEach { (q, p) -> appendLine("$q\n    → $p") }
    }
    println(report)
    File("build/perf").apply { mkdirs() }.resolve("perf-$count.txt").writeText(report)
  }

  private fun time(label: String, block: () -> Unit) {
    System.err.println("perf: $label …")
    val t0 = System.nanoTime()
    block()
    results[label] = (System.nanoTime() - t0) / 1_000_000
  }

  /** Subscribes like a screen would and pumps the main looper until [done] holds. */
  private fun <T> await(flow: StateFlow<T>, done: (T) -> Boolean) {
    val scope = CoroutineScope(Dispatchers.IO)
    scope.launch { flow.collect { } }
    val deadline = System.currentTimeMillis() + 90_000
    while (!done(flow.value)) {
      // Advances the main looper's virtual clock too, so debounce()/delay() on the main thread can fire.
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(1))
      Thread.sleep(1)
      check(System.currentTimeMillis() < deadline) { "90초 안에 준비되지 않았어요: ${flow.value.toString().take(600)}" }
    }
    scope.cancel()
  }

  private fun close(vm: ViewModel) { vm.viewModelScope.cancel() }

  private fun seed(count: Int) = runBlocking {
    val accounts = listOf(
      AccountEntity(id = 1, name = "생활비 통장", bankName = "토스뱅크", accountType = AccountType.BANK, balance = 5_000_000),
      AccountEntity(id = 2, name = "신한카드", bankName = "신한카드", accountType = AccountType.CREDIT_CARD, balance = 0, isDebt = true),
      AccountEntity(id = 3, name = "우리카드", bankName = "우리카드", accountType = AccountType.CREDIT_CARD, balance = 0, isDebt = true)
    )
    db.backupDao().insertAccounts(accounts)
    val rnd = Random(42)
    val start = clock.millis(LocalDateTime.of(2021, 11, 21, 0, 0))
    val end = clock.nowMillis()
    val shops = listOf("스타벅스", "이마트", "GS25", "쿠팡", "배달의민족", "한우마을", "지하철", "주유소", "다이소", "CU")
    val cats = listOf("카페/간식", "생활/마트", "편의점", "쇼핑", "식비", "식비", "교통", "자동차", "생활/마트", "편의점")
    val txs = (1..count).map { i ->
      val k = rnd.nextInt(shops.size)
      val ts = start + (end - start) * i / count
      val income = i % 40 == 0
      TransactionEntity(
        type = if (income) TransactionType.INCOME else TransactionType.EXPENSE,
        amount = if (income) 3_450_000 else 1_000L + rnd.nextInt(80_000),
        category = if (income) "급여" else cats[k],
        accountId = if (income) 1 else 1L + rnd.nextInt(3),
        accountName = accounts[if (income) 0 else rnd.nextInt(3)].name,
        timestamp = ts,
        memo = if (income) "월급" else shops[k] + if (i % 17 == 0) " #여행" else "",
        source = if (i % 3 == 0) TransactionSource.NOTIFICATION else TransactionSource.MANUAL,
        dedupKey = if (i % 3 == 0) "n:$i" else null,
        owner = if (i % 11 == 0) MoneyOwner.PERSONAL else MoneyOwner.SHARED,
        dealKind = when { i % 97 == 0 -> DealKind.DUTCH; i % 101 == 0 -> DealKind.EVENT; i % 103 == 0 -> DealKind.RECEIVABLE; else -> DealKind.NORMAL },
        splitPeople = if (i % 97 == 0) "지수,민준" else if (i % 103 == 0) "서연" else null,
        deletedAt = if (i % 500 == 0) end - 86_400_000L else null
      )
    }
    txs.chunked(5_000).forEach { db.backupDao().insertTransactions(it) }
    budgets.saveBudget(YearMonth.from(clock.today()), 2_000_000, emptyMap())
    val fam = db.familyDao()
    listOf("아내", "아들", "딸").forEachIndexed { m, name ->
      val id = fam.insertMember(FamilyMemberEntity(name = name, deviceId = "dev-$m", backupCreatedAt = end, importedAt = end))
      fam.insertTransactions((1..10_000).map { j ->
        val k = rnd.nextInt(shops.size)
        FamilyTransactionEntity(
          memberId = id, type = if (j % 40 == 0) TransactionType.INCOME else TransactionType.EXPENSE,
          amount = 1_000L + rnd.nextInt(60_000), category = cats[k], timestamp = start + (end - start) * j / 10_000, memo = shops[k],
          dealKind = if (j % 101 == 0) DealKind.EVENT else DealKind.NORMAL
        )
      })
    }
  }
}
