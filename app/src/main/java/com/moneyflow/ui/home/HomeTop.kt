package com.moneyflow.ui.home

import com.moneyflow.ui.titles.scoreFrame
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyflow.data.model.AccountEntity
import com.moneyflow.domain.HouseholdScoreResult
import com.moneyflow.domain.StartStep
import com.moneyflow.ui.common.MfAmount
import com.moneyflow.ui.common.MfCard
import com.moneyflow.ui.common.MfCardTitle
import com.moneyflow.ui.common.MfChevron
import com.moneyflow.ui.common.MfInfoBox
import com.moneyflow.ui.common.MfListRow
import com.moneyflow.ui.common.MfSwitchRow
import com.moneyflow.ui.common.formatManWon
import com.moneyflow.ui.theme.AccentRedText
import com.moneyflow.ui.theme.CardSurface
import com.moneyflow.ui.theme.Gray100
import com.moneyflow.ui.theme.Gray200
import com.moneyflow.ui.theme.Gray500
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.OnBrand
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.ui.theme.TossBlueContainer
import com.moneyflow.ui.theme.TossBlueText
import kotlin.math.abs
import kotlin.math.roundToInt
import com.moneyflow.ui.theme.Gray600

/* 3.4 홈 윗부분 (시안 Main · ScoreSheet · MainNew). */

private val Secondary = 14.sp
private val Body = 16.sp

/** "N월에 쓴 돈" + 지난달 같은 날 비교 + 예산 막대 + 예산 줄(→ 예산 화면) + 하루 금액. */
@Composable
internal fun HomeSummaryCard(state: HomeUiState, onOpenBudget: () -> Unit, onOpenFamily: () -> Unit = {}) {
  MfCard(modifier = Modifier.testTag("home_spending_card")) {
    Text("${state.month.monthValue}월에 쓴 돈", fontSize = Secondary, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = Gray700)
    state.coupleLabel?.let { label ->
      Text(label, fontSize = Secondary, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = TossBlueText, modifier = Modifier.testTag("home_couple_label"))
    }
    MfAmount(state.monthlyExpense, modifier = Modifier.testTag("monthly_spending_amount_text"))
    state.coupleFreshness?.let { Text(it, fontSize = Secondary, lineHeight = 20.sp, color = Gray700) }
    if (state.coupleHint) {
      Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
          .clickable(role = Role.Button, onClick = onOpenFamily).testTag("home_couple_hint"),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("배우자 기록을 불러오면 합산돼요", fontSize = Secondary, lineHeight = 20.sp, color = Gray700, modifier = Modifier.weight(1f))
        MfChevron()
      }
    }
    state.lastMonthSameDayExpense?.let { prev ->
      val diff = state.budgetExpense - prev
      Text(
        buildAnnotatedString {
          append("지난달 같은 날보다 ")
          withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = if (diff > 0) Gray900 else TossBlueText)) {
            append(if (abs(diff) < 10_000) "비슷하게" else "${formatManWon(abs(diff))} ${if (diff > 0) "많이" else "적게"}")
          }
          append(" 썼어요")
        },
        fontSize = Body, lineHeight = 24.sp, color = Gray900
      )
    }
    Spacer(Modifier.height(16.dp))
    val budget = state.budget
    if (budget?.isSet == true) {
      BudgetBar(state.budgetSpentRatio, over = state.remainingBudget < 0)
      Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
          .clickable(role = Role.Button, onClick = onOpenBudget).testTag("home_budget_row"),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          buildAnnotatedString {
            append("예산의 "); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${(state.budgetExpense * 100.0 / budget.total).roundToInt()}%") }; append(" 사용")
          },
          fontSize = Body, color = Gray700, modifier = Modifier.weight(1f)
        )
        Text(
          buildAnnotatedString {
            if (state.remainingBudget >= 0) { append("남은 예산 "); withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Gray900)) { append(formatManWon(state.remainingBudget)) } }
            else { append("예산 "); withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = AccentRedText)) { append("${formatManWon(-state.remainingBudget)} 넘음") } }
          },
          fontSize = Body, color = Gray700, textAlign = androidx.compose.ui.text.style.TextAlign.End,
          modifier = Modifier.weight(1f, fill = false).padding(start = 8.dp)
        )
        MfChevron()
      }
      if (state.dailyAllowance > 0) {
        Text(
          buildAnnotatedString {
            append("하루 "); withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Gray900)) { append(formatManWon(state.dailyAllowance)) }; append("씩 쓰면 예산에 딱 맞아요")
          },
          fontSize = Secondary, lineHeight = 20.sp, color = Gray700
        )
      }
    } else {
      Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(8.dp))
          .clickable(role = Role.Button, onClick = onOpenBudget).testTag("home_budget_prompt"),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("예산을 정하면 남은 돈을 매일 알려 드려요", fontSize = Body, color = Gray700, modifier = Modifier.weight(1f))
        Text("예산 정하기", fontSize = Body, fontWeight = FontWeight.Bold, color = TossBlueText)
        MfChevron()
      }
    }
  }
}

