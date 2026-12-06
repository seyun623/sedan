package com.moneyflow.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyflow.data.model.FinanceCategories
import com.moneyflow.data.model.TransactionEntity
import com.moneyflow.data.model.TransactionType
import com.moneyflow.ui.theme.AccentGreen
import com.moneyflow.ui.theme.AccentRed
import com.moneyflow.ui.theme.Gray100
import com.moneyflow.ui.theme.Gray400
import com.moneyflow.ui.theme.Gray600
import com.moneyflow.ui.theme.Gray700
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.util.Formatters

/**
 * One transaction in a list. Tapping opens the edit form; deleting is done there (or via
 * swipe in the ledger), so the row has no small icon buttons that are easy to mis-tap.
 *
 * @param showDate show the date instead of only the time (lists that are not grouped by day)
 */
@Composable
fun TransactionRow(
  transaction: TransactionEntity,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  showDate: Boolean = false
) {
  val catColor = Color(FinanceCategories.getColorForCategory(transaction.category))
  val title = transaction.memo.ifBlank { transaction.category }
  // One line under the title: "신한카드 · 카페·간식" (transfers: "A → B").
  val subtitle = when (transaction.type) {
    TransactionType.TRANSFER -> buildString {
      append(transaction.accountName)
      transaction.toAccountName?.let { append(" → ").append(it) }
    }
    else -> (listOf(transaction.accountName, transaction.category) + dealTags(transaction))
      .filter { it.isNotBlank() }.joinToString(" · ")
  }.let { if (showDate) "${Formatters.formatFullDate(transaction.timestamp)} · $it" else it }
  val amountText = when (transaction.type) {
    TransactionType.EXPENSE -> "−${Formatters.formatCurrency(transaction.amount)}"
    TransactionType.INCOME -> "+${Formatters.formatCurrency(transaction.amount)}"
    TransactionType.TRANSFER -> Formatters.formatCurrency(transaction.amount)
    TransactionType.REFUND -> "+${Formatters.formatCurrency(transaction.amount)} 환불"
  }
  // Spoken form: TalkBack often skips "−", so say what kind of money it is.
  val amountSpoken = when (transaction.type) {
    TransactionType.EXPENSE -> "지출 "
    TransactionType.INCOME -> "수입 "
    TransactionType.TRANSFER -> "이체 "
    TransactionType.REFUND -> "환불 "
  } + Formatters.formatCurrency(transaction.amount)
  val lines = mfMaxLines()
  // Red is kept for "예산 넘음" only; spending amounts are plain dark text.
  val amountColor = when (transaction.type) {
    TransactionType.EXPENSE -> Gray900
    TransactionType.INCOME, TransactionType.REFUND -> com.moneyflow.ui.theme.AccentGreenText
    TransactionType.TRANSFER -> Gray700
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 64.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(role = Role.Button, onClickLabel = "내역 보기", onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 10.dp)
      .testTag("tx_item_${transaction.id}"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      modifier = Modifier.size(40.dp).clip(CircleShape).background(catColor.copy(alpha = 0.15f)),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = CategoryIconHelper.getIconForCategory(transaction.category),
        contentDescription = null,
        tint = catColor,
        modifier = Modifier.size(20.dp)
      )
    }
    Spacer(Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = title,
          fontSize = 16.sp,
          lineHeight = 24.sp,
          fontWeight = FontWeight.SemiBold,
          color = Gray900,
          maxLines = lines,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false)
        )
        if (transaction.isExcludedFromBudget) Badge("예산제외")
        if (transaction.source.isAutoCaptured) Badge("자동")
        if (transaction.dupOfId != null) Badge("중복 같아요")
      }
      Text(
        text = subtitle,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = Gray700,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis
      )
    }
    Spacer(Modifier.width(8.dp))
    Text(
      amountText, fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, color = amountColor, maxLines = 1,
      modifier = Modifier.semantics { contentDescription = amountSpoken }
    )
  }
}

@Composable
private fun Badge(text: String) {
  Spacer(Modifier.width(6.dp))
  Box(
    Modifier.clip(RoundedCornerShape(6.dp)).background(Gray100).padding(horizontal = 6.dp, vertical = 2.dp)
  ) { Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = Gray700, maxLines = 1) }
}

/** Short extra tags for the row's second line: "더치페이 3명", "경조사", "받을 돈", "내 돈". */
internal fun dealTags(tx: com.moneyflow.data.model.TransactionEntity): List<String> = buildList {
  when (tx.dealKind) {
    com.moneyflow.data.model.DealKind.DUTCH -> add(tx.splitPeopleList.size.let { if (it > 0) "더치페이 ${it}명" else "더치페이" })
    com.moneyflow.data.model.DealKind.EVENT -> add("경조사")
    com.moneyflow.data.model.DealKind.RECEIVABLE -> add("받을 돈")
    com.moneyflow.data.model.DealKind.NORMAL -> {}
  }
  if (tx.owner == com.moneyflow.data.model.MoneyOwner.PERSONAL) add("내 돈")
}
