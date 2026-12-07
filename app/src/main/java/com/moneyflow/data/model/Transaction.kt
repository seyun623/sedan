package com.moneyflow.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TransactionType(val title: String) {
  EXPENSE("지출"),
  INCOME("수입"),
  TRANSFER("이체"),
  /** Money back for a purchase (returned goods, cancelled order): lowers spending in its category. */
  REFUND("환불");

  /** Counts as spending (a refund is negative spending). */
  val isSpending: Boolean get() = this == EXPENSE || this == REFUND
}

/** Where a transaction came from. Stored as its name. */
enum class TransactionSource(val label: String) {
  MANUAL("직접 입력"),
  RECURRING("고정 거래"),
  NOTIFICATION("알림 자동 기록"),
  SMS("문자 자동 기록"),
  GOAL("목표 저축"),
  CARD_IMPORT("카드사 가져오기");

  val isAutoCaptured: Boolean get() = this == NOTIFICATION || this == SMS
}

/** 누구 돈: 생활비(가족·부부와 함께 보는 돈) / 내 돈(나만 보는 돈). 저장은 이름. */
enum class MoneyOwner(val label: String) {
  SHARED("생활비"),
  PERSONAL("내 돈");

  /** 부부 모드에서 쓰는 이름. */
  fun coupleLabel(): String = if (this == SHARED) "우리 돈" else label
}

/** 무슨 거래: 일반 / 더치페이 / 경조사 / 받을 돈. 저장은 이름. */
enum class DealKind(val label: String) {
  NORMAL("일반"),
  DUTCH("더치페이"),
  EVENT("경조사"),
  RECEIVABLE("받을 돈")
}

object FinanceCategories {
  const val OTHER_EXPENSE = "기타지출"
  const val OTHER_INCOME = "기타수입"
  const val SALARY = "급여"
  const val FINANCE_INSURANCE = "금융/보험"
  const val ACCOUNT_TRANSFER = "계좌이체"
  const val SAVING_TRANSFER = "저축/투자이체"
  const val CARD_PAYMENT = "카드대금납부"

  val expenseCategories = listOf(
    "식비" to 0xFFF04452,
    "카페/간식" to 0xFFFF8A00,
    "쇼핑" to 0xFF7059F6,
    "교통" to 0xFF0064FF,
    "주거/통신" to 0xFF00A389,
    FINANCE_INSURANCE to 0xFF3182F6,
    "의료/건강" to 0xFFE03131,
    "문화/여가" to 0xFF9C36B5,
    "생활/마트" to 0xFF2F9E44,
    OTHER_EXPENSE to 0xFF8B95A1
  )

  val incomeCategories = listOf(
    SALARY to 0xFF00B074,
    "상여금" to 0xFF00C788,
    "금융소득/배당" to 0xFF3182F6,
    "용돈" to 0xFFFF8A00,
    "부수입/중고거래" to 0xFF7059F6,
    OTHER_INCOME to 0xFF8B95A1
  )

  val transferCategories = listOf(
    ACCOUNT_TRANSFER to 0xFF0064FF,
    SAVING_TRANSFER to 0xFF00B074,
    CARD_PAYMENT to 0xFF7059F6
  )

  fun categoriesFor(type: TransactionType): List<String> = when (type) {
    TransactionType.EXPENSE, TransactionType.REFUND -> expenseCategories.map { it.first }
    TransactionType.INCOME -> incomeCategories.map { it.first }
    TransactionType.TRANSFER -> transferCategories.map { it.first }
  }

  fun getColorForCategory(category: String): Long {
    val all = expenseCategories + incomeCategories + transferCategories
    return all.firstOrNull { it.first == category }?.second ?: 0xFF8B95A1
  }
}

@Entity(
  tableName = "transactions",
  indices = [
    Index("timestamp"),
    // (accountId, timestamp): card-import duplicate checks and per-account lists read one account's range.
    Index(value = ["accountId", "timestamp"]),
    Index("toAccountId"),
    // No index on deletedAt: SQLite would pick it for "deletedAt IS NULL" (almost every row) instead of
    // the timestamp index and sort the whole table (measured in docs/perf-2026-12.md).
    Index(value = ["dedupKey"], unique = true),
    // '중복 같아요' (v13): almost always NULL, so the index stays tiny; read only as "IS NOT NULL" / "= id".
    Index("dupOfId")
  ]
)
data class TransactionEntity(
  @PrimaryKey(autoGenerate = true)
  val id: Long = 0,
  val type: TransactionType,
  val amount: Long, // in KRW, always > 0
  val category: String,
  val accountId: Long,
  /** Snapshot of the account name; kept in sync on rename, retained if the account is deleted. */
  val accountName: String = "",
  val toAccountId: Long? = null,
  val toAccountName: String? = null,
  val timestamp: Long, // Epoch millis
  val memo: String,
  val paymentMethod: String = "체크카드",
  val isExcludedFromBudget: Boolean = false,
  @ColumnInfo(defaultValue = "MANUAL")
  val source: TransactionSource = TransactionSource.MANUAL,
  /** Unique key for auto-captured transactions (prevents the same notification being stored twice). */
  val dedupKey: String? = null,
  val recurringId: Long? = null,
  val goalId: Long? = null,
  /** 누구 돈. 3.4.0 전 기록은 모두 생활비(가족 합산에 그대로 보임). */
  @ColumnInfo(defaultValue = "SHARED")
  val owner: MoneyOwner = MoneyOwner.SHARED,
  @ColumnInfo(defaultValue = "NORMAL")
  val dealKind: DealKind = DealKind.NORMAL,
  /** 더치페이로 나눈 사람 이름 (쉼표로 구분, 나는 빼고). */
  val splitPeople: String? = null,
  /** 휴지통에 넣은 시각. null이면 살아 있는 기록. 휴지통 기록은 잔액·합계·통계에서 빠진다. */
  val deletedAt: Long? = null,
  /**
   * '중복 같아요' (v13): 자동 기록이 30분 안의 같은 가게·같은 금액·같은 계좌 자동 기록과 겹칠 때, 먼저 기록된
   * 쪽의 id. 지우지 않고 표시만 한다. '둘 다 맞아요'를 누르면 null로 돌아가고 다시 표시되지 않는다.
   */
  val dupOfId: Long? = null
) {
  val isDeleted: Boolean get() = deletedAt != null
  val splitPeopleList: List<String> get() = splitPeople?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
}

/** Spending of a record: a purchase counts +amount, a refund -amount, anything else 0. */
val TransactionEntity.spending: Long
  get() = when (type) {
    TransactionType.EXPENSE -> amount
    TransactionType.REFUND -> -amount
    else -> 0L
  }
