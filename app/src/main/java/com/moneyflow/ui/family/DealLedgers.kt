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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 가족 탭 / 장부 화면의 칸. */
enum class LedgerTab(val label: String) { SHARED("생활비"), DEBTS("받을 돈"), EVENTS("경조사") }

/** 받을 돈 장부·경조사 장부 (이 휴대폰의 기록 기준). */
@HiltViewModel
class DealLedgerViewModel @Inject constructor(
  ledger: LedgerRepository,
  private val settings: SettingsRepository,
  private val clock: AppClock,
  family: com.moneyflow.data.repository.FamilyRepository
) : ViewModel() {
  private val year = MutableStateFlow(clock.today().year)
  private val withFamily = MutableStateFlow(false)
  val eventsWithFamily: StateFlow<Boolean> = withFamily

  /** 불러온 가족이 있는지 (경조사 나/가족 합계 고르기를 보일지). */
  val hasFamily: StateFlow<Boolean> = combine(family.members, family.allTransactions) { m, _ -> m.isNotEmpty() }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

  /** 가족마다 받을 돈 (그 가족이 받을 돈, 내 장부와 따로). */
  val familyDebts: StateFlow<List<com.moneyflow.domain.MemberDebtBook>> = combine(family.members, family.allTransactions) { m, f ->
    DealLedgers.familyDebtBooks(m, f)
  }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val debts: StateFlow<DebtBook?> = combine(ledger.transactions, settings.settings) { txs, s ->
    DealLedgers.debtBook(txs, s.receivedDebts)
  }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  val events: StateFlow<EventBook?> = combine(ledger.transactions, year, family.members, family.allTransactions, withFamily) { txs, y, m, f, wf ->
    // Over every record (mine + imported family): off the main thread.
    DealLedgers.eventBook(txs, y, clock.zone, m, f, wf)
  }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  fun setReceived(key: String, received: Boolean) = viewModelScope.launch { settings.setDebtReceived(key, received) }
  fun setYear(y: Int) { year.value = y }
  fun setEventsWithFamily(on: Boolean) { withFamily.value = on }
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
      val family by viewModel.familyDebts.collectAsStateWithLifecycle()
      book?.let { DebtBookCards(it, onToggle = viewModel::setReceived, onOpenTransaction = onOpenTransaction) }
      FamilyDebtCards(family)
    }
    LedgerTab.EVENTS -> {
      val book by viewModel.events.collectAsStateWithLifecycle()
      val hasFamily by viewModel.hasFamily.collectAsStateWithLifecycle()
      val withFamily by viewModel.eventsWithFamily.collectAsStateWithLifecycle()
      if (hasFamily) {
        MfSegmented(
          options = listOf(false to "나", true to "가족 합계"),
          selected = withFamily,
          onSelect = viewModel::setEventsWithFamily,
          modifier = Modifier.testTag("events_scope")
        )
      }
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
        subtitle = listOfNotNull(e.who, Formatters.formatFullDate(e.timestamp), if (e.sent) "보냄" else "받음").joinToString(" · "),
        // 가족 기록은 그 가족 휴대폰의 기록이라 여기서 열지 않는다.
        onClick = if (e.who == null) ({ onOpenTransaction(e.txId) }) else null,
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


/** 가족이 받을 돈 (그 가족의 기록, 읽기만). 내 받을 돈과 섞지 않는다. */
@Composable
internal fun ColumnScope.FamilyDebtCards(books: List<com.moneyflow.domain.MemberDebtBook>) {
  if (books.isEmpty()) return
  com.moneyflow.ui.common.MfSectionLabel("가족이 받을 돈")
  books.forEach { mb ->
    MfCard(modifier = Modifier.testTag("family_debts_${mb.member}")) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        MfCardTitle("${mb.member}이(가) 받을 돈", modifier = Modifier.weight(1f))
        Text(
          if (!mb.marksKnown) "${"%,d".format(mb.book.people.sumOf { p -> p.items.sumOf { it.amount } })}원"
          else if (mb.book.outstanding > 0) "${"%,d".format(mb.book.outstanding)}원 남음" else "다 받았어요",
          fontSize = 16.sp, fontWeight = FontWeight.Bold,
          color = if (mb.marksKnown && mb.book.outstanding == 0L) AccentGreenText else Gray900
        )
      }
      Text(
        if (mb.marksKnown) "받았는지는 ${mb.member}의 휴대폰에서 표시해요." else "받았는지는 상대 휴대폰에서 표시해요. (새 백업을 불러오면 여기에도 보여요)",
        fontSize = 14.sp, color = Gray700
      )
      mb.book.people.forEach { p ->
        p.items.forEach { item ->
          MfListRow(
            title = "${mb.member}의 ${item.kind.label} · ${item.title}",
            subtitle = "${p.person} · ${Formatters.formatFullDate(item.timestamp)} · ${"%,d".format(item.amount)}원",
            trailing = {
              if (mb.marksKnown) Text(
                if (item.received) "✓ 받음" else "아직",
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                color = if (item.received) AccentGreenText else Gray700
              )
            }
          )
        }
      }
    }
  }
}
