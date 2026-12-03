package com.moneyflow.ui.family

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.moneyflow.data.repository.LedgerRepository
import com.moneyflow.data.repository.SettingsRepository
import com.moneyflow.domain.AppClock
import com.moneyflow.domain.DealLedgers
import com.moneyflow.domain.DebtBook
import com.moneyflow.domain.EventBook
import com.moneyflow.ui.common.MfCard
import com.moneyflow.ui.common.MfCardTitle
import com.moneyflow.ui.common.MfInfoBox
import com.moneyflow.ui.common.MfListRow
import com.moneyflow.ui.common.MfSegmented
import com.moneyflow.ui.settings.SettingsScaffold
import com.moneyflow.ui.theme.AccentGreenText
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.TossBlueText
import com.moneyflow.util.Formatters
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 가족 탭 / 장부 화면의 칸. */
enum class LedgerTab(val label: String) { SHARED("생활비"), DEBTS("받을 돈"), EVENTS("경조사") }

/** 받을 돈 장부·경조사 장부 (이 휴대폰의 기록 기준). */
@HiltViewModel
class DealLedgerViewModel @Inject constructor(
  ledger: LedgerRepository,
  private val settings: SettingsRepository,
  private val clock: AppClock
) : ViewModel() {
  private val year = MutableStateFlow(clock.today().year)

  val debts: StateFlow<DebtBook?> = combine(ledger.transactions, settings.settings) { txs, s ->
    DealLedgers.debtBook(txs, s.receivedDebts)
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  val events: StateFlow<EventBook?> = combine(ledger.transactions, year) { txs, y ->
    DealLedgers.eventBook(txs, y, clock.zone)
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  fun setReceived(key: String, received: Boolean) = viewModelScope.launch { settings.setDebtReceived(key, received) }
  fun setYear(y: Int) { year.value = y }
}

/** 혼자 모드·홈 링크에서 여는 장부 화면 (가족 탭 밖). */
@Composable
fun DealLedgerScreen(
  initialTab: LedgerTab,
  onBack: () -> Unit,
  onOpenTransaction: (Long) -> Unit,
  viewModel: DealLedgerViewModel = hiltViewModel()
) {
  var tab by rememberSaveable { mutableStateOf(if (initialTab == LedgerTab.SHARED) LedgerTab.DEBTS else initialTab) }
  SettingsScaffold(title = if (tab == LedgerTab.DEBTS) "받을 돈 장부" else "경조사 장부", onBack = onBack) {
    MfSegmented(
      options = listOf(LedgerTab.DEBTS to LedgerTab.DEBTS.label, LedgerTab.EVENTS to LedgerTab.EVENTS.label),
      selected = tab,
      onSelect = { tab = it },
      modifier = Modifier.testTag("ledger_tabs")
    )
    DealLedgerContent(tab, onOpenTransaction, viewModel)
  }
}

/** 받을 돈 또는 경조사 장부 내용 (가족 탭과 장부 화면에서 같이 씀). */
@Composable
fun ColumnScope.DealLedgerContent(tab: LedgerTab, onOpenTransaction: (Long) -> Unit, viewModel: DealLedgerViewModel = hiltViewModel()) {
  when (tab) {
    LedgerTab.DEBTS -> {
      val book by viewModel.debts.collectAsStateWithLifecycle()
      book?.let { DebtBookCards(it, onToggle = viewModel::setReceived, onOpenTransaction = onOpenTransaction) }
    }
    LedgerTab.EVENTS -> {
      val book by viewModel.events.collectAsStateWithLifecycle()
      book?.let { EventBookCards(it, onYear = viewModel::setYear, onOpenTransaction = onOpenTransaction) }
    }
    LedgerTab.SHARED -> {}
  }
}

@Composable
internal fun ColumnScope.DebtBookCards(book: DebtBook, onToggle: (String, Boolean) -> Unit, onOpenTransaction: (Long) -> Unit) {
  if (book.isEmpty) {
    MfInfoBox("내역 추가에서 '무슨 거래'를 더치페이나 받을 돈으로 고르면 여기에 모여요. 더치페이는 나와 함께한 사람 수로 똑같이 나눠요.")
    return
  }
  MfCard(modifier = Modifier.testTag("debts_summary")) {
    Text("아직 받을 돈", fontSize = 14.sp, color = Gray700)
    com.moneyflow.ui.common.MfAmount(book.outstanding)
    Text("${book.openCount}건 · 받은 돈 ${"%,d".format(book.receivedTotal)}원", fontSize = 14.sp, color = Gray700)
  }
  book.people.forEach { p ->
    MfCard(modifier = Modifier.testTag("debts_person_${p.person}")) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        MfCardTitle(p.person, modifier = Modifier.weight(1f))
        Text(
          if (p.outstanding > 0) "${"%,d".format(p.outstanding)}원 남음" else "다 받았어요",
          fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (p.outstanding > 0) Gray900 else AccentGreenText
        )
      }
      p.items.forEach { item ->
        MfListRow(
          title = item.title,
          subtitle = "${Formatters.formatFullDate(item.timestamp)} · ${item.kind.label} · ${"%,d".format(item.amount)}원",
          onClick = { onOpenTransaction(item.txId) },
          trailing = {
            TextButton(
              onClick = { onToggle(item.key, !item.received) },
              modifier = Modifier.heightIn(min = 48.dp).semantics {
                contentDescription = if (item.received) "${p.person} ${item.title} 받음 표시 지우기" else "${p.person} ${item.title} 받았어요"
              }
            ) {
              Text(
                if (item.received) "✓ 받음" else "받았어요",
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                color = if (item.received) AccentGreenText else TossBlueText
              )
            }
          }
        )
      }
    }
  }
}

@Composable
internal fun ColumnScope.EventBookCards(book: EventBook, onYear: (Int) -> Unit, onOpenTransaction: (Long) -> Unit) {
  if (book.years.size > 1) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      book.years.take(4).forEach { y ->
        androidx.compose.material3.FilterChip(
          selected = y == book.year,
          onClick = { onYear(y) },
          label = { Text("${y}년", fontSize = 16.sp) },
          modifier = Modifier.heightIn(min = 48.dp)
        )
      }
    }
  }
  MfCard(modifier = Modifier.testTag("events_summary")) {
    MfCardTitle("${book.year}년 경조사")
    Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
      Column(Modifier.weight(1f)) {
        Text("보낸 돈", fontSize = 14.sp, color = Gray700)
        Text("${"%,d".format(book.sentTotal)}원", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Gray900)
      }
      Column(Modifier.weight(1f)) {
        Text("받은 돈", fontSize = 14.sp, color = Gray700)
        Text("${"%,d".format(book.receivedTotal)}원", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Gray900)
      }
    }
  }
  if (book.isEmpty) {
    MfInfoBox("내역 추가에서 '무슨 거래'를 경조사로 고르면 여기에 모여요. 받은 축의금·부의금은 수입에서 경조사로 적어요. 누구 일인지 메모에 적어 두면 찾기 쉬워요.")
    return
  }
  MfCard {
    book.items.forEach { e ->
      MfListRow(
        title = e.title,
        subtitle = "${Formatters.formatFullDate(e.timestamp)} · ${if (e.sent) "보냄" else "받음"}",
        onClick = { onOpenTransaction(e.txId) },
        trailing = {
          Text(
            (if (e.sent) "−" else "+") + "%,d".format(e.amount) + "원",
            fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (e.sent) Gray900 else AccentGreenText
          )
        }
      )
    }
  }
}

