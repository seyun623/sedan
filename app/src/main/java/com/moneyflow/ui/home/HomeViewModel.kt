package com.moneyflow.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.SavingGoalEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.spending
import com.moneyflow.data.repository.BudgetRepository
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.MonthBudget
import com.moneyflow.data.repository.SampleDataSeeder
import com.moneyflow.data.repository.SettingsRepository
import com.moneyflow.domain.AppClock
import com.moneyflow.domain.CategorySpend
import com.moneyflow.domain.MonthlyStatsCalculator
import com.moneyflow.domain.MonthlyTrendItem
import com.moneyflow.ui.common.UserMessageBus
import com.moneyflow.util.Formatters
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import com.moneyflow.domain.todayFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class HomeUiState(
  val isLoading: Boolean = true,
  val accounts: List<AccountEntity> = emptyList(),
  val totalAssets: Long = 0,
  val totalDebts: Long = 0,
  val netWorth: Long = 0,
  /** Always the real current month (home does not follow the ledger's month picker). */
  val month: YearMonth = YearMonth.now(),
  val monthLabel: String = "",
  val monthlyIncome: Long = 0,
  val monthlyExpense: Long = 0,
  val budget: MonthBudget? = null,
  val budgetExpense: Long = 0,
  /** 0..1, 0 when no budget is set. */
  val budgetSpentRatio: Float = 0f,
  val remainingBudget: Long = 0,
  val categoryBreakdown: List<CategorySpend> = emptyList(),
  /** Last 6 months of real spending, oldest first. */
  val monthlyTrends: List<MonthlyTrendItem> = emptyList(),
  /** Spending change vs last month in %, null if last month had no spending. */
  val expenseChangeVsLastMonthPct: Float? = null,
  val recentTransactions: List<TransactionEntity> = emptyList(),
  val goals: List<SavingGoalEntity> = emptyList(),
  val isLockEnabled: Boolean = false,
  /** 실적 status of cards that have 실적 settings. */
  val cardStatuses: List<com.moneyflow.domain.card.CardStatus> = emptyList(),
  /** "어디서 어떤 카드?" rows from registered card benefits. */
  val cardGuide: List<com.moneyflow.domain.card.CardGuideRow> = emptyList(),
  /** 포인트 모아보기 (2.20): saved point balances of existing card accounts. */
  val cardPoints: Map<Long, com.moneyflow.domain.card.CardPoint> = emptyMap(),
  /** 시작하기 checklist (empty when finished or closed). */
  val startSteps: List<com.moneyflow.domain.StartStep> = emptyList(),
  /** 3.4 살림 점수 (null while loading). */
  val score: com.moneyflow.domain.HouseholdScoreResult? = null,
  /** Change vs last month's final score, null without last-month records. */
  val scoreDelta: Int? = null,
  val scoreHidden: Boolean = false,
  /** 3.5: days 1–3, the month whose 결산 card is shown (null = no card). */
  val recapMonth: YearMonth? = null,
  val emergencyAccountIds: Set<Long> = emptySet(),
  /** Spending last month up to the same day, null when last month had none. */
  val lastMonthSameDayExpense: Long? = null,
  /** Remaining budget ÷ days left (today included), 0 without a budget. */
  val dailyAllowance: Long = 0,
  /** 오늘 챙길 것: only what is due within 7 days. */
  val upcoming: List<UpcomingItem> = emptyList(),
  /** 3.5 받을 돈 장부에서 아직 못 받은 몫 (건수, 금액). */
  val receivableCount: Int = 0,
  val receivableAmount: Long = 0,
  /** Spending in the last 7 days and the 7 days before. */
  val weekExpense: Long = 0,
  val prevWeekExpense: Long = 0,
  val hasTransactions: Boolean = false,
  /** 3.5 부부 합산: 카드 위 작은 이름 ("부부 합산" / "부부 합산 · 예산은 내 예산 기준"), null = 내 숫자. */
  val coupleLabel: String? = null,
  /** "지수 기록 · 어제 오후 3시 기준". */
  val coupleFreshness: String? = null,
  /** 부부 합산을 골랐지만 배우자 기록이 아직 없음 → "배우자 기록을 불러오면 합산돼요 ›". */
  val coupleHint: Boolean = false,
  /** "처음 할 일" for a user with no records yet. */
  val firstSteps: List<com.moneyflow.domain.StartStep> = emptyList(),
  /** 3.4 질문형 시작하기를 마쳤는지 (true while loading so it never flashes). */
  val onboardingDone: Boolean = true
) {
  val hasNoAccounts: Boolean get() = !isLoading && accounts.isEmpty()
  val isNewUser: Boolean get() = !isLoading && accounts.isNotEmpty() && !hasTransactions
}

