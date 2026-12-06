package com.moneyflow.ui.transaction

import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import com.moneyflow.ui.theme.Gray400
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.ui.common.CategoryIconHelper
import com.moneyflow.ui.theme.AccentGreen
import com.moneyflow.ui.theme.AccentRed
import com.moneyflow.ui.theme.CardSurface
import com.moneyflow.ui.theme.Gray100
import com.moneyflow.ui.theme.Gray200
import com.moneyflow.ui.theme.Gray500
import com.moneyflow.ui.theme.Gray600
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray800
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.OnBrand
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.util.Formatters

internal val PAYMENT_METHODS = listOf("체크카드", "신용카드", "계좌이체", "현금", "간편결제", "지역화폐", "온누리상품권")

internal fun TransactionType.accentColor(): Color = when (this) {
  TransactionType.EXPENSE -> AccentRed
  TransactionType.INCOME, TransactionType.REFUND -> AccentGreen
  TransactionType.TRANSFER -> TossBlue
}

/** White rounded card used for each form section. */
@Composable
internal fun FormCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Surface(color = CardSurface, shape = RoundedCornerShape(20.dp), modifier = modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), content = content)
  }
}

@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier) {
  Text(
    text,
    style = MaterialTheme.typography.labelLarge,
    color = Gray600,
    fontWeight = FontWeight.SemiBold,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier
  )
}

/** 지출 / 수입 / 이체 / 환불 — one "pick one" style (white + border when selected). */
@Composable
internal fun TypeSegmentedControl(selected: TransactionType, onSelect: (TransactionType) -> Unit) {
  Row(
    Modifier
      .fillMaxWidth()
      .height(56.dp)
      .background(Gray200, RoundedCornerShape(14.dp))
      .padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    TransactionType.entries.forEach { type ->
      val isSelected = type == selected
      Surface(
        onClick = { onSelect(type) },
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) CardSurface else Color.Transparent,
        border = if (isSelected) BorderStroke(1.5.dp, Gray500) else null,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .semantics { this.selected = isSelected; role = Role.Tab }
          .testTag("form_type_tab_${type.name.lowercase()}")
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            type.title,
            fontSize = 16.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (isSelected) Gray900 else Gray700,
            maxLines = 1
          )
        }
      }
    }
  }
}

/** Big amount: number 32sp + "원" 20sp (grey while empty). */
@Composable
internal fun AmountInput(
  value: String,
  onValueChange: (String) -> Unit,
  isError: Boolean,
  autofilled: Boolean,
  modifier: Modifier = Modifier,
  focusRequester: androidx.compose.ui.focus.FocusRequester? = null,
  onDone: () -> Unit = {}
) {
  Column(modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
      androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = { onValueChange(com.moneyflow.ui.common.sanitizeAmountInput(it)) },
        singleLine = true,
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, color = Gray900),
        visualTransformation = com.moneyflow.ui.common.ThousandsSeparatorTransformation,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
          keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
          imeAction = androidx.compose.ui.text.input.ImeAction.Done
        ),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone() }),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(TossBlue),
        decorationBox = { inner ->
          Box {
            if (value.isEmpty()) Text("0", fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, color = Gray600)
            inner()
          }
        },
        modifier = Modifier
          .width(androidx.compose.foundation.layout.IntrinsicSize.Min)
          .widthIn(min = 24.dp, max = 260.dp)
          .let { m -> if (focusRequester != null) m.focusRequester(focusRequester) else m }
          .semantics { contentDescription = "금액" }
          .testTag("form_amount_input")
      )
      Spacer(Modifier.width(4.dp))
      Text(
        "원",
        fontSize = 20.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (value.isEmpty()) Gray400 else Gray700
      )
    }
    androidx.compose.foundation.layout.Box(
      Modifier.fillMaxWidth().padding(top = 4.dp).height(2.dp).background(if (isError) AccentRed else TossBlue)
    )
    if (isError) Text("금액을 입력해 주세요", fontSize = 14.sp, lineHeight = 20.sp, color = com.moneyflow.ui.theme.AccentRedText, modifier = Modifier.padding(top = 4.dp))
    if (autofilled) AutofillLabel(Modifier.padding(top = 6.dp))
  }
}

