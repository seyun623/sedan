package com.moneyflow.ui.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneyflow.data.model.TransactionType
import com.moneyflow.domain.CategorySpend
import com.moneyflow.ui.common.EmptyState
import com.moneyflow.ui.common.MonthSwitcher
import com.moneyflow.ui.common.TransactionRow
import com.moneyflow.ui.common.MfLinkBox
import com.moneyflow.ui.common.formatManWon
import androidx.compose.ui.semantics.heading
import com.moneyflow.ui.theme.CardSurface
import com.moneyflow.ui.theme.Gray100
import com.moneyflow.ui.theme.Gray200
import com.moneyflow.ui.theme.Gray500
import com.moneyflow.ui.theme.Gray600
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.ui.theme.TossBlueContainer
import com.moneyflow.util.Formatters

@Composable
fun AnalyticsScreen(
  onOpenTransaction: (Long) -> Unit,
  onOpenYearly: () -> Unit = {},
  onOpenTax: () -> Unit = {},
  onOpenBudget: () -> Unit = {},
  onOpenRecap: () -> Unit = {},
  onOpenCard: (Long) -> Unit = {},
  onOpenHome: () -> Unit = {},
  viewModel: AnalyticsViewModel = hiltViewModel()
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val polished by viewModel.polished.collectAsStateWithLifecycle()
  AnalyticsContent(
    polished = polished,
    onRequestPolish = viewModel::requestPolish,
    onAction = { a ->
      when (a) {
        is com.moneyflow.domain.AnalysisAction.Budget -> onOpenBudget()
        is com.moneyflow.domain.AnalysisAction.Card -> onOpenCard(a.accountId)
        is com.moneyflow.domain.AnalysisAction.Home -> onOpenHome()
        is com.moneyflow.domain.AnalysisAction.Yearly -> onOpenYearly()
      }
    },
    state = state,
    onPrevMonth = viewModel::previousMonth,
    onNextMonth = viewModel::nextMonth,
    onCurrentMonth = viewModel::goToCurrentMonth,
    onOpenTransaction = onOpenTransaction,
    onOpenYearly = onOpenYearly,
    onOpenTax = onOpenTax,
    onOpenBudget = onOpenBudget,
    onOpenRecap = onOpenRecap
  )
}

