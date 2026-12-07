package com.moneyflow.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A family member whose backup file was loaded for the combined view (read-only copy). */
@Entity(tableName = "family_members", indices = [Index(value = ["deviceId"])])
data class FamilyMemberEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  /** Install id stored in the backup (same phone → the member is updated instead of added). */
  val deviceId: String,
  /** When the loaded backup file was made. */
  val backupCreatedAt: Long,
  val importedAt: Long,
  /**
   * 그 가족이 자기 휴대폰에서 '받았어요'로 표시한 받을 돈 키 (줄바꿈 구분).
   * null = 표시를 담지 않은 예전 백업 파일 (3.5 전) → "상대 휴대폰에서 표시"로 보인다.
   */
  val receivedDebts: String? = null
) {
  val receivedDebtSet: Set<String>? get() = receivedDebts?.split('\n')?.filter { it.isNotEmpty() }?.toSet()
}

/** Income / expense of a family member, copied from their backup. Transfers are not kept. */
@Entity(
  tableName = "family_transactions",
  foreignKeys = [ForeignKey(entity = FamilyMemberEntity::class, parentColumns = ["id"], childColumns = ["memberId"], onDelete = ForeignKey.CASCADE)],
  indices = [Index(value = ["memberId"]), Index(value = ["timestamp"])]
)
data class FamilyTransactionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val memberId: Long,
  val type: TransactionType,
  val amount: Long,
  val category: String,
  val timestamp: Long,
  val memo: String,
  val isExcludedFromBudget: Boolean = false,
  /** 무슨 거래 (3.5 B6). 예전 파일에서 불러온 기록은 일반. */
  @ColumnInfo(defaultValue = "NORMAL")
  val dealKind: DealKind = DealKind.NORMAL,
  /** 더치페이를 나눈 사람 / 받을 돈의 받을 사람 (쉼표 구분). */
  val splitPeople: String? = null,
  /**
   * 그 가족 휴대폰에서의 기록 번호 (v13, 백업 파일의 "id"). 다시 불러와도 같아서, '서로 다른 지출이에요'
   * 표시를 기억하는 데 쓴다. v13 전에 불러온 기록은 null (다음 합산 때 채워진다).
   */
  val sourceId: Long? = null
)

/** A family member's saving goal, copied from their backup (for shared goals). */
@Entity(
  tableName = "family_goals",
  foreignKeys = [ForeignKey(entity = FamilyMemberEntity::class, parentColumns = ["id"], childColumns = ["memberId"], onDelete = ForeignKey.CASCADE)],
  indices = [Index(value = ["memberId"])]
)
data class FamilyGoalEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val memberId: Long,
  val title: String,
  val targetAmount: Long,
  val currentAmount: Long,
  val targetDate: Long
)

/** Same as [TransactionEntity.spending] for a family member's copy. */
val FamilyTransactionEntity.spending: Long
  get() = when (type) {
    TransactionType.EXPENSE -> amount
    TransactionType.REFUND -> -amount
    else -> 0L
  }