/** Small "영수증에서 채움" mark next to fields filled from a receipt photo. */
@Composable
internal fun AutofillLabel(modifier: Modifier = Modifier) {
  Text(
    "영수증에서 채움",
    fontSize = 14.sp,
    lineHeight = 20.sp,
    fontWeight = FontWeight.SemiBold,
    color = com.moneyflow.ui.theme.TossBlueText,
    modifier = modifier
      .background(com.moneyflow.ui.theme.TossBlueContainer, RoundedCornerShape(6.dp))
      .padding(horizontal = 8.dp, vertical = 2.dp)
      .testTag("receipt_autofill_label")
  )
}

/** A 56dp row that opens a picker: "결제 수단   신한카드 · 신용카드 ›". */
@Composable
internal fun PickerRow(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Row(
    modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .clip(RoundedCornerShape(14.dp))
      .border(1.dp, Gray200, RoundedCornerShape(14.dp))
      .clickable(role = Role.Button, onClickLabel = "$label 바꾸기", onClick = onClick)
      .padding(horizontal = 16.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(label, fontSize = 16.sp, color = Gray700, modifier = Modifier.padding(end = 12.dp))
    Text(
      value,
      fontSize = 16.sp,
      fontWeight = FontWeight.SemiBold,
      color = Gray900,
      // Large text: wrap instead of cutting the card name (1 line at normal size).
      maxLines = com.moneyflow.ui.common.mfMaxLines(),
      overflow = TextOverflow.Ellipsis,
      textAlign = androidx.compose.ui.text.style.TextAlign.End,
      modifier = Modifier.weight(1f).padding(vertical = 8.dp)
    )
    com.moneyflow.ui.common.MfChevron()
  }
}

/** Bottom sheet: pick the card/account and how it was paid (현금 included). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PaymentSheet(
  accounts: List<AccountEntity>,
  selectedId: Long,
  method: String,
  onPickAccount: (Long) -> Unit,
  onPickMethod: (String) -> Unit,
  onDismiss: () -> Unit
) {
  androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = CardSurface) {
    Column(
      Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp)
        .semantics { paneTitle = "결제 수단 고르기" }
        .testTag("payment_sheet")
    ) {
      SheetHeader("결제 수단", onDismiss)
      SectionLabel("카드·계좌")
      accounts.forEach { acc ->
        val on = acc.id == selectedId
        Row(
          Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = on, role = Role.RadioButton) { onPickAccount(acc.id) }
            .testTag("payment_account_${acc.id}"),
          verticalAlignment = Alignment.CenterVertically
        ) {
          androidx.compose.material3.RadioButton(selected = on, onClick = null)
          Spacer(Modifier.width(12.dp))
          Column(Modifier.weight(1f)) {
            Text(acc.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Gray900, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(acc.bankName, fontSize = 14.sp, color = Gray700, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
      Spacer(Modifier.height(12.dp))
      SectionLabel("결제 방식")
      Spacer(Modifier.height(6.dp))
      PaymentMethodChips(selected = method, onSelect = onPickMethod)
      Spacer(Modifier.height(16.dp))
      androidx.compose.material3.Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = TossBlue, contentColor = OnBrand),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
      ) { Text("확인", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
  }
}

/** Edit mode: one row "카테고리 카페/간식 ›" that opens a picker for this transaction only. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CategoryPickerSheet(categories: List<String>, selected: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
  androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = CardSurface) {
    Column(
      Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp)
        .semantics { paneTitle = "카테고리 고르기" }
        .testTag("category_sheet")
    ) {
      SheetHeader("이 내역의 카테고리", onDismiss)
      Column(Modifier.verticalScroll(rememberScrollState())) {
        CategoryChips(categories = categories, selected = selected, onSelect = { onSelect(it); onDismiss() })
      }
    }
  }
}

@Composable
private fun SheetHeader(title: String, onClose: () -> Unit) {
  Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(title, fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, color = Gray900, modifier = Modifier.weight(1f).semantics { heading() })
    androidx.compose.material3.IconButton(onClick = onClose) {
      Icon(Icons.Default.Close, contentDescription = "닫기", tint = Gray900)
    }
  }
}

private data class QuickTemplate(val label: String, val amount: Long, val category: String, val memo: String, val paymentMethod: String)

private fun templatesFor(type: TransactionType): List<QuickTemplate> = when (type) {
  TransactionType.REFUND -> listOf(
    QuickTemplate("🛍 쇼핑 반품", 30000L, "쇼핑", "반품 환불", "신용카드"),
    QuickTemplate("📦 주문 취소", 20000L, "쇼핑", "주문 취소 환불", "간편결제")
  )
  TransactionType.EXPENSE -> listOf(
    QuickTemplate("☕ 커피", 4500L, "카페/간식", "커피", "체크카드"),
    QuickTemplate("🍱 점심 식사", 10000L, "식비", "점심 식사", "체크카드"),
    QuickTemplate("🚇 대중교통", 1500L, "교통", "지하철/버스", "체크카드"),
    QuickTemplate("🛒 편의점/마트", 8500L, "생활/마트", "편의점", "체크카드"),
    QuickTemplate("💵 현금 결제", 10000L, "식비", "현금 결제", "현금"),
    QuickTemplate("👥 더치페이", 15000L, "식비", "모임 정산", "계좌이체")
  )
  TransactionType.INCOME -> listOf(
    QuickTemplate("💼 월급", 3_000_000L, "급여", "월급", "계좌이체"),
    QuickTemplate("👥 더치페이 받음", 15000L, "용돈", "모임 정산 받음", "계좌이체"),
    QuickTemplate("🥕 중고거래", 30000L, "부수입/중고거래", "중고거래", "계좌이체"),
    QuickTemplate("📈 이자", 10000L, "금융소득/배당", "예금 이자", "계좌이체")
  )
  TransactionType.TRANSFER -> listOf(
    QuickTemplate("🏦 저축", 300000L, "저축/투자이체", "저축 이체", "계좌이체"),
    QuickTemplate("💳 카드대금", 200000L, "카드대금납부", "카드대금 납부", "계좌이체")
  )
}

/** One-tap presets that fill amount, category, memo and payment method. */
@Composable
internal fun QuickTemplatesCard(
  type: TransactionType,
  onApply: (amount: Long, category: String, memo: String, paymentMethod: String) -> Unit
) {
  FormCard {
    SectionLabel("자주 쓰는 내역")
    Spacer(Modifier.height(4.dp))
    Row(
      Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      templatesFor(type).forEachIndexed { idx, tpl ->
        Surface(
          onClick = { onApply(tpl.amount, tpl.category, tpl.memo, tpl.paymentMethod) },
          shape = RoundedCornerShape(12.dp),
          color = Gray100,
          modifier = Modifier.testTag("preset_chip_$idx")
        ) {
          Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(tpl.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Gray900, maxLines = 1)
            Text(Formatters.formatCurrency(tpl.amount), style = MaterialTheme.typography.labelSmall, color = com.moneyflow.ui.theme.TossBlueText, maxLines = 1)
          }
        }
      }
    }
  }
}

