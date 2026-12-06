package com.moneyflow.ui.transaction

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneyflow.data.model.FinanceCategories
import com.moneyflow.data.model.TransactionType
import com.moneyflow.domain.capture.FormPrefill
import com.moneyflow.ui.common.MfSegmented
import com.moneyflow.ui.common.mfLargeFont
import com.moneyflow.ui.theme.AccentRedText
import com.moneyflow.ui.theme.CardSurface
import com.moneyflow.ui.theme.Gray600
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.OnBrand
import com.moneyflow.ui.theme.TossBlue

/** How many category chips the sheet shows (most used first); the full list is in 자세히 입력. */
internal const val QUICK_CATEGORY_COUNT = 8

/**
 * Shows the 빠른 추가 sheet whenever [store] has a request (FAB, app-icon shortcut). Lives in the
 * app content, so with an app lock a shortcut's request waits until the user has unlocked.
 */
@Composable
fun QuickAddHost(
  store: com.moneyflow.ui.common.QuickAddStore,
  onOpenFullForm: (FormPrefill) -> Unit,
  viewModel: @Composable () -> QuickAddViewModel = { hiltViewModel() }
) {
  var typeName by rememberSaveable { mutableStateOf<String?>(null) }
  LaunchedEffect(store) {
    store.pending.collect { t -> if (t != null) { store.take(); typeName = t.name } }
  }
  typeName?.let { name ->
    androidx.compose.runtime.key(name) {
      QuickAddSheet(
        initialType = TransactionType.valueOf(name),
        onDismiss = { typeName = null },
        onOpenFullForm = { p -> typeName = null; onOpenFullForm(p) },
        viewModel = viewModel()
      )
    }
  }
}

