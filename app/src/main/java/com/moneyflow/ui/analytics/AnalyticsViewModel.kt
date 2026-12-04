package com.moneyflow.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.domain.AppClock
import com.moneyflow.domain.CategorySpend
import com.moneyflow.domain.MonthlyStatsCalculator
import com.moneyflow.domain.MonthlyTrendItem
import com.moneyflow.domain.WeeklyProgressItem
import com.moneyflow.ui.common.SelectedMonthStore
import com.moneyflow.util.Formatters
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class AnalyticsUiState(
  val month: YearMonth = YearMonth.now(),
  val monthLabel: String = "",
  val isCurrentMonth: Boolean = true,
  val monthlyIncome: Long = 0,
  val monthlyExpense: Long = 0,
  /** Expense / elapsed days (days so far for the current month, whole month otherwise). */
  val dailyAverageExpense: Long = 0,
  val elapsedDays: Int = 1,
  val categoryBreakdown: List<CategorySpend> = emptyList(),
  /** Monday..Sunday expense totals. */
  val weekdaySpend: List<Pair<String, Long>> = emptyList(),
  /** 6 months ending at the selected month, oldest first; real data only. */
  val monthlyTrends: List<MonthlyTrendItem> = emptyList(),
  /** Average over months in [monthlyTrends] that have any spending. */
  val averageMonthlyExpense: Long = 0,
  val weeklyProgress: List<WeeklyProgressItem> = emptyList(),
  /** Unfiltered expenses of the month, largest first (for "top spending"). */
  val topExpenses: List<TransactionEntity> = emptyList(),
  /** Unfiltered transactions of the month. */
  val monthTransactions: List<TransactionEntity> = emptyList(),
  /** #tag totals of the month. */
  val tags: List<com.moneyflow.util.TagSpend> = emptyList(),
  /** Month-end net worth for up to 12 months ending this month, oldest first. */
  val netWorth: List<com.moneyflow.domain.report.NetWorthPoint> = emptyList(),
  /** 첫 카드 결론 (null for a future month). */
  val pace: com.moneyflow.domain.AnalysisPace? = null,
  /** 질문 4개 (3.5 B8). */
  val insights: AnalysisInsights? = null,
  val isLoading: Boolean = true
)

/** The four analysis questions for the selected month: which to highlight and every rule-based answer. */
data class AnalysisInsights(
  val ranking: com.moneyflow.domain.AnalysisRanking,
  val answers: Map<com.moneyflow.domain.AnalysisQuestion, com.moneyflow.domain.AnalysisAnswer>,
  /** "yyyy-MM|today": AI rewording is limited per day. */
  val dayKey: String
) {
  fun polishKey(q: com.moneyflow.domain.AnalysisQuestion): String = "$dayKey|${q.id}|${answers[q]?.factsKey}"
}