/** "+1천 / +5천 / +1만 / +5만 / +10만" quick increments. */
@Composable
internal fun AmountIncrementRow(onAdd: (Long) -> Unit) {
  val all = listOf(1_000L to "+1천", 5_000L to "+5천", 10_000L to "+1만", 50_000L to "+5만", 100_000L to "+10만")
  // Large font: five buttons in one row cut their labels, so use rows of three.
  val rows = if (com.moneyflow.ui.common.mfLargeFont()) all.chunked(3) else listOf(all)
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    rows.forEach { row ->
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        row.forEach { (inc, label) ->
          Surface(
            onClick = { onAdd(inc) },
            shape = RoundedCornerShape(10.dp),
            color = Gray100,
            modifier = Modifier.weight(1f).testTag("amount_add_$inc")
              .semantics { contentDescription = "${Formatters.formatCurrency(inc)} 더하기" }
          ) {
            Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
              Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Gray900, maxLines = 1)
            }
          }
        }
        // Keep the last short row's buttons the same width as the others.
        repeat(rows.first().size - row.size) { Spacer(Modifier.weight(1f)) }
      }
    }
  }
}

/** "오늘 11:20 | 어제 | 날짜 고르기" — the time sits inside the selected date chip; a row below changes it. */
@Composable
internal fun DateTimeCard(
  timestamp: Long,
  dayOffsetSelected: (Int) -> Boolean,
  onPickDate: () -> Unit,
  onPickTime: () -> Unit,
  onQuickDay: (Int) -> Unit
) {
  FormCard {
    SectionLabel("언제")
    Spacer(Modifier.height(8.dp))
    val time = Formatters.formatTime(timestamp)
    val today = dayOffsetSelected(0)
    val yesterday = dayOffsetSelected(1)
    val other = !today && !yesterday
    val dateLabel = if (other) Formatters.formatDayHeader(timestamp) else "날짜 고르기"
    if (com.moneyflow.ui.common.mfLargeFont()) {
      // Large font: three chips side by side cut "날짜 고르기", so stack them.
      Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DateChip(if (today) "오늘 $time" else "오늘", today, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("date_chip_0")) { onQuickDay(0) }
        DateChip(if (yesterday) "어제 $time" else "어제", yesterday, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("date_chip_1")) { onQuickDay(1) }
        DateChip(dateLabel, other, Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_date_picker_button"), onPickDate)
      }
    } else {
      Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DateChip(if (today) "오늘 $time" else "오늘", today, Modifier.weight(1.2f).testTag("date_chip_0").fillMaxHeight()) { onQuickDay(0) }
        DateChip(if (yesterday) "어제 $time" else "어제", yesterday, Modifier.weight(1f).testTag("date_chip_1").fillMaxHeight()) { onQuickDay(1) }
        DateChip(dateLabel, other, Modifier.weight(1.3f).testTag("open_date_picker_button").fillMaxHeight(), onPickDate)
      }
    }
    androidx.compose.material3.TextButton(
      onClick = onPickTime,
      modifier = Modifier.heightIn(min = 48.dp).testTag("open_time_picker_button")
    ) {
      Icon(Icons.Default.AccessTime, contentDescription = null, tint = com.moneyflow.ui.theme.TossBlueText, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text("시각 $time 바꾸기", fontSize = 16.sp, color = com.moneyflow.ui.theme.TossBlueText, fontWeight = FontWeight.SemiBold)
    }
  }
}

