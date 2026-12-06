package com.moneyflow.ui.analytics

import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.FinanceCategories
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.data.repository.BudgetRepository
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.SettingsRepository
import com.moneyflow.domain.AppClock
import com.moneyflow.domain.MonthlyRecap
import com.moneyflow.domain.MonthlyRecapData
import com.moneyflow.ui.common.MfAmount
import com.moneyflow.ui.common.MfCard
import com.moneyflow.ui.common.MfCardTitle
import com.moneyflow.ui.common.MfInfoBox
import com.moneyflow.ui.common.UserMessageBus
import com.moneyflow.ui.common.formatManWon
import com.moneyflow.ui.settings.SettingsScaffold
import com.moneyflow.ui.theme.AccentRedText
import com.moneyflow.ui.theme.Gray200
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.OnBrand
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.util.Formatters
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.compose.ui.semantics.contentDescription

const val ARG_RECAP_MONTH = "month"

data class RecapUiState(
  val data: MonthlyRecapData? = null,
  val monthLabel: String = "",
  /** The month just finished (the one whose leftover can go to this month). */
  val isLastMonth: Boolean = false,
  val carryOverOn: Boolean = false,
  val accounts: List<AccountEntity> = emptyList(),
  val emergencyAccountIds: Set<Long> = emptySet()
) {
  val emergencyAccounts: List<AccountEntity> get() = accounts.filter { it.id in emergencyAccountIds }
  val fromAccounts: List<AccountEntity> get() = accounts.filter { !it.isDebt && it.id !in emergencyAccountIds }
}

/** 3.5 월간 결산 (기본: 지난달). */
@HiltViewModel
class RecapViewModel @Inject constructor(
  savedState: SavedStateHandle,
  private val ledger: LedgerRepository,
  private val budgets: BudgetRepository,
  private val settings: SettingsRepository,
  private val clock: AppClock,
  private val messages: UserMessageBus
) : ViewModel() {
  val month: YearMonth = savedState.get<String>(ARG_RECAP_MONTH)?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
    ?: clock.currentMonth().minusMonths(1)

  val uiState: StateFlow<RecapUiState> = combine(ledger.transactions, ledger.accounts, budgets.observeBudget(month), settings.settings) { all, accounts, b, s ->
    val budget = budgets.withCarry(b, s.budgetCarryOver, clock.zone).total
    RecapUiState(
      data = MonthlyRecap.compute(month, clock.today(), all, accounts, budget, s.emergencyAccountIds, clock.zone),
      monthLabel = "${month.monthValue}월",
      isLastMonth = month == clock.currentMonth().minusMonths(1),
      carryOverOn = s.budgetCarryOver,
      accounts = accounts,
      emergencyAccountIds = s.emergencyAccountIds
    )
  }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecapUiState())

  fun turnOnCarryOver() = viewModelScope.launch {
    settings.setBudgetCarryOver(true)
    messages.show("이번 달 예산에 지난달 남은 돈을 더했어요. 예산 화면에서 끌 수 있어요")
  }

  /** Records the leftover as a transfer into the 비상금 account (the money itself is moved by the user in the bank app). */
  fun recordEmergencyTransfer(fromId: Long, toId: Long, amount: Long) = viewModelScope.launch {
    val accounts = uiState.value.accounts
    val from = accounts.firstOrNull { it.id == fromId } ?: return@launch
    val to = accounts.firstOrNull { it.id == toId } ?: return@launch
    if (amount <= 0) return@launch
    ledger.addTransaction(
      TransactionEntity(
        type = TransactionType.TRANSFER,
        amount = amount,
        category = FinanceCategories.SAVING_TRANSFER,
        accountId = from.id,
        accountName = from.name,
        toAccountId = to.id,
        toAccountName = to.name,
        timestamp = clock.nowMillis(),
        memo = "${month.monthValue}월 남은 예산 → 비상금",
        paymentMethod = "계좌이체"
      )
    )
    messages.show("${to.name}(으)로 ${Formatters.formatCurrency(amount)} 옮겼다고 기록했어요")
  }
}

@Composable
fun RecapScreen(onBack: () -> Unit, onOpenBudget: () -> Unit = {}, viewModel: RecapViewModel = hiltViewModel()) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  RecapContent(
    state = state,
    onBack = onBack,
    onOpenBudget = onOpenBudget,
    onCarryOver = viewModel::turnOnCarryOver,
    onEmergency = viewModel::recordEmergencyTransfer
  )
}

