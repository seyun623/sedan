package com.moneyflow.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyflow.ui.theme.CardSurface
import com.moneyflow.ui.theme.Gray100
import com.moneyflow.ui.theme.Gray200
import com.moneyflow.ui.theme.Gray500
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.OnBrand
import com.moneyflow.ui.theme.TossBlue

/*
 * 3.4 디자인 부품 (시안 v3 기준).
 * 글자: 보조 14/20 · 본문 16/24 · 제목 18/26, 화면 첫 숫자 28/700 + "원" 20.
 * 목록 줄 64dp, 버튼 48/56dp, 누르는 상자는 테두리 + ›, 안내 상자는 회색 바탕.
 */

object Mf {
  val RowHeight: Dp = 64.dp
  val CardRadius: Dp = 20.dp
  val CardPadding: Dp = 20.dp
  val SecondarySize: TextUnit = 14.sp
  val BodySize: TextUnit = 16.sp
  val TitleSize: TextUnit = 18.sp
}

/**
 * 휴대폰 글자 크기를 130% 근처 이상으로 키운 경우. 이때는 한 줄로 자르던 글자에 줄을 더 주고,
 * 가로로 나란히 놓던 숫자는 세로로 쌓아서 글자가 "…"로 잘리지 않게 한다.
 */
@Composable
@ReadOnlyComposable
fun mfLargeFont(): Boolean = LocalDensity.current.fontScale >= 1.15f

/** 보통은 [normal]줄, 큰 글씨에서는 2줄 더. */
@Composable
@ReadOnlyComposable
fun mfMaxLines(normal: Int = 1): Int = if (mfLargeFont()) normal + 2 else normal

/** 흰 카드 (모서리 20, 안쪽 여백 20). */
@Composable
fun MfCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(Mf.CardRadius))
      .background(CardSurface)
      .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
      .padding(Mf.CardPadding),
    content = content
  )
}

/** 카드 제목 18/700. 화면 낭독기에서 제목으로 읽힌다. */
@Composable
fun MfCardTitle(text: String, modifier: Modifier = Modifier) {
  Text(text, modifier = modifier.semantics { heading() }, fontSize = Mf.TitleSize, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = Gray900)
}

/** 섹션 이름 14/600 (카드 밖 묶음 제목). */
@Composable
fun MfSectionLabel(text: String, modifier: Modifier = Modifier) {
  Text(
    text,
    modifier = modifier.padding(horizontal = 4.dp).semantics { heading() },
    fontSize = Mf.SecondarySize,
    lineHeight = 20.sp,
    fontWeight = FontWeight.SemiBold,
    color = Gray700
  )
}

/** 안내 상자: 회색 바탕, 누를 수 없음. */
@Composable
fun MfInfoBox(text: String, modifier: Modifier = Modifier) {
  Text(
    text,
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(Gray100)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    fontSize = Mf.SecondarySize,
    lineHeight = 20.sp,
    color = Gray700
  )
}

/** 누를 수 있는 상자: 테두리 + ›. */
@Composable
fun MfLinkBox(title: String, modifier: Modifier = Modifier, subtitle: String? = null, onClick: () -> Unit) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = Mf.RowHeight)
      .clip(RoundedCornerShape(16.dp))
      .border(1.dp, Gray200, RoundedCornerShape(16.dp))
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(Modifier.weight(1f)) {
      Text(title, fontSize = Mf.BodySize, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, color = Gray900)
      if (subtitle != null) Text(subtitle, fontSize = Mf.SecondarySize, lineHeight = 20.sp, color = Gray700)
    }
    MfChevron()
  }
}

@Composable
fun MfChevron() {
  Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Gray500, modifier = Modifier.size(20.dp))
}

/** 목록 한 줄 (최소 64dp). [onClick]이 있으면 줄 끝에 › 를 단다. */
@Composable
fun MfListRow(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  leading: (@Composable () -> Unit)? = null,
  trailing: (@Composable RowScope.() -> Unit)? = null,
  onClick: (() -> Unit)? = null
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = Mf.RowHeight)
      // Not clickable: still read as one item ("제목, 부제, 금액") instead of three stops.
      .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier.semantics(mergeDescendants = true) {})
      .padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    if (leading != null) leading()
    Column(Modifier.weight(1f)) {
      Text(title, fontSize = Mf.BodySize, lineHeight = 24.sp, fontWeight = FontWeight.Medium, color = Gray900, maxLines = mfMaxLines(), overflow = TextOverflow.Ellipsis)
      if (subtitle != null) Text(subtitle, fontSize = Mf.SecondarySize, lineHeight = 20.sp, color = Gray700, maxLines = mfMaxLines(), overflow = TextOverflow.Ellipsis)
    }
    if (trailing != null) trailing()
    if (onClick != null) MfChevron()
  }
}

/** 줄 전체가 스위치. 화면 낭독기는 이름 + 켬/끔으로 한 번에 읽는다. */
@Composable
fun MfSwitchRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  enabled: Boolean = true
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = Mf.RowHeight)
      .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
      .padding(vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Column(Modifier.weight(1f)) {
      Text(title, fontSize = Mf.BodySize, lineHeight = 24.sp, fontWeight = FontWeight.Medium, color = Gray900)
      if (subtitle != null) Text(subtitle, fontSize = Mf.SecondarySize, lineHeight = 20.sp, color = Gray700)
    }
    // onCheckedChange = null: the row handles the toggle, so the switch is not a second target.
    Switch(
      checked = checked,
      onCheckedChange = null,
      enabled = enabled,
      colors = SwitchDefaults.colors(checkedTrackColor = TossBlue, checkedThumbColor = OnBrand)
    )
  }
}