@Composable
private fun DateChip(label: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = if (on) CardSurface else Gray100,
    border = if (on) BorderStroke(1.5.dp, Gray500) else null,
    modifier = modifier.semantics { selected = on }
  ) {
    Box(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
      Text(
        label,
        fontSize = 16.sp,
        color = Gray900,
        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
        maxLines = com.moneyflow.ui.common.mfMaxLines(),
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun PickerButton(
  icon: @Composable () -> Unit,
  text: String,
  onClickLabel: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = TossBlue.copy(alpha = 0.08f),
    border = BorderStroke(1.dp, TossBlue.copy(alpha = 0.3f)),
    modifier = modifier.semantics { role = Role.Button }
  ) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
      icon()
      Spacer(Modifier.width(6.dp))
      Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = Gray900,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

/** Category chips for the current type. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryCard(categories: List<String>, selected: String, onSelect: (String) -> Unit, title: String = "카테고리") {
  FormCard {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = Gray900,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.weight(1f)
      )
      Text(
        selected,
        style = MaterialTheme.typography.labelLarge,
        color = Color(CategoryIconHelper.getColorForCategory(selected)),
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
    Spacer(Modifier.height(8.dp))
    CategoryChips(categories, selected, onSelect)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryChips(categories: List<String>, selected: String, onSelect: (String) -> Unit) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      categories.forEach { cat ->
        val isSelected = cat == selected
        val catColor = Color(CategoryIconHelper.getColorForCategory(cat))
        Surface(
          onClick = { onSelect(cat) },
          shape = RoundedCornerShape(14.dp),
          color = if (isSelected) catColor.copy(alpha = 0.15f) else Gray100,
          border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) catColor else Color.Transparent),
          modifier = Modifier.semantics { this.selected = isSelected }.testTag("form_category_$cat")
        ) {
          Row(Modifier.heightIn(min = 44.dp).padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
              Modifier.size(24.dp).background(if (isSelected) catColor else Gray200, CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                CategoryIconHelper.getIconForCategory(cat),
                contentDescription = null,
                tint = if (isSelected) OnBrand else Gray700,
                modifier = Modifier.size(14.dp)
              )
            }
            Spacer(Modifier.width(6.dp))
            Text(
              cat,
              style = MaterialTheme.typography.bodyMedium,
              color = if (isSelected) catColor else Gray800,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              maxLines = 1
            )
          }
        }
      }
    }
}

/** Account dropdown. [accounts] are the selectable options. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccountDropdown(
  label: String,
  accounts: List<AccountEntity>,
  selectedId: Long,
  onSelect: (Long) -> Unit,
  modifier: Modifier = Modifier,
  testTag: String = "form_account_dropdown"
) {
  var expanded by rememberSaveable { mutableStateOf(false) }
  val selected = accounts.firstOrNull { it.id == selectedId }
  ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = modifier.fillMaxWidth()) {
    OutlinedTextField(
      value = selected?.name ?: "",
      onValueChange = {},
      readOnly = true,
      singleLine = true,
      label = { Text(label) },
      placeholder = { Text("계좌를 선택해 주세요") },
      supportingText = selected?.let { { Text("${it.bankName} · 잔액 ${Formatters.formatCurrency(it.balance)}", maxLines = 1, overflow = TextOverflow.Ellipsis) } },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      shape = RoundedCornerShape(12.dp),
      modifier = Modifier
        .fillMaxWidth()
        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
        .testTag(testTag)
    )
    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = CardSurface) {
      accounts.forEach { acc ->
        DropdownMenuItem(
          text = {
            Column {
              Text(acc.name, color = Gray900, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text(
                "${acc.bankName} · ${Formatters.formatCurrency(acc.balance)}",
                style = MaterialTheme.typography.labelSmall,
                color = Gray600,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          },
          leadingIcon = { Box(Modifier.size(10.dp).background(Color(acc.colorHex), CircleShape)) },
          onClick = {
            onSelect(acc.id)
            expanded = false
          },
          contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaymentMethodChips(selected: String, onSelect: (String) -> Unit) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
    PAYMENT_METHODS.forEach { method ->
      val isSelected = method == selected
      Surface(
        onClick = { onSelect(method) },
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) TossBlue else Gray100,
        modifier = Modifier.semantics { this.selected = isSelected }.testTag("payment_method_$method")
      ) {
        Text(
          method,
          style = MaterialTheme.typography.labelLarge,
          color = if (isSelected) OnBrand else Gray900,
          fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
          maxLines = 1,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
      }
    }
  }
}

@Composable
internal fun ExcludeFromBudgetRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
  Row(
    Modifier
      .fillMaxWidth()
      .heightIn(min = 64.dp)
      .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
      .testTag("form_budget_exclude_row"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(Modifier.weight(1f)) {
      Text("예산에서 제외", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Gray900)
      Text(
        "경조사비, 회사 대납금 등 예외 지출일 때 켜 주세요",
        style = MaterialTheme.typography.labelSmall,
        color = Gray600
      )
    }
    Spacer(Modifier.width(8.dp))
    Switch(
      checked = checked,
      onCheckedChange = null,
      colors = SwitchDefaults.colors(checkedTrackColor = TossBlue, checkedThumbColor = OnBrand),
      modifier = Modifier.testTag("form_budget_exclude_switch")
    )
  }
}

/** "이 결제는 ○○카드가 유리해요 · 약 600원 혜택" under the account picker (expenses only). */
@Composable
internal fun CardPickHint(
  picks: List<com.moneyflow.domain.card.CardPick>,
  accounts: List<AccountEntity>,
  selectedId: Long,
  onUse: (Long) -> Unit
) {
  val best = picks.firstOrNull { p -> accounts.any { it.id == p.accountId } } ?: return
  val name = accounts.first { it.id == best.accountId }.name
  val selectedIsBest = best.accountId == selectedId
  val text = when {
    best.forPerformance && selectedIsBest -> "이 카드는 실적이 ${com.moneyflow.util.Formatters.formatCurrency(best.shortage)} 남았어요"
    best.forPerformance -> "혜택 카드는 없어요. ${name} 실적이 ${com.moneyflow.util.Formatters.formatCurrency(best.shortage)} 남았어요"
    selectedIsBest -> "가장 유리한 카드예요 · 약 ${com.moneyflow.util.Formatters.formatCurrency(best.expected)} 혜택 (${best.benefit?.title.orEmpty()})"
    else -> "${name}(으)로 내면 약 ${com.moneyflow.util.Formatters.formatCurrency(best.expected)} 혜택 (${best.benefit?.title.orEmpty()})"
  }
  androidx.compose.material3.Surface(
    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    color = if (selectedIsBest) com.moneyflow.ui.theme.Gray100 else com.moneyflow.ui.theme.TossBlueContainer,
    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).testTag("card_pick_hint")
  ) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
      Text("💳 $text", style = MaterialTheme.typography.bodySmall, color = Gray900, modifier = Modifier.weight(1f))
      if (!selectedIsBest) {
        androidx.compose.material3.TextButton(onClick = { onUse(best.accountId) }) { Text("이 카드로", fontWeight = FontWeight.Bold) }
      }
    }
  }
}

