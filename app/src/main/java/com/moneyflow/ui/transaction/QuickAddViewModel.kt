package com.moneyflow.ui.transaction

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.ui.common.UserMessage
import com.moneyflow.ui.common.UserMessageBus
import com.moneyflow.ui.common.formatAmountNumber
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What the 빠른 추가 sheet needs to start: defaults and category order per type. */
data class QuickAddData(
  val accounts: List<AccountEntity>,
  val lastUsed: Map<TransactionType, LastUsed>,
  val categories: Map<TransactionType, List<String>>
)

sealed interface QuickAddEvent {
  data object Saved : QuickAddEvent
  data class Error(val message: String) : QuickAddEvent
}

/** 빠른 추가 (home + app-icon shortcut): amount, category, optional memo; account and method from the last entry. */
@HiltViewModel
class QuickAddViewModel @Inject constructor(
  private val ledger: LedgerRepository,
  private val messages: UserMessageBus
) : ViewModel() {

  /** Null until accounts and records have loaded. */
  val data: StateFlow<QuickAddData?> = combine(ledger.transactions, ledger.accounts) { txs, accs ->
    val now = System.currentTimeMillis()
    QuickAddData(
      accounts = accs,
      lastUsed = lastUsedByType(txs, accs.mapTo(HashSet()) { it.id }),
      categories = listOf(TransactionType.EXPENSE, TransactionType.INCOME).associateWith { categoriesByUse(txs, it, now) }
    )
  }
    .flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  private val _events = Channel<QuickAddEvent>(Channel.BUFFERED)
  val events = _events.receiveAsFlow()

  private var saving = false

  fun save(type: TransactionType, amount: Long, category: String, memo: String, accountId: Long, paymentMethod: String) {
    if (saving) return
    val error = when {
      amount <= 0 -> "금액을 입력해 주세요."
      accountId <= 0 -> "먼저 계좌를 하나 추가해 주세요."
      else -> null
    }
    if (error != null) { _events.trySend(QuickAddEvent.Error(error)); return }
    saving = true
    viewModelScope.launch {
      val tx = TransactionEntity(
        type = type,
        amount = amount,
        category = category,
        accountId = accountId,
        timestamp = System.currentTimeMillis(),
        memo = memo.trim().ifBlank { category },
        paymentMethod = paymentMethod
      )
      runCatching { ledger.addTransaction(tx) }
        .onSuccess { id ->
          val saved = tx.copy(id = id)
          messages.show(
            UserMessage("${type.title} ${formatAmountNumber(amount)}원을 저장했어요.", "실행 취소") {
              if (ledger.deleteTransaction(saved) != null) messages.show("방금 저장한 내역을 휴지통으로 옮겼어요.")
            }
          )
          _events.send(QuickAddEvent.Saved)
        }
        .onFailure { _events.send(QuickAddEvent.Error(com.moneyflow.util.UserErrors.message(it, "저장하지 못했어요."))) }
      saving = false
    }
  }
}
