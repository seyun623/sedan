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
import kotlinx.coroutines.flow.first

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
  db: AppDatabase,
  ledger: LedgerRepository,
  private val settings: SettingsRepository,
  recurring: RecurringRepository,
  private val clock: AppClock
) {
  private val familyDao = db.familyDao()

  val state: Flow<TitlesState> = combine(
    ledger.transactions,
    ledger.accounts,
    db.budgetDao().observeAllBudgets(),
    recurring.items,
    combine(settings.settings, familyDao.observeMembers(), familyDao.observeBetween(0L, Long.MAX_VALUE)) { s, m, f -> Triple(s, m, f) }
  ) { txs, accounts, budgets, rec, (s, members, family) ->
    val zone = clock.zone
    val familyMonths = family.groupBy { it.memberId }
      .mapValues { (_, l) -> l.map { YearMonth.from(Instant.ofEpochMilli(it.timestamp).atZone(zone)) }.toSet() }
    val input = TitleInput(
      today = clock.today(),
      zone = zone,
      transactions = txs,
      accounts = accounts,
      budgets = budgets,
      recurring = rec,
      emergencyAccountIds = s.emergencyAccountIds,
      mode = s.householdModeWith(hasFamilyMembers = members.isNotEmpty()),
      familyMemberCount = members.size,
      familyRecordMonths = familyMonths
    )
    TitlesState(Titles.evaluate(input, s.titlesUnlocked), s)
  }.distinctUntilChanged()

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

  suspend fun current(): TitlesState = state.first()
}