@Composable
internal fun RecapContent(
  state: RecapUiState,
  onBack: () -> Unit,
  onOpenBudget: () -> Unit = {},
  onCarryOver: () -> Unit = {},
  onEmergency: (Long, Long, Long) -> Unit = { _, _, _ -> }
) {
  SettingsScaffold(title = "${state.monthLabel} 결산", onBack = onBack) {
    val d = state.data ?: return@SettingsScaffold
    if (!d.hasRecords) {
      com.moneyflow.ui.common.EmptyState(
        icon = androidx.compose.material.icons.Icons.Default.CalendarMonth,
        title = "${state.monthLabel}에 기록된 내역이 없어요.",
        description = "내역을 기록하면 이 달의 결산을 정리해 드려요.",
        actionLabel = "돌아가기",
        onAction = onBack,
        modifier = Modifier.testTag("recap_empty")
      )
      return@SettingsScaffold
    }
    var choiceDone by rememberSaveable { mutableStateOf(false) }
    var showEmergency by rememberSaveable { mutableStateOf(false) }

    // ---- 한 줄 결론 + 쓴 돈 ----
    MfCard(Modifier.testTag("recap_summary")) {
      Text(headline(d, state.monthLabel), fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = Gray900, modifier = Modifier.semantics { heading() })
      Text("${state.monthLabel}에 쓴 돈", fontSize = 14.sp, color = Gray700, modifier = Modifier.padding(top = 12.dp))
      MfAmount(d.spent)
      if (d.hasBudget) {
        val ratio = (d.spent.toFloat() / d.budget).coerceIn(0f, 1f)
        Box(Modifier.fillMaxWidth().padding(top = 12.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Gray200)) {
          Box(Modifier.fillMaxWidth(ratio).height(8.dp).clip(RoundedCornerShape(4.dp)).background(if (d.leftover < 0) AccentRedText else TossBlue))
        }
        Text("예산 ${formatManWon(d.budget)} 중 ${(d.spent * 100 / d.budget)}% 썼어요", fontSize = 14.sp, color = Gray700, modifier = Modifier.padding(top = 6.dp))
      }
      d.spentChangeVsPrev?.let { diff ->
        val prevLabel = "${d.month.minusMonths(1).monthValue}월"
        val diffText = if (diff > 0) "${prevLabel}보다 ▲ ${formatManWon(diff)}" else if (diff < 0) "${prevLabel}보다 ▼ ${formatManWon(-diff)}" else "${prevLabel}와 같아요"
        Text(diffText, fontSize = 14.sp, color = Gray700, modifier = Modifier.semantics { contentDescription = com.moneyflow.ui.common.spokenText(diffText) })
      }
    }

    // ---- 남은 돈, 어떻게 할까요? ----
    if (state.isLastMonth && d.underBudget && !choiceDone) {
      MfCard(Modifier.testTag("recap_leftover")) {
        MfCardTitle("남은 ${formatManWon(d.leftover)}, 어떻게 할까요?")
        if (state.carryOverOn) {
          Text("예산 이월이 켜져 있어서 이번 달 예산에 이미 더해졌어요.", fontSize = 14.sp, color = Gray700, modifier = Modifier.padding(top = 4.dp))
          OutlinedButton(onClick = onOpenBudget, modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp)) { Text("이번 달 예산 보기") }
        } else {
          Text("다음 달 예산에 더하면 매달 남은 돈이 넘어가요. 예산 화면에서 언제든 끌 수 있어요.", fontSize = 14.sp, color = Gray700, modifier = Modifier.padding(top = 4.dp))
          Button(
            onClick = { onCarryOver(); choiceDone = true },
            colors = ButtonDefaults.buttonColors(containerColor = TossBlue, contentColor = OnBrand),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 56.dp).testTag("recap_carry")
          ) { Text("다음 달 예산에 더하기", fontWeight = FontWeight.Bold) }
        }
        if (state.emergencyAccounts.isNotEmpty() && state.fromAccounts.isNotEmpty()) {
          OutlinedButton(onClick = { showEmergency = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp).testTag("recap_emergency")) {
            Text("비상금 통장으로 옮겼다고 기록")
          }
        }
        TextButton(onClick = { choiceDone = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("그대로 두기", color = Gray700) }
      }
    }

    // ---- 어디에 썼나 ----
    if (d.categories.isNotEmpty()) {
      MfCard(Modifier.testTag("recap_categories")) {
        MfCardTitle("어디에 썼나")
        d.categories.forEach { c ->
          Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(FinanceCategories.getColorForCategory(c.category))))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
              Text(c.category, fontSize = 16.sp, color = Gray900, maxLines = com.moneyflow.ui.common.mfMaxLines(), overflow = TextOverflow.Ellipsis)
              c.changeVsPrev?.takeIf { it != 0L }?.let { ch ->
                val chText = if (ch > 0) "지난달보다 ▲ ${formatManWon(ch)}" else "지난달보다 ▼ ${formatManWon(-ch)}"
                Text(chText, fontSize = 14.sp, color = Gray700, modifier = Modifier.semantics { contentDescription = com.moneyflow.ui.common.spokenText(chText) })
              }
            }
            Text(Formatters.formatCurrency(c.amount), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Gray900)
          }
        }
      }
    }

    // ---- 이런 달이었어요 ----
    MfCard(Modifier.testTag("recap_facts")) {
      MfCardTitle("이런 달이었어요")
      Fact("무지출일", "${d.noSpendDays}일")
      d.biggestExpense?.let { Fact("가장 큰 지출", "${it.memo.ifBlank { it.category }} ${formatManWon(it.amount)}") }
      if (d.income > 0) Fact("번 돈", formatManWon(d.income))
      Fact("기록", "${d.recordCount}건")
      d.score?.let { s -> Fact("살림 점수", "${s.total}점 · ${s.phrase}" + (s.basisLabel?.let { " ($it)" } ?: "")) }
    }

    if (showEmergency) {
      EmergencyDialog(state, d.leftover, onDismiss = { showEmergency = false }) { from, to ->
        onEmergency(from, to, d.leftover); showEmergency = false; choiceDone = true
      }
    }
  }
}

