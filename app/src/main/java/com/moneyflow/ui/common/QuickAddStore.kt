package com.moneyflow.ui.common

import com.moneyflow.data.model.TransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A "빠른 추가" request from outside the screens (app-icon shortcut). Kept until the app content is
 * shown, so with an app lock the sheet opens right after unlocking.
 */
@Singleton
class QuickAddStore @Inject constructor() {
  private val _pending = MutableStateFlow<TransactionType?>(null)
  val pending: StateFlow<TransactionType?> = _pending.asStateFlow()

  fun request(type: TransactionType) {
    _pending.value = if (type == TransactionType.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
  }

  /** The pending request (cleared), or null. */
  fun take(): TransactionType? = _pending.value.also { _pending.value = null }
}