/** 일시불 / 2·3·6·10·12개월 — the purchase is recorded as one expense per month. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun InstallmentChips(months: Int, amount: Long, onSelect: (Int) -> Unit) {
  Text("할부", style = MaterialTheme.typography.labelLarge, color = Gray900, fontWeight = FontWeight.SemiBold)
  FlowRow(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("installment_chips")) {
    listOf(0, 2, 3, 6, 10, 12).forEach { m ->
      androidx.compose.material3.FilterChip(
        selected = months == m,
        onClick = { onSelect(m) },
        label = { Text(if (m == 0) "일시불" else "${m}개월") }
      )
    }
  }
  if (months > 1 && amount >= months) {
    Text(
      "매달 약 ${com.moneyflow.util.Formatters.formatCurrency(amount / months)}씩 ${months}개월로 나눠 기록해요 (카드 잔액에는 전액 반영)",
      style = MaterialTheme.typography.bodySmall,
      color = com.moneyflow.ui.theme.Gray600
    )
  }
}

/** Recently used #tags: tapping adds the tag to the memo. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun TagChips(tags: List<String>, memo: String, onToggle: (String) -> Unit) {
  val used = com.moneyflow.util.Tags.extract(memo).toSet()
  FlowRow(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("tag_chips")) {
    tags.forEach { t ->
      androidx.compose.material3.FilterChip(selected = t in used, onClick = { onToggle(t) }, label = { Text("#$t") })
    }
  }
}
