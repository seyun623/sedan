package com.moneyflow.ui.family

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.moneyflow.data.model.FamilyMemberEntity
import com.moneyflow.data.model.FinanceCategories
import com.moneyflow.data.repository.FamilyMonth
import com.moneyflow.data.repository.FamilyRepository
import com.moneyflow.domain.AppClock
import com.moneyflow.ui.common.ConfirmDialog
import com.moneyflow.ui.common.MonthSwitcher
import com.moneyflow.ui.common.UserMessageBus
import com.moneyflow.ui.settings.SettingsItem
import com.moneyflow.ui.settings.SettingsScaffold
import com.moneyflow.ui.settings.SettingsSection
import com.moneyflow.ui.theme.AccentGreen
import com.moneyflow.ui.theme.AccentRed
import com.moneyflow.ui.theme.Gray200
import com.moneyflow.ui.theme.Gray600
import com.moneyflow.ui.theme.Gray900
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.util.Formatters
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import javax.inject.Inject
import com.moneyflow.ui.theme.AccentRedText
import com.moneyflow.ui.theme.AccentGreenText

/** 구성원을 내보냈는데 새 비밀번호로 다시 올리지 못했을 때 (예전 비밀번호 파일이 아직 드라이브에 남음). */
internal const val REUPLOAD_PENDING =
  "새 비밀번호로 내 파일을 아직 올리지 못했어요. 그때까지는 내보낸 사람도 드라이브의 예전 파일을 열 수 있어요. 인터넷을 확인하고 '지금 합산'을 눌러 주세요."

