package com.moneyflow.ui.home

import java.time.YearMonth
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneyflow.data.model.AccountEntity
import com.moneyflow.data.model.AccountType
import com.moneyflow.ui.account.AccountFormDialog
import com.moneyflow.ui.account.TransferDialog
import com.moneyflow.ui.common.EmptyState
import com.moneyflow.ui.common.TransactionRow
import com.moneyflow.ui.theme.AccentRed
import com.moneyflow.ui.theme.CardSurface
import com.moneyflow.ui.theme.Gray600
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.util.Formatters
import com.moneyflow.ui.theme.AccentRedText

@Composable
fun HomeScreen(
  onAddTransaction: () -> Unit,
  onOpenTransaction: (Long) -> Unit,
  onOpenAccount: (Long) -> Unit,
  onOpenSettings: () -> Unit,
  onOpenSecurity: () -> Unit,
  onNavigateToLedger: () -> Unit,
  onNavigateToAnalytics: () -> Unit,
  onNavigateToBudget: () -> Unit,
  onOpenBackup: () -> Unit = {},
  onOpenStartStep: (String) -> Unit = {},
  onOpenRecap: (YearMonth) -> Unit = {},
  onOpenTitles: () -> Unit = {},
  onOpenReceivables: () -> Unit = {},
  viewModel: HomeViewModel = hiltViewModel()
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val titleState by viewModel.titleState.collectAsStateWithLifecycle()
  var showAddAccount by rememberSaveable { mutableStateOf(false) }
  var showTransfer by rememberSaveable { mutableStateOf(false) }
  var transferFromId by rememberSaveable { mutableStateOf<Long?>(null) }
  var lockTipDismissed by rememberSaveable { mutableStateOf(false) }
  var showScore by rememberSaveable { mutableStateOf(false) }

  val groups = remember(state.accounts) { groupAccounts(state.accounts) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("home_screen"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item(key = "header") {
      HomeHeader(onAddAccount = { showAddAccount = true }, onOpenSettings = onOpenSettings)
    }

    if (state.isLoading) {
      item(key = "loading") {
        Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = TossBlue)
        }
      }
      return@LazyColumn
    }

    if (!state.isLockEnabled && !lockTipDismissed) {
      item(key = "lock_tip") {
        LockTipCard(onOpenSecurity = onOpenSecurity, onDismiss = { lockTipDismissed = true })
      }
    }

    if (state.hasNoAccounts && !state.onboardingDone) {
      item(key = "onboarding_flow") {
        OnboardingFlow(
          onFinish = { mode, budget -> viewModel.finishOnboarding(mode, budget) },
          onOpenFamilyShare = { onOpenStartStep("family") }
        )
      }
      return@LazyColumn
    }

    if (state.hasNoAccounts) {
      item(key = "onboarding") {
        Surface(shape = RoundedCornerShape(24.dp), color = CardSurface) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 16.dp)) {
            EmptyState(
              icon = Icons.Filled.AccountBalanceWallet,
              title = "먼저 계좌를 등록해 주세요",
              description = "통장, 카드, 현금을 등록하면 잔액과 지출을 한눈에 볼 수 있어요.",
              actionLabel = "계좌 추가",
              onAction = { showAddAccount = true },
              modifier = Modifier.testTag("home_onboarding")
            )
            TextButton(onClick = onOpenBackup, modifier = Modifier.testTag("home_restore_backup")) {
              Text("백업 파일에서 복원하기", color = com.moneyflow.ui.theme.TossBlueText, fontWeight = FontWeight.SemiBold)
            }
            TextButton(onClick = viewModel::loadSampleData, modifier = Modifier.testTag("home_load_sample")) {
              Text("샘플 데이터로 둘러보기", color = Gray600, fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
      return@LazyColumn
    }

    if (state.isNewUser) {
      item(key = "summary") { HomeSummaryCard(state, onOpenBudget = onNavigateToBudget, onOpenFamily = { onOpenStartStep("family") }) }
      item(key = "first_steps") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          FirstStepsCard(state.firstSteps) { id -> if (id == "first") onAddTransaction() else onOpenStartStep(id) }
        }
      }
    } else {
      state.recapMonth?.let { m ->
        item(key = "recap") { RecapHomeCard(m, onOpen = { onOpenRecap(m) }, onClose = { viewModel.dismissRecap(m) }) }
      }
      titleState?.unseen?.takeIf { it.isNotEmpty() }?.let { fresh ->
        item(key = "new_title") {
          NewTitleCard(fresh.map { it.def.name }, onOpen = { viewModel.markTitlesSeen(fresh.map { it.def.id }); onOpenTitles() }, onClose = { viewModel.markTitlesSeen(fresh.map { it.def.id }) })
        }
      }
      item(key = "summary") { HomeSummaryCard(state, onOpenBudget = onNavigateToBudget, onOpenFamily = { onOpenStartStep("family") }) }
      state.score?.let { score ->
        item(key = "score") {
          val st = titleState?.settings
          if (state.scoreHidden) HiddenScoreRow(onOpen = { showScore = true })
          else HomeScoreCard(
            score, state.scoreDelta, onOpen = { showScore = true },
            gauge = st?.scoreGauge ?: com.moneyflow.domain.GaugeStyle.HALF,
            accent = st?.scoreAccent ?: com.moneyflow.domain.ScoreAccent.BLUE,
            frame = st?.scoreFrame ?: com.moneyflow.domain.CardFrame.NONE
          )
        }
      }
      if (state.upcoming.isNotEmpty() || state.receivableCount > 0) {
        item(key = "upcoming") {
          UpcomingCard(
            state.upcoming, onOpenBudget = onNavigateToBudget,
            receivableCount = state.receivableCount, receivableAmount = state.receivableAmount,
            onOpenReceivables = onOpenReceivables
          )
        }
      }
      item(key = "weekly") { WeeklyRow(state.weekExpense, state.prevWeekExpense, onOpen = onNavigateToAnalytics) }
    }

    if (state.startSteps.isNotEmpty() && !state.isNewUser) {
      item(key = "start_guide") {
        StartGuideCard(state.startSteps, onOpen = onOpenStartStep, onClose = viewModel::dismissStartGuide)
      }
    }

    item(key = "assets") {
      TotalAssetsCard(
        state = state,
        onTransfer = { transferFromId = null; showTransfer = true }
      )
    }

    if (state.cardStatuses.isNotEmpty()) {
      item(key = "card_goals") {
        CardGoalsCard(
          statuses = state.cardStatuses,
          names = state.accounts.associate { it.id to it.name },
          onOpenAccount = onOpenAccount
        )
      }
    }

    if (state.cardGuide.isNotEmpty()) {
      item(key = "card_guide") {
        CardGuideCard(
          rows = state.cardGuide,
          names = state.accounts.associate { it.id to it.name },
          onOpenAccount = onOpenAccount
        )
      }
    }

    if (state.cardPoints.isNotEmpty()) {
      item(key = "card_points") {
        CardPointsCard(points = state.cardPoints, names = state.accounts.associate { it.id to it.name }, onOpenAccount = onOpenAccount)
      }
    }

    groups.forEach { group ->
      item(key = "group_${group.title}") {
        AccountSectionHeader(title = group.title, count = group.accounts.size, total = group.total, isDebt = group.isDebt)
      }
      items(group.accounts, key = { "acc_${it.id}" }) { account ->
        AccountCard(account = account, onClick = { onOpenAccount(account.id) })
      }
    }

    item(key = "recent_header") {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          "최근 내역",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = Gray900,
          modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onNavigateToLedger, modifier = Modifier.testTag("home_view_all_transactions")) {
          Text("전체 보기", color = com.moneyflow.ui.theme.TossBlueText, fontWeight = FontWeight.Bold)
        }
      }
    }

    if (state.recentTransactions.isEmpty()) {
      item(key = "recent_empty") {
        Surface(shape = RoundedCornerShape(20.dp), color = CardSurface) {
          EmptyState(
            icon = Icons.AutoMirrored.Filled.ReceiptLong,
            title = "아직 거래 내역이 없어요",
            description = "첫 지출이나 수입을 기록해 보세요.",
            actionLabel = "거래 추가",
            onAction = onAddTransaction
          )
        }
      }
    } else {
      items(state.recentTransactions, key = { "tx_${it.id}" }) { tx ->
        Surface(shape = RoundedCornerShape(16.dp), color = CardSurface) {
          TransactionRow(transaction = tx, onClick = { onOpenTransaction(tx.id) }, showDate = true)
        }
      }
    }
  }

  val score = state.score
  if (showScore && score != null) {
    ScoreSheet(
      score = score,
      delta = state.scoreDelta,
      hidden = state.scoreHidden,
      accounts = state.accounts,
      emergencyIds = state.emergencyAccountIds,
      onHiddenChange = viewModel::setScoreHidden,
      onToggleEmergency = { viewModel.toggleEmergencyAccount(it) },
      onDismiss = { showScore = false },
      titlesLabel = titleState?.let { "${it.unlockedCount}/${it.statuses.size}" },
      onOpenTitles = { showScore = false; onOpenTitles() },
      coupleCombined = state.coupleLabel != null
    )
  }

  if (showAddAccount) {
    AccountFormDialog(
      initial = null,
      onDismiss = { showAddAccount = false },
      onSubmit = { d ->
        viewModel.addAccount(d.name, d.bankName, d.type, d.accountNumber, d.balance, d.colorHex, d.isDebt, d.paymentDay)
        showAddAccount = false
      }
    )
  }

  if (showTransfer) {
    TransferDialog(
      accounts = state.accounts,
      initialFromId = transferFromId,
      onDismiss = { showTransfer = false },
      onTransfer = { from, to, amount, memo -> viewModel.transfer(from, to, amount, memo) }
    )
  }
}