/**
 * 빠른 추가: amount (keyboard up right away), category chips, optional memo.
 * Account and payment method start from the last hand-entered record of the type; "자세히 입력"
 * opens the full form with everything typed so far.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
  initialType: TransactionType,
  onDismiss: () -> Unit,
  onOpenFullForm: (FormPrefill) -> Unit,
  viewModel: QuickAddViewModel = hiltViewModel(),
  /** false = draw the same content in place (screenshots / large-font checks). */
  asSheet: Boolean = true
) {
  val data by viewModel.data.collectAsStateWithLifecycle()
  var typeName by rememberSaveable { mutableStateOf(initialType.name) }
  val type = TransactionType.valueOf(typeName)
  var amount by rememberSaveable { mutableStateOf("") }
  var memo by rememberSaveable { mutableStateOf("") }
  var category by rememberSaveable { mutableStateOf("") }
  var categoryTouched by rememberSaveable { mutableStateOf(false) }
  var accountId by rememberSaveable { mutableStateOf(0L) }
  var method by rememberSaveable { mutableStateOf(PAYMENT_METHODS.first()) }
  var paymentTouched by rememberSaveable { mutableStateOf(false) }
  var amountError by rememberSaveable { mutableStateOf(false) }
  var error by rememberSaveable { mutableStateOf<String?>(null) }
  var showPayment by rememberSaveable { mutableStateOf(false) }
  var focused by rememberSaveable { mutableStateOf(false) }
  val amountFocus = remember { FocusRequester() }
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  // Defaults for the current type: last hand-picked category / account / method.
  LaunchedEffect(data, typeName) {
    val d = data ?: return@LaunchedEffect
    val last = d.lastUsed[type]
    val valid = FinanceCategories.categoriesFor(type)
    if (!categoryTouched || category !in valid) {
      category = last?.category?.takeIf { it in valid } ?: d.categories[type]?.firstOrNull() ?: valid.first()
    }
    if (!paymentTouched) {
      accountId = last?.accountId?.takeIf { id -> d.accounts.any { it.id == id } } ?: d.accounts.firstOrNull()?.id ?: 0L
      method = last?.paymentMethod?.takeIf { it in PAYMENT_METHODS } ?: PAYMENT_METHODS.first()
    } else if (d.accounts.none { it.id == accountId }) {
      accountId = d.accounts.firstOrNull()?.id ?: 0L
    }
  }

  LaunchedEffect(viewModel) {
    viewModel.events.collect { e ->
      when (e) {
        QuickAddEvent.Saved -> onDismiss()
        is QuickAddEvent.Error -> {
          error = e.message
          if (e.message.startsWith("금액")) amountError = true
        }
      }
    }
  }

  // Number keyboard up as soon as the sheet is on screen (once; not again after rotation).
  // The sheet has its own window, so wait until it is shown before asking for focus.
  LaunchedEffect(Unit) {
    if (focused) return@LaunchedEffect
    if (asSheet) androidx.compose.runtime.snapshotFlow { sheetState.currentValue }.first { it != androidx.compose.material3.SheetValue.Hidden }
    focused = true
    runCatching { amountFocus.requestFocus() }
  }

  fun save() {
    error = null
    viewModel.save(type, amount.toLongOrNull() ?: 0L, category, memo, accountId, method)
  }

  fun fullForm() = onOpenFullForm(
    FormPrefill(
      type = type,
      amount = amount.toLongOrNull()?.takeIf { it > 0 },
      memo = memo.trim(),
      category = category.takeIf { it.isNotBlank() },
      accountId = accountId.takeIf { it > 0 },
      paymentMethod = method
    )
  )

  val body: @Composable () -> Unit = {
    Column(
      Modifier
        .fillMaxWidth()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp)
        .semantics { paneTitle = "빠르게 추가" }
        .testTag("quick_add_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
          "빠르게 추가",
          fontSize = 18.sp,
          lineHeight = 26.sp,
          fontWeight = FontWeight.Bold,
          color = Gray900,
          modifier = Modifier.weight(1f).semantics { heading() }
        )
        IconButton(onClick = onDismiss, modifier = Modifier.testTag("quick_add_close")) {
          Icon(Icons.Default.Close, contentDescription = "닫기", tint = Gray900)
        }
      }

      MfSegmented(
        options = listOf(TransactionType.EXPENSE to "지출", TransactionType.INCOME to "수입"),
        selected = type,
        onSelect = { if (it != type) { typeName = it.name; categoryTouched = false } },
        modifier = Modifier.testTag("quick_add_type")
      )

      Column {
        SectionLabel(if (type == TransactionType.INCOME) "얼마를 받았나요?" else "얼마를 썼나요?")
        Spacer(Modifier.height(6.dp))
        AmountInput(
          value = amount,
          onValueChange = { amount = it; amountError = false; error = null },
          isError = amountError,
          autofilled = false,
          focusRequester = amountFocus,
          onDone = { save() }
        )
      }

      Column {
        SectionLabel("카테고리")
        Spacer(Modifier.height(6.dp))
        val chips = (data?.categories?.get(type) ?: FinanceCategories.categoriesFor(type))
          .take(QUICK_CATEGORY_COUNT)
          .let { if (category.isNotBlank() && category !in it) listOf(category) + it.dropLast(1) else it }
        CategoryChips(categories = chips, selected = category, onSelect = { category = it; categoryTouched = true })
      }

      OutlinedTextField(
        value = memo,
        onValueChange = { memo = it.take(100) },
        label = { Text(if (type == TransactionType.INCOME) "받은 곳·메모 (선택)" else "가게 이름·메모 (선택)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { save() }),
        modifier = Modifier.fillMaxWidth().testTag("quick_add_memo")
      )

      // Account + method: one tappable line; the full picker is the same sheet as in the form.
      val accounts = data?.accounts.orEmpty()
      val accountName = accounts.firstOrNull { it.id == accountId }?.name
      PickerRow(
        label = "결제",
        value = if (accountName == null) "계좌 없음" else "$accountName · $method",
        onClick = { showPayment = true },
        modifier = Modifier.testTag("quick_add_payment_row")
      )

      error?.let {
        Text(it, fontSize = 14.sp, lineHeight = 20.sp, color = AccentRedText, modifier = Modifier.testTag("quick_add_error"))
      }

      val buttons: @Composable (Modifier) -> Unit = { m ->
        OutlinedButton(
          onClick = { fullForm() },
          shape = RoundedCornerShape(16.dp),
          modifier = m.heightIn(min = 52.dp).testTag("quick_add_full_form")
        ) { Text("자세히 입력", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Gray700, maxLines = 2, overflow = TextOverflow.Ellipsis) }
      }
      val save: @Composable (Modifier) -> Unit = { m ->
        Button(
          onClick = { save() },
          shape = RoundedCornerShape(16.dp),
          colors = ButtonDefaults.buttonColors(containerColor = TossBlue, contentColor = OnBrand),
          modifier = m.heightIn(min = 52.dp).testTag("quick_add_save")
        ) { Text("저장", fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2) }
      }
      if (mfLargeFont()) {
        // Large text: stack the buttons so neither label is cut.
        save(Modifier.fillMaxWidth())
        buttons(Modifier.fillMaxWidth())
      } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          buttons(Modifier.weight(1f))
          save(Modifier.weight(1f))
        }
      }
      Text(
        "날짜는 지금으로 저장돼요. 날짜·할부·메모 태그는 자세히 입력에서 바꿀 수 있어요.",
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = Gray600
      )
    }
  }
  if (asSheet) ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = CardSurface) { body() }
  else androidx.compose.foundation.layout.Box(Modifier.background(CardSurface)) { body() }

  if (showPayment) {
    PaymentSheet(
      accounts = data?.accounts.orEmpty(),
      selectedId = accountId,
      method = method,
      onPickAccount = { accountId = it; paymentTouched = true },
      onPickMethod = { method = it; paymentTouched = true },
      onDismiss = { showPayment = false }
    )
  }
}
