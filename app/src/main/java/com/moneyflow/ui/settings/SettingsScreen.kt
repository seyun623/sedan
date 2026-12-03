package com.moneyflow.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Science
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.moneyflow.ui.theme.TossBlue
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moneyflow.BuildConfig
import com.moneyflow.data.repository.ThemeMode
import com.moneyflow.util.CsvExportHelper
import com.moneyflow.util.Formatters
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
  onBack: (() -> Unit)?,
  onOpenSecurity: () -> Unit,
  onOpenAutoCapture: () -> Unit,
  onOpenBackup: () -> Unit = {},
  onOpenAi: () -> Unit = {},
  onOpenCardImport: () -> Unit = {},
  onOpenReleaseHistory: () -> Unit = {},
  onOpenRules: () -> Unit = {},
  onOpenFamily: () -> Unit = {},
  onOpenDrive: () -> Unit = {},
  onOpenCleanup: () -> Unit = {},
  onOpenReport: () -> Unit = {},
  onOpenFeatureCheck: () -> Unit = {},
  onOpenFamilyShare: () -> Unit = onOpenFamily,
  onOpenPrivacy: () -> Unit = {},
  onOpenTrash: () -> Unit = {},
  onOpenAccounts: () -> Unit = {},
  onOpenTitles: () -> Unit = {},
  onOpenLedgers: (String) -> Unit = {},
  viewModel: SettingsViewModel = hiltViewModel()
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val settings = state.settings
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var exporting by remember { mutableStateOf(false) }
  /** 버전을 7번 누르면 '새 기능 확인하기'(점검용)가 보인다. */
  var devTaps by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(0) }

  SettingsScaffold(title = "전체", onBack = onBack) {
    SettingsSection("연결") {
      SettingsItem(
        title = "계좌·카드",
        subtitle = "${state.accounts.size}개 · 잔액과 카드 실적은 홈에서 봐요",
        icon = Icons.Filled.CreditCard,
        onClick = onOpenAccounts,
        modifier = Modifier.testTag("settings_accounts")
      )
      SettingsItem(
        title = "카드사에서 가져오기",
        subtitle = "카드사 홈페이지에 로그인해 이용내역·실적을 불러와요",
        icon = Icons.Filled.CreditCard,
        onClick = onOpenCardImport,
        modifier = Modifier.testTag("settings_card_import")
      )
      if (com.moneyflow.BuildConfig.AUTO_CAPTURE_AVAILABLE) {
      // Saved switches alone can say "사용 중" while Android has taken the access away: check it too.
      val access = androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
      val on = listOfNotNull(
        "알림".takeIf { settings.notificationCaptureEnabled && access },
        "문자".takeIf { settings.smsCaptureEnabled }
      )
      SettingsItem(
        title = "결제 자동 기록",
        subtitle = when {
          settings.notificationCaptureEnabled && !access -> "⚠ 알림 접근 권한이 꺼져 있어요. 눌러서 점검해 주세요"
          on.isEmpty() -> "꺼져 있어요"
          else -> "${on.joinToString(", ")} 자동 기록 사용 중"
        },
        icon = Icons.Filled.NotificationsActive,
        onClick = onOpenAutoCapture,
        modifier = Modifier.testTag("settings_auto_capture")
      )
      }
    }

    SettingsSection("함께 쓰기") {
      SettingsItem(
        title = "가족 공유",
        subtitle = "${settings.householdModeWith(state.familyMembers > 0).label} · 구성원 ${state.familyMembers + 1}명 · 초대 · 함께 보는 범위",
        icon = Icons.Filled.FamilyRestroom,
        onClick = onOpenFamilyShare,
        modifier = Modifier.testTag("settings_family")
      )
    }

    SettingsSection("기록 도구") {
      // 3.5: 가족·부부 모드는 가족 탭의 받을 돈·경조사 칸에서, 혼자 모드는 여기서 장부를 연다.
      if (settings.householdModeWith(state.familyMembers > 0) == com.moneyflow.data.repository.HouseholdMode.SOLO) {
        SettingsItem(
          title = "받을 돈 장부",
          subtitle = "더치페이·빌려준 돈을 사람별로 모아 '받았어요'로 표시해요",
          icon = Icons.Filled.FamilyRestroom,
          onClick = { onOpenLedgers("DEBTS") },
          modifier = Modifier.testTag("settings_ledger_debts")
        )
        SettingsItem(
          title = "경조사 장부",
          subtitle = "보낸 돈·받은 돈을 해마다 모아 봐요",
          icon = Icons.Filled.FamilyRestroom,
          onClick = { onOpenLedgers("EVENTS") },
          modifier = Modifier.testTag("settings_ledger_events")
        )
      }
      val receiptContext = androidx.compose.ui.platform.LocalContext.current
      val photoPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
      ) { granted ->
        if (granted[com.moneyflow.work.ReceiptWatchWorker.PERMISSION] == true) viewModel.setReceiptAuto(receiptContext, true)
        else android.widget.Toast.makeText(receiptContext, "사진 권한을 '모두 허용'으로 해야 새 영수증 사진을 알아볼 수 있어요.", android.widget.Toast.LENGTH_LONG).show()
      }
      SettingsSwitchItem(
        title = "영수증 자동 인식",
        subtitle = "카메라로 영수증을 찍으면 휴대폰 안에서 읽어, 이미 기록된 카드 결제에 품목을 붙이거나 '확인하고 저장' 알림을 보내요. 다른 사진은 건너뛰어요",
        icon = Icons.Filled.NotificationsActive,
        checked = settings.receiptAutoEnabled,
        onCheckedChange = { on ->
          if (on && !com.moneyflow.work.ReceiptWatchWorker.hasPhotoAccess(receiptContext)) {
            photoPermission.launch(
              (listOf(com.moneyflow.work.ReceiptWatchWorker.PERMISSION) +
                if (android.os.Build.VERSION.SDK_INT >= 33) listOf(android.Manifest.permission.POST_NOTIFICATIONS) else emptyList()).toTypedArray()
            )
          } else viewModel.setReceiptAuto(receiptContext, on)
        },
        modifier = Modifier.testTag("settings_receipt_auto")
      )
      SettingsItem(
        title = "자동 분류 규칙",
        subtitle = "가맹점별 카테고리 지정, 기록하지 않을 알림 정하기",
        icon = Icons.Filled.CreditCard,
        onClick = onOpenRules,
        modifier = Modifier.testTag("settings_rules")
      )
      SettingsItem(
        title = "거래 정리",
        subtitle = "중복 의심 거래 찾기, '기타' 거래 한꺼번에 분류",
        icon = Icons.Filled.CreditCard,
        onClick = onOpenCleanup,
        modifier = Modifier.testTag("settings_cleanup")
      )
      SettingsSwitchItem(
        title = "할부 결제 나눠 기록",
        subtitle = "자동 기록·카드사 가져오기에서 할부 결제를 개월 수만큼 매달 지출로 나눠요",
        icon = Icons.Filled.CreditCard,
        checked = settings.splitInstallments,
        onCheckedChange = viewModel::setSplitInstallments,
        modifier = Modifier.testTag("settings_split_installments")
      )
      SettingsItem(
        title = "전체 거래 CSV 내보내기",
        subtitle = if (exporting) "내보내는 중…" else "엑셀에서 열 수 있는 파일로 공유해요",
        icon = Icons.Filled.FileDownload,
        enabled = !exporting,
        showChevron = false,
        onClick = {
          exporting = true
          scope.launch {
            try {
              val txs = viewModel.allTransactions()
              CsvExportHelper.exportTransactionsToCsv(context, txs, "전체")
            } finally {
              exporting = false
            }
          }
        },
        modifier = Modifier.testTag("settings_export_csv")
      )
      if (state.canLoadSampleData) {
        SettingsItem(
          title = "샘플 데이터 불러오기",
          subtitle = "예시 계좌와 거래로 앱을 둘러볼 수 있어요",
          icon = Icons.Filled.Science,
          showChevron = false,
          onClick = viewModel::loadSampleData,
          modifier = Modifier.testTag("settings_load_sample")
        )
      }
    }


    SettingsSection("설정") {
      val lastBackup = state.settings.lastBackupAt
      SettingsItem(
        title = "백업 및 복원",
        subtitle = if (lastBackup > 0) "마지막 백업 ${Formatters.formatFullDate(lastBackup)}" else "아직 백업한 적이 없어요",
        icon = Icons.Filled.Backup,
        onClick = onOpenBackup,
        modifier = Modifier.testTag("settings_backup")
      )
      SettingsItem(
        title = "앱 잠금 및 보안",
        subtitle = when {
          settings.usesDeviceLock -> "휴대폰 잠금으로 여는 중"
          settings.isLockEnabled -> if (settings.biometricEnabled) "PIN · 생체 인증 사용 중" else "PIN 잠금 사용 중"
          else -> "잠금이 꺼져 있어요"
        },
        icon = Icons.Filled.Lock,
        onClick = onOpenSecurity,
        modifier = Modifier.testTag("settings_security")
      )
      SettingsItem(
        title = "AI 카테고리 추천",
        subtitle = when {
          settings.isAiReady -> "사용 중 · ${settings.aiModel}"
          settings.hasAiKey -> "API 키 등록됨 · 꺼져 있어요"
          else -> "내 Gemini API 키를 등록해서 사용해요"
        },
        icon = Icons.Filled.AutoAwesome,
        onClick = onOpenAi,
        modifier = Modifier.testTag("settings_ai")
      )
    }

    SettingsSection("알림") {
      var alertsOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
      val alertsOn = listOf(
        settings.cardAlertsEnabled, settings.budgetAlertsEnabled, settings.monthlySummaryEnabled,
        settings.weeklyReportEnabled, settings.billRemindersEnabled, settings.backupReminderEnabled
      ).count { it }
      SettingsItem(
        title = "알림 설정 (${alertsOn}/6 켜짐)",
        subtitle = if (alertsOpen) "아래에서 알림마다 켜고 끌 수 있어요" else "카드 실적, 예산, 지난달 요약, 주간 리포트, 결제일, 백업",
        icon = Icons.Filled.NotificationsActive,
        trailing = if (alertsOpen) "접기 ▲" else "펼치기 ▼",
        trailingColor = TossBlue,
        showChevron = false,
        onClick = { alertsOpen = !alertsOpen },
        modifier = Modifier.testTag("settings_alerts_toggle")
      )
      if (alertsOpen) {
        val context = androidx.compose.ui.platform.LocalContext.current
        val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
          androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { granted -> viewModel.setCardAlertsEnabled(granted) }
        SettingsSwitchItem(
          title = "카드 실적·혜택 알림",
          subtitle = "실적 기간이 5일 남았는데 모자랄 때, 혜택 한도를 다 썼을 때 알려 드려요",
          icon = Icons.Filled.NotificationsActive,
          checked = settings.cardAlertsEnabled,
          onCheckedChange = { on ->
            if (on && android.os.Build.VERSION.SDK_INT >= 33 &&
              androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
              android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
              permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else {
              viewModel.setCardAlertsEnabled(on)
            }
          },
          modifier = Modifier.testTag("settings_card_alerts")
        )
        val budgetPermission = androidx.activity.compose.rememberLauncherForActivityResult(
          androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { granted -> if (granted) viewModel.setBudgetAlerts(true) }
        val summaryPermission = androidx.activity.compose.rememberLauncherForActivityResult(
          androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { granted -> if (granted) viewModel.setMonthlySummary(true) }
        val needsPermission = {
          android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        SettingsSwitchItem(
          title = "예산 알림",
          subtitle = "이번 달 예산의 80%, 100%를 넘을 때와 카테고리 예산을 넘을 때 알려 드려요",
          icon = Icons.Filled.NotificationsActive,
          checked = settings.budgetAlertsEnabled,
          onCheckedChange = { on ->
            if (on && needsPermission()) budgetPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS) else viewModel.setBudgetAlerts(on)
          },
          modifier = Modifier.testTag("settings_budget_alerts")
        )
        SettingsSwitchItem(
          title = "매월 1일 지난달 요약",
          subtitle = "지난달 지출·수입, 예산 대비, 가장 많이 쓴 곳을 알려 드려요",
          icon = Icons.Filled.NotificationsActive,
          checked = settings.monthlySummaryEnabled,
          onCheckedChange = { on ->
            if (on && needsPermission()) summaryPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS) else viewModel.setMonthlySummary(on)
          },
          modifier = Modifier.testTag("settings_monthly_summary")
        )
        val weeklyPermission = androidx.activity.compose.rememberLauncherForActivityResult(
          androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { granted -> if (granted) viewModel.setWeeklyReport(true) }
        SettingsSwitchItem(
          title = "매주 월요일 주간 소비 리포트",
          subtitle = "지난주 쓴 돈을 최근 4주 평균과 비교하고, 가장 많이 쓴 곳과 가장 큰 지출을 알려 드려요",
          icon = Icons.Filled.NotificationsActive,
          checked = settings.weeklyReportEnabled,
          onCheckedChange = { on ->
            if (on && needsPermission()) weeklyPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS) else viewModel.setWeeklyReport(on)
          },
          modifier = Modifier.testTag("settings_weekly_report")
        )
        val billPermission = androidx.activity.compose.rememberLauncherForActivityResult(
          androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { granted -> if (granted) viewModel.setBillReminders(true) }
        SettingsSwitchItem(
          title = "결제일 미리 알림",
          subtitle = "카드 결제일·대출 상환일 3일 전, 고정 지출 하루 전에 알려 드려요 (결제일은 홈 → 카드를 눌러 수정에서 넣어 주세요)",
          icon = Icons.Filled.NotificationsActive,
          checked = settings.billRemindersEnabled,
          onCheckedChange = { on ->
            if (on && needsPermission()) billPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS) else viewModel.setBillReminders(on)
          },
          modifier = Modifier.testTag("settings_bill_reminders")
        )
        val backupPermission = androidx.activity.compose.rememberLauncherForActivityResult(
          androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
        ) { granted -> if (granted) viewModel.setBackupReminder(true) }
        SettingsSwitchItem(
          title = "백업 알림",
          subtitle = "2주 넘게 백업하지 않았거나 자동 백업이 실패하면 알려 드려요",
          icon = Icons.Filled.NotificationsActive,
          checked = settings.backupReminderEnabled,
          onCheckedChange = { on ->
            if (on && needsPermission()) backupPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS) else viewModel.setBackupReminder(on)
          },
          modifier = Modifier.testTag("settings_backup_reminder")
        )
      }
    }

    SettingsSection("화면") {
      SettingsItem(
        title = "칭호 ${settings.titlesUnlocked.size}/${com.moneyflow.domain.Titles.all.size}",
        subtitle = "꾸미기 보상만 있어요 · 점수 게이지 모양·강조색·테두리 바꾸기",
        icon = Icons.Filled.AutoAwesome,
        onClick = onOpenTitles,
        modifier = Modifier.testTag("settings_titles")
      )
      val widgetContext = androidx.compose.ui.platform.LocalContext.current
      SettingsItem(
        title = "위젯 설정",
        subtitle = "홈 화면 위젯에 보일 항목(최대 3개)·기록 버튼·금액 가리기",
        icon = Icons.Filled.Widgets,
        onClick = { widgetContext.startActivity(android.content.Intent(widgetContext, com.moneyflow.widget.WidgetConfigActivity::class.java)) },
        modifier = Modifier.testTag("settings_widget")
      )
      SettingsSwitchItem(
        title = "간단 모드",
        subtitle = "글씨를 크게 하고, 첫 화면을 이번 달 쓴 돈과 큰 기록 버튼만으로 보여 줘요 (부모님용)",
        icon = Icons.Filled.Info,
        checked = settings.simpleMode,
        onCheckedChange = viewModel::setSimpleMode,
        modifier = Modifier.testTag("settings_simple_mode")
      )
      ThemeMode.entries.forEach { mode ->
        SettingsRadioItem(
          title = when (mode) {
            ThemeMode.SYSTEM -> "시스템 설정 따르기"
            ThemeMode.LIGHT -> "라이트"
            ThemeMode.DARK -> "다크"
          },
          selected = settings.themeMode == mode,
          onSelect = { viewModel.setThemeMode(mode) }
        )
      }
    }

    SettingsSection("휴지통") {
      SettingsItem(
        title = "휴지통",
        subtitle = "지운 내역은 30일 동안 여기서 되살릴 수 있어요",
        icon = Icons.Filled.Delete,
        onClick = onOpenTrash,
        modifier = Modifier.testTag("settings_trash")
      )
    }

    SettingsSection("도움") {
      SettingsItem(
        title = "업데이트 내역",
        subtitle = "버전마다 바뀐 점을 볼 수 있어요",
        onClick = onOpenReleaseHistory,
        modifier = Modifier.testTag("settings_release_history")
      )
      SettingsItem(
        title = "문제 보고",
        subtitle = "앱 오류 기록을 보고 보낼 수 있어요",
        onClick = onOpenReport,
        modifier = Modifier.testTag("settings_report")
      )
      SettingsItem(
        title = "개인정보 처리방침",
        subtitle = "무엇을 어디에 저장하고 무엇을 보내는지",
        onClick = onOpenPrivacy,
        modifier = Modifier.testTag("settings_privacy")
      )
      if (BuildConfig.DEBUG || devTaps >= 7) SettingsItem(
        title = "새 기능 확인하기",
        subtitle = "확인이 필요한 기능을 시험하고, 결과를 복사해 보낼 수 있어요",
        onClick = onOpenFeatureCheck,
        modifier = Modifier.testTag("settings_feature_check")
      )
      SettingsItem(
        title = "버전",
        icon = Icons.Filled.Info,
        trailing = BuildConfig.VERSION_NAME,
        showChevron = false,
        onClick = { devTaps++ },
        modifier = Modifier.testTag("settings_version")
      )
    }
    Spacer(Modifier.height(24.dp))
  }
}
