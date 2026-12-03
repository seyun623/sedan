package com.moneyflow.ui.transaction

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyflow.data.model.DealKind
import com.moneyflow.data.model.MoneyOwner
import com.moneyflow.data.repository.HouseholdMode
import com.moneyflow.ui.common.MfSegmented
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.TossBlueText

/** 더치페이 사람 목록 <-> 저장용 문자열 ("지수, 민준"). */
internal fun peopleOf(text: String): List<String> = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
internal fun joinPeople(names: List<String>): String = names.joinToString(", ")

/** 무슨 거래 고르기: 지출은 넷 다, 수입은 일반/경조사(받은 경조사비)만, 이체는 없음. */
internal fun dealKindsFor(type: com.moneyflow.data.model.TransactionType): List<DealKind> = when (type) {
  com.moneyflow.data.model.TransactionType.EXPENSE -> DealKind.entries
  com.moneyflow.data.model.TransactionType.INCOME -> listOf(DealKind.NORMAL, DealKind.EVENT)
  else -> emptyList()
}

/** 저장할 무슨 거래: 그 종류에서 고를 수 없는 값이면 일반. */
internal fun allowedDeal(type: com.moneyflow.data.model.TransactionType, kind: DealKind): DealKind =
  if (kind in dealKindsFor(type)) kind else DealKind.NORMAL

/** Message when a 더치페이 is not ready to save, else null. */
internal fun dutchError(kind: DealKind, headCount: Int, people: List<String>): String? =
  if (kind == DealKind.DUTCH && people.size != headCount) "더치페이 받을 사람을 ${headCount}명 골라 주세요. (지금 ${people.size}명)" else null

/**
 * 누구 돈 (가족·부부 모드에서만) + 무슨 거래 (지출만) + 더치페이 사람.
 * 누구 돈은 가족 공유 범위의 예외를 정하는 칸이라, 범위 자체는 가족 공유 화면에서 정한다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoneyKindCard(
  mode: HouseholdMode,
  showDeal: Boolean,
  kinds: List<DealKind> = DealKind.entries,
  owner: MoneyOwner,
  onOwner: (MoneyOwner) -> Unit,
  dealKind: DealKind,
  onDealKind: (DealKind) -> Unit,
  headCount: Int,
  onHeadCount: (Int) -> Unit,
  people: List<String>,
  onPeople: (List<String>) -> Unit,
  recentNames: List<String>,
  onOpenScope: () -> Unit
) {
  val showOwner = mode != HouseholdMode.SOLO
  if (!showOwner && !showDeal) return
  FormCard {
    if (showOwner) {
      Label("누구 돈")
      Spacer(Modifier.height(8.dp))
      MfSegmented(
        options = MoneyOwner.entries.map { it to if (mode == HouseholdMode.COUPLE) it.coupleLabel() else it.label },
        selected = owner,
        onSelect = onOwner,
        modifier = Modifier.testTag("form_owner")
      )
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          if (owner == MoneyOwner.SHARED) "가족과 함께 봐요" else "나만 봐요. 가족 합산에는 빠져요",
          fontSize = 14.sp, color = Gray700, modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onOpenScope, modifier = Modifier.heightIn(min = 48.dp)) {
          Text("범위 정하기 ›", fontSize = 14.sp, color = TossBlueText, fontWeight = FontWeight.SemiBold)
        }
      }
    }
    if (showDeal) {
      if (showOwner) Spacer(Modifier.height(8.dp))
      Label("무슨 거래")
      Spacer(Modifier.height(8.dp))
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        kinds.forEach { k ->
          FilterChip(
            selected = dealKind == k,
            onClick = { onDealKind(k) },
            label = { Text(k.label, fontSize = 16.sp) },
            modifier = Modifier.heightIn(min = 48.dp).testTag("form_deal_${k.name.lowercase()}"),
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = Gray900, selectedLabelColor = androidx.compose.ui.graphics.Color.White
            )
          )
        }
      }
      when (dealKind) {
        DealKind.EVENT -> Hint("결혼식·장례식처럼 주고받는 돈이에요. 경조사 장부에 모여요. 누구 일인지 메모에 적어 두세요.")
        DealKind.RECEIVABLE -> {
          Hint("돌려받을 돈이에요. 받을 돈 장부에 모이고, 받으면 '받았어요'를 눌러요.")
          DutchPeople(1, {}, people.take(1), { onPeople(it.take(1)) }, recentNames, single = true)
        }
        DealKind.DUTCH -> DutchPeople(headCount, onHeadCount, people, onPeople, recentNames)
        DealKind.NORMAL -> {}
      }
    }
  }
}

@Composable
private fun Label(text: String) {
  Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Gray700, modifier = Modifier.semantics { heading() })
}

@Composable
private fun Hint(text: String) {
  Text(text, fontSize = 14.sp, color = Gray700, modifier = Modifier.padding(top = 8.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DutchPeople(
  headCount: Int,
  onHeadCount: (Int) -> Unit,
  people: List<String>,
  onPeople: (List<String>) -> Unit,
  recentNames: List<String>,
  single: Boolean = false
) {
  Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
    if (!single) Row(verticalAlignment = Alignment.CenterVertically) {
      Text("나 말고 몇 명?", fontSize = 16.sp, color = Gray900, modifier = Modifier.weight(1f))
      IconButton(onClick = { onHeadCount((headCount - 1).coerceAtLeast(1)) }, modifier = Modifier.testTag("dutch_minus")) {
        Icon(Icons.Filled.Remove, contentDescription = "한 명 빼기")
      }
      Text("${headCount}명", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Gray900)
      IconButton(onClick = { onHeadCount((headCount + 1).coerceAtMost(20)) }, modifier = Modifier.testTag("dutch_plus")) {
        Icon(Icons.Filled.Add, contentDescription = "한 명 더하기")
      }
    }
    Text(if (single) "누구에게 받을 돈인가요? (선택)" else "받을 사람 ${people.size}/${headCount}명 골랐어요", fontSize = 14.sp, color = Gray700)
    Spacer(Modifier.height(8.dp))
    val names = (people + recentNames).distinct()
    if (names.isNotEmpty()) {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEach { n ->
          val on = n in people
          FilterChip(
            selected = on,
            onClick = { onPeople(if (on) people - n else if (single) listOf(n) else if (people.size < headCount) people + n else people) },
            label = { Text(n, fontSize = 16.sp) },
            modifier = Modifier.heightIn(min = 48.dp),
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = Gray900, selectedLabelColor = androidx.compose.ui.graphics.Color.White
            )
          )
        }
      }
    }
    var typed by rememberSaveable { mutableStateOf("") }
    fun addTyped() {
      val n = typed.trim().replace(",", " ")
      if (n.isNotEmpty() && single) onPeople(listOf(n))
      else if (n.isNotEmpty() && n !in people && people.size < headCount) onPeople(people + n)
      typed = ""
    }
    OutlinedTextField(
      value = typed,
      onValueChange = { typed = it.take(20) },
      label = { Text("이름 적어 넣기") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
      keyboardActions = KeyboardActions(onDone = { addTyped() }),
      trailingIcon = {
        IconButton(onClick = { addTyped() }) { Icon(Icons.Filled.Add, contentDescription = "이름 넣기", modifier = Modifier.size(24.dp)) }
      },
      modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("dutch_name_input")
    )
  }
}
