package com.moneyflow.ui.titles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.moneyflow.data.repository.SettingsRepository
import com.moneyflow.data.repository.TitlesRepository
import com.moneyflow.data.repository.TitlesState
import com.moneyflow.domain.CardFrame
import com.moneyflow.domain.GaugeStyle
import com.moneyflow.domain.ScoreAccent
import com.moneyflow.domain.TitleLevel
import com.moneyflow.domain.TitleReward
import com.moneyflow.domain.TitleStatus
import com.moneyflow.domain.Titles
import com.moneyflow.ui.common.MfCard
import com.moneyflow.ui.common.MfCardTitle
import com.moneyflow.ui.common.MfInfoBox
import com.moneyflow.ui.common.MfSectionLabel
import com.moneyflow.ui.settings.SettingsScaffold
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
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.moneyflow.ui.theme.Gray600

@HiltViewModel
class TitlesViewModel @Inject constructor(
  private val titles: TitlesRepository,
  private val settings: SettingsRepository
) : ViewModel() {
  // Titles are worked out over every record: off the main thread.
  val state: StateFlow<TitlesState?> = titles.state.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  init {
    viewModelScope.launch { titles.state.collect { titles.persistNew(it) } }
  }

  fun setGauge(g: GaugeStyle) = viewModelScope.launch { settings.setScoreGauge(g) }
  fun setAccent(a: ScoreAccent) = viewModelScope.launch { settings.setScoreAccent(a) }
  fun setFrame(f: CardFrame) = viewModelScope.launch { settings.setScoreFrame(f) }
}

private enum class Filter(val label: String, val level: TitleLevel?) { ALL("전체", null), EASY("쉬움", TitleLevel.EASY), NORMAL("보통", TitleLevel.NORMAL), HARD("어려움", TitleLevel.HARD) }

/** 칭호 도감 (3.5). 보상은 꾸미기만, 얻은 칭호는 사라지지 않아요. */
@Composable
fun TitlesScreen(onBack: () -> Unit, viewModel: TitlesViewModel = hiltViewModel()) {
  val state by viewModel.state.collectAsStateWithLifecycle()
  TitlesContent(state, onBack, viewModel::setGauge, viewModel::setAccent, viewModel::setFrame)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TitlesContent(
  state: TitlesState?,
  onBack: () -> Unit,
  onGauge: (GaugeStyle) -> Unit,
  onAccent: (ScoreAccent) -> Unit,
  onFrame: (CardFrame) -> Unit
) {
  var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
  var openId by rememberSaveable { mutableStateOf<Int?>(null) }
  SettingsScaffold(title = "칭호 도감", onBack = onBack) {
    if (state == null) return@SettingsScaffold
    val statuses = state.statuses
    val s = state.settings
    val mode = s.householdModeWith(hasFamilyMembers = false)
    MfCard(Modifier.testTag("titles_summary")) {
      Row(verticalAlignment = Alignment.Bottom) {
        Text("${state.unlockedCount}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Gray900)
        Text(" / ${statuses.size}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Gray700, modifier = Modifier.padding(bottom = 2.dp))
        Spacer(Modifier.width(12.dp))
        // weight: at large font the caption wraps instead of drawing over "4 / 18".
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
          Text("${Titles.collectionPercent(statuses)}%", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TossBlueText)
          Text("수집률 (가족 전용 제외)", fontSize = 14.sp, color = Gray700, textAlign = androidx.compose.ui.text.style.TextAlign.End)
        }
      }
      Spacer(Modifier.height(8.dp))
      Text("보상은 꾸미기만 있어요. 연속 기록이나 돈을 써야 하는 조건은 없고, 받은 칭호는 사라지지 않아요.", fontSize = 14.sp, lineHeight = 20.sp, color = Gray700)
    }
    Titles.nextUp(statuses, mode)?.let { next ->
      Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(TossBlueContainer)
          .clickable(role = Role.Button) { openId = next.def.id }.padding(20.dp).testTag("titles_next")
      ) {
        Text("곧 받을 칭호 · ${next.def.name}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TossBlueText)
        Spacer(Modifier.height(8.dp))
        ProgressBar(next.progress)
        Spacer(Modifier.height(6.dp))
        Text("${next.def.condition} · ${next.progressText}", fontSize = 14.sp, lineHeight = 20.sp, color = Gray900)
      }
    }
    DecorCard(state, onGauge, onAccent, onFrame)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Filter.entries.forEach { f ->
        Chip(f.label, f == filter) { filter = f }
      }
    }
    TitleLevel.entries.filter { filter.level == null || it == filter.level }.forEach { level ->
      MfSectionLabel(level.label)
      MfCard {
        statuses.filter { it.def.level == level }.forEachIndexed { i, st ->
          if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Gray100))
          TitleRow(st) { openId = st.def.id }
        }
      }
    }
    MfInfoBox("놓친 칭호는 알리지 않아요. 앱 아이콘·캐릭터 보상은 준비 중이라 칭호만 먼저 받고, 보상은 나중에 자동으로 생겨요.")
    Spacer(Modifier.height(8.dp))
  }
  val open = openId?.let { id -> state?.statuses?.firstOrNull { it.def.id == id } }
  if (open != null && state != null) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { openId = null }, sheetState = sheet, containerColor = CardSurface) {
      Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding().testTag("title_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text(open.def.name, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = Gray900)
            Text(
              open.def.level.label + (if (open.def.familyOnly) " · 가족 전용" else "") +
                (open.unlockedOn?.let { " · ${it.monthValue}월 ${it.dayOfMonth}일에 받았어요" } ?: if (open.unlocked) " · 받았어요" else ""),
              fontSize = 14.sp, color = TossBlueText
            )
          }
          IconButton(onClick = { openId = null }) { Icon(Icons.Filled.Close, contentDescription = "닫기", tint = Gray700) }
        }
        Text("조건", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gray700)
        Text(open.def.condition, fontSize = 16.sp, lineHeight = 24.sp, color = Gray900)
        if (!open.unlocked) {
          ProgressBar(open.progress)
          Text(open.progressText, fontSize = 14.sp, color = Gray700)
        }
        Text("보상", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gray700)
        open.def.rewards.forEach { r ->
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(r.label, fontSize = 16.sp, color = if (r.later) Gray500 else Gray900, modifier = Modifier.weight(1f))
            if (open.unlocked && !r.later) {
              val applied = when (r) {
                is TitleReward.Gauge -> state.settings.scoreGauge == r.style
                is TitleReward.Accent -> state.settings.scoreAccent == r.accent
                is TitleReward.Frame -> state.settings.scoreFrame == r.frame
                else -> false
              }
              if (applied) Text("쓰는 중", fontSize = 14.sp, color = TossBlueText, fontWeight = FontWeight.SemiBold)
              else Text(
                "적용하기", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = OnBrand,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(TossBlue)
                  .clickable(role = Role.Button) {
                    when (r) {
                      is TitleReward.Gauge -> onGauge(r.style)
                      is TitleReward.Accent -> onAccent(r.accent)
                      is TitleReward.Frame -> onFrame(r.frame)
                      else -> {}
                    }
                  }.padding(horizontal = 16.dp, vertical = 12.dp)
              )
            }
          }
        }
        Spacer(Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun TitleRow(st: TitleStatus, onClick: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp)
      .testTag("title_${st.def.id}"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      Modifier.size(40.dp).clip(CircleShape).background(if (st.unlocked) TossBlueContainer else Gray100),
      contentAlignment = Alignment.Center
    ) {
      if (st.unlocked) Icon(Icons.Filled.Check, contentDescription = null, tint = TossBlueText)
      // Fixed size inside the 40dp circle; the progress is also in the row text ("6/15일").
      else {
        val fixed = with(androidx.compose.ui.platform.LocalDensity.current) { 13.dp.toSp() }
        Text("${(st.progress * 100).toInt()}%", fontSize = fixed, lineHeight = fixed, fontWeight = FontWeight.SemiBold, color = Gray700)
      }
    }
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
      Text(
        st.def.name + if (st.def.familyOnly) " · 가족" else "",
        fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = Gray900
      )
      Text(st.def.condition, fontSize = 14.sp, lineHeight = 20.sp, color = Gray700, maxLines = com.moneyflow.ui.common.mfMaxLines(2))
      Text("보상 · " + st.def.rewards.joinToString(" + ") { it.label }, fontSize = 14.sp, lineHeight = 20.sp, color = if (st.unlocked) TossBlueText else Gray600, maxLines = com.moneyflow.ui.common.mfMaxLines(2))
    }
    Spacer(Modifier.width(8.dp))
    Text(if (st.unlocked) "받음" else st.progressText, fontSize = 14.sp, color = if (st.unlocked) TossBlueText else Gray700, fontWeight = FontWeight.SemiBold)
  }
}