/** A payment due soon (card bill or 고정 거래). */
data class UpcomingItem(val title: String, val date: java.time.LocalDate, val amount: Long, val daysLeft: Int)

/** Items due from today through today + 7 days, soonest first (pure, testable). */
internal fun upcomingWithin7Days(
  today: java.time.LocalDate,
  accounts: List<AccountEntity>,
  recurring: List<com.moneyflow.data.model.RecurringTransactionEntity>
): List<UpcomingItem> {
  fun nextDate(day: Int): java.time.LocalDate {
    val thisMonth = YearMonth.from(today)
    val d = thisMonth.atDay(day.coerceIn(1, thisMonth.lengthOfMonth()))
    if (!d.isBefore(today)) return d
    val next = thisMonth.plusMonths(1)
    return next.atDay(day.coerceIn(1, next.lengthOfMonth()))
  }
  val month = com.moneyflow.domain.MonthKeys.of(YearMonth.from(today))
  val cards = accounts.filter { it.isDebt && it.paymentDay > 0 && it.balance > 0 }.map { a ->
    val d = nextDate(a.paymentDay)
    UpcomingItem("${a.name} 결제", d, a.balance, java.time.temporal.ChronoUnit.DAYS.between(today, d).toInt())
  }
  val fixed = recurring.filter { it.isActive && it.type == com.moneyflow.data.model.TransactionType.EXPENSE }.mapNotNull { r ->
    var d = nextDate(r.dayOfMonth)
    // Already recorded this month → the next one is next month.
    if (YearMonth.from(d) == YearMonth.from(today) && r.lastExecutedMonth == month) {
      val next = YearMonth.from(today).plusMonths(1)
      d = next.atDay(r.dayOfMonth.coerceIn(1, next.lengthOfMonth()))
    }
    UpcomingItem(r.title, d, r.amount, java.time.temporal.ChronoUnit.DAYS.between(today, d).toInt())
  }
  return (cards + fixed).filter { it.daysLeft in 0..7 }.sortedBy { it.date }
}