internal fun headline(d: MonthlyRecapData, label: String): String = when {
  !d.hasBudget -> "${label}에 ${formatManWon(d.spent)} 썼어요"
  d.leftover > 0 -> "${label} 예산을 지켰어요. ${formatManWon(d.leftover)} 남았어요"
  d.leftover == 0L -> "${label} 예산을 딱 맞게 썼어요"
  else -> "${label} 예산을 ${formatManWon(-d.leftover)} 넘었어요"
}

@Composable
private fun Fact(label: String, value: String) {
  Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, fontSize = 16.sp, color = Gray700)
    Text(
      value, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Gray900, maxLines = com.moneyflow.ui.common.mfMaxLines(),
      overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.weight(1f, fill = false).padding(start = 16.dp)
    )
  }
}

@Composable
private fun EmergencyDialog(state: RecapUiState, amount: Long, onDismiss: () -> Unit, onConfirm: (Long, Long) -> Unit) {
  var fromId by rememberSaveable { mutableStateOf(state.fromAccounts.first().id) }
  var toId by rememberSaveable { mutableStateOf(state.emergencyAccounts.first().id) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("비상금으로 옮겼다고 기록할까요?") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${Formatters.formatCurrency(amount)}을 이체로 기록해요. 실제 이체는 은행 앱에서 해 주세요.", fontSize = 14.sp, color = Gray700)
        Text("보내는 계좌", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gray900)
        state.fromAccounts.forEach { a -> PickRow(a.name, a.id == fromId) { fromId = a.id } }
        Text("비상금 통장", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gray900)
        state.emergencyAccounts.forEach { a -> PickRow(a.name, a.id == toId) { toId = a.id } }
      }
    },
    confirmButton = { TextButton(onClick = { onConfirm(fromId, toId) }, modifier = Modifier.testTag("recap_emergency_confirm")) { Text("기록하기") } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
  )
}

@Composable
private fun PickRow(label: String, selected: Boolean, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
      .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    verticalAlignment = Alignment.CenterVertically
  ) {
    androidx.compose.material3.RadioButton(selected = selected, onClick = null)
    Text(label, fontSize = 16.sp, color = Gray900, modifier = Modifier.padding(start = 8.dp))
  }
}