@HiltViewModel
class FamilyViewModel @Inject constructor(
  @ApplicationContext private val context: Context,
  private val repo: FamilyRepository,
  private val familySync: com.moneyflow.data.repository.FamilySyncRepository,
  settingsRepo: com.moneyflow.data.repository.SettingsRepository,
  private val messages: UserMessageBus,
  clock: AppClock
) : ViewModel() {
  private val _month = MutableStateFlow(clock.currentMonth())
  val month: StateFlow<YearMonth> = _month.asStateFlow()

  @OptIn(ExperimentalCoroutinesApi::class)
  val summary: StateFlow<FamilyMonth?> = _month.flatMapLatest { repo.month(it) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
  val members: StateFlow<List<FamilyMemberEntity>> = repo.members.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
  val sharedGoals: StateFlow<List<com.moneyflow.data.repository.SharedGoal>> =
    repo.sharedGoals.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  val settings: StateFlow<com.moneyflow.data.repository.AppSettings?> =
    settingsRepo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

  fun syncNow() = viewModelScope.launch {
    if (_busy.value) return@launch
    _busy.value = true
    try {
      val r = familySync.sync(forceUpload = true) ?: return@launch
      messages.show(if (r.loaded.isEmpty()) "가족 기록이 최신이에요." else "${r.loaded.joinToString(", ")}님의 새 기록을 받았어요.")
    } catch (e: Exception) {
      _errors.send(com.moneyflow.util.UserErrors.message(e, "합산하지 못했어요."))
    } finally {
      _busy.value = false
    }
  }

  private val _busy = MutableStateFlow(false)
  val busy: StateFlow<Boolean> = _busy.asStateFlow()
  private val _errors = Channel<String>(Channel.BUFFERED)
  val errors = _errors.receiveAsFlow()

  private val settingsRepository = settingsRepo
  fun setSettled(key: String, done: Boolean) = viewModelScope.launch { settingsRepository.setTransferSettled(key, done) }

  fun moveMonth(delta: Long) { _month.value = _month.value.plusMonths(delta) }

  /** '서로 다른 지출이에요': the pair is counted twice again, and never merged again. */
  fun unmerge(pairKey: String) = viewModelScope.launch {
    settingsRepository.setFamilyPairUnmerged(pairKey, true)
    messages.show("서로 다른 지출로 따로 셌어요.")
  }

  fun setHouseholdMode(mode: com.moneyflow.data.repository.HouseholdMode) = viewModelScope.launch { settingsRepository.setHouseholdMode(mode) }
  fun setCoupleHomeCombined(on: Boolean) = viewModelScope.launch { settingsRepository.setCoupleHomeCombined(on) }

  fun import(uri: Uri, password: String, name: String) = viewModelScope.launch {
    if (_busy.value) return@launch
    _busy.value = true
    try {
      val bytes = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("파일을 열 수 없어요.")
      }
      val r = repo.import(bytes, password.toCharArray(), name)
      messages.show(if (r.updated) "${r.member.name}님의 기록을 새 백업으로 바꿨어요. (${r.transactionCount}건)" else "${r.member.name}님의 기록 ${r.transactionCount}건을 불러왔어요.")
    } catch (e: Exception) {
      _errors.send(com.moneyflow.util.UserErrors.message(e, "불러오지 못했어요.", network = false))
    } finally {
      _busy.value = false
    }
  }

  fun setBudget(amount: Long) = viewModelScope.launch {
    repo.setBudget(amount)
    messages.show(if (amount > 0) "가족 예산을 ${Formatters.formatCurrency(amount)}(으)로 정했어요." else "가족 예산을 지웠어요.")
  }

  fun delete(member: FamilyMemberEntity) = viewModelScope.launch {
    repo.delete(member)
    messages.show("${member.name}님의 기록을 지웠어요.")
  }

  /** 3.5: 가족에게 올리는 내 파일의 범위 (가족 공유 화면에서만). 다음 합산 때 새 범위로 올라간다. */
  fun setShareScope(scope: com.moneyflow.data.repository.FamilyShareScope) = viewModelScope.launch {
    settingsRepository.setFamilyShareScope(scope)
    messages.show("다음 합산부터 '${scope.label}'(으)로 올려요.")
    if (settings.value?.familySyncEnabled == true) com.moneyflow.work.FamilySyncWorker.runSoon(context, delaySeconds = 5)
  }

  private val _newPassword = MutableStateFlow<String?>(null)
  /** 구성원을 내보내고 만든 새 가족 비밀번호 (한 번 보여 주고 공유한다). */
  val newPassword: StateFlow<String?> = _newPassword.asStateFlow()
  fun dismissNewPassword() { _newPassword.value = null }

  /** 구성원 내보내기: 가족 비밀번호를 바꿔 내 파일을 다시 올리고, 그 사람의 기록을 이 휴대폰에서 지운다. */
  fun removeMember(member: FamilyMemberEntity) = viewModelScope.launch {
    if (_busy.value) return@launch
    _busy.value = true
    try {
      val pw = familySync.rotatePassword(
        com.moneyflow.data.repository.FamilySyncRepository.fileNameFor(member.name),
        removedDeviceId = member.deviceId
      )
      repo.delete(member)
      _newPassword.value = pw
      // 새 비밀번호로 다시 올린다. 실패해도 다음 자동 합산 때 다시 올라가지만, 그때까지는 드라이브의
      // 내 파일이 예전 비밀번호로 남아 있으므로 알려 준다.
      val uploaded = runCatching { familySync.sync(forceUpload = true)?.uploaded == true }.getOrDefault(false)
      if (!uploaded) _errors.send(REUPLOAD_PENDING)
    } catch (e: Exception) {
      _errors.send(com.moneyflow.util.UserErrors.message(e, "내보내지 못했어요."))
    } finally {
      _busy.value = false
    }
  }

  /** 나가기: 합산을 끄고 불러온 가족 기록을 지운다. 내 기록은 그대로. */
  fun leave(deleteMyFile: Boolean) = viewModelScope.launch {
    if (_busy.value) return@launch
    _busy.value = true
    try {
      val deleted = familySync.leave(deleteMyFile)
      members.value.forEach { repo.delete(it) }
      messages.show(
        if (!deleteMyFile) "가족에서 나왔어요. 내 기록은 이 휴대폰에 그대로 있어요."
        else if (deleted) "가족에서 나왔고, 폴더의 내 파일도 지웠어요."
        else "가족에서 나왔어요. 폴더의 내 파일은 폴더를 만든 사람이 지워야 해요."
      )
    } catch (e: Exception) {
      _errors.send(com.moneyflow.util.UserErrors.message(e, "나가지 못했어요."))
    } finally {
      _busy.value = false
    }
  }
}