@Composable
private fun AnalyticsContent(
  state: AnalyticsUiState,
  polished: Map<String, com.moneyflow.ai.PolishedAnswer> = emptyMap(),
  onRequestPolish: (com.moneyflow.domain.AnalysisQuestion) -> Unit = {},
  onAction: (com.moneyflow.domain.AnalysisAction) -> Unit = {},
  onPrevMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onCurrentMonth: () -> Unit,
  onOpenTransaction: (Long) -> Unit,
  onOpenYearly: () -> Unit = {},
  onOpenTax: () -> Unit = {},
  onOpenBudget: () -> Unit = {},
  onOpenRecap: () -> Unit = {}
) {
  val monthKey = state.month.toString()
  var selectedCategory by rememberSaveable(monthKey) { mutableStateOf<String?>(null) }
  var selectedTag by rememberSaveable(monthKey) { mutableStateOf<String?>(null) }
  // Clear the selection when that category no longer has spending (deleted / edited away).
  LaunchedEffect(state.categoryBreakdown) {
    if (selectedCategory != null && state.categoryBreakdown.none { it.category == selectedCategory }) selectedCategory = null
  }
  // "이번 달" only for the current month; otherwise "11월".
  val periodLabel = if (state.isCurrentMonth) "이번 달" else "${state.month.monthValue}월"

  val expenses = remember(state.monthTransactions) {
    state.monthTransactions.filter { it.type == TransactionType.EXPENSE }
  }
  val categories = remember(state.categoryBreakdown) { state.categoryBreakdown.sortedByDescending { it.amount } }
  val selectedCategoryTxs = remember(expenses, selectedCategory) {
    selectedCategory?.let { cat -> expenses.filter { it.category == cat }.sortedByDescending { it.amount } }.orEmpty()
  }
  val countsByCategory = remember(expenses) { expenses.groupingBy { it.category }.eachCount() }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .testTag("analytics_screen"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    item(key = "header") {
      Column {
        Text(
          text = "분석",
          fontSize = 22.sp,
          lineHeight = 30.sp,
          fontWeight = FontWeight.Bold,
          color = Gray900,
          modifier = Modifier.semantics { heading() }
        )
        MonthSwitcher(
          label = state.monthLabel,
          onPrevious = onPrevMonth,
          onNext = onNextMonth,
          showToday = !state.isCurrentMonth,
          onToday = onCurrentMonth,
          modifier = Modifier.padding(start = 0.dp)
        )
      }
    }

    if (state.isLoading) {
      item(key = "loading") {
        Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = TossBlue)
        }
      }
      return@LazyColumn
    }

    state.insights?.let { insights ->
      item(key = "analyst") { AnalystCard(insights, polished, onRequestPolish, onAction) }
    }

    if (state.monthTransactions.isEmpty()) {
      item(key = "empty") {
        SectionCard {
          EmptyState(
            icon = Icons.Default.BarChart,
            title = "${state.monthLabel}에 기록된 거래가 없어요",
            description = "거래를 기록하면 카테고리·요일별 소비 패턴을 분석해 드려요.",
            actionLabel = if (state.isCurrentMonth) "지난달 보기" else "이번 달로 가기",
            onAction = if (state.isCurrentMonth) onPrevMonth else onCurrentMonth,
            modifier = Modifier.testTag("analytics_empty")
          )
        }
      }
    } else {
      item(key = "summary") {
        SummaryCard(state = state, periodLabel = periodLabel, expenseCount = expenses.size, onOpenBudget = onOpenBudget)
      }

      item(key = "category") {
        SectionCard {
          SectionTitle("어디에 썼나", "항목을 누르면 그 카테고리 내역을 볼 수 있어요")
          Spacer(Modifier.height(16.dp))
          if (categories.isEmpty()) {
            EmptyState(icon = Icons.Default.BarChart, title = "$periodLabel 지출이 없어요")
          } else {
            CategorySection(
              categories = categories,
              total = state.monthlyExpense,
              counts = countsByCategory,
              selectedCategory = selectedCategory,
              onSelect = { selectedCategory = it }
            )
          }
        }
      }

      if (selectedCategory != null && selectedCategoryTxs.isNotEmpty()) {
        item(key = "drilldown_header") {
          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "'$selectedCategory' 지출 ${selectedCategoryTxs.size}건",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = Gray900,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { selectedCategory = null }) {
              Icon(Icons.Default.Close, contentDescription = "카테고리 선택 해제", tint = Gray600)
            }
          }
        }
        items(selectedCategoryTxs.take(10), key = { "cat_${it.id}" }) { tx ->
          TransactionRow(
            transaction = tx,
            onClick = { onOpenTransaction(tx.id) },
            showDate = true,
            modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(CardSurface)
          )
        }
      }

      item(key = "weekday") {
        SectionCard {
          SectionTitle("요일별 지출", "어느 요일에 지출이 몰리는지 확인해 보세요")
          Spacer(Modifier.height(16.dp))
          WeekdaySpendChart(data = state.weekdaySpend)
          val peak = state.weekdaySpend.maxByOrNull { it.second }
          if (peak != null && peak.second > 0) {
            Spacer(Modifier.height(12.dp))
            InsightPill("${peak.first}요일에 가장 많이 썼어요 (${Formatters.formatCurrency(peak.second)})")
          }
        }
      }
    }

    if (state.monthTransactions.isNotEmpty()) {
      if (state.weeklyProgress.isNotEmpty()) {
        item(key = "weekly") {
          SectionCard {
            SectionTitle("주차별 지출", "${state.monthLabel} 주마다 얼마나 썼는지 보여드려요")
            Spacer(Modifier.height(16.dp))
            WeeklyProgressList(weeks = state.weeklyProgress)
          }
        }
      }

      if (state.tags.isNotEmpty()) {
        item(key = "tags") {
          TagCard(
            tags = state.tags,
            periodLabel = periodLabel,
            selected = selectedTag,
            onSelect = { selectedTag = if (selectedTag == it) null else it }
          )
        }
        state.tags.firstOrNull { it.tag == selectedTag }?.let { t ->
          items(t.transactions, key = { "tag_${it.id}" }) { tx ->
            TransactionRow(
              transaction = tx,
              onClick = { onOpenTransaction(tx.id) },
              showDate = true,
              modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(CardSurface)
            )
          }
        }
      }

      val top = state.topExpenses.take(5)
      if (top.isNotEmpty()) {
        item(key = "top_header") {
          Text(
            text = "$periodLabel 가장 큰 지출",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Gray900,
            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
          )
        }
        items(top, key = { "top_${it.id}" }) { tx ->
          TransactionRow(
            transaction = tx,
            onClick = { onOpenTransaction(tx.id) },
            showDate = true,
            modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(CardSurface)
          )
        }
      }
    }

    if (state.netWorth.isNotEmpty()) {
      item(key = "net_worth") { NetWorthCard(state.netWorth) }
    }
    if (state.isCurrentMonth) {
      item(key = "recap") {
        MfLinkBox(
          title = "지난달 결산 보기",
          subtitle = "${state.month.minusMonths(1).monthValue}월에 쓴 돈, 남은 돈, 어디에 썼는지",
          onClick = onOpenRecap,
          modifier = Modifier.background(CardSurface, RoundedCornerShape(16.dp)).testTag("open_recap")
        )
      }
    }
    item(key = "yearly") {
      MfLinkBox(
        title = "월별 흐름은 연간 결산에서",
        subtitle = "${state.month.year}년 번 돈·쓴 돈, 가장 많이 쓴 곳, 이미지로 공유",
        onClick = onOpenYearly,
        modifier = Modifier.background(CardSurface, RoundedCornerShape(16.dp)).testTag("open_yearly_report")
      )
    }
    item(key = "tax") {
      MfLinkBox(
        title = "연말정산 카드 소득공제 미리보기",
        subtitle = "공제 예상액과 어떤 결제가 유리한지 알려 줘요",
        onClick = onOpenTax,
        modifier = Modifier.background(CardSurface, RoundedCornerShape(16.dp)).testTag("open_tax_preview")
      )
    }
  }
}