@Composable
private fun HomeHeader(onAddAccount: () -> Unit, onOpenSettings: () -> Unit) {
  Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(
      "머니플로우",
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      color = Gray900,
      modifier = Modifier.weight(1f).padding(start = 4.dp),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    IconButton(onClick = onAddAccount, modifier = Modifier.testTag("home_add_account_button")) {
      Icon(Icons.Filled.Add, contentDescription = "계좌 추가", tint = Gray900)
    }
    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("home_settings_button")) {
      Icon(Icons.Outlined.Settings, contentDescription = "설정", tint = Gray900)
    }
  }
}

@Composable
private fun AccountSectionHeader(title: String, count: Int, total: Long, isDebt: Boolean) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(
      "$title $count",
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      color = Gray900,
      modifier = Modifier.weight(1f),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
    Text(
      Formatters.formatCurrency(total),
      style = MaterialTheme.typography.titleSmall,
      fontWeight = FontWeight.SemiBold,
      color = if (isDebt) AccentRedText else TossBlue,
      maxLines = 1
    )
  }
}

internal data class AccountGroup(
  val title: String,
  val accounts: List<AccountEntity>,
  val isDebt: Boolean
) {
  val total: Long get() = accounts.sumOf { it.balance }
}

/** Groups accounts for the home list; favorites first inside each group. */
internal fun groupAccounts(accounts: List<AccountEntity>): List<AccountGroup> {
  val sorted = accounts.sortedByDescending { it.isFavorite }
  val debts = sorted.filter { it.isDebt }
  val assets = sorted.filter { !it.isDebt }
  return listOf(
    AccountGroup("입출금 · 예적금 · 현금", assets.filter { it.accountType != AccountType.INVESTMENT }, isDebt = false),
    AccountGroup("투자", assets.filter { it.accountType == AccountType.INVESTMENT }, isDebt = false),
    AccountGroup("카드 · 대출", debts, isDebt = true)
  ).filter { it.accounts.isNotEmpty() }
}


/** 3.5: days 1–3 of a month, "N월 결산이 나왔어요 ›" (closable, remembered per month). */
@Composable
private fun RecapHomeCard(month: YearMonth, onOpen: () -> Unit, onClose: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CardSurface)
      .heightIn(min = 64.dp).testTag("home_recap_card"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(
      Modifier.weight(1f).heightIn(min = 64.dp)
        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onOpen)
        .padding(start = 20.dp, top = 12.dp, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(Modifier.weight(1f)) {
        Text("${month.monthValue}월 결산이 나왔어요", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = com.moneyflow.ui.theme.Gray900)
        Text("쓴 돈·남은 돈·어디에 썼는지 한 번에 봐요", fontSize = 14.sp, color = com.moneyflow.ui.theme.Gray700)
      }
      com.moneyflow.ui.common.MfChevron()
    }
    androidx.compose.material3.IconButton(onClick = onClose, modifier = Modifier.testTag("home_recap_close")) {
      Icon(Icons.Filled.Close, contentDescription = "결산 알림 닫기", tint = com.moneyflow.ui.theme.Gray700)
    }
  }
}
