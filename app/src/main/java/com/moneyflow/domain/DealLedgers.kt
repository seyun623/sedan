package com.moneyflow.domain

import com.moneyflow.data.model.DealKind
import com.moneyflow.data.model.FamilyMemberEntity
import com.moneyflow.data.model.FamilyTransactionEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import java.time.Instant
import java.time.ZoneId

/** 받을 돈 한 건: 더치페이의 한 사람 몫, 또는 '받을 돈'으로 적은 지출 전체. */
data class DebtItem(
  /** 받았어요 표시 키. 백업·복원 뒤에도 같도록 id 대신 시각·금액·사람으로 만든다. */
  val key: String,
  val person: String,
  val amount: Long,
  val txId: Long,
  val timestamp: Long,
  val title: String,
  val kind: DealKind,
  val received: Boolean
)

data class PersonDebts(val person: String, val items: List<DebtItem>) {
  val outstanding: Long get() = items.filter { !it.received }.sumOf { it.amount }
  val receivedTotal: Long get() = items.filter { it.received }.sumOf { it.amount }
  val openCount: Int get() = items.count { !it.received }
}

data class DebtBook(val people: List<PersonDebts>) {
  val outstanding: Long get() = people.sumOf { it.outstanding }
  val receivedTotal: Long get() = people.sumOf { it.receivedTotal }
  val openCount: Int get() = people.sumOf { it.openCount }
  val isEmpty: Boolean get() = people.isEmpty()
}

/**
 * 가족 한 명이 받을 돈 장부 (그 가족의 기록). 내 장부와 섞지 않는다: 그 가족이 받을 돈이다.
 * [marksKnown] = false: 그 가족의 '받았어요' 표시가 파일에 없어서 알 수 없음 (예전 백업).
 */
data class MemberDebtBook(val member: String, val book: DebtBook, val marksKnown: Boolean)

/** 경조사 한 건: 보낸 돈(지출) 또는 받은 돈(수입). [who] = null이면 나, 아니면 가족 이름. */
data class EventItem(val txId: Long, val title: String, val amount: Long, val sent: Boolean, val timestamp: Long, val who: String? = null)

data class EventBook(val year: Int, val items: List<EventItem>, val years: List<Int>) {
  val sentTotal: Long get() = items.filter { it.sent }.sumOf { it.amount }
  val receivedTotal: Long get() = items.filter { !it.sent }.sumOf { it.amount }
  val isEmpty: Boolean get() = items.isEmpty()
}

/** 받을 돈 장부·경조사 장부 계산 (순수 함수). 휴지통 기록은 빠진다. */
object DealLedgers {
  /** 받을 사람을 모를 때 쓰는 이름. */
  const val UNKNOWN_PERSON = "이름 없음"

  /**
   * 더치페이 나누기: 나 + [people]이 똑같이 낸다. 한 사람 몫 = 금액 ÷ (사람 수 + 1), 원 단위 내림.
   * 나누고 남는 몇 원은 내가 낸 것으로 본다.
   */
  fun dutchShares(amount: Long, people: List<String>): List<Pair<String, Long>> {
    if (people.isEmpty() || amount <= 0) return emptyList()
    val share = amount / (people.size + 1)
    return people.map { it to share }
  }

  fun key(tx: TransactionEntity, person: String): String = "${tx.timestamp}:${tx.amount}:$person"

  fun debtBook(txs: List<TransactionEntity>, received: Set<String>): DebtBook {
    val items = txs.asSequence()
      .filter { !it.isDeleted && it.type == TransactionType.EXPENSE }
      .flatMap { tx ->
        when (tx.dealKind) {
          DealKind.DUTCH -> {
            // 같은 이름이 두 번 적혀 있으면(동명이인) 두 번째부터 키에 #2, #3…을 붙여 받았어요 표시가 섞이지 않게 한다.
            val seen = HashMap<String, Int>()
            dutchShares(tx.amount, tx.splitPeopleList).map { (p, a) ->
              val n = (seen[p] ?: 0) + 1
              seen[p] = n
              item(tx, p, a, received, if (n == 1) key(tx, p) else key(tx, p) + "#$n")
            }.asSequence()
          }
          DealKind.RECEIVABLE -> sequenceOf(item(tx, tx.splitPeopleList.firstOrNull() ?: UNKNOWN_PERSON, tx.amount, received))
          else -> emptySequence()
        }
      }
      .filter { it.amount > 0 }
      .toList()
    val people = items.groupBy { it.person }
      .map { (p, list) -> PersonDebts(p, list.sortedByDescending { it.timestamp }) }
      .sortedWith(compareByDescending<PersonDebts> { it.outstanding }.thenBy { it.person })
    return DebtBook(people)
  }