/** 가족 탭: 이번 달 가족 합산, 정산, 함께 모으는 목표. 구성원·초대·모드는 [FamilyShareScreen] 한 곳에서. */
@Composable
fun FamilyScreen(
  onBack: (() -> Unit)?,
  onOpenDrive: () -> Unit = {},
  onOpenShare: () -> Unit = {},
  onOpenTransaction: (Long) -> Unit = {},
  initialTab: LedgerTab = LedgerTab.SHARED,
  viewModel: FamilyViewModel = hiltViewModel(),
  ledgerViewModel: DealLedgerViewModel = hiltViewModel()
) {
  var tab by rememberSaveable { mutableStateOf(initialTab) }
  val appSettings by viewModel.settings.collectAsStateWithLifecycle()
  val month by viewModel.month.collectAsStateWithLifecycle()
  val summary by viewModel.summary.collectAsStateWithLifecycle()
  val members by viewModel.members.collectAsStateWithLifecycle()
  val busy by viewModel.busy.collectAsStateWithLifecycle()
  val sharedGoals by viewModel.sharedGoals.collectAsStateWithLifecycle()
  var error by rememberSaveable { mutableStateOf<String?>(null) }
  var editBudget by rememberSaveable { mutableStateOf(false) }
  LaunchedEffect(viewModel) { viewModel.errors.collect { error = it } }

  SettingsScaffold(
    title = "가족",
    onBack = onBack,
    actions = { FamilyMemberChip(members.map { it.name }, onClick = onOpenShare) }
  ) {
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = TossBlue)
    val mode = appSettings?.householdModeWith(members.isNotEmpty())
    if (members.isEmpty() && appSettings?.familySyncEnabled != true) {
      com.moneyflow.ui.common.MfCard(modifier = Modifier.testTag("family_intro")) {
        com.moneyflow.ui.common.MfCardTitle(if (mode == com.moneyflow.data.repository.HouseholdMode.COUPLE) "배우자와 함께 써 보세요" else "가족과 함께 써 보세요")
        Text(
          "각자 기록하면 이번 달 함께 쓴 돈, 누가 얼마 썼는지, 함께 모으는 목표를 여기서 봐요.",
          style = MaterialTheme.typography.bodyMedium, color = Gray600, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )
        com.moneyflow.ui.common.MfLinkBox(title = "가족 공유 시작하기", subtitle = "구성원 · 초대 · 함께 보는 범위", onClick = onOpenShare, modifier = Modifier.testTag("family_open_share"))
      }
    }
    com.moneyflow.ui.common.MfSegmented(
      options = LedgerTab.entries.map { it to it.label },
      selected = tab,
      onSelect = { tab = it },
      modifier = Modifier.testTag("family_tabs")
    )
    if (tab != LedgerTab.SHARED) {
      DealLedgerContent(tab, onOpenTransaction, ledgerViewModel)
      return@SettingsScaffold
    }
    MonthSwitcher(
      label = Formatters.formatMonth(month),
      onPrevious = { viewModel.moveMonth(-1) },
      onNext = { viewModel.moveMonth(1) },
      modifier = Modifier.padding(horizontal = 8.dp)
    )
    summary?.let { s -> FamilySummary(s, onEditBudget = { editBudget = true }, onUnmerge = viewModel::unmerge) }

    // 3.4: #공동 반반 정산은 쓰지 않기로 해서 화면에서 뺐어요 (기록·메모 태그는 그대로).

    if (members.isNotEmpty()) SettingsSection("함께 모으는 목표") {
      if (sharedGoals.isEmpty()) {
        Text(
          "가족이 각자 예산 화면에서 같은 이름의 저축 목표(예: 가족 여행)를 만들면, 여기서 함께 모은 금액을 보여 드려요.",
          style = MaterialTheme.typography.bodySmall, color = Gray600, modifier = Modifier.padding(16.dp)
        )
      }
      sharedGoals.forEach { g -> SharedGoalRow(g) }
    }

    val st = appSettings
    if (st?.familySyncEnabled == true) SettingsSection(null) {
      SettingsItem(
        title = "가족 기록 지금 합산하기",
        subtitle = (if (st.familySyncLastAt > 0) "마지막 합산 ${Formatters.formatDateTime(st.familySyncLastAt)}" else "곧 첫 합산을 해요") +
          (st.familySyncError?.let { " · ⚠ 확인 필요" } ?: ""),
        icon = Icons.Filled.FamilyRestroom,
        enabled = !busy,
        showChevron = false,
        onClick = viewModel::syncNow,
        modifier = Modifier.testTag("family_sync_status")
      )
      st.familySyncError?.let {
        Text("⚠ $it", style = MaterialTheme.typography.bodySmall, color = AccentRedText, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
      }
    }
    // 가족 탭은 ＋ 버튼이 떠 있어서, 마지막 줄이 가려지지 않게 아래 여백을 둬요.
    Spacer(Modifier.height(96.dp))
  }

  if (editBudget) {
    var value by rememberSaveable { mutableStateOf(summary?.budget?.takeIf { it > 0 }?.toString() ?: "") }
    AlertDialog(
      onDismissRequest = { editBudget = false },
      title = { Text("가족 한 달 예산", fontWeight = FontWeight.Bold) },
      text = {
        com.moneyflow.ui.common.KrwAmountField(value = value, onValueChange = { value = it }, label = "가족 전체 예산", supportingText = "비워 두면 가족 예산을 쓰지 않아요")
      },
      confirmButton = { TextButton(onClick = { editBudget = false; viewModel.setBudget(value.toLongOrNull() ?: 0) }) { Text("저장", fontWeight = FontWeight.Bold) } },
      dismissButton = { TextButton(onClick = { editBudget = false }) { Text("취소") } }
    )
  }
  error?.let { msg ->
    AlertDialog(
      onDismissRequest = { error = null },
      title = { Text("확인이 필요해요", fontWeight = FontWeight.Bold) },
      text = { Text(msg) },
      confirmButton = { TextButton(onClick = { error = null }) { Text("확인") } }
    )
  }
}

