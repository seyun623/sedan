package com.moneyflow.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyflow.data.repository.HouseholdMode
import com.moneyflow.ui.theme.CardSurface
import com.moneyflow.ui.theme.Gray200
import com.moneyflow.ui.theme.Gray500
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.OnBrand
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.ui.theme.TossBlueContainer
import com.moneyflow.ui.theme.TossBlueText

/** 시작하기에서 고르는 한 달 예산 (원). null = 나중에. */
internal val OnboardingBudgets = listOf(1_000_000L, 1_500_000L, 2_000_000L, 3_000_000L)

/** 다음 단계 번호: 가족·부부만 초대 단계(2)를 거친다. */
internal fun onboardingNextStep(step: Int, mode: HouseholdMode): Int = when (step) {
  0 -> 1
  1 -> if (mode == HouseholdMode.SOLO) 3 else 2
  else -> 3
}

/**
 * 3.4 질문형 시작하기 (시안 Onboarding): 누구와 → 예산 → (가족·부부) 초대 → 끝.
 * 결제 자동 기록은 켜지 않는다 (전부 꺼진 채 시작, 홈의 '처음 할 일'에서 켠다).
 */
@Composable
fun OnboardingFlow(
  onFinish: (HouseholdMode, Long?) -> Unit,
  /** 끝낸 뒤 가족 공유 화면 열기 (초대하기 / 초대받았어요). */
  onOpenFamilyShare: () -> Unit
) {
  var step by rememberSaveable { mutableIntStateOf(0) }
  var mode by rememberSaveable { mutableStateOf<HouseholdMode?>(null) }
  var budget by rememberSaveable { mutableStateOf<Long?>(null) }
  val total = if (mode == null || mode == HouseholdMode.SOLO) 3 else 4

  Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(CardSurface).padding(20.dp).testTag("onboarding_flow"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    val shown = when (step) { 0 -> 1; 1 -> 2; 2 -> 3; else -> total }
    LinearProgressIndicator(
      progress = { shown / total.toFloat() },
      modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
      color = TossBlue,
      trackColor = Gray200
    )
    when (step) {
      0 -> {
        Title("누구와 함께 쓰나요?", "나중에 가족 공유에서 바꿀 수 있어요.")
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(
            HouseholdMode.SOLO to "나 혼자 써요",
            HouseholdMode.FAMILY to "가족과 함께 써요",
            HouseholdMode.COUPLE to "부부가 함께 써요"
          ).forEach { (m, label) -> ChoiceCard(label, selected = mode == m, tag = "onboarding_mode_${m.name.lowercase()}") { mode = m } }
        }
        PrimaryButton("다음", enabled = mode != null, tag = "onboarding_next") { step = onboardingNextStep(0, mode!!) }
        TextButton(
          onClick = { onFinish(HouseholdMode.FAMILY, null); onOpenFamilyShare() },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_invited")
        ) { Text("초대받았어요", color = TossBlueText, fontWeight = FontWeight.SemiBold) }
      }
      1 -> {
        Title("한 달 예산은 얼마로 할까요?", "생활비 기준이에요. 언제든 예산 화면에서 바꿀 수 있어요.")
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OnboardingBudgets.forEach { b ->
            ChoiceCard(com.moneyflow.ui.common.formatManWon(b), selected = budget == b, tag = "onboarding_budget_$b") { budget = b }
          }
        }
        PrimaryButton(if (budget == null) "금액을 골라 주세요" else "다음", enabled = budget != null, tag = "onboarding_next") {
          step = onboardingNextStep(1, mode ?: HouseholdMode.SOLO)
        }
        OutlinedButton(
          onClick = { budget = null; step = onboardingNextStep(1, mode ?: HouseholdMode.SOLO) },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_budget_later"),
          shape = RoundedCornerShape(14.dp)
        ) { Text("나중에 정할게요", color = Gray900, fontWeight = FontWeight.SemiBold) }
      }
      2 -> {
        val who = if (mode == HouseholdMode.COUPLE) "배우자" else "가족"
        Title("${who}을 초대할까요?", "가족 공유 화면에서 초대 방법을 안내해요. 나중에 해도 돼요.")
        PrimaryButton("${who} 초대하러 가기", enabled = true, tag = "onboarding_invite") {
          onFinish(mode ?: HouseholdMode.FAMILY, budget); onOpenFamilyShare()
        }
        OutlinedButton(
          onClick = { step = 3 },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("onboarding_invite_later"),
          shape = RoundedCornerShape(14.dp)
        ) { Text("나중에 할게요", color = Gray900, fontWeight = FontWeight.SemiBold) }
      }
      else -> {
        Title("준비됐어요", null)
        Text(
          buildString {
            append("· 함께 쓰는 사람: ${(mode ?: HouseholdMode.SOLO).label}\n")
            append("· 예산: ${budget?.let { com.moneyflow.ui.common.formatManWon(it) } ?: "나중에 정하기"}\n")
            append("· 결제 자동 기록은 꺼져 있어요. 홈의 '처음 할 일'에서 하나씩 켤 수 있어요.")
          },
          fontSize = 16.sp, lineHeight = 24.sp, color = Gray700
        )
        PrimaryButton("시작하기", enabled = true, tag = "onboarding_finish") { onFinish(mode ?: HouseholdMode.SOLO, budget) }
      }
    }
  }
}

@Composable
private fun Title(title: String, sub: String?) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(title, modifier = Modifier.semantics { heading() }, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = Gray900)
    if (sub != null) Text(sub, fontSize = 14.sp, lineHeight = 20.sp, color = Gray700)
  }
}

/** 고르는 카드: 테두리가 또렷하고, 고르면 파란 테두리 + 체크 (선택 상태를 읽어 준다). */
@Composable
private fun ChoiceCard(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
  val shape = RoundedCornerShape(16.dp)
  Row(
    Modifier
      .fillMaxWidth()
      .heightIn(min = 64.dp)
      .clip(shape)
      .background(if (selected) TossBlueContainer else CardSurface)
      .border(if (selected) 2.dp else 1.dp, if (selected) TossBlue else Gray500, shape)
      .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
      .padding(horizontal = 16.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(label, modifier = Modifier.weight(1f), fontSize = 16.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = Gray900)
    if (selected) Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = TossBlue, modifier = Modifier.size(24.dp))
  }
}

@Composable
private fun PrimaryButton(label: String, enabled: Boolean, tag: String, onClick: () -> Unit) {
  Spacer(Modifier.height(4.dp))
  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag(tag),
    shape = RoundedCornerShape(16.dp),
    colors = ButtonDefaults.buttonColors(containerColor = TossBlue, contentColor = OnBrand)
  ) { Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
}
