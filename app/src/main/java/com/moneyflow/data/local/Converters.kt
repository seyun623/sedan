package com.moneyflow.data.local

import androidx.room.TypeConverter
import com.moneyflow.data.model.AccountType
import com.moneyflow.data.model.BenefitKind
import com.moneyflow.data.model.DealKind
import com.moneyflow.data.model.MoneyOwner
import com.moneyflow.data.model.TransactionSource
import com.moneyflow.data.model.TransactionType

class Converters {
  @TypeConverter
  fun fromAccountType(type: AccountType?): String? = type?.name

  @TypeConverter
  fun toAccountType(value: String?): AccountType? =
    value?.let { runCatching { AccountType.valueOf(it) }.getOrDefault(AccountType.BANK) }

  @TypeConverter
  fun fromTransactionType(type: TransactionType?): String? = type?.name

  @TypeConverter
  fun toTransactionType(value: String?): TransactionType? =
    value?.let { runCatching { TransactionType.valueOf(it) }.getOrDefault(TransactionType.EXPENSE) }

  @TypeConverter
  fun fromSource(source: TransactionSource?): String? = source?.name

  @TypeConverter
  fun toSource(value: String?): TransactionSource? =
    value?.let { runCatching { TransactionSource.valueOf(it) }.getOrDefault(TransactionSource.MANUAL) }

  @TypeConverter
  fun fromOwner(owner: MoneyOwner?): String? = owner?.name

  @TypeConverter
  fun toOwner(value: String?): MoneyOwner? =
    value?.let { runCatching { MoneyOwner.valueOf(it) }.getOrDefault(MoneyOwner.SHARED) }

  @TypeConverter
  fun fromDealKind(kind: DealKind?): String? = kind?.name

  @TypeConverter
  fun toDealKind(value: String?): DealKind? =
    value?.let { runCatching { DealKind.valueOf(it) }.getOrDefault(DealKind.NORMAL) }

  @TypeConverter
  fun fromBenefitKind(kind: BenefitKind?): String? = kind?.name

  @TypeConverter
  fun toBenefitKind(value: String?): BenefitKind? =
    value?.let { runCatching { BenefitKind.valueOf(it) }.getOrDefault(BenefitKind.PERCENT) }
}
