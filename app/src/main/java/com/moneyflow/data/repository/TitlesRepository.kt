package com.moneyflow.data.repository

import com.moneyflow.data.local.AppDatabase
import com.moneyflow.domain.TitleInput
import com.moneyflow.domain.TitleStatus
import com.moneyflow.domain.Titles
import com.moneyflow.domain.AppClock
import java.time.Instant
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

/** 칭호 상태: 지금 데이터로 계산하고, 조건을 채운 칭호는 저장해서 다시는 빼지 않는다. */
data class TitlesState(
  val statuses: List<TitleStatus>,
  val settings: AppSettings
) {
  val unlockedCount: Int get() = statuses.count { it.unlocked }
  /** 받았지만 홈에서 아직 알리지 않은 칭호. */
  val unseen: List<TitleStatus> get() = statuses.filter { it.unlocked && it.def.id !in settings.titlesSeen }
}

@Singleton
class TitlesRepository @Inject constructor(
  private val db: AppDatabase,
  private val ledger: LedgerRepository,
  private val settings: SettingsRepository,
  private val recurring: RecurringRepository,
  private val clock: AppClock
) {
  private val familyDao = db.familyDao()

  val state: Flow<TitlesState> = stateFrom(ledger.transactions)

  /** Titles computed now, from records read now (not the shared list, which can lag a just-saved record). */
  suspend fun current(): TitlesState = stateFrom(flow { emit(ledger.allTransactionsNow()) }).first()

  /**
   * Inputs of one evaluation. Lists are compared by identity: combine() hands back the same list object until
   * its source emits again, so a settings-only change (sync time, widget, theme…) reuses the last statuses
   * instead of re-scoring every record. Same inputs → same statuses, so results are unchanged.
   */
  private class EvalKey(
    val txs: Any, val accounts: Any, val budgets: Any, val rec: Any, val family: Any,
    val today: java.time.LocalDate, val emergency: Set<Long>,
    val mode: com.moneyflow.data.repository.HouseholdMode, val memberCount: Int,
    val unlocked: Map<Int, java.time.LocalDate>
  ) {
    fun sameAs(o: EvalKey?): Boolean = o != null && txs === o.txs && accounts === o.accounts &&
      budgets === o.budgets && rec === o.rec && family === o.family && today == o.today &&
      emergency == o.emergency && mode == o.mode && memberCount == o.memberCount && unlocked == o.unlocked
  }

  private fun stateFrom(transactions: Flow<List<com.moneyflow.data.model.TransactionEntity>>): Flow<TitlesState> = flow {
    // Inside flow { }: each collector (home, 칭호 도감) keeps its own last result, so nothing is shared across threads.
    var lastKey: EvalKey? = null
    var lastStatuses: List<TitleStatus> = emptyList()
    var lastFamily: Any? = null
    var lastFamilyMonths: Map<Long, Set<YearMonth>> = emptyMap()
    emitAll(combine(
      transactions,
      ledger.accounts,
      db.budgetDao().observeAllBudgets(),
      recurring.items,
      combine(settings.settings, familyDao.observeMembers(), familyDao.observeBetween(0L, Long.MAX_VALUE)) { s, m, f -> Triple(s, m, f) }
    ) { txs, accounts, budgets, rec, (s, members, family) ->
      val zone = clock.zone
      val today = clock.today()
      val mode = s.householdModeWith(hasFamilyMembers = members.isNotEmpty())
      val key = EvalKey(txs, accounts, budgets, rec, family, today, s.emergencyAccountIds, mode, members.size, s.titlesUnlocked)
      if (!key.sameAs(lastKey)) {
        if (family !== lastFamily) {
          lastFamilyMonths = family.groupBy { it.memberId }
            .mapValues { (_, l) -> l.map { YearMonth.from(Instant.ofEpochMilli(it.timestamp).atZone(zone)) }.toSet() }
          lastFamily = family
        }
        val input = TitleInput(
          today = today,
          zone = zone,
          transactions = txs,
          accounts = accounts,
          budgets = budgets,
          recurring = rec,
          emergencyAccountIds = s.emergencyAccountIds,
          mode = mode,
          familyMemberCount = members.size,
          familyRecordMonths = lastFamilyMonths
        )
        lastStatuses = Titles.evaluate(input, s.titlesUnlocked)
        lastKey = key
      }
      TitlesState(lastStatuses, s)
    }.distinctUntilChanged())
  }

  /** Saves titles that are met now. Call whenever [state] changes. */
  suspend fun persistNew(state: TitlesState) {
    val fresh = Titles.newlyMet(state.statuses, state.settings.titlesUnlocked)
    if (fresh.isNotEmpty()) settings.addUnlockedTitles(fresh, clock.today())
  }

  /**
   * First run of the feature: titles an existing user already qualifies for are saved as seen,
   * so home does not announce a dozen at once (they are listed in 칭호 도감).
   */
  suspend fun markSeen(ids: Collection<Int>) = settings.markTitlesSeen(ids)
}