@HiltViewModel
class HomeViewModel @Inject constructor(
  private val ledger: LedgerRepository,
  private val budgets: BudgetRepository,
  private val settings: SettingsRepository,
  private val cards: com.moneyflow.data.repository.CardRepository,
  private val seeder: SampleDataSeeder,
  private val stats: MonthlyStatsCalculator,
  private val messages: UserMessageBus,
  private val clock: AppClock,
  private val recurring: com.moneyflow.data.repository.RecurringRepository,
  private val titles: com.moneyflow.data.repository.TitlesRepository,
  private val db: com.moneyflow.data.local.AppDatabase
) : ViewModel() {

  /** 칭호 (3.5): 점수 꾸미기와 새로 받은 칭호 알림. 조건을 채운 칭호는 여기서 저장한다(앱 시작·내역 변경 때). */
  @OptIn(kotlinx.coroutines.FlowPreview::class)
  val titleState: StateFlow<com.moneyflow.data.repository.TitlesState?> =
    // Settings change often (sync times, widget, …): wait for a quiet moment instead of re-scoring every write.
    titles.state.debounce(300).flowOn(kotlinx.coroutines.Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.Eagerly, null)

  init {
    viewModelScope.launch {
      titleState.collect { st ->
        if (st != null) runCatching { titles.persistNew(st) }
      }
    }
  }

  fun markTitlesSeen(ids: List<Int>) = viewModelScope.launch { titles.markSeen(ids) }


  @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
  val uiState: StateFlow<HomeUiState> = clock.todayFlow()
    .distinctUntilChanged()
    .flatMapLatest { today -> state(today) }
    .flowOn(kotlinx.coroutines.Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

  private fun state(today: java.time.LocalDate) = YearMonth.from(today).let { month -> combine(
    ledger.accounts,
    ledger.transactions,
    ledger.goals,
    combine(budgets.observeBudget(month), settings.settings) { b, st -> budgets.withCarry(b, st.budgetCarryOver, clock.zone) },
    combine(settings.settings, cards.statuses, cards.guide, recurring.items, familyMonth(month)) { s, c, g, r, f -> Extras(s, c, g, r, f) }
  ) { accounts, txs, goals, myBudget, (s, cardStatuses, cardGuide, recurringItems, family) ->
    val assets = accounts.filter { !it.isDebt }.sumOf { it.balance }
    val debts = accounts.filter { it.isDebt }.sumOf { it.balance }
    val monthTxs = stats.inMonth(txs, month)
    val couple = if (s.effectiveHouseholdMode == com.moneyflow.data.repository.HouseholdMode.COUPLE && s.coupleHomeCombined)
      com.moneyflow.domain.CoupleHome.summarize(monthTxs, family.second, family.first, myBudget.total, s.familyBudget, s.familyUnmergedPairs, clock.zone) else null
    val coupleWanted = s.effectiveHouseholdMode == com.moneyflow.data.repository.HouseholdMode.COUPLE && s.coupleHomeCombined
    val budget = if (couple != null) myBudget.copy(total = couple.budget) else myBudget
    val budgetExpense = couple?.budgetExpense ?: stats.budgetExpense(monthTxs)
    val trends = stats.monthlyTrends(txs, month, month)
    val zone = clock.zone
    val score = com.moneyflow.domain.HouseholdScore.compute(today, month, txs, accounts, myBudget.total, s.emergencyAccountIds, zone)
    val prevMonth = month.minusMonths(1)
    val hasPrevRecords = stats.inMonth(txs, prevMonth).isNotEmpty()
    val prevScore = if (hasPrevRecords) com.moneyflow.domain.HouseholdScore.compute(today, prevMonth, txs, accounts, myBudget.total, s.emergencyAccountIds, zone) else null
    fun dateOf(t: TransactionEntity) = java.time.Instant.ofEpochMilli(t.timestamp).atZone(zone).toLocalDate()
    val prevSameDay = stats.inMonth(txs, prevMonth).filter { dateOf(it).dayOfMonth <= today.dayOfMonth }
    val daysLeft = month.lengthOfMonth() - today.dayOfMonth + 1
    // Day boundaries in millis (no per-record date conversion over all records).
    fun spentBetween(from: java.time.LocalDate, to: java.time.LocalDate): Long {
      val start = com.moneyflow.domain.MonthKeys.dayStartMillis(from, zone)
      val end = minOf(com.moneyflow.domain.MonthKeys.dayEndMillis(to, zone), com.moneyflow.domain.MonthKeys.dayEndMillis(today, zone))
      return txs.filter { it.timestamp in start..end }.sumOf { it.spending }.coerceAtLeast(0)
    }
    val debtBook = com.moneyflow.domain.DealLedgers.debtBook(txs, s.receivedDebts)
    HomeUiState(
      isLoading = false,
      accounts = accounts,
      totalAssets = assets,
      totalDebts = debts,
      netWorth = assets - debts,
      month = month,
      monthLabel = Formatters.formatMonth(month),
      monthlyIncome = stats.totalIncome(monthTxs),
      monthlyExpense = couple?.expense ?: stats.totalExpense(monthTxs),
      coupleLabel = couple?.let { if (it.usesFamilyBudget) "부부 합산" else "부부 합산 · 예산은 내 예산 기준" },
      coupleFreshness = couple?.let { com.moneyflow.domain.CoupleHome.freshness(it.partnerNames, it.partnerAsOf, today, zone) },
      coupleHint = coupleWanted && couple == null,
      budget = budget,
      budgetExpense = budgetExpense,
      budgetSpentRatio = if (budget.total > 0) (budgetExpense.toFloat() / budget.total).coerceIn(0f, 1f) else 0f,
      remainingBudget = budget.total - budgetExpense,
      categoryBreakdown = stats.categoryBreakdown(monthTxs),
      monthlyTrends = trends,
      expenseChangeVsLastMonthPct = trends.lastOrNull()?.changeVsPrevPct,
      // Future installment parts / scheduled items are not "recent".
      recentTransactions = clock.nowMillis().let { now -> txs.filter { it.timestamp <= now }.take(RECENT_COUNT) },
      goals = goals,
      isLockEnabled = s.isLockEnabled,
      cardStatuses = cardStatuses.filter { it.target > 0 },
      cardGuide = cardGuide,
      startSteps = com.moneyflow.domain.StartGuide.steps(
        hasAccounts = accounts.isNotEmpty(),
        autoCaptureAvailable = com.moneyflow.BuildConfig.AUTO_CAPTURE_AVAILABLE,
        hasAutoRecords = txs.any { it.source == com.moneyflow.data.model.TransactionSource.NOTIFICATION || it.source == com.moneyflow.data.model.TransactionSource.SMS },
        budgetSet = myBudget.isSet,
        familyOn = s.familySyncEnabled,
        backupOn = s.autoBackupEnabled || s.lastBackupAt > 0
      ).takeIf { com.moneyflow.domain.StartGuide.visible(it, s.startGuideDismissed, s.startGuideForced) }.orEmpty(),
      cardPoints = s.cardPoints.filterKeys { id -> accounts.any { it.id == id } }.filterValues { it.amount > 0 },
      score = score,  // 점수는 부부 합산이어도 내 기록 기준
      scoreDelta = prevScore?.let { score.total - it.total },
      scoreHidden = s.homeScoreHidden,
      recapMonth = com.moneyflow.domain.MonthlyRecap.homeCardMonth(today, hasPrevRecords, s.recapDismissedMonth),
      onboardingDone = s.onboardingDone,
      emergencyAccountIds = s.emergencyAccountIds,
      lastMonthSameDayExpense = if (hasPrevRecords && couple == null) stats.budgetExpense(prevSameDay) else null,
      dailyAllowance = if (budget.total > 0 && daysLeft > 0) ((budget.total - budgetExpense).coerceAtLeast(0) / daysLeft) else 0,
      upcoming = upcomingWithin7Days(today, accounts, recurringItems),
      receivableCount = debtBook.openCount,
      receivableAmount = debtBook.outstanding,
      weekExpense = spentBetween(today.minusDays(6), today),
      prevWeekExpense = spentBetween(today.minusDays(13), today.minusDays(7)),
      hasTransactions = txs.isNotEmpty(),
      firstSteps = listOf(
        com.moneyflow.domain.StartStep("first", "첫 내역 적기", "직접 적거나 영수증을 찍어요", txs.isNotEmpty()),
        com.moneyflow.domain.StartStep("capture", "결제 자동 기록 켜기", "무엇을 읽는지 보고 하나씩 켜요", txs.any { it.source.isAutoCaptured }),
        com.moneyflow.domain.StartStep("budget", "한 달 예산 정하기", "정하면 남은 돈을 매일 알려 드려요", myBudget.isSet)
      ) + if (s.effectiveHouseholdMode == com.moneyflow.data.repository.HouseholdMode.SOLO) emptyList() else listOf(
        com.moneyflow.domain.StartStep(
          "family",
          if (s.effectiveHouseholdMode == com.moneyflow.data.repository.HouseholdMode.COUPLE) "배우자 초대하기" else "가족 초대하기",
          "함께 쓰면 생활비를 같이 봐요",
          s.familySyncEnabled
        )
      )
    )
  } }

  private data class Extras(
    val s: com.moneyflow.data.repository.AppSettings,
    val statuses: List<com.moneyflow.domain.card.CardStatus>,
    val guide: List<com.moneyflow.domain.card.CardGuideRow>,
    val recurring: List<com.moneyflow.data.model.RecurringTransactionEntity>,
    val family: Pair<List<com.moneyflow.data.model.FamilyMemberEntity>, List<com.moneyflow.data.model.FamilyTransactionEntity>>
  )

  /** 이번 달 불러온 가족 기록 (부부 합산 홈). */
  private fun familyMonth(month: YearMonth) = combine(
    db.familyDao().observeMembers(),
    db.familyDao().observeBetween(
      com.moneyflow.domain.MonthKeys.startMillis(month, clock.zone),
      com.moneyflow.domain.MonthKeys.endMillis(month, clock.zone)
    )
  ) { m, t -> m to t }

  fun setScoreHidden(hidden: Boolean) = viewModelScope.launch { settings.setHomeScoreHidden(hidden) }

  fun toggleEmergencyAccount(id: Long) = viewModelScope.launch {
    val now = uiState.value.emergencyAccountIds
    settings.setEmergencyAccounts(if (id in now) now - id else now + id)
  }

  fun dismissStartGuide() = viewModelScope.launch { settings.setStartGuideDismissed() }

  fun dismissRecap(month: YearMonth) = viewModelScope.launch { settings.setRecapDismissed(month) }

  fun addAccount(
    name: String, bankName: String, type: AccountType, accountNumber: String,
    balance: Long, colorHex: Long, isDebt: Boolean, paymentDay: Int = 0
  ) = viewModelScope.launch {
    ledger.addAccount(
      AccountEntity(
        name = name.trim(), bankName = bankName.trim(), accountType = type,
        accountNumber = accountNumber.trim(), balance = balance, colorHex = colorHex, isDebt = isDebt, paymentDay = paymentDay
      )
    )
    messages.show("'${name.trim()}' 계좌를 추가했어요.")
  }

  fun transfer(from: AccountEntity, to: AccountEntity, amount: Long, memo: String) = viewModelScope.launch {
    runCatching { ledger.transfer(from, to, amount, memo) }
      .onSuccess { messages.show("${to.name}(으)로 ${Formatters.formatCurrency(amount)} 이체를 기록했어요.") }
      .onFailure { messages.show(com.moneyflow.util.UserErrors.message(it, "이체를 기록하지 못했어요.")) }
  }

  /** 시작하기 마침: 함께 쓰는 사람과 (고른 경우) 이번 달 예산을 저장. */
  fun finishOnboarding(mode: com.moneyflow.data.repository.HouseholdMode, monthlyBudget: Long?) = viewModelScope.launch {
    settings.setHouseholdMode(mode)
    if (monthlyBudget != null && monthlyBudget > 0) budgets.saveBudget(clock.currentMonth(), monthlyBudget, emptyMap())
    settings.setOnboardingDone()
  }

  fun loadSampleData() = viewModelScope.launch {
    if (seeder.canSeed()) {
      seeder.seed()
      messages.show("샘플 데이터를 불러왔어요. 설정에서 언제든 직접 수정할 수 있어요.")
    }
  }

  private companion object {
    const val RECENT_COUNT = 10
  }
}