@Composable
private fun BudgetBar(ratio: Float, over: Boolean) {
  Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Gray200)) {
    Box(Modifier.fillMaxWidth(ratio.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(if (over) AccentRedText else TossBlue))
  }
}

/** 살림 점수 카드: 반원 + 숫자 + 짧은 말 + 다음 할 일. 누르면 근거 시트. */
@Composable
internal fun HomeScoreCard(
  score: HouseholdScoreResult,
  delta: Int?,
  onOpen: () -> Unit,
  gauge: com.moneyflow.domain.GaugeStyle = com.moneyflow.domain.GaugeStyle.HALF,
  accent: com.moneyflow.domain.ScoreAccent = com.moneyflow.domain.ScoreAccent.BLUE,
  frame: com.moneyflow.domain.CardFrame = com.moneyflow.domain.CardFrame.NONE
) {
  MfCard(onClick = onOpen, modifier = Modifier.testTag("home_score_card").then(Modifier.scoreFrame(frame, accent))) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.alpha(if (score.preview) 0.6f else 1f)) {
      if (gauge == com.moneyflow.domain.GaugeStyle.HALF && accent == com.moneyflow.domain.ScoreAccent.BLUE) ScoreGauge(score.total, Modifier.size(width = 120.dp, height = 72.dp))
      else com.moneyflow.ui.titles.StyledScoreGauge(score.total, gauge, accent, Modifier.size(width = 120.dp, height = 72.dp))
      Spacer(Modifier.width(16.dp))
      Column(Modifier.weight(1f)) {
        Text(
          buildAnnotatedString {
            append("살림 점수")
            if (score.preview) append(" · 미리보기")
            else if (delta != null && delta != 0) { append(" · 지난달보다 "); withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = if (delta > 0) TossBlueText else Gray900)) { append(if (delta > 0) "+$delta" else "−${-delta}") } }
          },
          fontSize = Secondary, lineHeight = 20.sp, color = Gray700, maxLines = 1,
          overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
        Text(score.phrase, fontSize = Body, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = Gray900)
        // Korean breaks by phrase (어절) so a word is never split; at most two lines.
        Text(
          com.moneyflow.ui.common.keepWords(score.nextStep), fontSize = Secondary, lineHeight = 20.sp, color = Gray700, maxLines = 2,
          overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
          style = androidx.compose.material3.LocalTextStyle.current.copy(
            lineBreak = androidx.compose.ui.text.style.LineBreak(
              androidx.compose.ui.text.style.LineBreak.Strategy.Balanced,
              androidx.compose.ui.text.style.LineBreak.Strictness.Normal,
              androidx.compose.ui.text.style.LineBreak.WordBreak.Phrase
            )
          )
        )
        score.basisLabel?.let { Text(it, fontSize = Secondary, lineHeight = 20.sp, color = Gray600) }
      }
      MfChevron()
    }
  }
}

/** 반원 게이지 (기본 모양). 만점 100. */
@Composable
internal fun ScoreGauge(total: Int, modifier: Modifier = Modifier) {
  val track = Gray200
  val fill = TossBlue
  Box(modifier.semantics { contentDescription = "살림 점수 ${total}점, 100점 만점" }, contentAlignment = Alignment.BottomCenter) {
    Canvas(Modifier.fillMaxWidth().height(72.dp)) {
      val stroke = 12.dp.toPx()
      val d = minOf(size.width, size.height * 2) - stroke
      val topLeft = Offset((size.width - d) / 2, stroke / 2)
      drawArc(track, 180f, 180f, false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
      drawArc(fill, 180f, 180f * total.coerceIn(0, 100) / 100f, false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
    }
    Text(
      buildAnnotatedString {
        withStyle(SpanStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold)) { append("$total") }
        withStyle(SpanStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)) { append("점") }
      },
      color = Gray900
    )
  }
}

/** 점수를 숨겼을 때 남는 한 줄 (다시 보이게 할 길). */
@Composable
internal fun HiddenScoreRow(onOpen: () -> Unit) {
  RowCard {
    MfListRow(title = "살림 점수 숨김", subtitle = "눌러서 근거를 보거나 다시 보이게 해요", onClick = onOpen, modifier = Modifier.testTag("home_score_hidden_row"))
  }
}