  private fun item(tx: TransactionEntity, person: String, amount: Long, received: Set<String>, k: String = key(tx, person)): DebtItem {
    return DebtItem(k, person, amount, tx.id, tx.timestamp, tx.memo.ifBlank { tx.category }, tx.dealKind, k in received)
  }

  /** 가족 기록을 장부 계산용 기록으로 바꾼다 (id는 음수: 내 기록으로 열 수 없음을 표시). */
  fun asLedgerTx(f: FamilyTransactionEntity): TransactionEntity = TransactionEntity(
    id = -f.id, type = f.type, amount = f.amount, category = f.category, accountId = 0,
    timestamp = f.timestamp, memo = f.memo, isExcludedFromBudget = f.isExcludedFromBudget,
    dealKind = f.dealKind, splitPeople = f.splitPeople
  )

  /** 가족마다 받을 돈 장부. 받을 돈이 없는 가족은 뺀다. */
  fun familyDebtBooks(members: List<FamilyMemberEntity>, familyTxs: List<FamilyTransactionEntity>): List<MemberDebtBook> {
    val byMember = familyTxs.groupBy { it.memberId }
    return members.mapNotNull { m ->
      val received = m.receivedDebtSet
      val book = debtBook(byMember[m.id].orEmpty().map(::asLedgerTx), received.orEmpty())
      if (book.isEmpty) null else MemberDebtBook(m.name, book, received != null)
    }
  }

  /** 나 + 가족의 경조사 장부 ([withFamily] = false면 나만). 가족 기록은 [EventItem.who]에 이름이 붙는다. */
  fun eventBook(
    txs: List<TransactionEntity>,
    year: Int,
    zone: ZoneId,
    members: List<FamilyMemberEntity>,
    familyTxs: List<FamilyTransactionEntity>,
    withFamily: Boolean
  ): EventBook {
    val mine = eventBook(txs, year, zone)
    if (!withFamily) return mine
    val names = members.associate { it.id to it.name }
    val familyBooks = familyTxs.filter { it.memberId in names }.groupBy { it.memberId }.map { (id, list) ->
      eventBook(list.map(::asLedgerTx), year, zone).let { b -> b.copy(items = b.items.map { it.copy(who = names.getValue(id)) }) }
    }
    val years = (mine.years + familyBooks.flatMap { it.years }).distinct().sortedDescending()
    val items = (mine.items + familyBooks.flatMap { it.items }).sortedByDescending { it.timestamp }
    return EventBook(year, items, years)
  }

  /** [year]의 경조사 장부. [years]에는 경조사 기록이 있는 해를 최근 순으로 넣는다. */
  fun eventBook(txs: List<TransactionEntity>, year: Int, zone: ZoneId): EventBook {
    fun yearOf(t: TransactionEntity) = Instant.ofEpochMilli(t.timestamp).atZone(zone).year
    val events = txs.filter {
      !it.isDeleted && it.dealKind == DealKind.EVENT && (it.type == TransactionType.EXPENSE || it.type == TransactionType.INCOME)
    }
    val years = (events.map(::yearOf) + year).distinct().sortedDescending()
    val items = events.filter { yearOf(it) == year }
      .sortedByDescending { it.timestamp }
      .map { EventItem(it.id, it.memo.ifBlank { it.category }, it.amount, it.type == TransactionType.EXPENSE, it.timestamp) }
    return EventBook(year, items, years)
  }
}
