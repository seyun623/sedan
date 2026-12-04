package com.moneyflow.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneyflow.data.repository.BackupRepository
import com.moneyflow.ui.common.ConfirmDialog
import com.moneyflow.ui.theme.AccentRed
import com.moneyflow.ui.theme.Gray600
import com.moneyflow.ui.theme.TossBlue
import com.moneyflow.util.Formatters
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import com.moneyflow.ui.theme.AccentRedText

private enum class PasswordPurpose { SAVE, SHARE, OPEN, AUTO, AUTO_DRIVE }

/** Create an encrypted backup file and restore from one. */
@Composable
fun BackupScreen(
  onBack: () -> Unit,
  onRestored: () -> Unit = onBack,
  viewModel: BackupViewModel = hiltViewModel()
) {
  val context = LocalContext.current
  val lastBackupAt by viewModel.lastBackupAt.collectAsStateWithLifecycle()
  val busy by viewModel.busy.collectAsStateWithLifecycle()
  val pending by viewModel.pendingRestore.collectAsStateWithLifecycle()
  val auto by viewModel.autoState.collectAsStateWithLifecycle()
  var confirmAutoOff by rememberSaveable { mutableStateOf(false) }

  var passwordPurpose by rememberSaveable { mutableStateOf<PasswordPurpose?>(null) }
  var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
  // Kept only in memory between the password dialog and the file picker result.
  var heldPassword by remember { mutableStateOf<String?>(null) }
  var openedUri by rememberSaveable { mutableStateOf<String?>(null) }
  var confirmRestore by rememberSaveable { mutableStateOf(false) }

  val fileName = remember { "moneyflow-backup-${LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)}.${BackupRepository.FILE_EXTENSION}" }

  val saveToGoogle = rememberGooglePasswordSaver()
  val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
    val pw = heldPassword
    heldPassword = null
    if (uri == null) return@rememberLauncherForActivityResult
    if (pw == null) { errorMessage = "다시 시도해 주세요."; return@rememberLauncherForActivityResult }
    viewModel.saveBackup(uri, pw)
  }
  val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
    val pw = heldPassword
    heldPassword = null
    if (uri == null) return@rememberLauncherForActivityResult
    if (pw == null) { errorMessage = "다시 시도해 주세요."; return@rememberLauncherForActivityResult }
    viewModel.enableAutoBackup(uri, pw, intervalDays = 7)
    saveToGoogle(com.moneyflow.util.GooglePasswords.BACKUP, pw)
  }
  val createDriveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
    val pw = heldPassword
    heldPassword = null
    if (uri == null) return@rememberLauncherForActivityResult
    if (pw == null) { errorMessage = "다시 시도해 주세요."; return@rememberLauncherForActivityResult }
    viewModel.enableDriveAutoBackup(uri, pw)
    saveToGoogle(com.moneyflow.util.GooglePasswords.BACKUP, pw)
  }
  val openDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      openedUri = uri.toString()
      passwordPurpose = PasswordPurpose.OPEN
    }
  }

  LaunchedEffect(viewModel) {
    viewModel.events.collect { e ->
      when (e) {
        is BackupEvent.Error -> errorMessage = e.message
        is BackupEvent.Share -> {
          val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", e.file)
          val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
          }
          context.startActivity(Intent.createChooser(send, "백업 파일 보내기"))
        }
        BackupEvent.Restored -> onRestored()
      }
    }
  }

  SettingsScaffold(title = "백업 및 복원", onBack = onBack) {
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = TossBlue)

    SettingsSection("백업") {
      Text(
        text = if (lastBackupAt > 0) "마지막 백업: ${Formatters.formatDateTime(lastBackupAt)}" else "아직 백업한 적이 없어요",
        style = MaterialTheme.typography.bodyMedium,
        color = Gray600,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
      )
      Text(
        text = "🔒 백업 파일은 비밀번호로 잠겨 있어요. 비밀번호 없이는 아무도 열 수 없어요.",
        style = MaterialTheme.typography.bodyMedium,
        color = Gray600,
        modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp).testTag("backup_locked_note")
      )
      SettingsItem(
        title = "백업 파일로 저장",
        subtitle = "휴대폰 저장공간이나 구글 드라이브에 저장해요",
        icon = Icons.Filled.SaveAlt,
        enabled = !busy,
        showChevron = false,
        onClick = { passwordPurpose = PasswordPurpose.SAVE },
        modifier = Modifier.testTag("backup_save")
      )
      SettingsItem(
        title = "백업 파일 보내기",
        subtitle = "카카오톡 '나에게 보내기', 메일 등으로 보내요",
        icon = Icons.AutoMirrored.Filled.Send,
        enabled = !busy,
        showChevron = false,
        onClick = { passwordPurpose = PasswordPurpose.SHARE },
        modifier = Modifier.testTag("backup_share")
      )
    }

    SettingsSection("자동 백업") {
      SettingsSwitchItem(
        title = "자동 백업",
        subtitle = if (auto.enabled && auto.toDrive) "${auto.folderName}에 ${if (auto.intervalDays == 1) "매일" else "매주"} 덮어써요 (이전 내용은 드라이브 '버전 관리'에 남아요)"
          else if (auto.enabled) "${auto.folderName ?: "선택한 폴더"}에 ${if (auto.intervalDays == 1) "매일" else "매주"} 저장해요 (최근 ${com.moneyflow.data.repository.AutoBackupRepository.KEEP}개 보관)"
          else "휴대폰 안의 고른 폴더에 백업 파일을 자동으로 저장해요",
        icon = Icons.Filled.Backup,
        checked = auto.enabled,
        enabled = !busy,
        onCheckedChange = { on -> if (on) passwordPurpose = PasswordPurpose.AUTO else confirmAutoOff = true },
        modifier = Modifier.testTag("auto_backup_switch")
      )
      if (auto.driveReady || auto.toDrive) {
        Text(
          BACKUP_FOLDER_NOTICE,
          style = MaterialTheme.typography.bodySmall, color = Gray600,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag("backup_folder_notice")
        )
      }
      if (auto.enabled && auto.sameAsFamilyPassword) {
        Text(
          "⚠ 자동 백업 비밀번호가 가족 비밀번호와 같아요. 가족도 백업 파일을 열 수 있어요. 자동 백업을 껐다가 다른 비밀번호로 다시 켜 주세요.",
          style = MaterialTheme.typography.bodySmall, color = AccentRedText,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).testTag("backup_same_as_family")
        )
      }
      if (!auto.enabled) {
        SettingsItem(
          title = "구글 드라이브에 자동 백업",
          subtitle = if (auto.driveReady) "'${auto.driveFolderName}' 폴더의 백업 파일 하나를 봇이 매일 새로 덮어써요"
            else "먼저 설정 → 가족 → 구글 드라이브 · 가족 합산에서 봇과 폴더를 연결해 주세요",
          icon = Icons.Filled.Backup,
          enabled = !busy && auto.driveReady,
          showChevron = false,
          onClick = { passwordPurpose = PasswordPurpose.AUTO_DRIVE },
          modifier = Modifier.testTag("auto_backup_drive")
        )
      }
      if (auto.enabled) {
        Text(
          buildString {
            append(if (auto.lastAt > 0) "마지막 자동 백업: ${Formatters.formatDateTime(auto.lastAt)}" else "아직 자동 백업 전이에요")
          },
          style = MaterialTheme.typography.bodySmall, color = Gray600,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        auto.error?.let {
          Text("⚠ $it", style = MaterialTheme.typography.bodySmall, color = AccentRedText, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        listOf(1 to "매일", 7 to "매주").forEach { (days, label) ->
          SettingsRadioItem(title = "$label 백업", selected = auto.intervalDays == days, onSelect = { viewModel.setAutoBackupInterval(days) })
        }
        var showPassword by rememberSaveable { mutableStateOf(false) }
        SettingsItem(
          title = "자동 백업 비밀번호 보기",
          subtitle = "잊었을 때: 앱 잠금을 확인한 뒤 보여 드려요",
          icon = Icons.Filled.Backup,
          showChevron = false,
          onClick = { showPassword = true },
          modifier = Modifier.testTag("auto_backup_show_password")
        )
        if (showPassword) SavedPasswordDialog(SavedPassword.AUTO_BACKUP, onDismiss = { showPassword = false })
        SettingsItem(
          title = "지금 자동 백업",
          subtitle = if (auto.toDrive) "드라이브 백업 파일을 바로 덮어써요" else "자동 백업 폴더에 바로 저장해요",
          icon = Icons.Filled.SaveAlt,
          enabled = !busy,
          showChevron = false,
          onClick = viewModel::autoBackupNow
        )
      }
    }

    SettingsSection("복원") {
      SettingsItem(
        title = "백업 파일 불러오기",
        subtitle = "지금 있는 기록은 모두 백업 내용으로 바뀌어요",
        icon = Icons.Filled.Restore,
        enabled = !busy,
        showChevron = false,
        onClick = { openDocument.launch(arrayOf("*/*")) },
        modifier = Modifier.testTag("backup_restore")
      )
      val preRestoreAt by viewModel.preRestoreAt.collectAsStateWithLifecycle()
      var confirmUndo by rememberSaveable { mutableStateOf(false) }
      if (preRestoreAt > 0) {
        SettingsItem(
          title = "복원 전으로 되돌리기",
          subtitle = "${Formatters.formatDateTime(preRestoreAt)}에 복원하기 직전 기록으로 돌아가요",
          icon = Icons.Filled.Restore,
          enabled = !busy,
          showChevron = false,
          onClick = { confirmUndo = true },
          modifier = Modifier.testTag("backup_undo_restore")
        )
      }
      if (confirmUndo) {
        ConfirmDialog(
          title = "복원 전으로 되돌릴까요?",
          message = "지금 기록이 복원하기 직전의 기록으로 바뀌어요. 복원한 뒤에 적은 내역은 사라져요.",
          confirmLabel = "되돌리기",
          onConfirm = { confirmUndo = false; viewModel.undoRestore() },
          onDismiss = { confirmUndo = false }
        )
      }
    }

    SettingsSection("알아 두세요") {
      Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        listOf(
          "백업 파일은 비밀번호로 암호화돼요. 비밀번호를 잊으면 아무도 열 수 없어요.",
          "계좌, 거래, 예산, 저축 목표, 고정 거래가 모두 들어가요. 앱 잠금 PIN과 화면 설정은 들어가지 않아요.",
          "휴대폰을 바꾸거나 초기화하기 전에 꼭 백업해 두세요. 앱을 지우면 기록도 함께 지워져요.",
          "자동 백업은 휴대폰 안 보안 영역에 백업 비밀번호를 암호화해 두고 정해진 주기에 저장해요.",
          "구글 드라이브 자동 백업은 공유 폴더의 파일 하나를 봇이 덮어써요. 예전 백업은 드라이브에서 그 파일 → ⋮ → 파일 정보 → 버전 관리에서 받을 수 있어요(약 30일 보관). 가족 폴더에 있지만 백업 비밀번호를 모르면 아무도 열 수 없어요.",
          "2주 넘게 백업하지 않으면 알려 드려요. (설정 → 알림에서 끌 수 있어요)"
        ).forEach {
          Text("• $it", style = MaterialTheme.typography.bodySmall, color = Gray600, modifier = Modifier.padding(vertical = 3.dp))
        }
      }
    }
  }

  passwordPurpose?.let { purpose ->
    BackupPasswordDialog(
      confirm = purpose != PasswordPurpose.OPEN,
      note = when (purpose) {
        PasswordPurpose.AUTO -> "다음 화면에서 백업 파일을 저장할 휴대폰 안 폴더를 골라 주세요. (구글 드라이브는 '구글 드라이브에 자동 백업'으로 켜 주세요)"
        PasswordPurpose.AUTO_DRIVE -> "다음 저장 화면에서 왼쪽 메뉴(☰) → 드라이브 → '${auto.driveFolderName ?: "머니플로우 가족"}' 폴더를 골라 저장해 주세요. 이 파일을 봇이 계속 덮어써요. 백업 비밀번호는 가족 비밀번호와 따로예요. 꼭 적어 두세요."
        else -> null
      },
      checkFamily = if (purpose == PasswordPurpose.AUTO || purpose == PasswordPurpose.AUTO_DRIVE) viewModel::isFamilyPassword else null,
      onDismiss = { passwordPurpose = null; openedUri = null },
      onSubmit = { pw ->
        passwordPurpose = null
        when (purpose) {
          PasswordPurpose.SAVE -> { heldPassword = pw; createDocument.launch(fileName) }
          PasswordPurpose.SHARE -> viewModel.shareBackup(pw, fileName)
          PasswordPurpose.OPEN -> openedUri?.let { viewModel.openBackup(android.net.Uri.parse(it), pw) }
          PasswordPurpose.AUTO -> { heldPassword = pw; pickFolder.launch(null) }
          PasswordPurpose.AUTO_DRIVE -> { heldPassword = pw; createDriveFile.launch(auto.driveFileName) }
        }
      }
    )
  }

  if (confirmAutoOff) {
    ConfirmDialog(
      title = "자동 백업을 끌까요?",
      message = "이미 저장된 백업 파일은 지워지지 않아요.",
      confirmLabel = "끄기",
      onConfirm = { confirmAutoOff = false; viewModel.disableAutoBackup() },
      onDismiss = { confirmAutoOff = false }
    )
  }

  val restoreOwner by viewModel.pendingRestoreOwner.collectAsStateWithLifecycle()
  pending?.let { content ->
    val s = content.summary
    if (!confirmRestore) {
      AlertDialog(
        onDismissRequest = viewModel::cancelRestore,
        title = { Text("백업 내용 확인", fontWeight = FontWeight.Bold) },
        text = {
          Column {
            Text("만든 날짜: ${Formatters.formatDateTime(s.createdAt)}")
            Text("계좌 ${s.accountCount}개 · 거래 ${s.transactionCount}건")
            Text("저축 목표 ${s.goalCount}개 · 고정 거래 ${s.recurringCount}개")
            Text(
              "바뀌는 것: 이 휴대폰의 계좌·거래·목표·고정 거래가 모두 이 백업 내용으로 바뀌어요.",
              style = MaterialTheme.typography.bodyMedium,
              modifier = Modifier.padding(top = 8.dp)
            )
            Text(
              "되돌리기: 복원 직전 기록을 따로 저장해 두어요. 백업 화면의 '복원 전으로 되돌리기'로 돌아갈 수 있어요.",
              style = MaterialTheme.typography.bodyMedium,
              color = Gray600,
              modifier = Modifier.padding(top = 4.dp).testTag("restore_undo_note")
            )
            restoreOwner?.let { owner ->
              Text(
                "⚠ 이 파일은 가족 '$owner'님의 휴대폰에서 만든 백업이에요. 복원하면 이 휴대폰의 기록이 $owner 님의 기록으로 바뀌어요. 가족 기록을 보려는 거라면 '가족 가계부 보기'를 써 주세요.",
                color = com.moneyflow.ui.theme.AccentRedText, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp).testTag("restore_other_person_warning")
              )
            }
          }
        },
        confirmButton = { TextButton(onClick = { confirmRestore = true }) { Text("복원하기", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = viewModel::cancelRestore) { Text("취소") } }
      )
    } else {
      ConfirmDialog(
        title = "지금 기록을 바꿀까요?",
        message = "이 휴대폰에 있는 계좌와 거래 기록이 모두 백업 내용으로 바뀌어요. 바꾸기 직전 기록은 따로 저장해 두니, 잘못 골랐다면 '복원 전으로 되돌리기'로 돌아갈 수 있어요.",
        confirmLabel = "바꾸기",
        onConfirm = { confirmRestore = false; viewModel.confirmRestore() },
        onDismiss = { confirmRestore = false; viewModel.cancelRestore() }
      )
    }
  }

  errorMessage?.let { msg ->
    AlertDialog(
      onDismissRequest = { errorMessage = null },
      title = { Text("하지 못했어요", fontWeight = FontWeight.Bold) },
      text = { Text(msg) },
      confirmButton = { TextButton(onClick = { errorMessage = null }) { Text("확인") } }
    )
  }
}

