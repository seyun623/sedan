package com.moneyflow.ui.analytics

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyflow.ai.PolishedAnswer
import com.moneyflow.domain.AnalysisAction
import com.moneyflow.domain.AnalysisAnswer
import com.moneyflow.domain.AnalysisQuestion
import com.moneyflow.ui.common.Mf
import com.moneyflow.ui.common.MfCard
import com.moneyflow.ui.common.MfChevron
import com.moneyflow.ui.common.MfListRow
import com.moneyflow.ui.theme.Gray100
import com.moneyflow.ui.theme.Gray200
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.TossBlueContainer
import com.moneyflow.ui.theme.TossBlueText
import kotlinx.coroutines.delay

/**
 * 분석 탭 맨 위 "질문 4개" 카드 (3.5 B8).
 *
 * The 1–2 questions that fit right now are answered openly; the rest wait under "다른 질문 보기".
 * The label says "AI 분석 · 제공자" only when an AI wrote the sentences, otherwise "자동 분석".
 */
@Composable
internal fun AnalystCard(
  insights: AnalysisInsights,
  polished: Map<String, PolishedAnswer>,
  onRequestPolish: (AnalysisQuestion) -> Unit,
  onAction: (AnalysisAction) -> Unit
) {
  var showOthers by rememberSaveable(insights.dayKey) { mutableStateOf(false) }
  var opened by rememberSaveable(insights.dayKey) { mutableStateOf<String?>(null) }
  MfCard(modifier = Modifier.testTag("analyst_card")) {
    insights.ranking.highlighted.forEachIndexed { i, q ->
      val answer = insights.answers[q] ?: return@forEachIndexed
      if (i > 0) HorizontalDivider(Modifier.padding(vertical = 16.dp), color = Gray200)
      LaunchedEffect(insights.polishKey(q)) { onRequestPolish(q) }
      AnswerBlock(answer, polished[insights.polishKey(q)], revealKey = insights.polishKey(q), onAction = onAction)
    }
    HorizontalDivider(Modifier.padding(top = 16.dp), color = Gray200)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .clickable(role = Role.Button) { showOthers = !showOthers }
        .semantics { stateDescription = if (showOthers) "펼쳐짐" else "접힘" }
        .testTag("analyst_more"),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text("다른 질문 보기", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Gray900, modifier = Modifier.weight(1f))
      Icon(if (showOthers) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Gray700)
    }
    if (showOthers) {
      insights.ranking.others.forEach { q ->
        val answer = insights.answers[q] ?: return@forEach
        val isOpen = opened == q.id
        MfListRow(
          title = q.title,
          leading = { QuestionMark() },
          onClick = { opened = if (isOpen) null else q.id }
        )
        if (isOpen) {
          LaunchedEffect(insights.polishKey(q)) { onRequestPolish(q) }
          Box(Modifier.padding(start = 4.dp, bottom = 12.dp)) {
            AnswerBlock(answer, polished[insights.polishKey(q)], revealKey = insights.polishKey(q), onAction = onAction, showTitle = false)
          }
        }
      }
    }
  }
}

@Composable
private fun QuestionMark() {
  Box(
    Modifier.size(32.dp).clip(CircleShape).background(TossBlueContainer),
    contentAlignment = Alignment.Center
  ) { Text("?", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TossBlueText) }
}

@Composable
private fun AnswerBlock(
  answer: AnalysisAnswer,
  polished: PolishedAnswer?,
  revealKey: String,
  onAction: (AnalysisAction) -> Unit,
  showTitle: Boolean = true
) {
  val shown = polished ?: PolishedAnswer(answer.lines, byAi = false)
  Column {
    // Sparkle + who wrote it: "AI 분석 · Google Gemini" only when an AI did.
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        Modifier.size(28.dp).clip(CircleShape).background(TossBlueContainer),
        contentAlignment = Alignment.Center
      ) { Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = TossBlueText, modifier = Modifier.size(16.dp)) }
      Spacer(Modifier.width(8.dp))
      Text(shown.label, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = TossBlueText, modifier = Modifier.testTag("analyst_label"))
    }
    if (showTitle) {
      Spacer(Modifier.height(8.dp))
      Text(answer.question.title, fontSize = Mf.TitleSize, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = Gray900, modifier = Modifier.semantics { heading() })
    }
    Spacer(Modifier.height(8.dp))
    RevealLines(shown.lines, key = revealKey + shown.byAi)
    EvidenceToggle(answer)
    answer.action?.let { action ->
      Spacer(Modifier.height(4.dp))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .clip(RoundedCornerShape(12.dp))
          .clickable(role = Role.Button) { onAction(action) }
          .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(action.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TossBlueText, modifier = Modifier.weight(1f))
        MfChevron()
      }
    }
  }
}

/** Sentences appear one by one (like an analyst writing); at once when animations are off. */
@Composable
private fun RevealLines(lines: List<String>, key: String) {
  val context = LocalContext.current
  val animate = remember {
    runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }.getOrDefault(1f) > 0f
  }
  var visible by remember(key) { mutableIntStateOf(if (animate) 0 else lines.size) }
  LaunchedEffect(key) {
    if (!animate) return@LaunchedEffect
    for (i in 1..lines.size) { delay(if (i == 1) 120 else 260); visible = i }
  }
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    lines.forEachIndexed { i, line ->
      AnimatedVisibility(visible = i < visible, enter = fadeIn() + expandVertically()) {
        Text(
          line,
          fontSize = if (i == 0) 17.sp else 16.sp,
          lineHeight = if (i == 0) 26.sp else 24.sp,
          fontWeight = if (i == 0) FontWeight.SemiBold else FontWeight.Normal,
          color = Gray900
        )
      }
    }
  }
}

@Composable
private fun EvidenceToggle(answer: AnalysisAnswer) {
  if (answer.evidence.isEmpty()) return
  var open by rememberSaveable(answer.question.id) { mutableStateOf(false) }
  Spacer(Modifier.height(8.dp))
  Row(
    modifier = Modifier
      .heightIn(min = 48.dp)
      .clickable(role = Role.Button) { open = !open }
      .semantics { stateDescription = if (open) "펼쳐짐" else "접힘" },
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text("근거 보기", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gray700)
    Icon(if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = Gray700, modifier = Modifier.size(20.dp))
  }
  if (open) {
    Column(
      Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Gray100).padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
      answer.evidence.forEach { (label, value) ->
        Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(label, fontSize = 14.sp, color = Gray700, modifier = Modifier.weight(1f))
          Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gray900)
        }
      }
      Text("이 휴대폰에 기록된 내역으로 계산했어요.", fontSize = 14.sp, color = Gray700, modifier = Modifier.padding(top = 4.dp))
    }
  }
}
