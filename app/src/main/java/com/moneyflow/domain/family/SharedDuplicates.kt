package com.moneyflow.domain.family

import com.moneyflow.data.model.FamilyMemberEntity
import com.moneyflow.data.model.FamilyTransactionEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** One spending record in the combined family view: this phone's ("나") or a loaded family copy. */
data class FamilyRecord(
  /** Stable across re-imports: "me:<id>" or "<deviceId>:<id on their phone>". */
  val key: String,
  /** null = this phone. */
  val memberId: Long?,
  val person: String,
  val type: TransactionType,
  val amount: Long,
  val timestamp: Long,
  val memo: String
)

/** The same shared expense recorded by two people: [dropped] is left out of the combined totals. */
data class SharedDuplicate(val kept: FamilyRecord, val dropped: FamilyRecord) {
  val pairKey: String get() = SharedDuplicates.pairKey(kept.key, dropped.key)
}

/**
 * A2 (3.5): 부부·가족이 같은 생활비 지출을 각자 기록하면 합산에서 두 번 세어진다. 서로 다른 사람의 지출 중
 * 금액이 같고, 날짜가 하루 안이고, 가게 이름(태그·지점 표시·띄어쓰기 뺀 것)이 똑같은 것을 한 쌍으로 보고
 * 합산에서 한 번만 센다. 각자의 가계부에는 그대로 남는다. '서로 다른 지출이에요'로 푼 쌍은 다시 묶지 않는다.
 *
 * 가게 이름은 똑같아야 한다 ("이마트" / "이마트24"는 다른 가게). 메모를 다르게 적은 같은 지출은 묶이지 않고
 * 예전처럼 두 번 세어진다 (잘못 묶어 합계를 줄이는 것보다 안전).
 */
object SharedDuplicates {
  fun pairKey(a: String, b: String): String = listOf(a, b).sorted().joinToString("|")

  fun myKey(tx: TransactionEntity) = "me:${tx.id}"

  /**
   * A family copy's key. [FamilyTransactionEntity.sourceId] is the record's id on their phone (in every
   * backup file); copies loaded before v13 don't have it yet, so their content stands in until the next sync.
   */
  fun familyKey(deviceId: String, tx: FamilyTransactionEntity): String =
    tx.sourceId?.let { "$deviceId:$it" } ?: "$deviceId:c:${tx.type}|${tx.amount}|${tx.timestamp}|${tx.memo}"

  fun mine(list: List<TransactionEntity>): List<FamilyRecord> =
    list.map { FamilyRecord(myKey(it), null, "나", it.type, it.amount, it.timestamp, it.memo) }

  fun family(list: List<FamilyTransactionEntity>, members: List<FamilyMemberEntity>): List<FamilyRecord> {
    val byId = members.associateBy { it.id }
    return list.mapNotNull { t ->
      val m = byId[t.memberId] ?: return@mapNotNull null
      FamilyRecord(familyKey(m.deviceId, t), m.id, m.name, t.type, t.amount, t.timestamp, t.memo)
    }
  }

  /** "이마트 성수점 #공동 (할부 3개월)" → "이마트성수점". */
  fun shopKey(memo: String): String =
    memo.replace(Regex("#\\S+"), "").substringBefore(" (")
      .replace(Regex("[\\s()（）㈜]|주식회사"), "").lowercase()

  /**
   * Pairs of the same expense recorded by two different people. Each record is in at most one pair;
   * closest in time first. The kept record is this phone's, else the first-loaded member's.
   */
  fun find(records: List<FamilyRecord>, unmerged: Set<String>, zone: ZoneId): List<SharedDuplicate> {
    val expenses = records.filter { it.type == TransactionType.EXPENSE && it.amount > 0 && shopKey(it.memo).length >= 2 }
    val candidates = mutableListOf<Pair<FamilyRecord, FamilyRecord>>()
    expenses.groupBy { it.amount to shopKey(it.memo) }.values.filter { it.size > 1 }.forEach { group ->
      for (i in group.indices) for (j in i + 1 until group.size) {
        val a = group[i]
        val b = group[j]
        if (a.memberId == b.memberId) continue
        if (dayGap(a.timestamp, b.timestamp, zone) > 1) continue
        if (pairKey(a.key, b.key) in unmerged) continue
        candidates += a to b
      }
    }
    val used = HashSet<String>()
    return candidates.sortedBy { (a, b) -> kotlin.math.abs(a.timestamp - b.timestamp) }.mapNotNull { (a, b) ->
      if (a.key in used || b.key in used) return@mapNotNull null
      used += a.key; used += b.key
      val aFirst = when {
        a.memberId == null -> true
        b.memberId == null -> false
        else -> a.memberId <= b.memberId
      }
      if (aFirst) SharedDuplicate(a, b) else SharedDuplicate(b, a)
    }
  }

  private fun dayGap(a: Long, b: Long, zone: ZoneId): Long {
    val da = Instant.ofEpochMilli(a).atZone(zone).toLocalDate()
    val db = Instant.ofEpochMilli(b).atZone(zone).toLocalDate()
    return kotlin.math.abs(ChronoUnit.DAYS.between(da, db))
  }
}