/** Analytics never uses the ledger's search/filter state. */
@HiltViewModel
class AnalyticsViewModel @Inject constructor(
  ledger: LedgerRepository,
  private val monthStore: SelectedMonthStore,
  private val stats: MonthlyStatsCalculator,
  private val clock: AppClock,
  private val budgets: com.moneyflow.data.repository.BudgetRepository,
  private val settings: com.moneyflow.data.repository.SettingsRepository,
  recurring: com.moneyflow.data.repository.RecurringRepository,
  cards: com.moneyflow.data.repository.CardRepository,
  private val writer: com.moneyflow.ai.AnalysisWriter
) : ViewModel() {

  private val extras = combine(recurring.items, cards.statuses, settings.settings) { r, c, s -> Triple(r, c, s.emergencyAccountIds) }

  private val _polished = kotlinx.coroutines.flow.MutableStateFlow<Map<String, com.moneyflow.ai.PolishedAnswer>>(emptyMap())
  /** AI-reworded answers by [AnalysisInsights.polishKey]; absent → the rule text (자동 분석) is shown. */
  val polished: StateFlow<Map<String, com.moneyflow.ai.PolishedAnswer>> = _polished
  private val polishing = mutableSetOf<String>()

  @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
  private val budgetTotal = monthStore.month.flatMapLatest { month ->
    combine(budgets.observeBudget(month), settings.settings) { b, st -> budgets.withCarry(b, st.budgetCarryOver, clock.zone).total }
  }

  val uiState: StateFlow<AnalyticsUiState> = combine(ledger.transactions, ledger.accounts, monthStore.month, budgetTotal, extras) { all, accounts, month, budgetTotal, extra ->
    val monthTxs = stats.inMonth(all, month)
    val expense = stats.totalExpense(monthTxs)
    val elapsed = stats.elapsedDays(month, clock.today())
    val trends = stats.monthlyTrends(all, month, clock.currentMonth())
    AnalyticsUiState(
      month = month,
      monthLabel = Formatters.formatMonth(month),
      isCurrentMonth = month == clock.currentMonth(),
      monthlyIncome = stats.totalIncome(monthTxs),
      monthlyExpense = expense,
      dailyAverageExpense = expense / elapsed.coerceAtLeast(1),
      elapsedDays = elapsed,
      categoryBreakdown = stats.categoryBreakdown(monthTxs),
      weekdaySpend = stats.weekdaySpend(monthTxs),
      monthlyTrends = trends,
      averageMonthlyExpense = stats.averageMonthlyExpense(trends),
      weeklyProgress = stats.weeklyProgress(monthTxs, month),
      topExpenses = monthTxs.filter { it.type == TransactionType.EXPENSE }.sortedByDescending { it.amount },
      monthTransactions = monthTxs,
      tags = com.moneyflow.util.Tags.summarize(monthTxs),
      netWorth = com.moneyflow.domain.report.NetWorthHistory.monthly(accounts, all, clock.currentMonth(), 12, clock.zone, clock.nowMillis()),
      pace = com.moneyflow.domain.AnalysisPace.compute(month, clock.today(), budgetTotal, stats.budgetExpense(monthTxs)),
      insights = insights(all, accounts, month, budgetTotal, extra.first, extra.second, extra.third),
      isLoading = false
    )
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AnalyticsUiState())

  private fun insights(
    all: List<TransactionEntity>,
    accounts: List<com.moneyflow.data.model.AccountEntity>,
    month: YearMonth,
    budgetTotal: Long,
    recurring: List<com.moneyflow.data.model.RecurringTransactionEntity>,
    cards: List<com.moneyflow.domain.card.CardStatus>,
    emergencyIds: Set<Long>
  ): AnalysisInsights? {
    val today = clock.today()
    if (month.isAfter(YearMonth.from(today))) return null
    val input = com.moneyflow.domain.AnalysisQuestions.Input(today, month, all, accounts, recurring, cards, budgetTotal, emergencyIds, clock.zone)
    return AnalysisInsights(
      ranking = com.moneyflow.domain.AnalysisQuestions.rank(com.moneyflow.domain.AnalysisQuestions.signals(input)),
      answers = com.moneyflow.domain.AnalysisQuestion.entries.associateWith { com.moneyflow.domain.AnalysisQuestions.answer(it, input) },
      dayKey = "$month|$today"
    )
  }

  /** Asks the AI to reword an answer when the user turned that on; otherwise nothing happens. */
  fun requestPolish(q: com.moneyflow.domain.AnalysisQuestion) {
    val insights = uiState.value.insights ?: return
    val answer = insights.answers[q] ?: return
    val key = insights.polishKey(q)
    synchronized(polishing) { if (key in _polished.value || !polishing.add(key)) return }
    viewModelScope.launch {
      try {
        val result = writer.polish(answer, insights.dayKey)
        if (result.byAi) _polished.value = _polished.value + (key to result)
      } finally {
        synchronized(polishing) { polishing.remove(key) }
      }
    }
  }

  fun previousMonth() = monthStore.previous()
  fun nextMonth() = monthStore.next()
  fun goToCurrentMonth() = monthStore.resetToCurrent()
}