@Composable
private fun NetWorthCard(points: List<com.moneyflow.domain.report.NetWorthPoint>) {
  val last = points.last()
  val prev = points.getOrNull(points.size - 2)
  SectionCard(modifier = Modifier.testTag("net_worth_card")) {
    SectionTitle("순자산 추이", "자산에서 부채(카드 대금·대출)를 뺀 금액이에요. 지난달까지는 기록으로 거꾸로 계산한 추정치예요")
    Text(
      Formatters.formatCurrency(last.netWorth),
      style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black,
      color = Gray900,
      maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
      modifier = Modifier.padding(top = 8.dp)
    )
    prev?.let { p ->
      val diff = last.netWorth - p.netWorth
      val diffText = if (diff == 0L) "지난달과 같아요" else "지난달보다 " + (if (diff > 0) "▲ " else "▼ ") + Formatters.formatCurrency(kotlin.math.abs(diff))
      Text(
        diffText,
        style = MaterialTheme.typography.bodySmall, color = Gray600,
        modifier = Modifier.semantics { contentDescription = com.moneyflow.ui.common.spokenText(diffText) }
      )
    }
    if (points.size >= 2) {
      val line = TossBlue
      val grid = Gray200
      val min = points.minOf { it.netWorth }
      val max = points.maxOf { it.netWorth }
      val span = (max - min).coerceAtLeast(1)
      val chartDescription = "월말 순자산: " + points.joinToString(", ") { "${it.month.monthValue}월 ${Formatters.formatCurrency(it.netWorth)}" }
      androidx.compose.foundation.Canvas(
        Modifier.fillMaxWidth().height(120.dp).padding(top = 12.dp)
          .semantics { contentDescription = chartDescription }
      ) {
        val stepX = size.width / (points.size - 1)
        fun y(v: Long) = size.height - (v - min).toFloat() / span * size.height
        drawLine(grid, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 2f)
        val path = androidx.compose.ui.graphics.Path()
        points.forEachIndexed { i, p ->
          val x = i * stepX
          if (i == 0) path.moveTo(x, y(p.netWorth)) else path.lineTo(x, y(p.netWorth))
        }
        drawPath(path, line, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 5f))
        points.forEachIndexed { i, p -> drawCircle(line, radius = 7f, center = androidx.compose.ui.geometry.Offset(i * stepX, y(p.netWorth))) }
      }
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("${points.first().month.monthValue}월", style = MaterialTheme.typography.labelSmall, color = Gray600)
        Text("${last.month.monthValue}월", style = MaterialTheme.typography.labelSmall, color = Gray600)
      }
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("자산 ${Formatters.formatCurrency(last.assets)}", style = MaterialTheme.typography.bodySmall, color = Gray600, modifier = Modifier.weight(1f))
      Text("부채 ${Formatters.formatCurrency(last.debts)}", style = MaterialTheme.typography.bodySmall, color = Gray600)
    }
  }
}