/** 오늘 챙길 것 (7일 안). */
@Composable
internal fun UpcomingCard(
  items: List<UpcomingItem>,
  onOpenBudget: () -> Unit,
  receivableCount: Int = 0,
  receivableAmount: Long = 0,
  onOpenReceivables: () -> Unit = {}
) {
  MfCard(modifier = Modifier.testTag("home_upcoming_card")) {
    MfCardTitle("오늘 챙길 것")
    if (receivableCount > 0) MfListRow(
      title = "받을 돈 ${receivableCount}건 · ${"%,d".format(receivableAmount)}원",
      subtitle = "받으면 장부에서 '받았어요'를 눌러요",
      onClick = onOpenReceivables,
      modifier = Modifier.testTag("home_receivables")
    )
    items.take(4).forEach { item ->
      MfListRow(
        title = item.title,
        subtitle = "${if (item.daysLeft == 0) "오늘" else "${item.daysLeft}일 뒤"} · ${item.date.monthValue}월 ${item.date.dayOfMonth}일 · ${"%,d".format(item.amount)}원",
        onClick = onOpenBudget
      )
    }
  }
}

/** 이번 주 한 줄 → 분석. */
@Composable
internal fun WeeklyRow(week: Long, prevWeek: Long, onOpen: () -> Unit) {
  val diff = week - prevWeek
  RowCard {
    MfListRow(
      title = when {
        prevWeek == 0L -> "이번 주 ${formatManWon(week)} 썼어요"
        abs(diff) < 1_000 -> "이번 주 · 지난주와 비슷하게 썼어요"
        diff < 0 -> "이번 주 · 지난주보다 ${"%,d".format(-diff)}원 덜 썼어요"
        else -> "이번 주 · 지난주보다 ${"%,d".format(diff)}원 더 썼어요"
      },
      onClick = onOpen,
      modifier = Modifier.testTag("home_analytics_link")
    )
  }
}

/** 처음 쓰는 사람 홈: 처음 할 일 체크리스트. */
@Composable
internal fun FirstStepsCard(steps: List<StartStep>, onOpen: (String) -> Unit) {
  val done = steps.count { it.done }
  MfCard(modifier = Modifier.testTag("home_first_steps")) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      MfCardTitle("처음 할 일", Modifier.weight(1f))
      Text("$done/${steps.size} 했어요", fontSize = Secondary, fontWeight = FontWeight.SemiBold, color = TossBlueText)
    }
    Spacer(Modifier.height(8.dp))
    BudgetBar(done.toFloat() / steps.size.coerceAtLeast(1), over = false)
    steps.forEach { step ->
      MfListRow(
        title = step.title,
        subtitle = step.hint,
        leading = {
          Box(
            Modifier.size(28.dp).clip(CircleShape).background(if (step.done) TossBlue else Gray100),
            contentAlignment = Alignment.Center
          ) { if (step.done) Icon(Icons.Filled.Check, contentDescription = "했어요", tint = OnBrand, modifier = Modifier.size(18.dp)) }
        },
        onClick = if (step.done) null else ({ onOpen(step.id) }),
        modifier = Modifier.testTag("first_step_${step.id}")
      )
    }
  }
  MfInfoBox("기록이 쌓이면 남은 예산, 오늘 챙길 것, 살림 점수가 첫 내역부터 하나씩 채워져요")
}

