package com.moneyflow.domain

import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.BudgetEntity
import com.moneyflow.data.model.FinanceCategories
import com.moneyflow.data.model.RecurringTransactionEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.model.spending
import com.moneyflow.data.repository.HouseholdMode
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

/*
 * 칭호 (3.5, docs/score-and-titles-review-2026-12.md 6장). 보상은 꾸미기만.
 * 규칙: 연속 조건 없음 · 돈을 써야 얻는 조건 없음 · 앱 연 횟수 없음 · 얻은 칭호는 회수하지 않음 ·
 * 가족 전용 칭호는 수집률에서 뺀다.
 */

enum class TitleLevel(val label: String) { EASY("쉬움"), NORMAL("보통"), HARD("어려움") }

/** 점수 게이지 모양. [HALF]가 기본. */
enum class GaugeStyle(val label: String) {
  HALF("반원"), RING("원형 링"), BAR("막대"), PIGGY("저금통 채우기"), STAIRS("계단"), DOUBLE_RING("이중 링"), NUMBER("숫자만")
}

/** 점수 카드 강조색. [BLUE]가 기본. */
enum class ScoreAccent(val label: String, val argb: Long) {
  BLUE("파랑", 0xFF0064FF),
  MINT("민트", 0xFF0CA678),
  SKY("하늘", 0xFF2F80ED),
  GOLD("골드", 0xFFB7791F),
  CORAL("코랄", 0xFFE8590C),
  DEEP_GREEN("딥그린", 0xFF1B7A4B)
}

/** 점수 카드 테두리. [NONE]이 기본. */
enum class CardFrame(val label: String) {
  NONE("없음"), DOTTED("점선"), ROUND("라운드"), RIBBON("리본"), NOTE("노트"), FAMILY("가족")
}

sealed class TitleReward(val label: String, val later: Boolean) {
  class Gauge(val style: GaugeStyle) : TitleReward("게이지 '${style.label}'", false)
  class Accent(val accent: ScoreAccent) : TitleReward("강조색 '${accent.label}'", false)
  class Frame(val frame: CardFrame) : TitleReward("카드 테두리 '${frame.label}'", false)
  /** 앱 아이콘·캐릭터: 로고·캐릭터 작업이 보류라 "추후" 지급. */
  class Later(what: String) : TitleReward(what, true)
}

data class TitleDef(
  val id: Int,
  val name: String,
  val level: TitleLevel,
  val condition: String,
  val rewards: List<TitleReward>,
  val familyOnly: Boolean = false
)

data class TitleStatus(
  val def: TitleDef,
  /** 0..1 */
  val progress: Float,
  /** 예: "2/3달", "1.4/3개월". */
  val progressText: String,
  /** 지금 조건을 채웠는지. */
  val met: Boolean,
  /** 처음 받은 날 (저장된 값). 받은 뒤에는 조건이 깨져도 그대로. */
  val unlockedOn: LocalDate?
) {
  val unlocked: Boolean get() = unlockedOn != null || met
}

/** Everything the evaluator reads. */
data class TitleInput(
  val today: LocalDate,
  val zone: ZoneId,
  val transactions: List<TransactionEntity>,
  val accounts: List<AccountEntity>,
  val budgets: List<BudgetEntity>,
  val recurring: List<RecurringTransactionEntity>,
  val emergencyAccountIds: Set<Long>,
  val mode: HouseholdMode,
  val familyMemberCount: Int,
  /** 가족 구성원별 기록이 있는 달 (불러온 가족 기록). */
  val familyRecordMonths: Map<Long, Set<YearMonth>>
)