// ------------------------------------------------------------------------------------------------

@Composable
private fun SummaryCard(state: AnalyticsUiState, periodLabel: String, expenseCount: Int, onOpenBudget: () -> Unit) {
  val pace = state.pace
  SectionCard(modifier = Modifier.testTag("monthly_expense_summary_card")) {
    if (pace != null) {
      val range = if (pace.isCurrentMonth) "${state.month.monthValue}월 1일~${state.elapsedDays}일 기준" else "${state.month.monthValue}월 결과"
      Text(range, fontSize = 14.sp, lineHeight = 20.sp, color = Gray600)
      Text(
        pace.conclusion,
        fontSize = 18.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        // Red only when the budget is (or will be) exceeded.
        color = if (pace.overBudget) com.moneyflow.ui.theme.AccentRedText else Gray900,
        modifier = Modifier.padding(top = 2.dp).testTag("analysis_conclusion")
      )
      if (pace.hasBudget) {
        Spacer(Modifier.height(16.dp))
        if (pace.isCurrentMonth) PaceBar("날짜", pace.dateRatio, Gray500)
        PaceBar("예산", pace.budgetRatio, if (pace.budgetRatio > 1f) com.moneyflow.ui.theme.AccentRedText else TossBlue)
        pace.detail?.let { Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = Gray600, modifier = Modifier.padding(top = 4.dp)) }
      }
      Spacer(Modifier.height(12.dp))
      MfLinkBox(
        title = if (pace.hasBudget) "예산 쓴 비율 ${Math.round(pace.budgetRatio * 100)}%" else "예산 정하기",
        subtitle = if (pace.hasBudget) "${formatManWon(pace.budget)} 중 ${formatManWon(pace.spent)}" else "예산을 정하면 넘을지 미리 알려 드려요",
        onClick = onOpenBudget,
        modifier = Modifier.testTag("analysis_open_budget")
      )
      Spacer(Modifier.height(12.dp))
    }
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(Gray100)
        .padding(vertical = 14.dp, horizontal = 8.dp)
    ) {
      StatItem("수입", formatManWon(state.monthlyIncome), Gray900, Modifier.weight(1f))
      StatItem(
        label = "하루 평균",
        value = formatManWon(state.dailyAverageExpense),
        valueColor = Gray900,
        modifier = Modifier.weight(1f),
        caption = "${state.elapsedDays}일 기준"
      )
      StatItem("$periodLabel 지출", "${expenseCount}건", Gray900, Modifier.weight(1f))
    }
  }
}

/** "날짜 ▬▬▬▬▭ 67%" — 8dp bar, label 14sp. */
@Composable
private fun PaceBar(label: String, ratio: Float, color: Color) {
  val pct = Math.round(ratio * 100)
  Row(
    Modifier.fillMaxWidth().heightIn(min = 32.dp).clearAndSetSemantics { contentDescription = "$label ${pct}%" },
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(label, fontSize = 14.sp, color = Gray600, modifier = Modifier.width(40.dp))
    Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Gray200)) {
      Box(Modifier.fillMaxWidth(ratio.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
    }
    Text("${pct}%", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gray900, modifier = Modifier.width(52.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
  }
}

@Composable
private fun StatItem(
  label: String,
  value: String,
  valueColor: Color,
  modifier: Modifier = Modifier,
  caption: String? = null
) {
  Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Text(label, style = MaterialTheme.typography.labelSmall, color = Gray600, maxLines = 1)
    Spacer(Modifier.height(4.dp))
    Text(
      text = value,
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.ExtraBold,
      color = valueColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    if (caption != null) {
      Text(caption, style = MaterialTheme.typography.labelSmall, color = Gray600, maxLines = 1)
    }
  }
}

@Composable
private fun CategorySection(
  categories: List<CategorySpend>,
  total: Long,
  counts: Map<String, Int>,
  selectedCategory: String?,
  onSelect: (String?) -> Unit
) {
  val selected = categories.firstOrNull { it.category == selectedCategory }
  Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    CategoryDonutChart(
      categories = categories,
      selectedCategory = selectedCategory,
      onSelectCategory = onSelect,
      modifier = Modifier.size(200.dp)
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(120.dp)) {
        Text(
          text = selected?.category ?: "총 지출",
          style = MaterialTheme.typography.labelMedium,
          color = Gray600,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = formatManWon(selected?.amount ?: total),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Black,
          color = Gray900,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        if (selected != null) {
          Text(
            text = "${(selected.percentage * 100).toInt()}%",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color(selected.colorHex)
          )
        }
      }
    }
  }
  Spacer(Modifier.height(20.dp))
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    categories.forEachIndexed { index, item ->
      CategoryRankRow(
        rank = index + 1,
        item = item,
        count = counts[item.category] ?: 0,
        isSelected = item.category == selectedCategory,
        onClick = { onSelect(if (item.category == selectedCategory) null else item.category) }
      )
    }
  }
}

