package com.moneyflow.ui.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.repository.DuplicatePair
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.ui.common.MfInfoBox
import com.moneyflow.ui.common.UserMessage
import com.moneyflow.ui.common.UserMessageBus
import com.moneyflow.ui.settings.SettingsScaffold
import com.moneyflow.ui.settings.SettingsSection
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.TossBlueText
import com.moneyflow.util.Formatters
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** '중복 같아요' 내역 확인: 같은 결제가 늦게 한 번 더 기록된 것 같은 쌍을 보여 주고, 하나를 지우거나 둘 다 둔다. */
@HiltViewModel
class DuplicateReviewViewModel @Inject constructor(
  private val ledger: LedgerRepository,
  private val messages: UserMessageBus
) : ViewModel() {
  val pairs: StateFlow<List<DuplicatePair>?> =
    ledger.suspectedDuplicates.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  /** '하나 지우기': the later copy goes to the trash (snackbar offers 실행 취소). */
  fun deleteLater(pair: DuplicatePair) = viewModelScope.launch {
    val removed = ledger.deleteTransaction(pair.later) ?: return@launch
    messages.show(
      UserMessage("나중에 기록된 '${label(removed)}' 내역을 휴지통으로 옮겼어요.", "실행 취소") { ledger.restoreTransaction(removed) }
    )
  }

  /** '둘 다 맞아요': both stay, and this pair is not asked about again. */
  fun keepBoth(pair: DuplicatePair) = viewModelScope.launch {
    ledger.markNotDuplicate(pair.later.id)
    messages.show("둘 다 맞는 내역으로 두었어요.")
  }

  private fun label(tx: TransactionEntity) = tx.memo.ifBlank { tx.category }
}

@Composable
fun DuplicateReviewScreen(onBack: () -> Unit, onOpenTransaction: (Long) -> Unit, viewModel: DuplicateReviewViewModel = hiltViewModel()) {
  val pairs by viewModel.pairs.collectAsStateWithLifecycle()
  SettingsScaffold(title = "중복 같은 내역", onBack = onBack) {
    MfInfoBox(
      "같은 가게에서 같은 금액이 30분 안에 두 번 자동 기록됐어요. 문자가 늦게 와서 한 번 더 들어온 것일 수 있어요. " +
        "정말 두 번 결제했다면 '둘 다 맞아요'를 눌러 주세요."
    )
    val list = pairs
    when {
      list == null -> {}
      list.isEmpty() -> com.moneyflow.ui.common.EmptyState(
        icon = Icons.Default.CheckCircle,
        title = "확인할 내역이 없어요.",
        description = "중복 같은 자동 기록이 생기면 여기에 모여요.",
        modifier = Modifier.testTag("dup_empty")
      )
      else -> SettingsSection("확인할 내역 ${list.size}건") {
        list.forEach { pair ->
          DuplicatePairCard(
            pair,
            onOpen = onOpenTransaction,
            onDeleteLater = { viewModel.deleteLater(pair) },
            onKeepBoth = { viewModel.keepBoth(pair) }
          )
        }
      }
    }
  }
}

@Composable
private fun DuplicatePairCard(pair: DuplicatePair, onOpen: (Long) -> Unit, onDeleteLater: () -> Unit, onKeepBoth: () -> Unit) {
  Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("dup_pair_${pair.later.id}")) {
    PairLine("먼저 기록", pair.earlier, onOpen)
    PairLine("나중 기록", pair.later, onOpen)
    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
      TextButton(
        onClick = onKeepBoth,
        modifier = Modifier.heightIn(min = 48.dp).testTag("dup_keep_${pair.later.id}")
      ) { Text("둘 다 맞아요", color = Gray700, fontSize = 16.sp) }
      TextButton(
        onClick = onDeleteLater,
        modifier = Modifier.heightIn(min = 48.dp).testTag("dup_delete_${pair.later.id}")
          .semantics { contentDescription = "나중 기록 하나 지우기" }
      ) { Text("하나 지우기", color = TossBlueText, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
  }
}

@Composable
private fun PairLine(label: String, tx: TransactionEntity, onOpen: (Long) -> Unit) {
  TextButton(onClick = { onOpen(tx.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
      Column(Modifier.weight(1f)) {
        Text(
          "$label · ${tx.memo.ifBlank { tx.category }}", fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Gray900,
          maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        Text(
          "${Formatters.formatDateTime(tx.timestamp)} · ${tx.accountName} · ${tx.source.label}",
          fontSize = 14.sp, color = Gray700, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
      }
      Text(Formatters.formatCurrency(tx.amount), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Gray900, maxLines = 1)
    }
  }
}