object Titles {
  val all: List<TitleDef> = listOf(
    TitleDef(1, "첫 장", TitleLevel.EASY, "첫 내역 기록", listOf(TitleReward.Accent(ScoreAccent.MINT))),
    TitleDef(2, "계획의 시작", TitleLevel.EASY, "처음으로 한 달 예산 정하기", listOf(TitleReward.Gauge(GaugeStyle.RING))),
    TitleDef(3, "정리의 달인", TitleLevel.EASY, "고정 거래·구독 3개 이상 등록", listOf(TitleReward.Frame(CardFrame.DOTTED))),
    TitleDef(4, "쉬어 가는 날", TitleLevel.EASY, "기록을 시작한 뒤 지출 없는 날 1일 (연속 아니어도 돼요)", listOf(TitleReward.Accent(ScoreAccent.SKY))),
    TitleDef(5, "깔끔한 장부", TitleLevel.EASY, "이번 달 내역 5건 이상, '기타'로 남은 내역 0건", listOf(TitleReward.Frame(CardFrame.ROUND))),
    TitleDef(6, "함께 쓰는 집", TitleLevel.EASY, "가족·부부 모드에서 구성원 1명 이상 연결", listOf(TitleReward.Later("앱 아이콘 '두 잎' (추후)")), familyOnly = true),
    TitleDef(7, "꾸준한 기록가", TitleLevel.NORMAL, "한 달 중 15일 이상 기록 (연속 아니어도 돼요)", listOf(TitleReward.Gauge(GaugeStyle.BAR))),
    TitleDef(8, "예산 지킴이", TitleLevel.NORMAL, "예산 안에서 한 달 마감 1회", listOf(TitleReward.Gauge(GaugeStyle.PIGGY))),
    TitleDef(9, "저축 새싹", TitleLevel.NORMAL, "저축 이체를 기록한 달 누적 3개월", listOf(TitleReward.Accent(ScoreAccent.GOLD))),
    TitleDef(10, "구독 다이어트", TitleLevel.NORMAL, "고정 거래·구독 1개 이상 일시정지", listOf(TitleReward.Frame(CardFrame.RIBBON))),
    TitleDef(11, "한 달 방석", TitleLevel.NORMAL, "비상금 1개월분 이상 (비상금 통장을 고른 경우)", listOf(TitleReward.Accent(ScoreAccent.CORAL))),
    TitleDef(12, "다시 일어서기", TitleLevel.NORMAL, "예산을 넘긴 다음 달에 예산 안에서 마감", listOf(TitleReward.Gauge(GaugeStyle.STAIRS))),
    TitleDef(13, "꼼꼼한 메모", TitleLevel.NORMAL, "직접 적은 내역 누적 30건", listOf(TitleReward.Frame(CardFrame.NOTE))),
    TitleDef(14, "든든한 살림꾼", TitleLevel.HARD, "예산 안에서 마감한 달 누적 3회", listOf(TitleReward.Gauge(GaugeStyle.DOUBLE_RING))),
    TitleDef(15, "20% 클럽", TitleLevel.HARD, "한 달 저축률 20% 이상 1회 (3개월 평균 소득 기준)", listOf(TitleReward.Accent(ScoreAccent.DEEP_GREEN))),
    TitleDef(16, "등대", TitleLevel.HARD, "비상금 3개월분 이상 (비상금 통장을 고른 경우)", listOf(TitleReward.Later("앱 아이콘 '등대' (추후)"))),
    TitleDef(17, "일 년의 기록", TitleLevel.HARD, "기록이 있는 달 누적 12개월", listOf(TitleReward.Gauge(GaugeStyle.NUMBER), TitleReward.Later("캐릭터 포즈 '축하' (추후)"))),
    TitleDef(18, "모두의 가계부", TitleLevel.HARD, "한 달 동안 구성원 3명 이상이 각자 1건 이상 기록", listOf(TitleReward.Frame(CardFrame.FAMILY)), familyOnly = true)
  )

  fun def(id: Int): TitleDef? = all.firstOrNull { it.id == id }

  /** 수집률: 가족 전용 칭호는 빼고 계산한다. */
  fun collectionPercent(statuses: List<TitleStatus>): Int {
    val base = statuses.filter { !it.def.familyOnly }
    if (base.isEmpty()) return 0
    return (base.count { it.unlocked } * 100.0 / base.size).roundToInt()
  }

  /** 아직 못 받은 칭호 중 가장 가까운 것 (가족 전용은 가족·부부 모드에서만). */
  fun nextUp(statuses: List<TitleStatus>, mode: HouseholdMode): TitleStatus? =
    statuses.filter { !it.unlocked && (!it.def.familyOnly || mode != HouseholdMode.SOLO) && it.progress > 0f }
      .maxByOrNull { it.progress }