@Composable
private fun CategoryRankRow(
  rank: Int,
  item: CategorySpend,
  count: Int,
  isSelected: Boolean,
  onClick: () -> Unit
) {
  val color = Color(item.colorHex)
  val track = Gray200
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 64.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(if (isSelected) TossBlueContainer else Color.Transparent)
      .clickable(role = Role.Button, onClickLabel = "${item.category} 내역 보기", onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 10.dp)
      .testTag("category_rank_${item.category}")
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = "$rank",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = if (rank <= 3) TossBlue else Gray500,
        modifier = Modifier.width(22.dp)
      )
      Box(Modifier.size(10.dp).clip(CircleShape).background(color))
      Spacer(Modifier.width(8.dp))
      // Name + count take the free space so the % and amount always sit at the row end.
      Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = item.category,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = Gray900,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(Modifier.width(6.dp))
        Text("${count}건", style = MaterialTheme.typography.labelSmall, color = Gray600, maxLines = 1)
      }
      Spacer(Modifier.width(8.dp))
      Text(
        text = "${(item.percentage * 100).toInt()}%",
        style = MaterialTheme.typography.labelMedium,
        color = Gray600,
        maxLines = 1
      )
      Spacer(Modifier.width(8.dp))
      Text(
        text = Formatters.formatCurrency(item.amount),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = Gray900,
        maxLines = 1
      )
    }
    Spacer(Modifier.height(8.dp))
    Box(
      Modifier
        .fillMaxWidth()
        .padding(start = 22.dp)
        .height(6.dp)
        .clip(RoundedCornerShape(3.dp))
        .background(track)
    ) {
      Box(
        Modifier
          .fillMaxWidth(item.percentage.coerceIn(0.01f, 1f))
          .height(6.dp)
          .clip(RoundedCornerShape(3.dp))
          .background(color)
      )
    }
  }
}

@Composable
private fun InsightPill(text: String) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(TossBlueContainer)
      .padding(12.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(text, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = com.moneyflow.ui.theme.TossBlueText)
  }
}

@Composable
private fun SectionTitle(title: String, subtitle: String? = null) {
  Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Gray900)
  if (subtitle != null) {
    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Gray600)
  }
}

@Composable
private fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(24.dp))
      .background(CardSurface)
      .padding(20.dp),
    content = content
  )
}

/** "#여행 3건 · 320,000원" rows; tapping one lists its transactions below. */
@Composable
private fun TagCard(tags: List<com.moneyflow.util.TagSpend>, periodLabel: String, selected: String?, onSelect: (String) -> Unit) {
  SectionCard(modifier = Modifier.testTag("tag_card")) {
    Text("$periodLabel 태그별", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Gray900)
    Text("메모에 #여행 처럼 붙인 태그로 모아 봐요", style = MaterialTheme.typography.bodySmall, color = Gray600)
    Spacer(Modifier.height(8.dp))
    tags.take(10).forEach { t ->
      Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
          .background(if (selected == t.tag) Gray100 else androidx.compose.ui.graphics.Color.Transparent)
          .clickable(role = Role.Button) { onSelect(t.tag) }
          .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("#${t.tag}", fontWeight = FontWeight.SemiBold, color = com.moneyflow.ui.theme.TossBlueText, modifier = Modifier.weight(1f))
        Text("${t.transactions.size}건 · ", style = MaterialTheme.typography.bodySmall, color = Gray600)
        Text(Formatters.formatCurrency(t.expense), fontWeight = FontWeight.Bold, color = Gray900)
      }
    }
  }
}