/** 제목 옆 구성원 묶음 "나·지수 ›" — 누르면 가족 공유(구성원·초대). */
@Composable
private fun FamilyMemberChip(names: List<String>, onClick: () -> Unit) {
  val label = if (names.isEmpty()) "함께 쓰기" else "나·" + names.first() + if (names.size > 1) " 외 ${names.size - 1}명" else ""
  androidx.compose.material3.Surface(
    onClick = onClick,
    shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
    color = com.moneyflow.ui.theme.CardSurface,
    border = androidx.compose.foundation.BorderStroke(1.dp, Gray200),
    modifier = Modifier
      .padding(end = 8.dp)
      .heightIn(min = 48.dp)
      .semantics { contentDescription = "가족 공유 열기, $label" }
      .testTag("family_member_chip")
  ) {
    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
      Text("$label ›", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Gray900, maxLines = 1)
    }
  }
}

@Composable
private fun FamilySummary(s: FamilyMonth, onEditBudget: () -> Unit, onUnmerge: (String) -> Unit = {}) {
  androidx.compose.material3.Surface(
    shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    color = com.moneyflow.ui.theme.CardSurface,
    modifier = Modifier.fillMaxWidth().testTag("family_summary")
  ) {
    Column(Modifier.padding(20.dp)) {
      Text("가족 전체 지출", color = Gray600, style = MaterialTheme.typography.labelLarge)
      Text(Formatters.formatCurrency(s.totalExpense), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall, color = Gray900)
      Text("수입 ${Formatters.formatCurrency(s.totalIncome)}", color = AccentGreenText, style = MaterialTheme.typography.bodyMedium)
      Spacer(Modifier.height(8.dp))
      if (s.budget > 0) {
        val left = s.budget - s.budgetExpense
        LinearProgressIndicator(
          progress = { (s.budgetExpense.toFloat() / s.budget).coerceIn(0f, 1f) },
          color = if (left < 0) AccentRed else TossBlue,
          trackColor = Gray200,
          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            if (left >= 0) "가족 예산 ${Formatters.formatCurrency(s.budget)} 중 ${Formatters.formatCurrency(left)} 남음"
            else "가족 예산보다 ${Formatters.formatCurrency(-left)} 더 썼어요",
            color = if (left < 0) AccentRedText else Gray600, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f)
          )
          TextButton(onClick = onEditBudget) { Text("수정") }
        }
      } else {
        TextButton(onClick = onEditBudget, modifier = Modifier.testTag("family_budget")) { Text("가족 예산 정하기") }
      }
      Spacer(Modifier.height(4.dp))
      s.people.forEach { p ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(p.name, fontWeight = FontWeight.SemiBold, color = Gray900, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
          Column(horizontalAlignment = Alignment.End) {
            Text("지출 ${Formatters.formatCurrency(p.expense)}", color = Gray900, style = MaterialTheme.typography.bodyMedium)
            Text("수입 ${Formatters.formatCurrency(p.income)}", color = Gray600, style = MaterialTheme.typography.bodySmall)
          }
        }
      }
      if (s.merged.isNotEmpty()) MergedDuplicates(s.merged, onUnmerge)
      if (s.categories.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        Text("함께 많이 쓴 곳", fontWeight = FontWeight.Bold, color = Gray900)
        val max = s.categories.first().total.coerceAtLeast(1)
        val showPeople = s.people.size > 1
        s.categories.take(6).forEach { c ->
          Column(Modifier.padding(vertical = 4.dp)) {
            Row {
              Text(c.category, color = Gray900, modifier = Modifier.weight(1f))
              Text(Formatters.formatCurrency(c.total), color = Gray600)
            }
            LinearProgressIndicator(
              progress = { c.total.toFloat() / max },
              color = Color(FinanceCategories.getColorForCategory(c.category)),
              trackColor = Gray200,
              modifier = Modifier.fillMaxWidth().padding(top = 3.dp)
            )
            if (showPeople) {
              Text(
                c.byPerson.joinToString(" · ") { (p, a) -> "$p ${Formatters.formatCurrency(a)}" },
                style = MaterialTheme.typography.labelSmall, color = Gray600, modifier = Modifier.padding(top = 2.dp)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun FamilyImportDialog(initialName: String, onDismiss: () -> Unit, onSubmit: (password: String, name: String) -> Unit) {
  var name by rememberSaveable { mutableStateOf(initialName) }
  var pw by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("가족 백업 불러오기", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = name, onValueChange = { name = it.take(10) }, label = { Text("이름 (예: 엄마, 남편)") }, singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("family_name")
        )
        OutlinedTextField(
          value = pw, onValueChange = { pw = it }, label = { Text("그 백업 파일의 비밀번호") }, singleLine = true,
          visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          modifier = Modifier.fillMaxWidth().testTag("family_password")
        )
      }
    },
    confirmButton = { TextButton(enabled = name.isNotBlank() && pw.length >= 4, onClick = { onSubmit(pw, name) }) { Text("불러오기", fontWeight = FontWeight.Bold) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
  )
}

@Composable
private fun SharedGoalRow(g: com.moneyflow.data.repository.SharedGoal) {
  Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp).testTag("shared_goal")) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(g.title, fontWeight = FontWeight.Bold, color = Gray900, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
      Text("${(g.progress * 100).toInt()}%", fontWeight = FontWeight.Bold, color = com.moneyflow.ui.theme.TossBlueText)
    }
    LinearProgressIndicator(progress = { g.progress }, color = TossBlue, trackColor = Gray200, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
    Text(
      "${Formatters.formatCurrency(g.saved)} / ${Formatters.formatCurrency(g.target)}" +
        if (g.saved < g.target) " · ${Formatters.formatCurrency(g.target - g.saved)} 남음" else " · 달성!",
      style = MaterialTheme.typography.bodySmall, color = Gray900
    )
    Text(g.byPerson.joinToString(" · ") { (p, a) -> "$p ${Formatters.formatCurrency(a)}" }, style = MaterialTheme.typography.labelSmall, color = Gray600)
  }
}

/** A2: "같은 지출 n건은 한 번만 셌어요" — 눌러서 어떤 것인지 보고, 잘못 묶였으면 푼다. */
@Composable
private fun MergedDuplicates(merged: List<com.moneyflow.domain.family.SharedDuplicate>, onUnmerge: (String) -> Unit) {
  var open by rememberSaveable { mutableStateOf(false) }
  Spacer(Modifier.height(8.dp))
  TextButton(
    onClick = { open = !open },
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("family_merged")
  ) {
    Text(
      "같은 지출 ${merged.size}건은 한 번만 셌어요 ${if (open) "▲" else "▼"}",
      color = Gray900, fontSize = 16.sp, modifier = Modifier.weight(1f)
    )
  }
  if (open) {
    Text(
      "둘이 각자 기록한 같은 지출(같은 금액·가게, 하루 안)이에요. 각자의 가계부에는 그대로 있어요.",
      color = Gray600, fontSize = 14.sp
    )
    merged.forEach { d ->
      Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("family_merged_${d.pairKey}"), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(
            "${d.kept.memo.ifBlank { "지출" }} ${Formatters.formatCurrency(d.kept.amount)}",
            color = Gray900, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
          )
          Text(
            "${Formatters.formatDateTime(d.kept.timestamp)} · ${d.kept.person}·${d.dropped.person} 둘 다 기록",
            color = Gray600, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
          )
        }
        TextButton(onClick = { onUnmerge(d.pairKey) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("서로 다른 지출이에요") }
      }
    }
  }
}