@Composable
private fun BackupPasswordDialog(
  confirm: Boolean,
  note: String? = null,
  checkFamily: (suspend (String) -> Boolean)? = null,
  onDismiss: () -> Unit,
  onSubmit: (String) -> Unit
) {
  var pw by remember { mutableStateOf("") }
  var pw2 by remember { mutableStateOf("") }
  // New passwords need 8+ characters (files may sit in Drive); older backups open with whatever they used.
  val tooShort = if (confirm) pw.length < MIN_PASSWORD else pw.isEmpty()
  val mismatch = confirm && pw2.isNotEmpty() && pw != pw2
  val canSubmit = !tooShort && (!confirm || pw == pw2)
  val sameAsFamily by androidx.compose.runtime.produceState(false, pw, checkFamily) {
    value = if (checkFamily != null && pw.isNotEmpty()) checkFamily(pw) else false
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (confirm) "백업 비밀번호 정하기" else "백업 비밀번호 입력", fontWeight = FontWeight.Bold) },
    text = {
      Column {
        if (confirm) {
          Text("복원할 때 이 비밀번호가 필요해요. 직접 저장하는 백업 파일의 비밀번호는 잊으면 찾을 수 없어요. (자동 백업 비밀번호는 구글 비밀번호 관리자에 저장할 수 있어요)", style = MaterialTheme.typography.bodySmall, color = AccentRedText)
          note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Gray600, modifier = Modifier.padding(top = 4.dp)) }
          Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(
          value = pw,
          onValueChange = { pw = it },
          label = { Text(if (confirm) "비밀번호 (${MIN_PASSWORD}자 이상)" else "비밀번호") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          modifier = Modifier.fillMaxWidth().testTag("backup_password")
        )
        if (sameAsFamily) Text(
          BACKUP_SAME_AS_FAMILY,
          style = MaterialTheme.typography.bodySmall, color = AccentRedText,
          modifier = Modifier.padding(top = 4.dp).testTag("backup_same_as_family_hint")
        )
        if (!confirm) GooglePasswordFetchButton(onPassword = { pw = it })
        if (confirm) {
          Spacer(Modifier.height(8.dp))
          OutlinedTextField(
            value = pw2,
            onValueChange = { pw2 = it },
            label = { Text("비밀번호 확인") },
            singleLine = true,
            isError = mismatch,
            supportingText = if (mismatch) { { Text("비밀번호가 서로 달라요") } } else null,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth().testTag("backup_password_confirm")
          )
        }
      }
    },
    confirmButton = {
      TextButton(onClick = { onSubmit(pw) }, enabled = canSubmit) { Text("확인", fontWeight = FontWeight.Bold) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
  )
}

private const val MIN_PASSWORD = 8

/** 백업 파일이 가족 폴더에 있다는 안내 (사장님 승인 문구). */
internal const val BACKUP_FOLDER_NOTICE = "백업 파일은 가족 폴더에 저장돼요. 가족 비밀번호와 다른 비밀번호를 쓰면 가족도 열 수 없어요."
internal const val BACKUP_SAME_AS_FAMILY = "⚠ 가족 비밀번호와 같아요. 가족도 이 백업 파일을 열 수 있어요. 다른 비밀번호를 쓰는 걸 권해요."
