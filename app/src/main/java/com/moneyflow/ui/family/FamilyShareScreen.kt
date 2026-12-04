package com.moneyflow.ui.family

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneyflow.data.model.FamilyMemberEntity
import com.moneyflow.data.repository.FamilyShareScope
import com.moneyflow.data.repository.HouseholdMode
import com.moneyflow.ui.common.ConfirmDialog
import com.moneyflow.ui.common.MfInfoBox
import com.moneyflow.ui.common.MfSegmented
import com.moneyflow.ui.settings.SavedPassword
import com.moneyflow.ui.settings.SavedPasswordDialog
import com.moneyflow.ui.settings.SettingsItem
import com.moneyflow.ui.settings.SettingsScaffold
import com.moneyflow.ui.settings.SettingsSection
import com.moneyflow.ui.theme.AccentRed
import com.moneyflow.ui.theme.Gray600
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.util.Formatters
import com.moneyflow.ui.theme.AccentRedText

/**
 * 가족 공유: 누구와 쓰는지(혼자·가족·부부), 구성원, 초대, 함께 보는 범위, 나가기.
 * 초대는 여기 한 곳에서만 한다. 서버가 없으므로 이 휴대폰이 아는 상태만 보여 준다.
 */
@Composable
fun FamilyShareScreen(onBack: () -> Unit, onOpenDrive: () -> Unit, viewModel: FamilyViewModel = hiltViewModel()) {
  val appSettings by viewModel.settings.collectAsStateWithLifecycle()
  val members by viewModel.members.collectAsStateWithLifecycle()
  val busy by viewModel.busy.collectAsStateWithLifecycle()
  var pickedUri by rememberSaveable { mutableStateOf<String?>(null) }
  var suggestedName by rememberSaveable { mutableStateOf("") }
  var error by rememberSaveable { mutableStateOf<String?>(null) }
  var managing by remember { mutableStateOf<FamilyMemberEntity?>(null) }
  var deleting by remember { mutableStateOf<FamilyMemberEntity?>(null) }
  var inviteOpen by rememberSaveable { mutableStateOf(false) }
  var leaveOpen by rememberSaveable { mutableStateOf(false) }
  var showPassword by rememberSaveable { mutableStateOf(false) }
  var widenOpen by rememberSaveable { mutableStateOf(false) }
  var removing by remember { mutableStateOf<FamilyMemberEntity?>(null) }
  val newPassword by viewModel.newPassword.collectAsStateWithLifecycle()
  val context = androidx.compose.ui.platform.LocalContext.current
  val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) pickedUri = uri.toString() }
  LaunchedEffect(viewModel) { viewModel.errors.collect { error = it } }

  val st = appSettings
  val mode = st?.householdModeWith(members.isNotEmpty()) ?: HouseholdMode.SOLO
  val syncOn = st?.familySyncEnabled == true

  SettingsScaffold(title = "가족 공유", onBack = onBack) {
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = TossBlue)

    SettingsSection("누구와 쓰나요") {
      Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        MfSegmented(
          options = HouseholdMode.entries.map { it to it.label },
          selected = mode,
          onSelect = viewModel::setHouseholdMode,
          modifier = Modifier.testTag("family_mode")
        )
        Text(
          when (mode) {
            HouseholdMode.SOLO -> "혼자 쓸 때는 홈에 '가족 초대하기'가 나오지 않아요."
            HouseholdMode.FAMILY -> "가족 각자 기록하고, 가족 탭에서 함께 봐요."
            HouseholdMode.COUPLE -> "부부 각자 기록하고, 가족 탭에서 함께 봐요."
          },
          style = MaterialTheme.typography.bodySmall, color = Gray600, modifier = Modifier.padding(top = 8.dp)
        )
      }
      if (mode == HouseholdMode.COUPLE) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
          Text("홈에서 볼 기준", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
          MfSegmented(
            options = listOf(false to "내 예산", true to "부부 합산"),
            selected = st?.coupleHomeCombined == true,
            onSelect = viewModel::setCoupleHomeCombined,
            modifier = Modifier.padding(top = 8.dp).testTag("family_couple_basis")
          )
          Text(
            "부부 합산을 고르면 홈의 쓴 돈·예산이 불러온 배우자 기록까지 더해서 보여요. 살림 점수는 내 기록 기준이에요.",
            style = MaterialTheme.typography.bodySmall, color = Gray600, modifier = Modifier.padding(top = 8.dp)
          )
        }
      }
    }

    SettingsSection("구성원 ${members.size + 1}명") {
      SettingsItem(
        title = "나" + (st?.familySyncName?.let { " ($it)" } ?: ""),
        subtitle = "이 휴대폰",
        icon = Icons.Filled.FamilyRestroom,
        showChevron = false
      )
      members.forEach { m ->
        SettingsItem(
          title = m.name,
          subtitle = "${Formatters.formatDateTime(m.backupCreatedAt)} 기록까지",
          icon = Icons.Filled.FamilyRestroom,
          onClick = { managing = m }
        )
      }
      SettingsItem(
        title = if (members.isEmpty()) "가족 초대하기" else "+ 가족 더 초대하기",
        subtitle = if (syncOn) "새 휴대폰을 같은 가족 폴더에 연결해요" else "구글 드라이브 공유 폴더로 자동으로 합쳐요",
        icon = Icons.Filled.PersonAdd,
        onClick = { inviteOpen = true },
        modifier = Modifier.testTag("family_invite")
      )
    }

    SettingsSection("함께 보는 범위") {
      Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        val scope = st?.familyShareScope ?: FamilyShareScope.SHARED_ONLY
        Text("보는 범위는 여기에서만 정해요.", style = MaterialTheme.typography.bodySmall, color = Gray600)
        MfSegmented(
          options = FamilyShareScope.entries.map { it to it.label },
          selected = scope,
          onSelect = { picked ->
            if (picked == FamilyShareScope.ALL && scope != FamilyShareScope.ALL) widenOpen = true else viewModel.setShareScope(picked)
          },
          modifier = Modifier.padding(top = 8.dp).testTag("family_scope")
        )
        MfInfoBox(
          com.moneyflow.ui.common.keepWords(when (scope) {
            FamilyShareScope.SHARED_ONLY ->
              "가족에게 보이는 것\n· 생활비로 적은 수입·지출의 금액·카테고리·날짜·메모\n· 저축 목표 이름과 모은 금액\n\n" +
                "올리지 않는 것\n· '내 돈' 내역, 휴지통, 계좌 사이 이체\n· 계좌 이름·잔액·계좌번호, 결제 수단\n· 예산, 고정 거래, 카드 정보\n· 함께한 사람 이름, 받을 돈 표시"
            FamilyShareScope.ALL ->
              "가족에게 보이는 것\n· '내 돈'을 포함한 모든 수입·지출\n· 받을 돈·경조사의 이름과 금액\n· 계좌 이름·잔액, 예산, 고정 거래, 카드 정보 (전체 백업과 같은 내용)\n\n" +
                "올리지 않는 것\n· 휴지통\n· 앱 잠금 비밀번호, 연결 열쇠 같은 설정 (어느 쪽이든 올리지 않아요)"
          } + "\n\n거르는 일은 이 휴대폰에서 올리기 전에 해요. 가족 기록은 보기 전용이라 내 가계부·잔액에는 섞이지 않아요." +
            (st?.familySyncLastUploadAt?.takeIf { it > 0 }?.let { "\n마지막으로 올린 때: ${Formatters.formatDateTime(it)}" } ?: "") +
            // '생활비만' 파일은 전체 백업이 아니다: 휴대폰을 잃어버렸을 때 이 파일만으로는 '내 돈' 기록을 되살릴 수 없다.
            (if (scope == FamilyShareScope.SHARED_ONLY && st?.autoBackupEnabled != true)
              "\n이 파일은 전체 백업이 아니에요. 휴대폰을 잃어버려도 '내 돈' 기록까지 되살리려면 전체 → 백업에서 자동 백업을 켜 두세요." else "")),
          modifier = Modifier.padding(top = 8.dp)
        )
      }
    }

    SettingsSection("연결") {
      if (syncOn) {
        SettingsItem(
          title = "구글 드라이브로 자동 합산 중",
          subtitle = (if (st!!.familySyncLastAt > 0) "마지막 합산 ${Formatters.formatDateTime(st.familySyncLastAt)}" else "곧 첫 합산을 해요") +
            (st.familySyncError?.let { " · ⚠ 확인 필요" } ?: "") + " · 눌러서 지금 합산",
          icon = Icons.Filled.FamilyRestroom,
          enabled = !busy,
          showChevron = false,
          onClick = viewModel::syncNow,
          modifier = Modifier.testTag("family_sync_status")
        )
      }
      SettingsItem(
        title = "구글 드라이브 가족 합산 설정",
        subtitle = if (syncOn) "연결 파일 · 가족 폴더 · 내 이름 · 가족 비밀번호" else "처음 한 번만: 연결 파일 불러오기, 내 이름·가족 비밀번호 정하기",
        icon = Icons.Filled.FamilyRestroom,
        onClick = onOpenDrive,
        modifier = Modifier.testTag("family_sync_open")
      )
      SettingsItem(
        title = "가족 백업 파일 불러오기",
        subtitle = "자동 합산 없이, 가족이 보내 준 백업 파일(.mfbackup)로 합쳐요",
        icon = Icons.Filled.PersonAdd,
        enabled = !busy,
        showChevron = false,
        onClick = { suggestedName = ""; openFile.launch(arrayOf("*/*")) },
        modifier = Modifier.testTag("family_add")
      )
    }

    if (syncOn || members.isNotEmpty()) SettingsSection(null) {
      SettingsItem(
        title = "가족에서 나가기",
        titleColor = AccentRed,
        subtitle = "합산을 끄고 불러온 가족 기록을 지워요. 내 기록은 그대로예요",
        onClick = { leaveOpen = true },
        modifier = Modifier.testTag("family_leave")
      )
    }
  }

  if (inviteOpen) {
    AlertDialog(
      onDismissRequest = { inviteOpen = false },
      title = { Text(if (mode == HouseholdMode.COUPLE) "배우자 초대하기" else "가족 초대하기", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          if (syncOn) {
            "새 가족의 휴대폰에서:\n" +
              "1. 머니플로우를 설치하고 전체 → 가족 공유 → 구글 드라이브 가족 합산 설정을 열어요.\n" +
              "2. 같은 연결 파일을 불러오고, 같은 가족 폴더를 골라요.\n" +
              "3. 자기 이름과 가족 비밀번호를 넣고 '내 가족 파일 만들기'를 눌러요.\n" +
              "가족 비밀번호는 아래 버튼으로 확인해 직접 알려 주세요."
          } else {
            "구글 드라이브 공유 폴더 하나로 가족 기록을 자동으로 합쳐요. 먼저 이 휴대폰에서 연결을 마친 뒤, 같은 방법으로 가족 휴대폰을 연결해요."
          }
        )
      },
      confirmButton = {
        if (syncOn) TextButton(onClick = { inviteOpen = false; showPassword = true }) { Text("가족 비밀번호 보기", fontWeight = FontWeight.Bold) }
        else TextButton(onClick = { inviteOpen = false; onOpenDrive() }) { Text("연결 시작하기", fontWeight = FontWeight.Bold) }
      },
      dismissButton = { TextButton(onClick = { inviteOpen = false }) { Text("닫기") } }
    )
  }
  if (showPassword) SavedPasswordDialog(SavedPassword.FAMILY, onDismiss = { showPassword = false })
  if (leaveOpen) {
    AlertDialog(
      onDismissRequest = { leaveOpen = false },
      title = { Text("가족에서 나갈까요?", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          "• 이 휴대폰에서 가족 자동 합산을 끄고, 불러온 가족 기록을 지워요.\n" +
            "• 내 기록은 이 휴대폰에 그대로 남아요.\n" +
            (if (syncOn) "• '내 파일도 지우기'는 폴더의 내 가족 파일 삭제를 시도해요. 앱이 지울 수 없는 파일이면 폴더를 만든 사람이 드라이브에서 지워야 해요." else "")
        )
      },
      confirmButton = {
        Column {
          if (syncOn) TextButton(onClick = { leaveOpen = false; viewModel.leave(deleteMyFile = true) }, modifier = Modifier.testTag("family_leave_delete")) {
            Text("나가고 내 파일도 지우기", color = AccentRedText, fontWeight = FontWeight.Bold)
          }
          TextButton(onClick = { leaveOpen = false; viewModel.leave(deleteMyFile = false) }, modifier = Modifier.testTag("family_leave_confirm")) {
            Text("나가기", color = AccentRedText, fontWeight = FontWeight.Bold)
          }
        }
      },
      dismissButton = { TextButton(onClick = { leaveOpen = false }) { Text("닫기") } }
    )
  }
  if (widenOpen) {
    ConfirmDialog(
      title = "'모두 함께'로 넓힐까요?",
      message = "다음 합산부터 '내 돈' 내역, 받을 돈·경조사의 사람 이름·금액, 계좌 이름·잔액·예산까지 가족이 보게 돼요. 이미 받아 간 파일은 되돌릴 수 없어요.",
      confirmLabel = "모두 함께 보기",
      onConfirm = { widenOpen = false; viewModel.setShareScope(FamilyShareScope.ALL) },
      onDismiss = { widenOpen = false }
    )
  }
  removing?.let { m ->
    ConfirmDialog(
      title = "${m.name}님을 내보낼까요?",
      message = "가족 비밀번호를 새로 만들어 내 파일을 다시 올리고, ${m.name}님의 기록을 이 휴대폰에서 지워요.\n\n" +
        "${m.name}님은 폴더의 파일 목록은 볼 수 있지만 새 비밀번호 없이는 내용을 못 열어요. 이미 받아 간 예전 기록은 되돌릴 수 없어요.\n\n" +
        "남은 가족에게 새 비밀번호를 알려 줘야 계속 합산돼요.",
      confirmLabel = "내보내기",
      onConfirm = { removing = null; viewModel.removeMember(m) },
      onDismiss = { removing = null }
    )
  }
  newPassword?.let { pw ->
    AlertDialog(
      onDismissRequest = viewModel::dismissNewPassword,
      title = { Text("새 가족 비밀번호", fontWeight = FontWeight.Bold) },
      text = {
        Column {
          Text(pw, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("family_new_password"))
          Text(
            "남은 가족에게 새 비밀번호 전달하기:\n" +
              "1. 아래 '보내기'로 남은 가족에게만 보내요.\n" +
              "2. 가족은 전체 → 가족 공유 → 구글 드라이브 가족 합산 설정에서 가족 비밀번호를 새 것으로 바꿔요.\n" +
              "3. 폴더를 만든 사람에게 내보낸 사람의 가족 파일을 드라이브에서 지워 달라고 해요.\n" +
              "이 비밀번호는 '구글 드라이브 가족 합산 설정'에서 다시 볼 수 있어요.",
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp)
          )
        }
      },
      confirmButton = {
        TextButton(onClick = {
          val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_TEXT, "머니플로우 새 가족 비밀번호: $pw\n전체 → 가족 공유 → 구글 드라이브 가족 합산 설정에서 바꿔 주세요.")
          }
          runCatching { context.startActivity(android.content.Intent.createChooser(send, "새 가족 비밀번호 보내기")) }
        }) { Text("보내기", fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        Row {
          TextButton(onClick = {
            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("가족 비밀번호", pw))
          }) { Text("복사") }
          TextButton(onClick = viewModel::dismissNewPassword) { Text("닫기") }
        }
      }
    )
  }
  pickedUri?.let { uri ->
    FamilyImportDialog(
      initialName = suggestedName,
      onDismiss = { pickedUri = null },
      onSubmit = { pw, name -> pickedUri = null; viewModel.import(Uri.parse(uri), pw, name) }
    )
  }
  managing?.let { m ->
    AlertDialog(
      onDismissRequest = { managing = null },
      title = { Text(m.name, fontWeight = FontWeight.Bold) },
      text = { Text("${Formatters.formatDateTime(m.backupCreatedAt)}에 만든 백업을 보고 있어요. 새 백업 파일을 받았다면 바꿔 주세요.") },
      confirmButton = {
        TextButton(onClick = { managing = null; suggestedName = m.name; openFile.launch(arrayOf("*/*")) }) { Text("새 백업으로 바꾸기", fontWeight = FontWeight.Bold) }
      },
      dismissButton = {
        Row {
          if (syncOn) TextButton(onClick = { managing = null; removing = m }, modifier = Modifier.testTag("family_remove_member")) { Text("내보내기", color = AccentRedText) }
          TextButton(onClick = { managing = null; deleting = m }) { Text("기록 지우기", color = AccentRedText) }
        }
      }
    )
  }
  deleting?.let { m ->
    ConfirmDialog(
      title = "${m.name}님의 기록을 지울까요?",
      message = "이 휴대폰에 불러온 가족 기록만 지워져요. 가족의 휴대폰에는 영향이 없어요.",
      confirmLabel = "지우기",
      onConfirm = { deleting = null; viewModel.delete(m) },
      onDismiss = { deleting = null }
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
