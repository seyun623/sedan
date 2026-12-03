package com.moneyflow.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 휴지통에서 완전히 지운 카드사·결제 알림 내역의 중복 키 (3.5, DB v11).
 * 같은 명세서를 다시 가져오거나 같은 알림이 다시 와도 지운 내역이 되살아나지 않게 1년 동안 남긴다.
 * 금액·가게 같은 내용은 남기지 않는다.
 */
@Entity(tableName = "purged_keys")
data class PurgedKeyEntity(
  @PrimaryKey val dedupKey: String,
  val purgedAt: Long
)
