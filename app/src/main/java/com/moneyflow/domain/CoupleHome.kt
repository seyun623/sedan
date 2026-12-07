package com.moneyflow.domain

import com.moneyflow.data.model.FamilyMemberEntity
import com.moneyflow.data.model.FamilyTransactionEntity
import com.moneyflow.data.model.MoneyOwner
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.spending

/**
 * 3.5 부부 합산 홈: 내 이번 달 내역 + 불러온 배우자 내역.
 * - '내 돈'으로 표시한 내 내역은 빼고 센다 (배우자 쪽은 불러올 때 이미 빠짐).
 * - 휴지통 내역은 들어오지 않는다 (목록 쿼리가 이미 거름).
 * - 예산: 가족 예산이 있으면 그것, 없으면 내 예산 (화면에 그렇게 적는다).
 */
data class CoupleHomeSummary(
  /** 둘이 이번 달 쓴 돈 (예산 제외 포함). */
  val expense: Long,
  /** 예산에 들어가는 지출 (예산 제외 빼고). */
  val budgetExpense: Long,
  /** 기준 예산 (0 = 없음). */
  val budget: Long,
  val usesFamilyBudget: Boolean,
  /** 합산에 들어간 배우자 이름(들). */
  val partnerNames: List<String>,
  /** 배우자 기록이 만들어진 시각 (가장 오래된 것). */
  val partnerAsOf: Long?
) {
  val remaining: Long get() = budget - budgetExpense
}

object CoupleHome {
  /**
   * [mine] / [partner]는 이번 달 내역. 배우자 기록이 하나도 없으면(구성원 없음) null → 화면은 내 숫자 + 안내.
   */
  fun summarize(
    mine: List<TransactionEntity>,
    partner: List<FamilyTransactionEntity>,
    members: List<FamilyMemberEntity>,
    myBudget: Long,
    familyBudget: Long,
    /** '서로 다른 지출이에요'로 푼 쌍 (가족 화면과 같게). */
    unmerged: Set<String> = emptySet(),
    zone: java.time.ZoneId = APP_ZONE
  ): CoupleHomeSummary? {
    if (members.isEmpty()) return null
    val ids = members.map { it.id }.toSet()
    // A2: 둘이 각자 기록한 같은 지출은 한 번만 센다 (가족 화면 합산과 같은 규칙).
    val dup = com.moneyflow.domain.family.SharedDuplicates
    val sharedAll = mine.filter { it.owner != MoneyOwner.PERSONAL }
    val theirAll = partner.filter { it.memberId in ids }
    val dropped = dup.find(dup.mine(sharedAll) + dup.family(theirAll, members), unmerged, zone).mapTo(HashSet()) { it.dropped.key }
    val devices = members.associate { it.id to it.deviceId }
    val shared = sharedAll.filter { dup.myKey(it) !in dropped }
    val theirs = theirAll.filter { t -> devices[t.memberId]?.let { dup.familyKey(it, t) } !in dropped }
    val expense = (shared.sumOf { it.spending } + theirs.sumOf { it.spending }).coerceAtLeast(0)
    val budgetExpense = (shared.filter { !it.isExcludedFromBudget }.sumOf { it.spending } +
      theirs.filter { !it.isExcludedFromBudget }.sumOf { it.spending }).coerceAtLeast(0)
    val useFamily = familyBudget > 0
    return CoupleHomeSummary(
      expense = expense,
      budgetExpense = budgetExpense,
      budget = if (useFamily) familyBudget else myBudget.coerceAtLeast(0),
      usesFamilyBudget = useFamily,
      partnerNames = members.map { it.name },
      partnerAsOf = members.minOfOrNull { it.backupCreatedAt }
    )
  }

  /** "지수 기록 · 어제 오후 3시 기준" (오늘/어제/그 밖은 M월 d일). */
  fun freshness(names: List<String>, asOf: Long?, today: java.time.LocalDate, zone: java.time.ZoneId): String? {
    if (asOf == null || asOf <= 0 || names.isEmpty()) return null
    val t = java.time.Instant.ofEpochMilli(asOf).atZone(zone)
    val d = t.toLocalDate()
    val day = when {
      d == today -> "오늘"
      d == today.minusDays(1) -> "어제"
      else -> "${d.monthValue}월 ${d.dayOfMonth}일"
    }
    val h = t.hour
    val time = (if (h < 12) "오전 " else "오후 ") + (if (h % 12 == 0) 12 else h % 12) + "시"
    return "${names.joinToString("·")} 기록 · $day $time 기준"
  }
}