/** 점수 꾸미기: 받은 보상 중에서 고른다. */
@Composable
private fun DecorCard(state: TitlesState, onGauge: (GaugeStyle) -> Unit, onAccent: (ScoreAccent) -> Unit, onFrame: (CardFrame) -> Unit) {
  val s = state.settings
  MfCard(Modifier.testTag("titles_decor")) {
    MfCardTitle("점수 꾸미기")
    Text("홈의 살림 점수 카드에 보여요. 칭호를 받으면 고를 수 있는 모양이 늘어나요.", fontSize = 14.sp, lineHeight = 20.sp, color = Gray700)
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(Modifier.size(width = 120.dp, height = 72.dp).scoreFrame(s.scoreFrame, s.scoreAccent).padding(4.dp)) {
        StyledScoreGauge(89, s.scoreGauge, s.scoreAccent, Modifier.fillMaxWidth().height(64.dp))
      }
      Spacer(Modifier.width(12.dp))
      Text("미리보기", fontSize = 14.sp, color = Gray600)
    }
    Spacer(Modifier.height(12.dp))
    Text("게이지", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gray700)
    ChoiceRow(Titles.availableGauges(state.statuses), s.scoreGauge, { it.label }, onGauge)
    Text("강조색", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gray700)
    ChoiceRow(Titles.availableAccents(state.statuses), s.scoreAccent, { it.label }, onAccent)
    Text("테두리", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gray700)
    ChoiceRow(Titles.availableFrames(state.statuses), s.scoreFrame, { it.label }, onFrame)
  }
}

@Composable
private fun <T> ChoiceRow(options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit) {
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    options.forEach { o -> Chip(label(o), o == selected) { onPick(o) } }
  }
}

@Composable
private fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
  Box(
    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
      .background(if (on) Gray900 else CardSurface)
      .border(1.dp, if (on) Gray900 else Gray500, RoundedCornerShape(24.dp))
      .selectable(selected = on, role = Role.Tab, onClick = onClick)
      .padding(horizontal = 16.dp),
    contentAlignment = Alignment.Center
  ) {
    Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (on) CardSurface else Gray900)
  }
}

@Composable
private fun ProgressBar(ratio: Float) {
  Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Gray200).semantics {}) {
    Box(Modifier.fillMaxWidth(ratio.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(TossBlue))
  }
}
