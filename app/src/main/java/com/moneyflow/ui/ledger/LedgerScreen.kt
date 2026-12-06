package com.moneyflow.ui.ledger

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.ui.common.EmptyState
import com.moneyflow.ui.common.MonthSwitcher
import com.moneyflow.ui.common.TransactionRow
import com.moneyflow.ui.common.formatManWon
import com.moneyflow.ui.theme.AccentGreenText
import com.moneyflow.ui.theme.Gray700
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import com.moneyflow.ui.theme.AccentGreen
import com.moneyflow.ui.theme.AccentRed
import com.moneyflow.ui.theme.CardSurface
import com.moneyflow.ui.theme.Gray100
import com.moneyflow.ui.theme.Gray200
import com.moneyflow.ui.theme.Gray600
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.OnBrand
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.util.CsvExportHelper
import com.moneyflow.util.Formatters
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import com.moneyflow.data.model.spending
import com.moneyflow.ui.theme.AccentRedText

@Composable
fun LedgerScreen(
  onAddTransaction: () -> Unit,
  onOpenTransaction: (Long) -> Unit,
  viewModel: LedgerViewModel = hiltViewModel(),
  /** Shown as a back arrow when the screen is opened from 간단 모드 (no bottom tabs there). */
  onBack: (() -> Unit)? = null,
  /** '중복 같은 내역 n건' 안내를 누르면. */
  onOpenDuplicates: () -> Unit = {}
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val duplicateCount by viewModel.duplicateCount.collectAsStateWithLifecycle()
  val query by viewModel.queryInput.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val exportScope = rememberCoroutineScope()
  val filters = state.filters

  // Group by day, keeping the newest-first order of the list.
  val groupedByDay = remember(state.transactions) {
    val zone = com.moneyflow.domain.APP_ZONE
    state.transactions.groupBy { Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalDate() }
  }
  val today = state.today
  var showDetail by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
  if (showDetail) {
    DetailFilterDialog(
      state = state,
      onDismiss = { showDetail = false },
      onApply = viewModel::setDetail,
      onSave = { viewModel.saveCurrent(it) },
      onDeleteSaved = viewModel::deleteSaved
    )
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(Gray100)
      .testTag("ledger_screen")
  ) {
    LedgerHeader(
      state = state,
      onPrevMonth = viewModel::previousMonth,
      onNextMonth = viewModel::nextMonth,
      onCurrentMonth = viewModel::goToCurrentMonth,
      onToggleCalendar = viewModel::toggleCalendarView,
      onBack = onBack,
      onExportCsv = {
        // Export exactly what is listed; name the file after the shown range (and mark filtered lists).
        val suffix = if (state.filters.isAnyActive) "${state.dateRangeLabel}_검색결과" else state.monthLabel
        val list = state.transactions
        exportScope.launch { CsvExportHelper.exportTransactionsToCsv(context, list, suffix) }
      }
    )

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      // Bottom padding keeps the last row clear of the floating "+" button.
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      item(key = "filters", contentType = "filters") {
        LedgerFilterBar(
          query = query,
          onQueryChange = viewModel::setQuery,
          state = state,
          onTypeSelect = viewModel::setType,
          onCategorySelect = viewModel::setCategory,
          onPresetSelect = viewModel::setPreset,
          onCustomRange = { s, e -> viewModel.setCustomRange(s, e) },
          onResetFilters = viewModel::resetFilters,
          onOpenDetail = { showDetail = true },
          onApplySaved = viewModel::applySaved
        )
      }

      if (duplicateCount > 0) {
        item(key = "duplicates", contentType = "duplicates") {
          com.moneyflow.ui.common.MfLinkBox(
            title = "중복 같은 내역 ${duplicateCount}건",
            subtitle = "같은 결제가 두 번 기록된 것 같아요. 눌러서 확인해 주세요.",
            modifier = Modifier.testTag("ledger_duplicates"),
            onClick = onOpenDuplicates
          )
        }
      }

      if (filters.isCalendarView) {
        item(key = "calendar", contentType = "calendar") {
          LedgerCalendar(
            month = state.month,
            dailyExpense = state.dailyExpense,
            dailyIncome = state.dailyIncome,
            selectedDate = filters.selectedDate,
            today = today,
            onSelectDate = { viewModel.selectDate(it) }
          )
        }
      }

      when {
        state.isLoading -> item(key = "loading", contentType = "loading") {
          Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = TossBlue)
          }
        }
        state.transactions.isEmpty() -> item(key = "empty", contentType = "empty") {
          if (filters.isAnyActive) {
            EmptyState(
              icon = Icons.Default.SearchOff,
              title = "조건에 맞는 내역이 없어요",
              description = "검색어나 기간, 카테고리 조건을 바꿔 보세요.",
              actionLabel = "필터 초기화",
              onAction = viewModel::resetFilters,
              modifier = Modifier.testTag("ledger_empty_filtered")
            )
          } else {
            EmptyState(
              icon = Icons.AutoMirrored.Filled.ReceiptLong,
              title = "이번 달 내역이 없어요",
              description = "지출이나 수입을 기록해 보세요.",
              actionLabel = "내역 추가",
              onAction = onAddTransaction,
              modifier = Modifier.testTag("ledger_empty")
            )
          }
        }
        else -> groupedByDay.forEach { (date, dayTxs) ->
          item(key = "day_$date", contentType = "dayHeader") {
            DayHeader(date, today, dayTxs)
          }
          items(dayTxs, key = { it.id }, contentType = { "tx" }) { tx ->
            SwipeToDeleteRow(
              transaction = tx,
              onClick = { onOpenTransaction(tx.id) },
              onDelete = { viewModel.delete(tx) }
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LedgerHeader(
  state: LedgerUiState,
  onPrevMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onCurrentMonth: () -> Unit,
  onToggleCalendar: () -> Unit,
  onExportCsv: () -> Unit,
  onBack: (() -> Unit)? = null
) {
  var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
  Surface(color = CardSurface, modifier = Modifier.fillMaxWidth()) {
    Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp)) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("ledger_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로", tint = Gray900)
          }
        }
        Text(
          "가계부",
          fontSize = 18.sp,
          lineHeight = 26.sp,
          fontWeight = FontWeight.Bold,
          color = Gray900,
          modifier = Modifier.weight(1f).padding(start = if (onBack == null) 8.dp else 0.dp).semantics { heading() }
        )
        IconButton(onClick = onToggleCalendar, modifier = Modifier.testTag("toggle_calendar_button")) {
          Icon(
            imageVector = if (state.filters.isCalendarView) Icons.AutoMirrored.Filled.FormatListBulleted else Icons.Default.CalendarMonth,
            contentDescription = if (state.filters.isCalendarView) "목록으로 보기" else "달력으로 보기",
            tint = Gray900
          )
        }
        IconButton(onClick = onExportCsv, modifier = Modifier.testTag("ledger_export_csv_button")) {
          Icon(Icons.Default.FileDownload, contentDescription = "CSV로 내보내기", tint = Gray900)
        }
      }
      MonthSwitcher(
        label = state.monthLabel,
        onPrevious = onPrevMonth,
        onNext = onNextMonth,
        showToday = !state.isCurrentMonth,
        onToday = onCurrentMonth,
        modifier = Modifier.fillMaxWidth()
      )

      // Month income / expense (unfiltered): one 64dp row, tap to see the details.
      val left = state.monthlyIncome - state.monthlyExpense
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 8.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(Gray100)
          .clickable(role = Role.Button, onClickLabel = if (expanded) "요약 접기" else "요약 펼치기") { expanded = !expanded }
          .padding(horizontal = 16.dp)
          .testTag("ledger_summary")
      ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
          if (com.moneyflow.ui.common.mfLargeFont()) {
            // Large font: three columns would cut the amounts ("15…"), so stack them.
            Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              DetailLine("수입", formatManWon(state.monthlyIncome), Gray900)
              DetailLine("지출", formatManWon(state.monthlyExpense), Gray900)
              DetailLine("남은 돈", formatManWon(left), if (left >= 0) com.moneyflow.ui.theme.TossBlueText else Gray900)
            }
          } else {
            SummaryCell("수입", formatManWon(state.monthlyIncome), Modifier.weight(1f))
            SummaryCell("지출", formatManWon(state.monthlyExpense), Modifier.weight(1f))
            SummaryCell("남은 돈", formatManWon(left), Modifier.weight(1f), emphasize = left >= 0)
          }
          Icon(
            if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = Gray700
          )
        }
        if (expanded) {
          Column(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DetailLine("총 수입", "+${Formatters.formatCurrency(state.monthlyIncome)}", AccentGreenText)
            DetailLine("총 지출", "−${Formatters.formatCurrency(state.monthlyExpense)}", Gray900)
            DetailLine("남은 돈", (if (left < 0) "−" else "") + Formatters.formatCurrency(kotlin.math.abs(left)), Gray900)
            if (state.monthlyIncome > 0) {
              Text(
                "지출이 수입의 ${state.monthlyExpense * 100 / state.monthlyIncome}%예요",
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = Gray700
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SummaryCell(label: String, value: String, modifier: Modifier = Modifier, emphasize: Boolean = false) {
  Column(modifier) {
    Text(label, fontSize = 14.sp, lineHeight = 20.sp, color = Gray700, maxLines = 1)
    Text(
      value,
      fontSize = 16.sp,
      lineHeight = 24.sp,
      fontWeight = FontWeight.Bold,
      color = if (emphasize) com.moneyflow.ui.theme.TossBlueText else Gray900,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun DetailLine(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text(label, fontSize = 14.sp, lineHeight = 20.sp, color = Gray700, modifier = Modifier.weight(1f))
    Text(value, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1,
      modifier = Modifier.semantics { contentDescription = com.moneyflow.ui.common.spokenText(value) })
  }
}

/** "20일 오늘 · 금요일" / "19일 어제 · 목요일" / "17일 화요일". */
internal fun dayHeaderLabel(date: LocalDate, today: LocalDate): String {
  val dow = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.KOREAN)
  val rel = when (date) {
    today -> "오늘 · "
    today.minusDays(1) -> "어제 · "
    else -> ""
  }
  val day = if (date.year == today.year && date.month == today.month) "${date.dayOfMonth}일" else "${date.monthValue}월 ${date.dayOfMonth}일"
  return "$day $rel$dow"
}

@Composable
private fun DayHeader(date: LocalDate, today: LocalDate, dayTxs: List<TransactionEntity>) {
  val dayExpense = dayTxs.sumOf { it.spending }.coerceAtLeast(0)
  val dayIncome = dayTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
  Row(
    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      dayHeaderLabel(date, today),
      fontSize = 14.sp,
      lineHeight = 20.sp,
      fontWeight = FontWeight.SemiBold,
      color = Gray700,
      maxLines = com.moneyflow.ui.common.mfMaxLines(),
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f)
    )
    if (dayIncome > 0) {
      Text("+${Formatters.formatCurrency(dayIncome)}", fontSize = 14.sp, color = AccentGreenText, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
    if (dayIncome > 0 && dayExpense > 0) Spacer(Modifier.width(8.dp))
    if (dayExpense > 0) {
      Text(
        "−${Formatters.formatCurrency(dayExpense)}", fontSize = 14.sp, color = Gray700, fontWeight = FontWeight.SemiBold, maxLines = 1,
        modifier = Modifier.semantics { contentDescription = "지출 ${Formatters.formatCurrency(dayExpense)}" }
      )
    }
  }
}

/** A transaction card that can be swiped right-to-left to delete, after a confirmation (the VM also offers undo). */
@Composable
internal fun SwipeToDeleteRow(
  transaction: TransactionEntity,
  onClick: () -> Unit,
  onDelete: () -> kotlinx.coroutines.Deferred<Boolean>
) {
  val dismissState = rememberSwipeToDismissBoxState()
  val scope = rememberCoroutineScope()
  var askDelete by remember { mutableStateOf(false) }
  val shape = RoundedCornerShape(16.dp)
  SwipeToDismissBox(
    state = dismissState,
    enableDismissFromStartToEnd = false,
    onDismiss = { value ->
      // A swipe alone never deletes: ask first (an accidental swipe is easy while scrolling).
      if (value == SwipeToDismissBoxValue.EndToStart) askDelete = true
    },
    backgroundContent = {
      Box(
        Modifier.fillMaxSize().background(AccentRed, shape).padding(horizontal = 20.dp),
        contentAlignment = Alignment.CenterEnd
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("삭제", color = OnBrand, fontWeight = FontWeight.Bold)
          Spacer(Modifier.width(6.dp))
          Icon(Icons.Default.Delete, contentDescription = null, tint = OnBrand, modifier = Modifier.size(20.dp))
        }
      }
    },
    modifier = Modifier.semantics {
      // Swipe is not discoverable for screen-reader users: expose delete as an action.
      customActions = listOf(CustomAccessibilityAction("삭제") { onDelete(); true })
    }
  ) {
    Surface(color = CardSurface, shape = shape, modifier = Modifier.fillMaxWidth()) {
      TransactionRow(transaction = transaction, onClick = onClick, modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp))
    }
  }
  if (askDelete) {
    val keep: () -> Unit = { askDelete = false; scope.launch { dismissState.reset() } }
    androidx.compose.material3.AlertDialog(
      onDismissRequest = keep,
      title = { Text("이 내역을 지울까요?", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          listOfNotNull(
            transaction.memo.takeIf { it.isNotBlank() } ?: transaction.category,
            Formatters.formatCurrency(transaction.amount)
          ).joinToString(" · ")
        )
      },
      confirmButton = {
        androidx.compose.material3.TextButton(
          onClick = {
            askDelete = false
            scope.launch {
              // Leave the row dismissed while the list updates; bring it back only if nothing was deleted.
              if (!onDelete().await()) dismissState.reset()
            }
          },
          modifier = Modifier.testTag("swipe_delete_confirm")
        ) { Text("지우기", color = AccentRedText, fontWeight = FontWeight.Bold) }
      },
      dismissButton = { androidx.compose.material3.TextButton(onClick = keep) { Text("취소") } }
    )
  }
}