/** 2~3개 중 하나 고르기. 4개 이상이면 칩을 쓴다. */
@Composable
fun <T> MfSegmented(
  options: List<Pair<T, String>>,
  selected: T,
  onSelect: (T) -> Unit,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(Gray200)
      .padding(4.dp)
      .selectableGroup()
  ) {
    options.forEach { (value, label) ->
      val on = value == selected
      Box(
        modifier = Modifier
          .weight(1f)
          .heightIn(min = 48.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(if (on) CardSurface else Color.Transparent)
          .then(if (on) Modifier.border(1.5.dp, Gray500, RoundedCornerShape(10.dp)) else Modifier)
          .selectable(selected = on, role = Role.Tab, onClick = { onSelect(value) })
          .padding(horizontal = 4.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
      ) {
        Text(
          label,
          fontSize = Mf.BodySize,
          fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
          color = if (on) Gray900 else Gray700,
          maxLines = mfMaxLines(),
          textAlign = TextAlign.Center
        )
      }
    }
  }
}

/**
 * 금액: 숫자는 크게, "원"은 작게. 예) 1,284,300원 → 숫자 28/700 + 원 20.
 * 화면 낭독기에는 "1,284,300원" 한 덩어리로 읽힌다.
 */
@Composable
fun MfAmount(
  amount: Long,
  modifier: Modifier = Modifier,
  numberSize: TextUnit = 28.sp,
  unitSize: TextUnit = 20.sp,
  color: Color = Gray900,
  signed: Boolean = false
) {
  val number = formatAmountNumber(amount, signed)
  val spoken = spokenAmount(amount, signed)
  Text(
    buildAnnotatedString {
      withStyle(SpanStyle(fontSize = numberSize, fontWeight = FontWeight.Bold)) { append(number) }
      withStyle(SpanStyle(fontSize = unitSize, fontWeight = FontWeight.SemiBold)) { append("원") }
    },
    modifier = modifier.semantics { contentDescription = spoken },
    color = color,
    maxLines = 1
  )
}

/**
 * 화면 낭독기용 금액. 화면에 쓰는 빼기 기호(−, U+2212)는 읽지 않고 건너뛰는 TTS 가 많아서
 * "마이너스 9,460원" / "플러스 3,450,000원"처럼 말로 풀어 준다.
 */
fun spokenAmount(amount: Long, signed: Boolean = false): String {
  val abs = "%,d".format(kotlin.math.abs(amount)) + "원"
  return when {
    amount < 0 -> "마이너스 $abs"
    signed && amount > 0 -> "플러스 $abs"
    else -> abs
  }
}

/**
 * 화면 글자를 낭독기가 읽기 좋게 바꾼다.
 * "−"(U+2212) → "마이너스 ", 앞에 붙은 "+" → "플러스 ",
 * "▲ 10만원" → "10만원 늘었어요", "▼ 3만원" → "3만원 줄었어요" (삼각형 기호는 낭독기가 도형 이름으로 읽는다).
 */
fun spokenText(text: String): String = text
  .replace(Regex("▲\\s*(\\S+)"), "$1 늘었어요")
  .replace(Regex("▼\\s*(\\S+)"), "$1 줄었어요")
  .replace("−", "마이너스 ")
  .replace(Regex("(^|\\s)\\+(?=\\d)"), "$1플러스 ")

/** "1,284,300" / signed: "+3,450,000" "−9,460". */
fun formatAmountNumber(amount: Long, signed: Boolean = false): String {
  val abs = "%,d".format(kotlin.math.abs(amount))
  return when {
    !signed -> if (amount < 0) "−$abs" else abs
    amount > 0 -> "+$abs"
    amount < 0 -> "−$abs"
    else -> abs
  }
}

/** 큰 금액 줄임: 1,284,300 → "128.4만원", 19,860,000 → "1,986만원", 9,800 → "9,800원". */
fun formatManWon(amount: Long): String {
  val a = kotlin.math.abs(amount)
  val sign = if (amount < 0) "−" else ""
  if (a < 10_000) return sign + "%,d".format(a) + "원"
  val man = a / 10_000.0
  return sign + when {
    a >= 10_000_000 -> "%,d".format(Math.round(man)) + "만원"
    else -> {
      val oneDecimal = Math.floor(man * 10) / 10
      if (oneDecimal == Math.floor(oneDecimal)) "%,d".format(oneDecimal.toLong()) + "만원" else "%.1f".format(oneDecimal) + "만원"
    }
  }
}

/**
 * 한국어 어절이 줄 끝에서 쪼개지지 않게(예: "늘 / 려도") 글자 사이에 단어 이음 문자(U+2060)를 넣는다.
 * 띄어쓰기에서만 줄이 바뀐다. 안드로이드 13 미만에서도 동작한다.
 */
fun keepWords(text: String): String = buildString(text.length * 2) {
  text.forEachIndexed { i, c ->
    if (i > 0 && !c.isWhitespace() && !text[i - 1].isWhitespace()) append('⁠')
    append(c)
  }
}
