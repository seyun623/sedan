package com.moneyflow.ui.settings

import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.LedgerResult
import com.moneyflow.data.repository.TRASH_DAYS
import com.moneyflow.domain.AppClock
import com.moneyflow.ui.common.MfInfoBox
import com.moneyflow.ui.common.UserMessageBus
import com.moneyflow.ui.theme.AccentRedText
import com.moneyflow.ui.theme.CardSurface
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

@HiltViewModel
class TrashViewModel @Inject constructor(
  private val ledger: LedgerRepository,
  private val messages: UserMessageBus,
  private val clock: AppClock
) : ViewModel() {
  val items: StateFlow<List<TransactionEntity>?> = ledger.trash.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  init {
    viewModelScope.launch { runCatching { ledger.purgeExpiredTrash() } }
  }

  /** Days left before [tx] is deleted for good. */
  fun daysLeft(tx: TransactionEntity): Int {
    val passed = ((clock.nowMillis() - (tx.deletedAt ?: clock.nowMillis())) / (24L * 3_600_000L)).toInt()
    return (TRASH_DAYS - passed).coerceIn(0, TRASH_DAYS)
  }

  fun restore(tx: TransactionEntity) = viewModelScope.launch {
    when (val r = ledger.restoreFromTrash(tx.id)) {
      LedgerResult.Ok -> messages.show("'${tx.memo.ifBlank { tx.category }}' 내역을 되살렸어요.")
      is LedgerResult.Rejected -> messages.show(r.reason)
    }
  }

  fun deleteForGood(tx: TransactionEntity) = viewModelScope.launch {
    ledger.deletePermanently(tx.id)
    messages.show("완전히 지웠어요.")
  }

  fun emptyAll() = viewModelScope.launch {
    val n = ledger.emptyTrash()
    messages.show("휴지통을 비웠어요 (${n}건).")
  }
}

@Composable
fun TrashScreen(onBack: () -> Unit, viewModel: TrashViewModel = hiltViewModel()) {
  val items by viewModel.items.collectAsStateWithLifecycle()
  var confirmId by rememberSaveable { mutableStateOf<Long?>(null) }
  var confirmAll by rememberSaveable { mutableStateOf(false) }

  SettingsScaffold(title = "휴지통", onBack = onBack) {
    MfInfoBox("지운 내역은 ${TRASH_DAYS}일 동안 여기 남아 있다가 자동으로 지워져요. 휴지통에 있는 내역은 잔액·합계·분석에 들어가지 않아요.")
    val list = items
    when {
      list == null -> {}
      list.isEmpty() -> com.moneyflow.ui.common.EmptyState(
        icon = androidx.compose.material.icons.Icons.Default.DeleteOutline,
        title = "휴지통이 비어 있어요.",
        description = "가계부에서 지운 내역이 ${TRASH_DAYS}일 동안 여기에 모여요.",
        modifier = Modifier.testTag("trash_empty")
      )
      else -> {
        SettingsSection("지운 내역 ${list.size}건") {
          list.forEach { tx -> TrashRow(tx, viewModel.daysLeft(tx), onRestore = { viewModel.restore(tx) }, onDelete = { confirmId = tx.id }) }
        }
        TextButton(
          onClick = { confirmAll = true },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("trash_empty_all")
        ) { Text("휴지통 비우기", color = AccentRedText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
      }
    }
  }

  confirmId?.let { id ->
    val tx = items.orEmpty().firstOrNull { it.id == id }
    if (tx == null) { confirmId = null } else AlertDialog(
      onDismissRequest = { confirmId = null },
      containerColor = CardSurface,
      title = { Text("완전히 지울까요?") },
      text = { Text("'${tx.memo.ifBlank { tx.category }}' 내역은 다시 되살릴 수 없어요.") },
      confirmButton = { TextButton(onClick = { viewModel.deleteForGood(tx); confirmId = null }) { Text("완전히 지우기", color = AccentRedText, fontWeight = FontWeight.Bold) } },
      dismissButton = { TextButton(onClick = { confirmId = null }) { Text("취소", color = Gray700) } }
    )
  }
  if (confirmAll) AlertDialog(
    onDismissRequest = { confirmAll = false },
    containerColor = CardSurface,
    title = { Text("휴지통을 비울까요?") },
    text = { Text("휴지통에 있는 내역 ${items.orEmpty().size}건을 모두 지워요. 다시 되살릴 수 없어요.") },
    confirmButton = { TextButton(onClick = { viewModel.emptyAll(); confirmAll = false }) { Text("모두 지우기", color = AccentRedText, fontWeight = FontWeight.Bold) } },
    dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("취소", color = Gray700) } }
  )
}

@Composable
private fun TrashRow(tx: TransactionEntity, daysLeft: Int, onRestore: () -> Unit, onDelete: () -> Unit) {
  val sign = when (tx.type) {
    TransactionType.EXPENSE -> "−"
    TransactionType.INCOME, TransactionType.REFUND -> "+"
    TransactionType.TRANSFER -> ""
  }
  Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("trash_row_${tx.id}")) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(tx.memo.ifBlank { tx.category }, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = Gray900, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
          "${Formatters.formatFullDate(tx.timestamp)} · ${tx.accountName} · ${daysLeft}일 뒤 지워져요",
          fontSize = 14.sp, color = Gray700, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
      }
      Text("$sign${Formatters.formatCurrency(tx.amount)}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Gray900)
    }
    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
      TextButton(onClick = onDelete, modifier = Modifier.heightIn(min = 48.dp)) { Text("완전히 지우기", color = Gray700, fontSize = 14.sp) }
      TextButton(onClick = onRestore, modifier = Modifier.heightIn(min = 48.dp).testTag("trash_restore_${tx.id}")) {
        Text("되살리기", color = TossBlueText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
      }
    }
  }
}