/** 살림 점수 근거 시트. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScoreSheet(
  score: HouseholdScoreResult,
  delta: Int?,
  hidden: Boolean,
  accounts: List<AccountEntity>,
  emergencyIds: Set<Long>,
  onHiddenChange: (Boolean) -> Unit,
  onToggleEmergency: (Long) -> Unit,
  onDismiss: () -> Unit,
  titlesLabel: String? = null,
  onOpenTitles: () -> Unit = {},
  coupleCombined: Boolean = false
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var pickEmergency by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = CardSurface) {
    Column(
      Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().testTag("score_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text("살림 점수 ${score.total}점", fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = Gray900)
          Text(
            buildString {
              append(score.phrase)
              if (score.preview) append(" · 월초 미리보기")
              delta?.let { append(" · 지난달보다 ${if (it >= 0) "+$it" else "$it"}") }
              score.basisLabel?.let { append(" · $it") }
            },
            fontSize = Secondary, lineHeight = 20.sp, color = TossBlueText
          )
        }
        IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "닫기", tint = Gray700) }
      }
      Text("우리 집의 지난달과만 비교해요. 막대 길이는 항목의 만점 크기예요.", fontSize = Secondary, lineHeight = 20.sp, color = Gray700)
      val fullMax = score.parts.maxOf { it.max }.toFloat()
      score.parts.forEach { part ->
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
          Row {
            Text(part.title, fontSize = Body, fontWeight = FontWeight.Bold, color = Gray900, modifier = Modifier.weight(1f))
            Text(if (part.score == null) "빼고 계산" else "${part.score}/${part.max}", fontSize = Body, fontWeight = FontWeight.SemiBold, color = if (part.score == null) Gray500 else Gray900)
          }
          Spacer(Modifier.height(4.dp))
          // Track width ∝ the part's max (35 = full); the fill shows score / max inside it.
          Box(Modifier.fillMaxWidth(part.max / fullMax).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Gray200)) {
            if (part.score != null) Box(Modifier.fillMaxWidth(part.score.toFloat() / part.max).height(8.dp).clip(RoundedCornerShape(4.dp)).background(TossBlue))
          }
          Text(part.detail, fontSize = Secondary, lineHeight = 20.sp, color = Gray700)
        }
        if (part.id == "emergency") {
          MfListRow(
            title = if (emergencyIds.isEmpty()) "비상금 통장 고르기" else "비상금 통장 ${emergencyIds.size}개",
            subtitle = "고르지 않으면 이 항목은 빼고 계산해요",
            onClick = { pickEmergency = !pickEmergency },
            modifier = Modifier.testTag("score_pick_emergency")
          )
          if (pickEmergency) {
            accounts.filter { !it.isDebt }.forEach { acc ->
              Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp)
                  .clickable(role = Role.Checkbox) { onToggleEmergency(acc.id) },
                verticalAlignment = Alignment.CenterVertically
              ) {
                Checkbox(checked = acc.id in emergencyIds, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = TossBlue))
                Spacer(Modifier.width(8.dp))
                Text(acc.name, fontSize = Body, color = Gray900, modifier = Modifier.weight(1f))
                Text(formatManWon(acc.balance), fontSize = Secondary, color = Gray700)
              }
            }
          }
        }
      }
      Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TossBlueContainer).padding(16.dp)) {
        Text("다음 할 일 하나", fontSize = Secondary, fontWeight = FontWeight.SemiBold, color = TossBlueText)
        Text(score.nextStep, fontSize = Body, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = Gray900)
      }
      MfInfoBox(
        "계산 방법\n" +
          "· 월초 1~7일은 미리보기로 흐리게 보여 줘요\n" +
          "· 소득은 최근 3개월 평균이에요\n" +
          "· 기록 습관은 최근 28일 중 기록한 날로 봐요. 연속일 필요 없어요\n" +
          "· 입력하지 않은 항목은 빼고 100점으로 바꿔요\n" +
          "· 앱을 연 횟수는 점수에 넣지 않아요" +
          (if (coupleCombined) "\n· 홈은 부부 합산이지만, 점수는 내 기록으로만 계산해요" else "")
      )
      MfSwitchRow(title = "홈에서 점수 숨기기", checked = hidden, onCheckedChange = onHiddenChange, modifier = Modifier.testTag("score_hide_switch"))
      MfListRow(
        title = "칭호 도감" + (titlesLabel?.let { " $it" } ?: ""),
        subtitle = "꾸미기 보상만 있어요 · 게이지 모양·강조색 바꾸기",
        onClick = onOpenTitles,
        modifier = Modifier.testTag("score_open_titles")
      )
      Spacer(Modifier.height(12.dp))
    }
  }
}

/** A white card holding a single 64dp row (no extra vertical padding). */
@Composable
private fun RowCard(content: @Composable () -> Unit) {
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardSurface).padding(horizontal = 20.dp)) { content() }
}


/** 새 칭호 알림 (한 번만). 놓친 칭호는 알리지 않는다. */
@Composable
internal fun NewTitleCard(names: List<String>, onOpen: () -> Unit, onClose: () -> Unit) {
  MfCard(onClick = onOpen, modifier = Modifier.testTag("home_new_title")) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(
          if (names.size == 1) "새 칭호를 받았어요" else "새 칭호 ${names.size}개를 받았어요",
          fontSize = Body, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = Gray900
        )
        Text(
          names.take(3).joinToString(" · ") + (if (names.size > 3) " 외 ${names.size - 3}개" else "") + " · 칭호 도감에서 꾸미기를 골라 보세요",
          fontSize = Secondary, lineHeight = 20.sp, color = Gray700, maxLines = com.moneyflow.ui.common.mfMaxLines(2)
        )
      }
      IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "새 칭호 알림 닫기", tint = Gray700) }
    }
  }
}