  /** Rewards the user may pick (from unlocked titles). Defaults are always available. */
  fun availableGauges(statuses: List<TitleStatus>): List<GaugeStyle> =
    listOf(GaugeStyle.HALF) + unlockedRewards(statuses).filterIsInstance<TitleReward.Gauge>().map { it.style }
  fun availableAccents(statuses: List<TitleStatus>): List<ScoreAccent> =
    listOf(ScoreAccent.BLUE) + unlockedRewards(statuses).filterIsInstance<TitleReward.Accent>().map { it.accent }
  fun availableFrames(statuses: List<TitleStatus>): List<CardFrame> =
    listOf(CardFrame.NONE) + unlockedRewards(statuses).filterIsInstance<TitleReward.Frame>().map { it.frame }

  private fun unlockedRewards(statuses: List<TitleStatus>) = statuses.filter { it.unlocked }.flatMap { it.def.rewards }

  fun evaluate(input: TitleInput, unlockedOn: Map<Int, LocalDate>): List<TitleStatus> {
    val zone = input.zone
    val today = input.today
    val current = YearMonth.from(today)
    // Each record's date is worked out once (this runs over every record on each change).
    val todayEnd = MonthKeys.dayEndMillis(today, zone)
    val txs = input.transactions.filter { !it.isDeleted && it.timestamp <= todayEnd }
    val dates = txs.map { MonthKeys.toLocalDate(it.timestamp, zone) }
    val dated = txs.zip(dates)
    val byMonth: Map<YearMonth, List<TransactionEntity>> =
      dated.groupBy({ YearMonth.from(it.second) }, { it.first })
    val datesByMonth: Map<YearMonth, List<LocalDate>> = dated.groupBy({ YearMonth.from(it.second) }, { it.second })
    val recordMonths = byMonth.keys
    val finished = recordMonths.filter { it.isBefore(current) }.sorted()

    fun budgetFor(m: YearMonth): Long {
      val key = m.toString()
      return input.budgets.filter { it.monthKey <= key }.maxByOrNull { it.monthKey }?.totalBudget ?: 0L
    }
    fun spentIn(m: YearMonth): Long =
      byMonth[m].orEmpty().filter { !it.isExcludedFromBudget }.sumOf { it.spending }.coerceAtLeast(0)
    val under = finished.filter { budgetFor(it) > 0 && spentIn(it) <= budgetFor(it) }
    val over = finished.filter { budgetFor(it) > 0 && spentIn(it) > budgetFor(it) }.toSet()

    // 비상금: 고른 통장 잔액 ÷ 최근 3개월 평균 지출.
    val emergencyMonths: Double? = run {
      val picked = input.accounts.filter { it.id in input.emergencyAccountIds && !it.isDebt }
      val spends = (0L..2L).map { current.minusMonths(it) }.map { m -> byMonth[m].orEmpty().sumOf { it.spending }.coerceAtLeast(0) }.filter { it > 0 }
      if (picked.isEmpty() || spends.isEmpty()) null else picked.sumOf { it.balance }.coerceAtLeast(0) / spends.average()
    }

    val accountTypes = input.accounts.associate { it.id to it.accountType }
    fun isSaving(t: TransactionEntity) = t.type == TransactionType.TRANSFER && (
      t.category == FinanceCategories.SAVING_TRANSFER ||
        accountTypes[t.toAccountId] == AccountType.SAVINGS || accountTypes[t.toAccountId] == AccountType.INVESTMENT
      )

    fun s(def: TitleDef, have: Int, need: Int, unit: String): TitleStatus {
      val met = have >= need
      return TitleStatus(def, (have.toFloat() / need).coerceIn(0f, 1f), "${have.coerceAtMost(need)}/$need$unit", met, unlockedOn[def.id])
    }
    fun months(def: TitleDef, value: Double?, need: Double): TitleStatus {
      val v = value ?: 0.0
      val met = value != null && v >= need
      val text = if (value == null) "비상금 통장을 고르면 계산해요" else "${"%.1f".format(minOf(v, need))}/${"%.0f".format(need)}개월"
      return TitleStatus(def, (v / need).toFloat().coerceIn(0f, 1f), text, met, unlockedOn[def.id])
    }

    return all.map { def ->
      when (def.id) {
        1 -> s(def, if (txs.isNotEmpty()) 1 else 0, 1, "건")
        2 -> s(def, if (input.budgets.any { it.totalBudget > 0 }) 1 else 0, 1, "")
        3 -> s(def, input.recurring.size, 3, "개")
        4 -> {
          val first = dates.minOrNull()
          val spendDays = dated.filter { it.first.type.isSpending }.map { it.second }.toSet()
          val restDays = if (first == null) 0 else
            generateSequence(first) { it.plusDays(1) }.takeWhile { it.isBefore(today) }.count { it !in spendDays }
          s(def, restDays.coerceAtMost(1), 1, "일")
        }
        5 -> {
          val month = byMonth[current].orEmpty()
          val others = month.count { it.category == FinanceCategories.OTHER_EXPENSE || it.category == FinanceCategories.OTHER_INCOME }
          val met = month.size >= 5 && others == 0
          TitleStatus(
            def, if (met) 1f else (month.size.coerceAtMost(5) / 10f + if (others == 0) 0.5f else 0f).coerceAtMost(0.9f),
            if (month.size < 5) "이번 달 ${month.size}/5건" else "'기타' ${others}건 남음", met, unlockedOn[def.id]
          )
        }
        6 -> s(def, if (input.mode != HouseholdMode.SOLO && input.familyMemberCount > 0) 1 else 0, 1, "명")
        7 -> s(def, datesByMonth.values.maxOfOrNull { l -> l.toSet().size } ?: 0, 15, "일")
        8 -> s(def, under.size.coerceAtMost(1), 1, "달")
        9 -> s(def, byMonth.count { (_, l) -> l.any(::isSaving) }, 3, "달")
        10 -> s(def, input.recurring.count { !it.isActive }.coerceAtMost(1), 1, "개")
        11 -> months(def, emergencyMonths, 1.0)
        12 -> s(def, if (under.any { it.minusMonths(1) in over }) 1 else 0, 1, "번")
        13 -> s(def, txs.count { it.source == TransactionSource.MANUAL }, 30, "건")
        14 -> s(def, under.size, 3, "달")
        15 -> {
          val hit = finished.takeLast(12).any { m ->
            // Only the 저축률 part is read: it depends on month m and the two before it, so the score
            // is worked out on those records only (12 months × all records was the slowest part here).
            val window = txs.filter { it.timestamp in MonthKeys.startMillis(m.minusMonths(2), zone)..MonthKeys.endMillis(m, zone) }
            val score = HouseholdScore.compute(today, m, window, input.accounts, budgetFor(m), emptySet(), zone)
            score.parts.firstOrNull { it.id == "saving" }?.score == 25
          }
          s(def, if (hit) 1 else 0, 1, "번")
        }
        16 -> months(def, emergencyMonths, 3.0)
        17 -> s(def, recordMonths.size, 12, "달")
        18 -> {
          val best = recordMonths.union(input.familyRecordMonths.values.flatten().toSet()).maxOfOrNull { m ->
            (if (m in recordMonths) 1 else 0) + input.familyRecordMonths.count { (_, ms) -> m in ms }
          } ?: 0
          s(def, if (input.mode == HouseholdMode.SOLO) 0 else best, 3, "명")
        }
        else -> TitleStatus(def, 0f, "", false, unlockedOn[def.id])
      }
    }
  }

  // ---- 저장 형식: "id@yyyy-MM-dd" ----
  fun encode(unlocked: Map<Int, LocalDate>): Set<String> = unlocked.map { (id, d) -> "$id@$d" }.toSet()
  fun decode(raw: Set<String>): Map<Int, LocalDate> = raw.mapNotNull { e ->
    val p = e.split('@')
    val id = p.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
    val d = p.getOrNull(1)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@mapNotNull null
    id to d
  }.toMap()

  /** Titles met now but not yet saved: save them with [today]. Saved ones are never removed. */
  fun newlyMet(statuses: List<TitleStatus>, saved: Map<Int, LocalDate>): List<Int> =
    statuses.filter { it.met && it.def.id !in saved }.map { it.def.id }
}
